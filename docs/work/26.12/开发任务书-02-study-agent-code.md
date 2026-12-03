# 开发任务书 02 · study + agent-code

## 一、任务概述

| 项目 | 内容 |
|---|---|
| 任务名称 | study-api 跨服务契约 Feign 化 + 学习进度查询补全 + 学情数据拉取契约（DWD）+ 代码调试智能体校验接入 |
| 负责人 | 蔡剑飞 |
| 涉及模块 | study（业务）、agent-code（代码调试智能体）、study-api / agent-code-api（契约）；**DWD 三拉取是 agent-analysis 数据中台的数据源（丁宇轩，任务书 01）**，code 校验依赖 knowledge（唐罗晨阳） |
| 核心功能 | ① 把已有 study-api 普通接口 Feign 化（行为上报/班级统计/编程判题）② 新增按用户列表/班级取进度查询接口 ③ **学情 DWD 三拉取契约（practice / code-run / behavior，analysis 中台唯一数据出口）** ④ agent-code 防代写核实 + 接教材校验 |
| 优先级 | **P0（study-api 契约 + DWD 三拉取是全组关键路径起点）** + P1（code 优化）。本轮只做代码级，编译级验证 |
| 前置依赖 | study-api 已有 `StudyBehaviorApi`/`StudyStatisticsService`/`StudyProgramming`（普通接口，未 Feign）、`StudyPracticeApi`（已 Feign）；实体 `StudyLearningProgress`/`StudyBehavior` 等已存在；`CodeAgentClient.debug` 已实现且 `CodeDebugResponse` 已标准化；`study_practice_record` 为 (user,question) 当前态且 `update_time` 随重做刷新 |
| 本次新增表 | 无（复用 study_learning_progress / study_behavior / study_practice_record / study_code_run_record / study_question_status） |
| 内容来源 | 《微服务架构整体设计方案 (3)》§7.2.3/§7.3.2；磁盘现状脚本统计（2026-11-15）；system 收尾任务书 §2.9 对 study-api 进度接口的依赖 |

> **口径（全组统一）**：以磁盘现状为准；已开发接口按「优化/扩展」，新链路给到接口路径 + DTO + 实体 + 数据定义层，不展开 Controller/Service 完整实现（关键算法给参考实现）。**凡需运行/学习微服务中间件（Nacos 联调、MQ、Dify 工作流）本轮延缓，放后续阶段，不砍、逐步落入。** 本机无 Nacos/Dify，跨服务与 AI 链路只做编译级验证。

---

## 二、任务 1：study-api 跨服务契约 Feign 化（P0，关键路径起点）

### 2.1 现状与关键点
- study-api 现有 4 个契约：`StudyPracticeApi`（**已 Feign**，getQuestionStatusBatch/getQuestionStatus）、`StudyBehaviorApi`、`StudyStatisticsService`、`StudyProgramming`（后三者为**普通接口，未 Feign 化**，目前只能 study 模块内本地调用）。
- teach `ClassAnalysisController` 的占位 TODO、丁宇轩 analysis 的数据源，都等这些接口跨服务可用。**本任务最优先交付契约草案**（第 1 天发群里对齐）。
- Feign 化方式：给已有接口加 `@FeignClient` + 在 study 侧补 internal 控制器实现，**接口签名与 DTO 不动**，避免下游改造。

### 2.2 接口清单（internal，供跨服务 Feign 调用）
| 接口 | 方法 | 权限 | 说明 |
|---|---|---|---|
| /internal/study/behavior/report | POST | 内部 Feign | 行为上报（已有 StudyBehaviorApi.report，异步落库 study_behavior） |
| /internal/study/stats/class | POST | 内部 Feign | 班级统计（已有 StudyStatisticsService.getClassStatistics，总人数+平均进度+开始/完成数） |
| /internal/study/programming/judge | POST | 内部 Feign | 编程题判题（已有 StudyProgramming.judgeProgramming，exam 批改调用） |
| /internal/study/progress/listByUserIds | POST | 内部 Feign | **新增**：按用户ID列表 + 可选章节取进度（teach 班级学情聚合用） |
| /internal/study/progress/getByUser | POST | 内部 Feign | **新增**：按单用户 + 可选章节取进度明细 |

### 2.3 Feign 化改造（已有接口加注解，签名不动）
```java
// StudyBehaviorApi（已有，补注解）
@FeignClient(name = "study-service", contextId = "studyBehaviorApi",
        path = "/internal/study/behavior", configuration = FeignConfig.class)
public interface StudyBehaviorApi {
    @PostMapping("/report")
    Result<Void> report(@RequestBody StudyBehaviorReportRequest request);
}
```
```java
// StudyStatisticsService（已有，补注解）
@FeignClient(name = "study-service", contextId = "studyStatisticsService",
        path = "/internal/study/stats", configuration = FeignConfig.class)
public interface StudyStatisticsService {
    @PostMapping("/class")
    Result<ClassStatisticsResponse> getClassStatistics(@RequestParam("classId") Long classId);
}
```
```java
// StudyProgramming（已有，补注解）
@FeignClient(name = "study-service", contextId = "studyProgramming",
        path = "/internal/study/programming", configuration = FeignConfig.class)
public interface StudyProgramming {
    @PostMapping("/judge")
    Result<ProgrammingJudgeResponse> judgeProgramming(@RequestBody ProgrammingJudgeRequest request);
}
```
> 已有 DTO 沿用，不重复定义：
> - `StudyBehaviorReportRequest{userId, behaviorType(BehaviorType 枚举), chapterId, questionId, duration, detail(Map)}`
> - `ClassStatisticsResponse{totalStudents, avgProgress, className, startedCount, completedCount}`
> - `ProgrammingJudgeRequest / ProgrammingJudgeResponse`（注意现有包名 `dto.resquest` 拼写错误，Feign 化时顺手归位 `dto.request`，见待确认）

### 2.4 新增进度查询契约（StudyProgressApi）
```java
package com.amlve.studyapi.service;

import com.amlve.common.request.Result;
import com.amlve.common.web.feign.FeignConfig;
import com.amlve.studyapi.dto.request.ProgressQueryRequest;
import com.amlve.studyapi.dto.response.StudyProgressDTO;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import java.util.List;

@FeignClient(name = "study-service", contextId = "studyProgressApi",
        path = "/internal/study/progress", configuration = FeignConfig.class)
public interface StudyProgressApi {
    /** 按用户ID列表 + 可选章节取进度（teach 班级学情聚合用） */
    @PostMapping("/listByUserIds")
    Result<List<StudyProgressDTO>> listProgressByUserIds(@RequestBody ProgressQueryRequest request);

    /** 按单用户 + 可选章节取进度明细 */
    @PostMapping("/getByUser")
    Result<List<StudyProgressDTO>> getByUser(@RequestBody ProgressQueryRequest request);
}
```
```java
package com.amlve.studyapi.dto.request;

import jakarta.validation.constraints.NotEmpty;
import lombok.Data;
import java.util.List;

@Data
public class ProgressQueryRequest {
    /** 用户ID列表；listByUserIds 必填，getByUser 取首个 */
    @NotEmpty(message = "用户ID列表不能为空")
    private List<Long> userIds;
    /** 可选章节；不传则返回该用户全部章节进度 */
    private Long chapterId;
}
```
```java
package com.amlve.studyapi.dto.response;

import lombok.Data;
import java.time.LocalDateTime;

/** 与 study_learning_progress 对齐 */
@Data
public class StudyProgressDTO {
    private Long userId;
    private Long chapterId;
    private Integer progressRate;     // 0~100
    private Integer studyDuration;    // 秒
    private LocalDateTime lastStudyTime;
    private Integer isCompleted;      // 0/1
}
```

### 2.5 实现要点
| 要点 | 说明 |
|---|---|
| 批量上限 | listProgressByUserIds 对超 500 个 userId 返回 PARAM_ERROR（防 IN 过大，与 system UserApi.getUsersByIds 同口径） |
| 章节可选 | chapterId 传入则只查该章节，不传查全部章节 |
| 数据来源 | 直查本模块 study_learning_progress（study 自己的表可直查），按 userId+chapterId 过滤 |
| 空数据 | 查不到返回空列表而非报错，由调用方判断 |
| internal 控制器 | 在 study 侧补 `StudyProgressApiController` 等实现 Feign 接口，复用现有 service |

---

## 三、任务 2：学情数据拉取契约（DWD，P0 数据源）

### 3.1 背景与定位

- 原"学生个人学情端点 `/api/study/learning/personal`"**删除**：学情展示与报告统一归 agent-analysis（任务书 01），study 不再做学情展示层。
- study 的职责变为**数据源**：把刷题、判题、行为三类明细以增量方式提供给 analysis 中台（唯一数据出口），由中台统一加工成掌握率/薄弱点/报告。
- 契约第 1 天与 2.2 一起发群；实现可与 analysis 建表并行。

### 3.2 接口清单（internal，analysis 消费）

| 接口 | 说明 |
|---|---|
| POST /internal/study/dwd/practice/pull | 刷题记录增量 |
| POST /internal/study/dwd/code-run/pull | 判题记录增量 |
| POST /internal/study/dwd/behavior/pull | 学习行为增量 |

统一请求：`sinceTime`（上次水位，可空=全量起步）、`lastId`（同水位翻页游标，默认 0）、`limit`（1~500，超限拒绝）。
统一返回：`records[]`、`nextWatermark`、`nextLastId`、`hasMore`。

### 3.3 字段与口径承诺

**practice/pull（源：study_practice_record）**

| 字段 | 说明 |
|---|---|
| id / userId / questionId / chapterId | 记录主键与学生/题目/章节 |
| practiceMode | 1 随机 / 2 章节专项 / 3 错题重做 |
| isCorrect / score / attemptCount / duration | 当前态结果、得分（主观题）、累计尝试次数、耗时秒 |
| submitTime / updateTime / deleted | 提交时间 / 变更时间（增量依据） / 删除标记 |

- 只回 `status=1`（已提交）且 `is_correct` 非空的记录；草稿不回。

**code-run/pull（源：study_code_run_record）**

| 字段 | 说明 |
|---|---|
| id / userId / questionId / chapterId / knowledgePoints | knowledgePoints 为逗号分隔知识点 ID |
| judgeResult / judgeStatus / passedCount / totalCount | 判题结果（-1 未判也返回，analysis 自过滤） |
| runDuration / createTime / updateTime / deleted | 耗时 / 事件时间 / 变更时间 / 删除标记 |

**behavior/pull（源：study_behavior）**

| 字段 | 说明 |
|---|---|
| id / userId / behaviorType / chapterId / questionId / duration | 行为类型与关联对象、耗时秒 |
| createTime / updateTime / deleted | 事件时间 / 变更时间 / 删除标记 |

**口径承诺（analysis 汇总正确性依赖这三条，写代码前群里确认）**

1. `update_time` 必须真实反映内容变更：刷题重做/改判（把 is_correct 改对）、判题结果写入、行为写入后都要刷新（列默认 ON UPDATE，写入代码不得绕过）。
2. 删除也出现在增量里：`deleted=1` 的记录随 `update_time` 正常返回，analysis 据此软删事实与重算。
3. `study_practice_record` 是 (user, question) **当前态**：重做覆盖同一条（attempt_count 累加、is_correct/score 更新）——analysis 按"每题最新状态"理解与计分。

### 3.4 实现要点

| 要点 | 说明 |
|---|---|
| 增量 SQL 语义 | `(update_time > sinceTime) OR (update_time = sinceTime AND id > lastId)`，`ORDER BY update_time, id LIMIT n`；用本批最大 (update_time, id) 推进游标 |
| 全量起步 | sinceTime 为空按 id 全量翻页（limit=500），完成后水位记本批最大 update_time |
| 删除同步 | 逻辑删除走 UPDATE：deleted 置 1 同时 update_time 刷新（现有逻辑删除字段已具备） |
| 只读 | 拉取接口只读，不影响业务写入；无分布式锁 |
| 性能 | 单批目标 ≤1s；利用 idx_user_id / idx_chapter_id / (update_time) 需确认索引（缺则补） |
| 契约先行 | 第 1 天发出，analysis 可先建表/空跑同步 |

---

## 四、任务 3：agent-code 代码调试智能体优化（P1，优化）

### 4.1 现状与关键点
- `CodeAgentClient.debug`（POST /internal/agent/code/debug）已实现，被 study `CodeRunServiceImpl` 调用。
- `CodeDebugResponse` **已标准化且丰富**：errorLineList/errorReason/optimizeSuggest/standardIdea/knowledgePoints + codeQuality/complexity/steps/commonMistakes/improvements/relatedKnowledge 等子对象。**本任务不重新定义 DTO**。
- 真实缺口：① 防代写约束需核实（steps 引导式、不给完整可运行代码）② **教材校验未接**——当前仅 agent-qa 接了 `KnowledgeChapterApi.verify`，agent-code 主代码未接。

### 4.2 接口清单（已有，优化）
| 接口 | 方法 | 权限 | 说明 |
|---|---|---|---|
| /internal/agent/code/debug | POST | 内部 Feign | 代码调试（已有），本轮补教材校验 + 防代写核实 |

### 4.3 已有 DTO（沿用，列出关键字段供核对）
```java
// CodeDebugRequest（已有）：code, chapterId, chapterName, questionId, questionContent,
//   questionStandardAnswer, questionRequirements, errorType, errorMsg, errorLine, runResult, testResult ...
// CodeDebugResponse（已有）：
//   errorLineList, errorReason, optimizeSuggest, standardIdea, knowledgePoints,
//   codeQuality(CodeQualityDTO), complexity(ComplexityDTO), steps(List<StepDTO>),
//   commonMistakes, improvements, relatedKnowledge ...
```

### 4.4 实现要点
| 要点 | 说明 |
|---|---|
| 教材校验接入 | 调试输出经 `KnowledgeChapterApi.verify`（唐罗晨阳）校验是否贴合章节，超纲内容拦截；入参 `KnowledgeVerifyRequest{chapterId, aiAnswer}` |
| 防代写核实 | 方案 §7.2.2/§7.4：steps 只给思路/片段提示，禁止输出完整可运行成品代码；核实 Dify prompt 与出参约束（Dify 工作流调整放后续） |
| 错误行定位 | errorLineList 与编译器 errorMsg/errorLine 对齐，核实定位准确 |
| Result 统一 | debug 已返回 Result<CodeDebugResponse>，无需改 |

---

## 五、api 模块接口补充（供跨模块调用）

本任务书对外契约（study-api）：

| 接口 | 方法 | 调用方 |
|---|---|---|
| StudyBehaviorApi.report | POST /internal/study/behavior/report | qa / exam（行为上报） |
| StudyStatisticsService.getClassStatistics | POST /internal/study/stats/class | teach / analysis |
| StudyProgramming.judgeProgramming | POST /internal/study/programming/judge | exam（编程题判分） |
| StudyProgressApi.listProgressByUserIds | POST /internal/study/progress/listByUserIds | teach（班级学情聚合） |
| StudyProgressApi.getByUser | POST /internal/study/progress/getByUser | 个人进度明细（页面展示） |
| StudyDwdApi.pullPractice | POST /internal/study/dwd/practice/pull（新增） | analysis（中台刷题事实） |
| StudyDwdApi.pullCodeRun | POST /internal/study/dwd/code-run/pull（新增） | analysis（中台判题事实） |
| StudyDwdApi.pullBehavior | POST /internal/study/dwd/behavior/pull（新增） | analysis（中台行为事实） |

> 跨模块返回统一 `Result<T>`；批量超 500 返回 PARAM_ERROR；查不到返回空列表/data=null 不报错。**严格走 *-api，禁止他模块直查 study 表。**

---

## 六、涉及数据表

### 6.1 已有表（本次读写）
| 表名 | 操作 | 说明 |
|---|---|---|
| study_learning_progress | 读写 | 进度查询数据源（userId/chapterId/progressRate/studyDuration/lastStudyTime/isCompleted） |
| study_behavior | 读写 | 行为上报异步落库（userId/behaviorType/chapterId/questionId/duration/detail） |
| study_practice_record | 只读 | 刷题统计来源 |
| study_code_run_record | 只读 | 代码运行统计来源 |
| study_question_status | 读写 | 题目状态（StudyPracticeApi 已用） |

### 6.2 本次新增表
无。

---

## 七、权限控制

| 操作 | 权限 |
|---|---|
| /internal/study/** | 内部服务 Feign（网关不暴露 internal） |
| /internal/study/dwd/**（三拉取） | 内部服务 Feign（仅 analysis 消费） |
| 代码运行 / 刷题（已有） | STUDENT |

落地口径：写接口 `@PreAuthorize` 到方法级；学情展示端点已删除（归 analysis）；internal 接口仅服务间调用。

---

## 八、验收标准

- [ ] StudyBehaviorApi/StudyStatisticsService/StudyProgramming 加 @FeignClient 后编译通过，签名与 DTO 不变
- [ ] study 侧 internal 控制器实现就绪，复用现有 service
- [ ] StudyProgressApi.listProgressByUserIds 按 userId 列表 + 可选章节返回进度；超 500 返回 PARAM_ERROR
- [ ] getByUser 单用户进度明细正确，查不到返回空列表
- [ ] DWD 三接口按 (update_time, id) 增量翻页正确，游标单调推进；limit>500 拒绝
- [ ] 删除记录随增量返回（deleted=1）；刷题重做后 update_time 刷新且可被增量捕获
- [ ] sinceTime 为空可从全量起步跑通；同一批重复拉取结果稳定（analysis 侧幂等对账）
- [ ] agent-code 输出经 KnowledgeChapterApi.verify 校验，超纲被拦
- [ ] 防代写约束核实：steps 引导式，不输出完整可运行成品代码
- [ ] 全部新增接口补 @Valid 与统一 Result

---

## 九、跨模块依赖与待确认事项

### 9.1 跨模块依赖
| 依赖 | 提供方 | 影响范围 | 未就绪时的处理 |
|---|---|---|---|
| analysis 中台同步消费 DWD | 丁宇轩（任务书 01） | 本任务 3 的调用方 | DWD 契约先行；analysis 未就绪不影响 study 交付 |
| KnowledgeChapterApi.verify | 唐罗晨阳（任务书 04，已 Feign） | agent-code 教材校验 | 已有，直接接 |
| common Result 新字段 | 丁宇轩（任务书 01） | 返回结构 | 等 common 先交付 |
| **exam 题库题型扩展重构（P0，任务书 05 · 任务 1B）** | 潘魏诚（任务书 05） | study 判分/作答校验经 Feign 消费 `QuestionDetailResponse.answer`（扁平字符串）——重构后**该契约保持不变**（由 Handler.toFlatAnswer 保证）；study 本轮代码零改动，但需在对方切读/清理阶段回归客观题判分与作答形态校验 | 契约由对方保证；回归前不合并对方删列变更 |

### 9.2 我卡别人（关键路径）
study-api 契约 + DWD 三拉取是 analysis 中台（丁宇轩）与 teach class/stats（蒋佳科）的数据源 → **第 1 天先出契约草案发群里对齐**，实现可并行。

### 9.3 待确认（写代码前群里对齐）
| 序号 | 待确认项 | 当前文档写法 |
|---|---|---|
| 1 | StudyProgramming 现有包名 `dto.resquest` 拼写错误是否本轮归位 | Feign 化时顺手改 `dto.request`，通知 exam 同步 import |
| 2 | getClassStatistics 原签名是 GET 语义，Feign 化用 POST /class 是否影响已有本地调用 | 保留本地方法，internal 控制器适配 |
| 3 | 进度查询是否需要分页（班级人数大时） | 本轮按 userId 列表批量，超 500 拒绝；分页视后续 |
| 4 | BehaviorType 枚举取值是否覆盖学情所需行为类型 | 沿用现有枚举，不足再扩 |

---

## 十、后续阶段（微服务中间件，逐步落入·不砍）

| 项 | 触发的中间件/能力 | 落入时机 |
|---|---|---|
| study-api 跨服务运行时联调 | Nacos + Feign | 起 Nacos 后 |
| agent-code Dify 调试工作流优化（防代写 prompt） | Dify（docs/dify_workflow/代码调试智能体.yml 可复用） | 起 Dify 后 |
| 行为上报异步增强（MQ 替代守护线程池） | MQ | 学 MQ 后 |
| 代码运行沙箱并发扩容 | 容器/资源隔离 | 远期 |
| DWD 拉取与 analysis 中台联调 | Nacos + Feign | Nacos 已可用，表就绪即联调 |

---

## 十一、人日与提交提醒

- 人日：study-api Feign 化 + 进度查询 2.5 + **DWD 三拉取 1** + agent-code 优化 1 = **4.5 人日**。关键路径起点，契约草案（含 DWD）第 1 天先出。
- 重构基线未提交，先提交基线再开本轮；study-api 契约改动单独 commit，便于下游（01/03/05）对齐 import。