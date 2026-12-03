# 开发任务书 05 · exam + agent-question（+ agent-score）

## 一、任务概述

| 项目 | 内容 |
|---|---|
| 任务名称 | exam_question json 列容错 + 批改重试与教师覆写 + 错题/题库优化 + 出题/批改智能体校验接入 + 学情 DWD 拉取接口 |
| 负责人 | 潘魏诚 |
| 涉及模块 | exam（业务）、agent-question（出题）、agent-score（批改，归并）、exam-api / agent-question-api / agent-score-api（契约）；校验依赖 knowledge（唐罗晨阳），**学情 DWD 拉取供 analysis 数据中台（丁宇轩）** |
| 核心功能 | ① exam_question json 列容错 TypeHandler（解全表 500）**＋题库题型扩展重构（payload 整合 / domain+Handler 注册表 / 快照 Handler 驱动 / teach 枚举去重）** ② 批改任务重试 + 教师人工覆写 ③ 错题快照版本兼容 + 写入侧 json 校验 ④ question/score 接教材校验 + score 统一 Result ⑤ 新增学情 DWD 拉取契约（批改/错题增量，供 analysis 中台；原 ExamStatsApi 聚合方案作废） |
| 优先级 | **P0（json 容错 + 题库题型扩展重构，两项先行）** + P1（批改/错题/agent/DWD 拉取）。本轮只做代码级，编译级验证 |
| 前置依赖 | `ExamGradingTask` 实体已存在（status=PENDING/DONE/FAILED，**无 retry_count、无覆写字段**）；`ExamGradingServiceImpl.gradeAsync` 已 `@Async`；`ExamQuestion` 多个 json 列用 `JacksonTypeHandler`（严格，一条坏数据全表 500）；`QuestionGenerateResponse`/`ScoreEvaluateResponse` 已标准化；question/score 主代码未接 verify |
| 本次新增表 | 无新表；`exam_question` 新增 `payload` 列（题型独有状态整合），`exam_grading_task` 扩展字段（retry_count + 覆写字段），均先 ALTER |
| 内容来源 | 《微服务架构整体设计方案 (3)》§7.2.5/§7.3.3/§7.3.4；磁盘现状脚本统计（2026-11-15）；exam_question json 列历史 incident；**《26.11.1.1题库题型扩展实现方案》《题库题型扩展改后代码》（docs/work/26.12，重构任务 1B 的契约与代码基线）** |

> **口径（全组统一）**：以磁盘现状为准；已开发接口按「优化」，新链路给到接口路径 + DTO + 实体 + 数据定义层，不展开 Controller/Service 完整实现（关键算法给参考实现）。**凡需运行/学习微服务中间件（Nacos 联调、MQ、Dify 工作流）本轮延缓，放后续阶段，不砍、逐步落入。** 本机无 Nacos/Dify，跨服务与 AI 链路只做编译级验证。
> 归并说明：agent-score（作业批改）与 exam 批改链路强耦合，未单独点名，归本任务书。

---

## 二、任务 1：exam_question json 列容错与题库题型扩展重构（P0，优化 + 新增·高优先级）

### 2.1 现状与关键点
- `ExamQuestion`（`@TableName(autoResultMap=true)`）多个 json 列用 `JacksonTypeHandler`，对元素类型与未知键严格：一条形状不符的数据让**整表查询** 500（历史 incident：knowledge_points 存了名称而非 id、requirements 存了对象而非字符串、legacy `output` 键）。
- 涉及 json 列：`render_config`(JsonNode)、`requirements`(List<String>)、`hints`(List<String>)、`related_question_ids`(List<Long>)、`answer`(JsonNode)、`ability_dimensions`(List<String>)、`common_mistakes`(List<String>)、`knowledge_points`(List<Long>)、`test_cases`(List<TestCase>)。
- answer 契约（已定）：entity 持 `JsonNode`，DTO/消费方持 `String`，按题型扁平化输出，**禁止裸 toString()**。

### 2.2 容错 TypeHandler（参考实现）
```java
package com.amlve.exam.handler;

import com.baomidou.mybatisplus.extension.handlers.JacksonTypeHandler;
import com.fasterxml.jackson.databind.JsonNode;
import org.apache.ibatis.type.JdbcType;
import java.sql.*;

/**
 * 容错 json handler：单条形状不符时跳过该字段并告警，不再让整表查询 500。
 * 继承 JacksonTypeHandler，仅重写读取分支的异常处理。
 */
public class TolerantJsonTypeHandler extends JacksonTypeHandler {
    public TolerantJsonTypeHandler(Class<?> type) { super(type); }

    @Override
    public Object getNullableResult(ResultSet rs, String columnName) throws SQLException {
        try {
            return super.getNullableResult(rs, columnName);
        } catch (Exception e) {
            // 记 warn（含列名 + 主键定位），返回 null，让该行其余字段照常读出
            log.warn("exam_question json 列形状不符，已跳过: column={}", columnName, e);
            return null;
        }
    }
    // 另两个 getNullableResult 重载同样包 try-catch
}
```
实体替换（逐列）：
```java
// ExamQuestion：把 strict 的 JacksonTypeHandler 换成容错 handler（按列类型构造）
@TableField(value = "knowledge_points", typeHandler = TolerantJsonTypeHandler.class)
private List<Long> knowledgePointIds;
@TableField(value = "requirements", typeHandler = TolerantJsonTypeHandler.class)
private List<String> requirements;
@TableField(value = "test_cases", typeHandler = TolerantJsonTypeHandler.class)
private List<TestCase> testCases;
// answer / renderConfig 保持 JsonNode，其余 json 列同理替换
```

### 2.3 实现要点
| 要点 | 说明 |
|---|---|
| 跳过策略 | 元素类型不符/未知键 → 该字段置 null + warn，不让整行/整表失败 |
| 定位 | warn 带列名 + 主键，便于事后修数据 |
| 存量修复 | 附存量坏数据修复脚本（temp/ 已有 exam_question_backup 可参照），修复前备份 |
| 写入侧约束 | 与容错配套，写入侧校验 json 形状（任务 3），防止新坏数据再入库 |
| answer 契约 | entity JsonNode、DTO String、按题型扁平化，不裸 toString |

### 2.4 重构目标与边界（任务 1B，P0·新增，与 2.1~2.3 同一数据层，先行）

> 定性：**题型处理器策略注册表（Handler Registry）+ Handler 内工厂方法**，不是经典工厂模式。
> 契约与代码基线：`docs/work/26.12/26.11.1.1题库题型扩展实现方案.md`（方案）与 `docs/work/26.12/题库题型扩展改后代码.md`（改后代码，含完整 DDL/领域层/Handler/VO 示例）。本节是两者的任务化摘要，实施细节以两份文档为准。

| 目标 | 落点 |
|---|---|
| 独有状态整合 | `exam_question` 新增 `payload JSON NULL`，把 options / code_framework / requirements / render_config / test_cases 收进 payload（公共列与 answer 保留列，禁止进 payload；payload 带 `v` 版本号） |
| 领域模型 | 新增 `com.amlve.exam.domain.Question` 抽象基类 + 6 子类（Choice/FillIn/Judge/ProgramRead/Programming/ShortAnswer），与 MP 实体解耦 |
| 转换层 | 新增 `com.amlve.exam.handler.*`：`QuestionHandler` 接口 + 6 实现 + `QuestionHandlerRegistry`（EnumMap，重复注册即抛）+ `QuestionHandlerChecker`（ApplicationRunner 启动自检） |
| 分支收敛 | `QuestionAnswerCodec` / `QuestionRenderConfigCodec` 的 switch 拆入各 Handler；`ExamQuestionGenerator.mapType` 字符串 switch 收敛为枚举映射；写入组装改「公共字段主流程填 + Handler 摘独有字段」 |
| 快照解耦 | `QuestionSnapshotCodec.viewOf/judgeOf` 白名单改为 Handler 的 `toSnapshotView/toSnapshotJudge`；fingerprint 纳入 payload 独有字段（options/testCases/codeFramework），版本更迭可触发 |
| 枚举去重 | 删除 `com.amlve.teach.enums.QuestionTypeEnum` 副本，`TeachServiceImpl` 三处 nameOf 改用 common `QuestionTypeEnum`（先核对 code↔desc 一致） |
| 硬契约 | **study 判分链路继续消费扁平 answer 字符串**（Handler.toFlatAnswer 保留扁平输出，跨服务 DTO answer 不变），本轮 study 零改动 |
| VO 分层 | exam-api 新增抽象 `QuestionDetailVO` + 6 扁平子 VO（管理端），学生端 VO 剔除 answer/analysis/is_correct；跨服务 `QuestionDetailResponse` 保留扁平 answer |

### 2.5 四阶段实施（每阶段可独立上线/回滚，禁止一步删列）

| 阶段 | 内容 | 上线门槛 |
|---|---|---|
| 一：加列 | `ALTER TABLE exam_question ADD COLUMN payload JSON NULL`；DO 加字段（JacksonTypeHandler）；老题型走老列，新题型可写 payload | online DDL，当前表仅约 15 行，锁表风险极低 |
| 二：模型与 Handler | domain 6 子类 + handler 6 实现 + 注册表 + 启动自检；两个 Codec 逻辑迁入；写入/读取切新模型，老列**双写**；快照 Handler 驱动 + fingerprint 扩展 | 启动自检通过；双写期校验 payload 与老列一致 |
| 三：迁移与切读 | 迁移脚本按 type 组装 payload；抽样比对「老列解析结果 == payload 解析结果（含 toFlatAnswer）」；读取优先 payload、兜底老列 | 抽样 100% 一致 |
| 四：清理 | 老列 rename `_deprecated_*` 观察一版后删除；移除双写与兜底；删两个 Codec 与 teach 枚举副本 | 观察期无差异 |

### 2.6 关键约束（写代码前必须遵守）

1. payload 只放**独有且低频查询**的状态；公共字段、answer、统计列禁止进 payload。
2. payload 反序列化 `FAIL_ON_UNKNOWN_PROPERTIES=false`，按 `v` 版本兜底解析，老结构变更不炸读。
3. 启动自检遍历 `QuestionTypeEnum.values()` 逐个 get，漏注册/重复注册在启动期暴露。
4. Handler 只依赖 ObjectMapper/工具类/Mapper，禁止反向依赖 Service（防循环依赖）；事务、AI 调用、权限留在 Service。
5. 学生端 VO 不含 answer/analysis/is_correct；防泄题不靠字段权限判断。
6. 管理端入参不再复用 `ExamQuestion.TestCase` 内部类，改独立 DTO。

### 2.7 交付物

- 新增：`exam/domain/*`（7 类）、`exam/handler/*`（接口+6 实现+注册表+自检+抽象基类）、`examapi/dto/response/QuestionDetailVO` 及 6 子 VO。
- 修改：`ExamQuestion`（payload 字段、双写）、`ExamQuestionGenerator`、`ExamQuestionAdminController`、`ExamQuestionApiImpl`、`ExamQuestionServiceImpl`、`QuestionSnapshotCodec`、`TeachServiceImpl`（枚举去重）。
- 迁移：payload 回填脚本 + 一致性抽样脚本；`_deprecated_*` 清理脚本（阶段四）。

---

## 三、任务 2：批改重试与教师覆写（P1，优化）

### 3.1 现状与关键点
- `ExamGradingTask` 已有：id/homeworkId/userId/totalScore/studentScore/scoreDetail/status/errorMessage；status 枚举 PENDING(0)/DONE(1)/FAILED(2)。**无 retry_count，无教师覆写字段**。
- `ExamGradingController` 现仅 `GET /api/exam/grading/result/{homeworkId}`，**无覆写接口**。
- `gradeAsync` 已 `@Async("examGradingExecutor")`，本轮补重试 + 覆写，不引入 MQ（MQ 放后续）。

### 3.2 接口清单
| 接口 | 方法 | 权限 | 说明 |
|---|---|---|---|
| /api/exam/grading/result/{homeworkId} | GET | TEACHER/STUDENT | 批改结果（已有，学生只查自己） |
| /api/exam/grading/override | PUT | TEACHER | **新增**：教师人工覆写某题得分（方案 §7.2.4 二次覆写） |
| /api/exam/grading/retry/{taskId} | POST | TEACHER/ADMIN | **新增**：失败任务手动重试 |
| /api/exam/score/ai/save | POST | 内部 Feign | AI 批改结果入库标准化（方案 §7.2.5，核实是否已有，无则补） |

### 3.3 实体扩展（先 ALTER 再上代码）
```sql
ALTER TABLE exam_grading_task
  ADD COLUMN retry_count   INT DEFAULT 0,
  ADD COLUMN override_score INT NULL,        -- 教师覆写总分（为空表示未覆写）
  ADD COLUMN override_by    BIGINT NULL,     -- 覆写教师ID
  ADD COLUMN override_time  DATETIME NULL;
```
```java
// ExamGradingTask 增字段：
@TableField("retry_count")
private Integer retryCount;
@TableField("override_score")
private Integer overrideScore;
@TableField("override_by")
private Long overrideBy;
@TableField("override_time")
private LocalDateTime overrideTime;
// ScoreDetailItem 增 overrideScore（单题覆写），与总分覆写口径二选一，见待确认
```

### 3.4 覆写请求 DTO
```java
package com.amlve.exam.dto.request;

import jakarta.validation.constraints.NotNull;
import lombok.Data;
import java.util.List;

/** 教师人工覆写批改结果 */
@Data
public class GradingOverrideRequest {
    @NotNull(message = "批改任务ID不能为空")
    private Long taskId;
    /** 单题覆写明细 */
    private List<OverrideItem> items;

    @Data
    public static class OverrideItem {
        @NotNull
        private Long questionId;
        @NotNull
        private Integer score;       // 覆写得分（0~fullScore）
        private String reason;       // 覆写理由
    }
}
```

### 3.5 实现要点
| 要点 | 说明 |
|---|---|
| 重试 | FAILED 任务 retry_count++ 后重新 gradeAsync；设最大重试次数（建议 3），超限保持 FAILED 待人工 |
| 覆写优先 | 覆写后学生成绩以 override 为准，原 AI 得分保留可追溯；覆写仅 TEACHER，且只能覆写自己带的班 |
| 幂等 | 重试/覆写幂等，并发不重复加分 |
| 异步 MDC | gradeAsync 异步线程 requestId 会丢，入口透传（与 common 任务书同口径） |

---

## 四、任务 3：错题 / 题库优化（P1，优化）

### 4.1 接口清单（已有，优化）
| 接口 | 方法 | 权限 | 说明 |
|---|---|---|---|
| /api/exam/wrong-question/** | GET/POST | STUDENT | 错题收录/复盘（已有快照机制） |
| /api/exam/question/admin/** | GET/POST/PUT/DELETE | TEACHER/ADMIN | 题库管理（补写入侧 json 校验） |

### 4.2 实现要点
| 要点 | 说明 |
|---|---|
| 错题快照 | `ExamQuestionSnapshot` 已保留学生错题版本，核实题目发布后版本更迭兼容（历史已修，回归） |
| 写入侧校验 | 题库 save/update 校验 json 列形状（knowledge_points 必须 id、requirements 必须字符串数组、test_cases 必须 expectedOutput），与任务 1 容错配套 |
| 错题归档 | ExamWrongQuestionApi.archiveWrongQuestion(s) 已 Feign，核实批改后归档触发 |

---

## 五、任务 4：agent-question 出题智能体优化（P1，优化）

### 5.1 现状与关键点
- `QuestionAgent.generate`（POST /internal/agent/question/generate）已实现，被 exam `ExamQuestionGenerator` 调用。
- `QuestionGenerateResponse` **已标准化**：questions(List<QuestionItem>)/total/status/errorMsg；QuestionItem 含 type/difficulty/knowledgePoints/content/renderConfig/options/answer/analysis/testCases/hints/weight 等。**不重新定义 DTO**。
- 真实缺口：**教材校验未接**（仅 qa 接了 verify）。

### 5.2 已有 DTO（沿用，关键字段）
```java
// QuestionGenerateRequest（已有）：chapterId, chapterName, difficulty(DifficultyConfig),
//   questionType(choice/fill/judge/read/correct/programming/all), count, userInstruction, allocation
// QuestionGenerateResponse.QuestionItem（已有）：id, type, difficulty(basic/intermediate/advanced),
//   knowledgePoint(s), content, shortTitle, renderConfig(JsonNode), options, answer, analysis,
//   difficultyScore, cognitiveLevel, requirements, codeFramework, hints, testCases, weight ...
```

### 5.3 实现要点
| 要点 | 说明 |
|---|---|
| 教材校验接入 | 生成题目经 `KnowledgeChapterApi.verify` 校验贴合章节，超纲题拦截 |
| 分层命题 | 核实 basic/intermediate/advanced 分层与知识点权重命题（权重取 knowledge WeightConfig，allocation 已传入） |
| 题型模板 | 核实各题型 renderConfig/testCases 形状与任务 1 写入校验一致 |
| Dify 工作流 | 出题工作流（docs/dify_workflow/出题智能体.yml）调整放后续 |

---

## 六、任务 5：agent-score 批改智能体优化（P1，优化）

### 6.1 现状与关键点
- `ScoreAgentClient.evaluate`（POST /internal/agent/score/evaluate）已实现，被 exam `ExamGradingServiceImpl` 调用。
- **返回裸 `ScoreEvaluateResponse`，未包 Result**（与其他 agent 不一致）→ 本轮统一为 `Result<ScoreEvaluateResponse>`。
- `ScoreEvaluateResponse` 已标准化：score/isCorrect/errorDetail/knowledgePoints/analysis/suggestion。**不重新定义出参**。
- 教材校验未接。

### 6.2 契约统一（优化）
```java
// ScoreAgentClient（改返回类型，通知 exam 调用方同步）
@PostMapping("/evaluate")
Result<ScoreEvaluateResponse> evaluate(@RequestBody ScoreEvaluateRequest request);
```
```java
// ScoreEvaluateRequest（已有）：questionId, questionType(1选择/2填空/3判断/4程序阅读/5编程/6简答),
//   questionContent, standardAnswer, studentAnswer, fullScore, chapterId, chapterName, knowledgePoints
// ScoreEvaluateResponse（已有）：score, isCorrect, errorDetail(ErrorDetail.errors[]),
//   knowledgePoints, analysis(Markdown), suggestion
```

### 6.3 实现要点
| 要点 | 说明 |
|---|---|
| Result 统一 | evaluate 包 Result，exam 调用方解包同步改；属破坏性变更，群里对齐后一次性改 |
| 教材校验接入 | 批改解析经 verify 校验，超纲补救建议拦截 |
| 柔性评分 | 方案 §7.2.4：编程题逻辑正确即得分，不卡死格式；核实四维评分（功能/语法/逻辑/规范） |
| 错因归类 | errorDetail.errorType（SYNTAX/LOGIC/CONCEPT/FORMAT/MISSING/OTHER）核实齐全 |
| Dify 工作流 | 批改工作流（docs/dify_workflow/作业批改智能体.yml）放后续 |

---

## 七、api 模块接口补充（供跨模块调用）

### 7.1 现有契约（已 Feign，沿用）
- `ExamQuestionApi`：getQuestionDetail / getQuestionsByIds / updateStatistics / getQuestionsByChapter
- `ExamWrongQuestionApi`：archiveWrongQuestion / archiveWrongQuestions / getRetryPayload

### 7.2 学情 DWD 拉取契约（供 analysis 数据中台）

> 原 `ExamStatsApi.aggregate` 聚合方案**作废**：学情聚合统一由 analysis 中台加工（任务书 01 §4.3/§4.4）；exam 只提供明细增量。

| 接口 | 方法 | 权限 | 说明 |
|---|---|---|---|
| /internal/exam/dwd/grading/pull | POST | 内部 Feign | 已批改任务增量（status=1）：taskId / homeworkId / userId / studentScore / totalScore / scoreDetail[{questionId,score,fullScore}] / updateTime / deleted |
| /internal/exam/dwd/wrong/pull | POST | 内部 Feign | 错题增量：id / userId / questionId（快照解析） / source / wrongCount / mastered / lastWrongTime / updateTime / deleted |

统一请求：sinceTime / lastId / limit（1~500）；统一返回：records / nextWatermark / nextLastId / hasMore。

**口径承诺（analysis 汇总正确性依赖，写代码前群里确认）**

1. 批改完成、失败重试、教师覆写都必须刷新 `exam_grading_task.update_time`（列 ON UPDATE，写入代码不得绕过）——analysis 以它做增量与覆盖；
2. score_detail 展开到题：questionId / score / fullScore；分析侧按 `score == fullScore` 判正确（部分得分不计正确率、计入掌握率）；
3. 错题 pull 的 `questionId` 必须由快照（`exam_question_snapshot.question_id`）解析后给出，不能只给 snapshotId；
4. 知识点与章节不随明细重复下发：analysis 复用 `ExamQuestionApi.getQuestionsByIds` 批量补全；
5. 逻辑删除随增量返回（deleted=1）；批量超 500 返回 PARAM_ERROR；查不到返回空结构；**禁止 analysis 直查 exam 表**。

---

## 八、涉及数据表

### 8.1 已有表（本次读写 / 扩展）
| 表名 | 操作 | 说明 |
|---|---|---|
| exam_question | 读写 + ALTER | json 列容错 + 写入侧校验 + **新增 payload 列（题型独有状态整合，双写过渡）**，不重建 |
| exam_grading_task | 读写 + ALTER | 补 retry_count + 覆写字段（先 ALTER 再上代码） |
| exam_question_snapshot | 读写 | 错题快照版本兼容 |
| exam_wrong_question | 读写 | 错题归档/复盘 |
| exam_homework_submit | 只读（配合 DWD 拉取） | 作业提交明细；analysis 中台事实来源之一，经拉取接口出域 |
| exam_question_difficulty_config | 只读 | 难度配置 |

### 8.2 本次新增表
无新表（exam_grading_task 扩展字段）。

---

## 九、权限控制

| 操作 | 权限 |
|---|---|
| 批改结果查询 | TEACHER（自己的班）/ STUDENT（只能查自己） |
| 教师覆写 / 重试 | TEACHER（覆写自己带的班）/ ADMIN（重试） |
| 题库管理 | TEACHER/ADMIN |
| 错题收录/复盘 | STUDENT（只能操作自己） |
| /internal/exam/**、/internal/agent/question/**、/internal/agent/score/** | 内部服务 Feign |

落地口径：写接口 `@PreAuthorize` 到方法级（九月静态测试已把只用 isAuthenticated() 列为 exam 缺陷，本轮回归）；学生数据隔离走 SecurityUtils.getCurrentUserId()，不接受前端传 userId。

---

## 十、验收标准

- [ ] exam_question 含一条形状不符 json 数据时，整表查询不再 500，坏字段置 null + warn 带主键定位
- [ ] answer 契约：entity JsonNode、DTO String、按题型扁平化，无裸 toString
- [ ] **题型扩展重构（P0）**：新增第七种题型不改表结构，仅新增 Handler + Payload + 子 VO + enum 值 + 前端 Renderer，启动自检通过
- [ ] **题型扩展重构（P0）**：漏写 Handler / 同题型重复注册时服务启动失败并给出明确报错
- [ ] **题型扩展重构（P0）**：存量 6 题型 payload 解析结果与老列一致，toFlatAnswer 输出一致（抽样 100%）
- [ ] **题型扩展重构（P0）**：study 客观题判分链路零改动回归通过（扁平 answer 契约未破坏）
- [ ] **题型扩展重构（P0）**：快照 view/judge 覆盖新题型独有字段，fingerprint 对 options/testCases/codeFramework 变化触发新版本
- [ ] **题型扩展重构（P0）**：每个 Handler 的 fromAiJson/toPayload/fromPayload/toDetailVO 往返一致性单测覆盖；teach 枚举副本删除后 typeName 输出不变
- [ ] 写入侧 json 校验生效，新坏数据被拦
- [ ] exam_grading_task retry_count/覆写字段 ALTER 落库，实体对齐
- [ ] FAILED 任务重试 retry_count++，超最大次数保持 FAILED；重试幂等
- [ ] 教师覆写仅 TEACHER 且限自己带的班，覆写后成绩以 override 为准、原分可追溯
- [ ] 错题快照版本更迭兼容回归通过
- [ ] agent-question 输出经 verify 校验，超纲题被拦
- [ ] agent-score evaluate 统一 Result，exam 调用方同步；柔性评分/错因归类核实
- [ ] DWD 两拉取按 (update_time, id) 增量翻页正确；批改完成/重试/覆写后 update_time 刷新可被捕获
- [ ] 错题 pull 返回快照解析后的 questionId；删除记录随增量返回；limit>500 拒绝
- [ ] ExamStatsApi 聚合方案已移除（grep 无残留），analysis 只经 DWD + getQuestionsByIds 取数
- [ ] 全部新增接口补 @Valid 与统一 Result

---

## 十一、跨模块依赖与待确认事项

### 11.1 跨模块依赖
| 依赖 | 提供方 | 影响范围 | 未就绪时的处理 |
|---|---|---|---|
| KnowledgeChapterApi.verify | 唐罗晨阳（04，已 Feign） | question/score 教材校验 | 已有，直接接 |
| StudyProgramming.judgeProgramming | 蔡剑飞（02） | 编程题判分 | 已有契约，Feign 化后联调 |
| common Result 新字段 | 丁宇轩（01） | 返回结构 | 等 common 先交付 |
| study 扁平 answer 契约（重构约束） | 蔡剑飞（02，已消费 ExamQuestionApi） | 题型扩展重构不得改跨服务 answer 输出；重构后需回归客观题判分 | 由本任务 Handler.toFlatAnswer 保证，study 零改动 |

### 11.2 我卡别人
ExamStatsApi（新增）是丁宇轩 analysis 掌握率/薄弱点的数据源 → 契约尽早给 01 对齐。

### 11.3 待确认（写代码前群里对齐）
| 序号 | 待确认项 | 当前文档写法 |
|---|---|---|
| 1 | 覆写粒度：总分 vs 单题 | 正文给单题 items + 总分 override_score，落地二选一统一 |
| 2 | score evaluate 包 Result 是破坏性变更 | 群里对齐后 exam 调用方一次性同步改 |
| 3 | 最大重试次数 | 建议 3，可配 |
| 4 | /api/exam/score/ai/save 是否已有 | 先核实磁盘，无则补 |
| 5 | 容错 handler 是否影响写入序列化 | 只改读取分支，写入仍严格校验 |

---

## 十二、后续阶段（微服务中间件，逐步落入·不砍）

| 项 | 触发的中间件/能力 | 落入时机 |
|---|---|---|
| 批量批改 MQ 异步（增强现有线程池）+ 死信队列 | MQ | 学 MQ 后 |
| question/score Dify 工作流 | Dify（出题/作业批改智能体.yml） | 起 Dify 后 |
| exam ↔ question/score/study 跨服务联调 | Nacos + Feign | 起 Nacos 后 |
| 大规模题库生成异步 | MQ | 学 MQ 后 |
| 考评数据汇入数据中台 | 统计聚合 | 中期 |

---

## 十三、人日与提交提醒

- 人日：json 容错 1 + **题库题型扩展重构 5（payload 0.5 + 领域模型/Handler 2 + 迁移切读 1 + 快照/枚举收敛 0.5 + 清理与回归 1）** + 批改重试/覆写 1.5 + 错题/题库 1 + question 优化 1 + score 优化 1 + 学情 DWD 拉取 0.5 = **11 人日**。P0 两项先行：json 容错（解全表 500 风险）→ 题型扩展重构（payload 列先上，四阶段推进）。
- 重构基线未提交，先提交基线再开本轮；json 容错附存量修复脚本与备份；exam_grading_task ALTER 与 score Result 变更单独 commit 并群里通知。