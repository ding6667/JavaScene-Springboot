# 开发任务书 01 · monitor + system + agent-analysis（含 common 公共件）

## 一、任务概述

| 项目 | 内容 |
|---|---|
| 任务名称 | 学情分析智能体从 0 落地 + 系统运维监控（轻量版）+ 全局返回规范对齐 + system 收尾优化 |
| 负责人 | 丁宇轩（队长，兼 common 公共件） |
| 涉及模块 | common-core / common-security（公共件）、monitor（新建）、agent-analysis（新建）、system（优化）；analysis 数据源依赖 study-api（蔡剑飞）、exam-api（潘魏诚） |
| 核心功能 | ① Result/错误码/公共字段对齐方案 §7.1、§7.5 ② monitor 日志上报 + 查询 + 智能体调用统计 ③ **agent-analysis 学情链路：轻量数据中台（javascene_analysis 11 表）+ 增量同步 + 指标加工 + 报告落库 + Dify 学情工作流** ④ system 批量导入回执与个人信息校验优化 |
| 优先级 | P0（common 规范、analysis 契约）+ P1（monitor、system 优化）。**本轮只做代码级，编译级验证** |
| 前置依赖 | `RequestIdFilter` 已生成 requestId（MDC key=`requestId`）；`BaseEntity`(createTime/updateTime/deleted) 已存在；**学情数据源契约**：study DWD 三拉取（任务书 02）、exam DWD 两拉取（任务书 05）、knowledge 知识点批量（任务书 04）、system 班级学生清单（已交付）；system 收尾任务书已交付（本任务书 system 部分仅做增量优化，不重复定义） |
| 本次新增表 | `monitor_log`；**javascene_analysis 11 张表**（明细 3 / 汇总 3 / 维度 1 / 报告 2 / 编排 2，字段见 4.2，DDL 见 `docs/sql/alter_20261201_analysis.sql`） |
| 内容来源 | 《微服务架构整体设计方案 (3)》§7.1/§7.2.1/§7.2.6/§7.3.5/§7.5；磁盘现状脚本统计（2026-11-15） |

> **口径（全组统一）**：以磁盘现状为准，文档仅作参考；已开发接口按「优化」，新链路给到接口路径 + DTO + 实体 + 数据定义层，不展开 Controller/Service 完整实现（关键算法给参考实现）。**凡需运行/学习微服务中间件（Nacos 联调、MQ、网关限流熔断、链路追踪、数据中台、Dify 工作流）本轮一律延缓，放第八节「后续阶段」，不砍、逐步落入。** 本机无 Nacos/Dify/Milvus，跨服务与 AI 链路只做编译级验证，不宣称「跑得通」。

---

## 二、任务 1：common 公共件规范对齐（P0，全局先行）

### 2.1 关键点
- `Result<T>` 当前只有 `code/message/data`，方案 §7.1.2 要求补 `timestamp/requestId`；requestId 从 `RequestIdFilter` 写入的 MDC 取，**不在每个 Service 里手工塞**。
- 错误码当前缺 400/404/429/503（方案 §7.1.3），补齐后网关限流（后续阶段）才有码可用。
- `BaseEntity` 缺 `createUser/updateUser`（方案 §7.5），由 `MyBatisPlusMetaHandler` 自动填充，取 `SecurityUtils.getCurrentUserId()`。
- 本任务改的是全局返回结构，**需提前在群里通知其余 4 人 + 前端**，按新字段兼容（旧字段不动，只增不改）。

### 2.2 Result 扩展（common-core）
```java
package com.amlve.common.request;

import lombok.Data;
import org.slf4j.MDC;

@Data
public class Result<T> {
    private int code;
    private String message;
    private T data;
    /** 方案 §7.1.2：返回时间戳（毫秒） */
    private long timestamp;
    /** 方案 §7.1.2：全局链路 ID，取自 RequestIdFilter 的 MDC */
    private String requestId;

    public Result() {}

    public Result(int code, String message, T data) {
        this.code = code;
        this.message = message;
        this.data = data;
        this.timestamp = System.currentTimeMillis();
        this.requestId = MDC.get("requestId");
    }
    // success / error 静态工厂沿用现有签名，内部统一走上面构造器填充 timestamp/requestId
}
```
实现要点：

| 要点 | 说明 |
|---|---|
| 填充时机 | 在构造器统一填，避免遗漏；异步线程（批改/行为上报）MDC 会丢，需在异步入口透传 requestId（后续阶段链路追踪再彻底解决） |
| 兼容 | 只增字段不改旧字段，前端/Feign 解码器（`ResultFeignDecoder`）无需改造即可兼容 |
| 跨服务 | Feign 调用方拿到被调方 requestId 与本地不同属正常，全链路统一放后续阶段 |

### 2.3 错误码补全（ErrorCodeConstant）
```java
// 在现有 200/401/403/500/1000~1006/2002~2003/3000~3001 基础上补：
public static final int BAD_REQUEST = 400;      // 参数校验失败
public static final int NOT_FOUND_HTTP = 404;   // 接口/资源不存在
public static final int TOO_MANY_REQUESTS = 429;// 限流（AI 高频调用拦截，后续阶段网关用）
public static final int SERVICE_UNAVAILABLE = 503; // 智能体繁忙/熔断降级
```

### 2.4 BaseEntity 扩展 + 自动填充
```java
// com.amlve.common.entity.BaseEntity 增：
@TableField(value = "create_user", fill = FieldFill.INSERT)
private Long createUser;
@TableField(value = "update_user", fill = FieldFill.INSERT_UPDATE)
private Long updateUser;
```
```java
// MyBatisPlusMetaHandler.insertFill 增（参考实现）：
Long uid = SecurityUtils.getCurrentUserId();   // 未登录（如内部上报）时为 null，允许空
this.strictInsertFill(metaObject, "createUser", Long.class, uid);
this.strictInsertFill(metaObject, "updateUser", Long.class, uid);
// updateFill 增：
this.strictUpdateFill(metaObject, "updateUser", Long.class, SecurityUtils.getCurrentUserId());
```
> 注意：存量表多数没有 create_user/update_user 列。**先补 ALTER TABLE 再上代码**（与 system 任务书 §2.8 同口径），否则查询报未知列。本轮可先只在新增表（monitor_log）落该字段，存量表分批 ALTER，列入待确认。

---

## 三、任务 2：monitor 系统运维（P1，新建·轻量版）

### 3.1 接口清单
日志上报与查询：

| 接口 | 方法 | 权限 | 说明 |
|---|---|---|---|
| /internal/monitor/log/save | POST | 内部服务（Feign） | 各服务上报操作/异常日志，异步落库，失败不影响调用方 |
| /api/monitor/log/page | GET | ADMIN | 分页查日志（按 serviceName/level/timeRange 筛选） |
| /api/monitor/agent/call-stats | GET | ADMIN | 智能体调用统计（次数/失败数/平均耗时），基于 monitor_log 聚合 |

> 方案 §7.2.6 的 `/api/monitor/status`（各服务在线状态）**依赖注册中心发现，放后续阶段**；本轮先做日志 + 统计，不接 Nacos discovery。

### 3.2 请求 / 响应 DTO（monitor-api，新建模块）
```java
package com.amlve.monitorapi.dto.request;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/** 日志上报请求（各服务 → monitor） */
@Data
public class MonitorLogReport {
    @NotBlank(message = "服务名不能为空")
    private String serviceName;
    /** 操作内容 / 日志正文 */
    private String operateContent;
    /** 链路 ID，调用方从 MDC 透传 */
    private String requestId;
    /** 异常信息（正常操作为空） */
    private String errorInfo;
    /** 级别：INFO / WARN / ERROR */
    private String level;
    /** 智能体调用耗时（ms），非智能体调用为空，用于 call-stats 聚合 */
    private Long costMs;
    /** 是否智能体调用，用于统计筛选 */
    private Boolean agentCall;
}
```
```java
package com.amlve.monitorapi.dto.response;

import lombok.Data;
import java.time.LocalDateTime;

@Data
public class MonitorLogVO {
    private Long id;
    private String serviceName;
    private String operateContent;
    private String requestId;
    private String errorInfo;
    private String level;
    private Long costMs;
    private LocalDateTime createTime;
}
```
```java
package com.amlve.monitorapi.dto.response;

import lombok.Data;

/** 智能体调用统计项 */
@Data
public class AgentCallStatsVO {
    private String serviceName;
    private Long callCount;
    private Long failCount;
    private Double avgCostMs;
}
```

### 3.3 实体与建表（monitor）
```java
package com.amlve.monitor.tableEnt;

import com.amlve.common.entity.BaseEntity;
import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("monitor_log")
public class MonitorLog extends BaseEntity {
    @TableId(type = IdType.AUTO)
    private Long id;
    @TableField("service_name")
    private String serviceName;
    @TableField("operate_content")
    private String operateContent;
    @TableField("request_id")
    private String requestId;
    @TableField("error_info")
    private String errorInfo;
    private String level;
    @TableField("cost_ms")
    private Long costMs;
    @TableField("agent_call")
    private Boolean agentCall;
}
```
```sql
CREATE TABLE monitor_log (
  id           BIGINT PRIMARY KEY AUTO_INCREMENT,
  service_name VARCHAR(64)  NOT NULL,
  operate_content TEXT,
  request_id   VARCHAR(32),
  error_info   TEXT,
  level        VARCHAR(16),
  cost_ms      BIGINT,
  agent_call   TINYINT(1) DEFAULT 0,
  create_user  BIGINT,
  update_user  BIGINT,
  create_time  DATETIME,
  update_time  DATETIME,
  deleted      INT DEFAULT 0,
  KEY idx_service_time (service_name, create_time),
  KEY idx_request (request_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
```

### 3.4 实现要点

| 要点 | 说明 |
|---|---|
| 异步落库 | 参照 study `StudyBehaviorApiImpl` 的守护线程池 + 有界队列，积压丢弃记 warn，绝不阻塞调用方 |
| 上报容错 | 上报失败只记日志，不抛异常影响业务主流程 |
| 统计口径 | call-stats 按 `agent_call=1` 分组，failCount = level=ERROR 计数，avgCostMs = cost_ms 均值 |
| 日志脱敏 | 方案 §7.1.5 要求脱敏，本轮上报侧不接收密码/身份证等敏感字段，operateContent 由调用方保证不含明文隐私 |
| 各服务接入 | 本轮先建 monitor 接收端；各服务埋点上报可分批接，先接 agent 调用处（耗时统计最有价值） |

---

## 四、任务 3：agent-analysis 学情链路（P1，新建·轻量数据中台）

### 4.1 现状、依据与目标

- 现状：agent-analysis 仅有启动类，无表、无接口；原稿"本轮不建表、纯实时聚合"无法支撑**按时间范围的报告**与结果留痕，本方案重写。
- 参考依据：《微服务架构整体设计方案 (3)》§2.4.5 / §2.5 / §7.2.5 / §7.3.5——"数据统一中台；所有行为数据、考评数据统一上报中台，再由学情智能体聚合计算"。
- 目标：在 analysis 服务内建 `javascene_analysis` **轻量数据中台**（MySQL 三层：明细 / 汇总 / 报告），形成「增量拉取 → 事实表 → 汇总指标 → 报告落库」闭环。
- 关键原则：**指标全部由 SQL 确定性计算**；LLM 只产出文字报告、诊断与干预建议，**不参与算数、不得改指标**。
- 技术取舍：不引入 ClickHouse/Hive/MQ；汇聚采用**定时增量拉取**（Nacos 可配，默认 5 分钟），MQ 就绪后仅替换传输层，表结构不变。

### 4.2 数据中台库表（11 张）

> 完整 DDL 落 `docs/sql/alter_20261201_analysis.sql` 并同步 init 脚本；以下为字段级说明（实现以 DDL 为准）。

**明细层（事实表，唯一键幂等）**

| 表 | 关键字段 | 唯一键 | 说明 |
|---|---|---|---|
| analysis_answer_fact | source(STUDY/EXAM)、source_id、question_id、student_id、class_id、chapter_id、point_ids(JSON)、homework_id、is_correct、score_sum、full_score、attempt_count、duration、answer_time、sync_batch、deleted | (source, source_id, question_id) | 统一答题事实；刷题=当前态、作业=批改后展开到题 |
| analysis_code_fact | source_id、student_id、class_id、question_id(可空)、chapter_id、point_ids、judge_status、judge_result、passed_count、total_count、run_duration、submitted_at | (source_id) | 编程判题事实 |
| analysis_behavior_fact | source_id、student_id、behavior_type、chapter_id、question_id、duration、event_time | (source_id) | 行为事实（活跃/时长，不参与掌握率） |

**汇总层（查询与报告只读这里）**

| 表 | 关键字段 | 唯一键 | 说明 |
|---|---|---|---|
| analysis_student_point_stat | student_id、chapter_id、point_id、total_count、correct_count、score_sum、full_score_sum、mastery、accuracy、last_answer_at | (student_id, point_id) | 学生×知识点全量掌握 |
| analysis_student_chapter_stat | student_id、chapter_id、total_count、correct_count、score_sum、full_score_sum、study_duration、active_days、last_active_at | (student_id, chapter_id) | 学生×章节 |
| analysis_class_point_stat | class_id、chapter_id、point_id、student_count、answered_count、avg_mastery、weak_count | (class_id, point_id) | 班级知识点排行/薄弱名单 |

**维度与编排**

| 表 | 关键字段 | 说明 |
|---|---|---|
| analysis_point_dict | point_id、chapter_id、name、difficulty、weight | knowledge 知识点镜像（weight 取权重配置） |
| analysis_sync_cursor | entity、watermark、last_id | 增量水位（按数据源一行） |
| analysis_task | task_type(REPORT/REBUILD/SYNC)、scope、target_id、chapter_id、window_start/end、status、retry_count、error_msg | 任务受理与状态（前端轮询） |

**报告层（智能体输出落库）**

| 表 | 关键字段 | 说明 |
|---|---|---|
| analysis_report | task_id、scope(STUDENT/CLASS)、target_id、class_id、chapter_id、window_start/end、master_rate、correct_rate、answer_count、weak_points(JSON 快照)、trend(JSON 快照)、learning_report(LONGTEXT)、intervention_suggest(LONGTEXT)、source(LOCAL/AGENT)、status、model、version、generated_at | 报告主表，版本递增 |
| analysis_report_point | report_id、point_id、point_name、mastery、rank、diagnosis、actions(JSON) | 报告薄弱点明细 |

### 4.3 数据接入（增量拉取）与同步编排

**拉取契约（各源服务提供，analysis 消费）**

| 提供方 | 接口 | 返回要点 |
|---|---|---|
| study | `POST /internal/study/dwd/practice/pull` | 刷题记录：id/userId/questionId/chapterId/isCorrect/score/attemptCount/duration/submitTime/updateTime/deleted |
| study | `POST /internal/study/dwd/code-run/pull` | 判题记录：id/userId/questionId/chapterId/judgeResult/judgeStatus/passedCount/totalCount/knowledgePoints/runDuration/createTime/updateTime/deleted |
| study | `POST /internal/study/dwd/behavior/pull` | 行为记录：id/userId/behaviorType/chapterId/questionId/duration/createTime/updateTime/deleted |
| exam | `POST /internal/exam/dwd/grading/pull` | 已批改任务：taskId/homeworkId/userId/studentScore/totalScore/scoreDetail[{questionId,score,fullScore}]/updateTime/deleted（仅 status=1） |
| exam | `POST /internal/exam/dwd/wrong/pull` | 错题：id/userId/questionId(快照解析)/source/wrongCount/mastered/lastWrongTime/updateTime/deleted |
| exam | 复用 `ExamQuestionApi.getQuestionsByIds` | 题目 → chapterId / knowledgePoints / score（事实入包补全） |
| knowledge | `POST /internal/knowledge/point/listByChapter`、`listByIds`（新增） | 知识点 name/difficulty/weight（含权重配置） |
| system | 复用 `UserApi.getStudentIdsByClass`；新增 `getClassBrief(classId)`（如无） | 班级学生清单、班级归属教师（权限用） |

统一请求 `{sinceTime, lastId, limit<=500}`；统一返回 `{records, nextWatermark, nextLastId, hasMore}`；**records 必须包含删除标记**（源删除要同步软删中台事实）。

**同步与重算规则**

| 规则 | 说明 |
|---|---|
| 节奏 | 默认每 5 分钟一轮，按数据源独立游标；Nacos `analysis.sync.cron` 可调 |
| 窗口 | `sinceTime = watermark - 2 分钟`（重叠防漏），同水位内按 `lastId` 翻页，批大小 <=500 |
| 幂等 | 事实表唯一键 upsert；失败批次整体回滚且**游标不前进** |
| 重算触发 | 每批入库后收集受影响 `(student, point)` 集合（point_ids 展开），分块 <=500，对该键从事实表**全量重算**（不做累加，避免漂移）；再级联重算受影响班级 |
| 全量校准 | 每晚 02:00 分批全量重算一次汇总层，防长期漂移 |
| 时间窗口 | 汇总层只存**全量累计**；带时间范围的报告/查询直接从**明细事实表**按 `answer_time / submitted_at` 聚合（窗口口径始终精确，不缓存窗口结果） |

### 4.4 指标加工细则（源记录 → 事实 → 汇总 → 报告 Payload）

#### 4.4.1 源记录 → 事实（四条转换规则）

**A. 刷题（study_practice_record）→ analysis_answer_fact**

| 环节 | 规则 |
|---|---|
| 过滤 | `deleted=0` 且 `status=1`（已提交；草稿不入）且 `is_correct` 非空 |
| 键 | source=STUDY，source_id=记录 id，question_id |
| is_correct | 原值 1/0 直传 |
| score_sum | `score` 非空取 score；否则满分取题目分值、失分记 0 |
| full_score | 题目分值（`exam_question.score`，经 getQuestionsByIds 批量取）；题目分缺失时按 1 分制（对=1/错=0）并记数据告警日志 |
| point_ids / chapter_id | 取题目 `knowledge_points` / `chapter_id`；题目缺失时 chapter 用记录自身、point 留空（该记录只进章节统计，不进知识点统计） |
| 时间 | answer_time = submit_time；attempt_count、duration 直传 |
| 语义（重要） | 源表唯一键 (user, question) 是**当前态**：同一题重做/改对后重新拉取会**覆盖**同一事实 → 每题在汇总中只贡献一条"最新状态"；刷题历史尝试不保留（源本身不存历史），趋势按最新状态的 submit_time 归桶 |
| 删除 | 源 deleted=1 → 事实软删并触发重算 |

**B. 作业批改（exam_grading_task + score_detail）→ analysis_answer_fact**

| 环节 | 规则 |
|---|---|
| 过滤 | `status=1`（批改完成）且 score_detail 非空 |
| 展开 | score_detail 每条一题一行；source=EXAM，source_id=grading_task.id，question_id=detail.questionId |
| is_correct | `detail.score == detail.fullScore` → 1，否则 0（主观题"部分得分"不算满分，但 score_sum 保留部分分） |
| score_sum / full_score | score_sum=detail.score；full_score=detail.fullScore（缺失取题目分，仍缺则跳过并告警） |
| 时间 | answer_time = grading_task.update_time（批改完成/教师覆写/重跑批改都会刷新该时间 → 重新拉取并覆盖） |
| point_ids / chapter_id | 取题目（题库当前归属；快照仅影响题面，不影响知识点归属，口径声明） |
| 删除 | 任务删除或状态回退 → 事实软删 |

**C. 编程判题（study_code_run_record）→ analysis_code_fact 与并入计分**

| 环节 | 规则 |
|---|---|
| 过滤 | judge_result ∈ {0,1} 且 total_count > 0 |
| 去重 | 同一 question_id 只取**最新一次**判题（create_time 最大）；question_id 为空（自由练习）只记行为，不进知识点 |
| point_ids | 解析 knowledge_points 逗号串为数字 ID，非数字丢弃 |
| 并入汇总的计分 | 增量贡献：total_count+1；correct_count += (passed==total)；full_score_sum += 题目满分；score_sum += round(题目满分 × passed_count / total_count)（四舍五入取整；题目分缺失按 10 分制） |

**D. 学习行为（study_behavior）→ analysis_behavior_fact**

过滤 deleted=0；event_time=create_time；仅用于活跃天数、学习时长、行为分布，**不参与掌握率/正确率**。

#### 4.4.2 事实 → 学生知识点汇总（analysis_student_point_stat，全量口径）

对每个 `(student, point)`，合并 answer_fact（point_ids 包含该点）与 code_fact 的贡献：

| 指标 | 公式 | 说明 |
|---|---|---|
| total_count | COUNT(事实) | 刷题每题一条当前态 + 作业每题一条 + 编程每题一条最新 |
| correct_count | COUNT(is_correct=1 或编程全用例通过) | |
| score_sum | SUM(score_sum) | 编程按通过比例折算 |
| full_score_sum | SUM(full_score) | |
| mastery | score_sum ÷ full_score_sum（保留 4 位小数） | full_score_sum=0 不建行 |
| accuracy | correct_count ÷ total_count（4 位小数） | 与 mastery 并列，口径不同：mastery 看分值，accuracy 看满分次数 |
| last_answer_at | MAX(answer_time / submitted_at) | |

重算语义：按键**全量重算**（读该学生该点全部事实重新汇总），存在即覆盖，绝不累加。

#### 4.4.3 事实 → 学生章节汇总（analysis_student_chapter_stat）

- 公式同 4.4.2，按 chapter 聚合 answer_fact + code_fact；
- study_duration = SUM(answer_fact.duration) + SUM(behavior_fact.duration)；
- active_days = 近 30 天 `behavior.event_time ∪ answer_time ∪ code.submitted_at` 去重天数；
- last_active_at = 三源时间最大值。

#### 4.4.4 事实 → 班级知识点汇总（analysis_class_point_stat）

- 班级成员：`UserApi.getStudentIdsByClass` 快照（重算时取，30 分钟内存缓存）；
- student_count = 在册人数；answered_count = 有作答学生数；
- avg_mastery = AVG(有作答学生的 mastery)（**无作答学生不进分母**）；
- weak_count = mastery < 阈值 的学生数（阈值默认 0.6，Nacos `analysis.weak-threshold`；注意是"小于"，等于阈值不算弱）。

#### 4.4.5 趋势分桶

- 默认近 12 个自然周（ISO 周，周一为起点）；桶内 accuracy = 桶内 correct_count ÷ total_count；
- 有效桶少于 3 个时改为**按天**分桶；
- 无作答的桶直接跳过，不补 0（避免"看起来下降"的误导）。

#### 4.4.6 报告窗口与 dataReady 语义

- 报告/查询带 startDate~endDate 时，**不读汇总层**，直接对明细事实按 `answer_time / submitted_at ∈ [startDate 00:00, endDate 23:59:59]` 聚合（学生级走 idx_student_time，班级级走 idx_class_time）；
- 窗口内 total=0 → `dataReady=false`，返回空结构 + 提示"该时间范围内暂无作答数据"，**不返回 0 误导**；部分知识点无数据时该点 mastery 为 null，不填 0。

#### 4.4.7 演算示例（从记录到指标的一次完整换算）

学生 S（第 8 章）：

1. **刷题**当前态 5 题（每题 2 分）：3 题满分、1 题 0 分、1 道主观题得 1 分
   → score_sum = 3×2 + 0 + 1 = 7；full = 10；total = 5；correct = 3
   → mastery = 7/10 = 0.70；accuracy = 3/5 = 0.60
2. **作业** 1 次 3 题（每题 2 分，得分 2/2/1）
   → 增量：score = 5；full = 6；correct += 2（前两题满分）
   → 累计：score_sum = 12；full = 16；total = 8；correct = 5
   → mastery = 12/16 = 0.75；accuracy = 5/8 = 0.625
3. **编程** 1 题（10 分，用例通过 3/4）
   → 增量：score = round(10×3/4) = 8；full = 10；correct += 0
   → 累计：score_sum = 20；full = 26；total = 9；correct = 5
   → **mastery = 20/26 ≈ 0.7692；accuracy = 5/9 ≈ 0.5556**
4. **判定**：阈值 0.6 → mastery 0.7692 ≥ 0.6，不弱；若只看刷题（0.70）与作业（0.75）都在阈上，编程拉低但未破线。
5. **班级聚合**：3 名有作答学生 mastery = 0.77 / 0.45 / 0.60
   → avg_mastery ≈ 0.6067；weak_count = 1（仅 0.45；0.60 不小于 0.6）；answered_count = 3（全班 40 人，其余未作答不进分母）。
6. **趋势**：三次作答分别在 W46/W47/W48 → 各桶 accuracy 分别为 0.60 / 0.625 / 0.5556（按当前态 submit_time 归桶）。

### 4.5 服务接口（路径 + 字段 + 权限）

**内部（Feign，网关不暴露）**

| 接口 | 请求要点 | 返回要点 |
|---|---|---|
| POST /internal/analysis/stats/aggregate | scope、studentId/classId、chapterId?、startDate?、endDate? | overview{masterRate/correctRate/answerCount/activeDays}、points[]、trend[]、dataReady |
| POST /internal/analysis/report/generate | scope、targetId、chapterId?、startDate?、endDate? | taskId（秒回；同 target 10 分钟防重） |
| GET /internal/analysis/report/{reportId} | — | 报告详情（含 learningReport/interventionSuggest/weakPoints/trend/source/version） |
| GET /internal/analysis/task/{taskId} | — | status/errorMsg |

**对外（网关 `/api/analysis/**`）**

| 接口 | 方法 | 权限 | 说明 |
|---|---|---|---|
| /api/analysis/me/overview | GET | STUDENT | 个人概览（token 取 userId） |
| /api/analysis/me/points | GET | STUDENT | 个人知识点掌握列表 |
| /api/analysis/me/reports | GET/POST | STUDENT | 本人报告列表 / 生成（10 分钟限流） |
| /api/analysis/classes/{classId}/overview | GET | TEACHER(本班)/ADMIN | 班级概览 |
| /api/analysis/classes/{classId}/points | GET | TEACHER(本班)/ADMIN | 班级知识点排行（薄弱 Top N） |
| /api/analysis/classes/{classId}/students | GET | TEACHER(本班)/ADMIN | 学生掌握率排行/薄弱名单（不返答案明细） |
| /api/analysis/classes/{classId}/reports | GET/POST | TEACHER(本班)/ADMIN | 班级报告列表/生成 |
| /api/analysis/admin/rebuild | POST | ADMIN | 全量重建汇总层 |

### 4.6 报告生成与 Dify 学情工作流

- 流程：受理（写 analysis_task，秒回 taskId）→ 组装 StatsPayload（4.4.6/4.4.7 口径）→ 调 Dify 工作流 → schema 校验 → 落 analysis_report + analysis_report_point → 更新 task 状态；
- Dify 输入：scope、targetName、chapterName、window、overview、points[]、trend[]、weakStudents[]、wrongTop[]（字段见方案文档《26.12.2.1 学情链路落地方案》§六）；
- Dify 输出（严格 JSON）：learningReport、interventionSuggest、weakPointInsights[]（pointId 必须 ∈ 输入 points）、recommendedResources[]；
- 校验失败重试 1 次，仍失败 → **本地模板报告**（source=LOCAL，指标完整、文本模板拼装，不报 500）；
- 交付物：新建 `docs/dify_workflow/学情分析智能体.yml`（组长导入发布）。

### 4.7 实现要点

| 要点 | 说明 |
|---|---|
| 事务边界 | 每批拉取一个事务；事实 upsert 与游标推进同批提交，失败整体回滚 |
| 幂等 | 唯一键 upsert；报告同 target 10 分钟内防重；重算全量覆盖不累加 |
| 查询性能 | 汇总层走唯一键；窗口查询走明细时间索引；列表接口不 select 报告长文本（LONGTEXT 仅在详情接口取） |
| 失败告警 | 同步失败/重算失败/LLM 失败分别记日志并更新 task/cursor 状态；连续失败 3 次标记 SYNC 任务失败待人工 |
| 脱敏 | 报告与接口不输出学生答案原文；学生只看自己，教师看班内聚合与名单 |

## 五、任务 4：system 收尾优化（P1，优化·引用已交付任务书）

> system 用户/班级/个人信息主体已在《用户与班级管理收尾》任务书交付，本任务书**不重复定义**，仅做增量优化。

| 优化点 | 说明 |
|---|---|
| 批量导入回执 | `/api/user/student/batch-add` 已有 `BatchImportResultVO`，核实失败清单 reason 分类完整（学号重复/姓名空/班级不存在/入库异常），同批内学号重复应用级拦截 |
| 个人信息校验 | 学生/教师扩展信息更新补 `@Valid` 与字段白名单回归（studentNo/teacherNo 首次后不可改） |
| 唯一索引 | 核实 sys_student_info.student_no、sys_teacher_info.teacher_no 唯一索引已落库 |

---

## 六、api 模块接口补充（供跨模块调用）

本任务书新增契约（均编译级验证）：

| 契约 | 位置 | 端点 |
|---|---|---|
| MonitorLogApi（新建） | monitor-api | POST /internal/monitor/log/save |
| AnalysisQueryApi（新建） | agent-analysis-api | POST /internal/analysis/stats/aggregate |
| AnalysisReportApi（新建） | agent-analysis-api | POST /internal/analysis/report/generate；GET /internal/analysis/report/{reportId}；GET /internal/analysis/task/{taskId} |

消费方：学情展示页直连 `/api/analysis/**`（学生个人 / 教师班级）；内部聚合接口供后续跨服务复用。
被依赖方：study DWD 三拉取（任务书 02）、exam DWD 两拉取（任务书 05）、knowledge 知识点批量（任务书 04）、system 班级清单与归属（已交付）。

> 旧的 `AnalysisAgentClient.learning` 契约**删除**，不保留兼容层（开发阶段无历史包袱）；学情请求/响应结构以本任务书 §4.4/§4.5 为准。

---

## 七、涉及数据表

### 7.1 已有表（本次读写 / 扩展）
| 表名 | 操作 | 说明 |
|---|---|---|
| sys_user / sys_student_info / sys_teacher_info / sys_admin_info / sys_class | 读写（优化） | system 收尾已建，本轮仅优化校验，不改结构 |

> 学情数据**不再**由 analysis 直查 study_*/exam_* 表；全部经任务书 02/05 的 DWD 拉取接口汇入中台。

### 7.2 本次新增表
| 表名 | 模块 | 操作 | 说明 |
|---|---|---|---|
| monitor_log | monitor | 读写 | 日志上报：服务名/正文/requestId/异常/级别/耗时/是否智能体调用 |
| analysis_answer_fact / analysis_code_fact / analysis_behavior_fact | agent-analysis | 读写 | 中台明细层（唯一键幂等，含删除同步） |
| analysis_student_point_stat / analysis_student_chapter_stat / analysis_class_point_stat | agent-analysis | 读写 | 汇总层（掌握率/正确率/趋势/班级排行） |
| analysis_point_dict / analysis_sync_cursor / analysis_task | agent-analysis | 读写 | 知识点镜像 / 同步水位 / 任务受理 |
| analysis_report / analysis_report_point | agent-analysis | 读写 | 智能体报告与薄弱点明细（版本化） |

> DDL 落 `docs/sql/alter_20261201_analysis.sql` 并同步 init 脚本；主键 IdType.AUTO。

---

## 八、权限控制

| 操作 | 权限 |
|---|---|
| /internal/monitor/log/save | 内部服务 Feign（网关不暴露 internal） |
| /api/monitor/log/page、/api/monitor/agent/call-stats | ADMIN |
| /internal/analysis/**（aggregate / generate / report / task） | 内部服务 Feign |
| /api/analysis/me/** | STUDENT（userId 取 token，不接受前端传 userId） |
| /api/analysis/classes/{classId}/** | TEACHER（仅自己带的班，system 班级归属校验）/ ADMIN |
| /api/analysis/admin/rebuild | ADMIN |
| system 批量导入 / 用户管理 | ADMIN（沿用已交付任务书） |
| system 个人信息完善 | STUDENT / TEACHER（只能改自己） |

落地口径：写接口 `@PreAuthorize` 到方法级，禁止只用 `isAuthenticated()`；学生数据隔离走 SecurityUtils.getCurrentUserId()；internal 接口不经网关对外，由 Feign 服务间调用。

---

## 九、验收标准

- [ ] Result 返回含 timestamp/requestId，requestId 与 RequestIdFilter 一致；旧字段不变，前端/Feign 兼容
- [ ] ErrorCodeConstant 含 400/404/429/503
- [ ] BaseEntity createUser/updateUser 自动填充，未登录内部上报允许 null
- [ ] monitor_log 建表 + 索引落库；上报异步落库，上报失败不影响调用方
- [ ] /api/monitor/log/page 按服务/级别/时间筛选分页正确；call-stats 统计次数/失败/平均耗时正确
- [ ] `javascene_analysis` 11 张表落库，init 脚本同步，脚本重复执行幂等
- [ ] 同一源记录重复拉取只入一行（唯一键 upsert）；失败批次整体回滚、游标不前进
- [ ] 三类事实按 4.4.1 规则转换正确（刷题当前态覆盖 / 作业满分口径 / 编程比例折算 / 行为不参与掌握率）
- [ ] 造数对账：按 4.4.7 示例复现，`analysis_student_point_stat` 的 mastery/accuracy 与手工计算一致（4 位小数）
- [ ] 班级聚合与逐人再平均一致（误差 ≤0.0001）；无作答学生不进分母；等于阈值不算弱
- [ ] 窗口查询只影响命中区间数据；窗口无数据时 `dataReady=false` + 提示，不返回 0 误导
- [ ] 报告生成：受理秒回 taskId；Dify 正常 `source=AGENT` 且输出 4 个必填字段；Dify 停掉 `source=LOCAL` 且不报 500
- [ ] 报告同 target 10 分钟防重生效；报告 version 递增；列表接口不返回长文本
- [ ] 学生只能看自己；教师只能看本班（跨班 403）；analysis 不直查 study/exam 表
- [ ] system 批量导入失败清单完整、同批学号重复被拦；唯一索引并发只成功一条
- [ ] 全部新增接口补 @Valid 与统一 Result

---

## 十、跨模块依赖与待确认事项

### 10.1 跨模块依赖
| 依赖 | 提供方 | 影响范围 | 未就绪时的处理 |
|---|---|---|---|
| study DWD 三拉取（practice / code-run / behavior） | 蔡剑飞（任务书 02） | analysis 明细层数据源（关键路径） | 先建表/同步骨架；拉取未就绪时返回 `dataReady=false` 空结构，不报 500 |
| exam DWD 两拉取（grading / wrong）+ getQuestionsByIds | 潘魏诚（任务书 05） | 作业事实/错题/知识点补全 | 同上降级 |
| knowledge 知识点批量（listByChapter / listByIds，含权重） | 唐罗晨阳（任务书 04） | point_dict 维度镜像 | 先用章节镜像占位，知识点名回退「知识点{id}」 |
| system getStudentIdsByClass（已交付）、getClassBrief（如无则新增） | 丁宇轩 | 班级聚合 / 教师班级校验 | 已有清单接口；classBrief 缺失时按已交付能力校验 |
| common Result 新字段 | 丁宇轩（本任务书） | 全组返回结构 | 最先交付，群里通知前端兼容 |

### 10.2 已落定口径
- 学情采用**轻量数据中台**（`javascene_analysis` 三层），汇聚=定时增量拉取；MQ 阶段再切事件上报，表结构不变。
- 汇总层只存全量累计；带时间范围的查询/报告**直接聚合明细事实**（窗口口径始终精确）。
- 指标全部确定性 SQL 计算；LLM 只写报告文本与建议，**不参与算数**。
- Dify 学情工作流本轮交付 yml（本机 Dify 已可用，可联调）；LLM 失败降级本地模板报告。
- 与 02/03 的边界：个人学情、班级学情展示**全部收敛到 analysis**；02 只做数据源拉取，03 只保留进度统计。

### 10.3 待确认（写代码前群里对齐）
| 序号 | 待确认项 | 当前文档写法 |
|---|---|---|
| 1 | 存量表是否本轮统一补 create_user/update_user 列 | 先只在 monitor_log / analysis 新表落，存量分批 ALTER |
| 2 | 作业"满分口径"是否接受（score==fullScore 才算正确） | 见 4.4.1-B：主观题部分得分不计 accuracy、计入 mastery |
| 3 | 刷题"当前态"口径是否接受（历史尝试不留存） | 见 4.4.1-A：源表无历史，趋势按最新状态归桶 |
| 4 | 报告防重窗口与个人生成频率 | 先 10 分钟防重，后续挂 Nacos |
| 5 | monitor 各服务埋点接入范围 | 先建接收端，先接 agent 调用处 |

---

## 十一、后续阶段（微服务中间件，逐步落入·不砍）

| 项 | 触发的中间件/能力 | 落入时机 |
|---|---|---|
| monitor 服务在线状态聚合 /api/monitor/status | Nacos discovery + actuator/health | 学会 Nacos、起服务后 |
| 学情汇聚由「拉取」切「事件上报」 | MQ（行为/批改完成事件） | 学 MQ 后，表结构不变 |
| 明细层超 MySQL 承载时迁移 | ClickHouse/Doris 等（对外接口不变） | 数据量到百万级/学期后 |
| 学情大屏 / 报告导出 PDF | 统计聚合 + 前端可视化 | 中期 |
| 分层教学干预推送 | 学情闭环 + 消息推送 | 中期 |
| 链路追踪 requestId 全链路（异步透传） | Sleuth/Zipkin 或等价 | 中期 |

---

## 十二、人日与提交提醒

- 人日：common 规范 1 + monitor 2 + **analysis 4**（DDL/同步 1.5 + 汇总与聚合接口 1 + 报告与降级 1 + Dify yml 0.5）+ system 优化 1 = **8 人日**（本轮最重）。
- 第一条交付：common 规范与 analysis DDL / DWD 拉取契约（第 1 天发出），解 02/03/05 的阻塞；Dify 学情工作流 yml 与报告链路在表与同步就绪后并行。
- 微服务重构仍在暂存区未提交：先单独提交重构基线（结构搬迁 / common / 各服务拆分 commit），再开本轮；common 全局改动与 analysis 建表分别单独 commit 并群里通知。
