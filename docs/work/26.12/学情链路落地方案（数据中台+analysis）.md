# 26.12.x 学情链路落地方案（data-service 数据中台 + agent-analysis 纯编排）

> 定位：修复 12 月任务书 01/02/03 中学情链路"只有外部实体、无输入输出规格、无落库"的问题。
> 参考依据：《微服务架构整体设计方案 (3)》§2.4.5 / §2.5 / §7.2.5 / §7.3.5 —— 明确要求"数据统一中台、行为与考评数据统一汇聚后由学情智能体聚合计算"。
> **口径澄清**：原文的"聚合计算"落地为 data-service 的确定性 SQL；智能体只做解读与建议。若原文表述与五层分层冲突，以 26.11.1.1 的分层硬约束为准（agent 不持库）。
> **分层整改（2026-12-03）**：中台从 `agent-analysis` 下沉到业务层 `data-service`，由 `data-service` 独占 `javascene_data`、负责拉取/加工/落库；`agent-analysis` 只保留 Dify 编排（StatsPayload 入、ReportDraft 出），不建库、不落库、不跑同步。五层硬约束见 26.11.1.1 §1/§3。
> 参考书未给出的部分（中台表结构、指标口径、同步方式）由本文补齐；本文审核通过后作为 01/02/03 三份任务书的修订基线。

---

## 一、总体结论（先看这里）

| 问题 | 结论 |
|---|---|
| 学情数据从哪来？ | **建轻量数据中台**：`data-service`（业务层，端口 8209）内新增 `javascene_data` 库，统一汇聚 study 刷题/行为/判题 + exam 作业批改/错题数据。不直接查他库表，全部经 *-api 拉取。 |
| 中台由谁持有？ | **data-service 独占**：11 张表、同步游标、汇总重算、任务与报告落库全归它；`agent-analysis` 不配置数据源、无实体、无 Mapper、不落库。 |
| 是数据中台还是直接查表？ | 中台。但不引入 ClickHouse/Hive 等大数据组件（本项目数据量为课程级），用 MySQL「明细层 + 汇总层 + 报告层」三层实现，接口与口径不变，将来量级上来了只换明细层引擎。 |
| 智能体输入从哪来？ | **指标全部由 data-service 的 SQL 确定性计算**，组装成固定 JSON（本文 §六）再喂给 Dify 学情工作流；LLM 只产出"解释、诊断、干预建议"，**不参与算数，不改指标**。 |
| 智能体输出放哪？ | `agent-analysis` 只返回 ReportDraft JSON；由 **data-service** 校验并落 `analysis_report` + `analysis_report_point`（含 Markdown 报告、薄弱点诊断、推荐资源），版本化保存，接口可查。 |
| 与 01/02/03 文档的冲突怎么处理？ | 02 的 `/api/study/learning/personal`、03 的 `/api/teach/learning/class` **删除**（开发阶段无历史包袱），前端直接调 `/api/analysis/**`（由 data-service 提供）；01 中"analysis 本轮不建表"改为"data-service 建 11 张表，analysis 零表"。 |
| 为什么不用 MQ？ | 当前环境 MQ 未纳入本轮；中台采用**定时增量拉取**（游标 + 幂等 upsert），不侵入 study/exam 写事务、可重放可回溯。学情是分钟级场景，不需要秒级。MQ 就绪后把"拉取"平滑替换为"事件上报"，两侧接口不变。 |

### 1.1 五层归属（先看这里）

| 层 | 服务 | 学情链路职责 | 数据边界 |
|---|---|---|---|
| api | `data-api` / `agent-analysis-api` | data-api：聚合/报告/任务契约；agent-analysis-api：StatsPayload → ReportDraft 契约 | 只放 DTO 与 FeignClient |
| business-service | **data-service（新增）** | 同步调度、明细/汇总加工、任务编排、报告落库、对外学情接口 | 独占 `javascene_data` |
| business-service | study / exam / knowledge / system | 提供 DWD 拉取、题目补全、知识点、班级清单 | 各自独占本库 |
| agent-service | **agent-analysis** | 只调 Dify 学情工作流，校验输出形状 | **无 MySQL、无 Mapper、无落库** |
| gateway-service | gateway | `/api/analysis/**`、`/api/data/**` 路由到 data-service | 不配数据源 |

---

## 二、数据流总览

```
┌──────────────────────────── javascene_data（数据中台，data-service 独占）────────────────────────────┐
│                                                                                                  │
│  ①明细层（事实表，幂等）              ②汇总层（指标，查询走这里）          ③报告层（data-service 落库） │
│  analysis_answer_fact ──聚合──► analysis_student_point_stat ──组装快照──► analysis_report           │
│  analysis_code_fact             analysis_student_chapter_stat             analysis_report_point      │
│  analysis_behavior_fact         analysis_class_point_stat                 analysis_task               │
│                                                                                                  │
│  拉取来源（全部经 *-api，禁止直查他库）：                                                             │
│  study  /internal/study/dwd/{practice|code-run|behavior}/pull                                      │
│  exam   /internal/exam/dwd/{grading|wrong}/pull + ExamQuestionApi.getQuestionsByIds                 │
│  knowledge /internal/knowledge/point/{listByChapter|listByIds}                                     │
│  system UserApi.getStudentIdsByClass / getClassBrief                                               │
└───────────────────────────────────┬──────────────────────────────────────────────────────────────┘
                                    │ 组装 StatsPayload（SQL 确定性计算）
                                    ▼
                    agent-analysis（纯 Dify 编排，无库无落库）
                                    │ POST /internal/agent/analysis/report/generate
                                    ▼
                         Dify「学情分析智能体」yml
                                    │ ReportDraft JSON（4 必填字段）
                                    ▼
                    data-service 校验 → 落 analysis_report / analysis_report_point
                                    └── 失败降级：本地模板报告（source=LOCAL）

对外：教师/学生 → /api/analysis/**（data-service）→ 查询汇总层/报告层
```

拉取节奏：默认每 5 分钟增量（Nacos 可配），`sinceTime = 水位 - 2 分钟` 重叠窗口防漏，`lastId` 翻页兜底；每晚 02:00 全量校准一次汇总层。

---

## 三、数据中台建表（`javascene_data`，11 张，data-service 独占）

> 全部继承 BaseEntity（id/create_time/update_time/deleted），utf8mb4；DDL 落到 `docs/sql/alter_20261201_data.sql` 并同步 init 脚本。表前缀 `analysis_` 表示学情分析域，归属 data-service；`agent-analysis` 不持有任何表。

### 3.1 明细层（事实，唯一键幂等）

```sql
-- 统一答题事实：刷题（STUDY）+ 作业批改（EXAM）都汇入这里
CREATE TABLE analysis_answer_fact (
  id            BIGINT PRIMARY KEY AUTO_INCREMENT,
  source        VARCHAR(8)  NOT NULL COMMENT 'STUDY=刷题 / EXAM=作业',
  source_id     BIGINT      NOT NULL COMMENT '来源记录ID：study_practice_record.id / exam_grading_task.id+question 组合时用 grading_task.id*1000+序号',
  student_id    BIGINT      NOT NULL,
  class_id      BIGINT      NULL     COMMENT '冗余：入包时 snapshot 班级，避免报告时再查 system',
  question_id   BIGINT      NOT NULL,
  chapter_id    BIGINT      NULL,
  point_ids     JSON        NOT NULL COMMENT '知识点ID数组（来自 exam_question.knowledge_points）',
  homework_id   BIGINT      NULL,
  is_correct    TINYINT(1)  NOT NULL COMMENT '满分记 1；部分得分记 0',
  score_sum     INT         NOT NULL DEFAULT 0 COMMENT '得分（批改分/刷题分）',
  full_score    INT         NOT NULL DEFAULT 0,
  attempt_count INT         NOT NULL DEFAULT 1 COMMENT '累计尝试次数（刷题当前态）',
  duration      INT         NOT NULL DEFAULT 0 COMMENT '作答耗时（秒，刷题）',
  answer_time   DATETIME    NOT NULL,
  sync_batch    VARCHAR(32) NOT NULL,
  UNIQUE KEY uk_source_question (source, source_id, question_id),
  KEY idx_student_time (student_id, answer_time),
  KEY idx_class_time (class_id, answer_time)
) COMMENT='答题事实（明细层）';

-- 编程判题事实
CREATE TABLE analysis_code_fact (
  id            BIGINT PRIMARY KEY AUTO_INCREMENT,
  source_id     BIGINT NOT NULL COMMENT 'study_code_run_record.id',
  student_id    BIGINT NOT NULL,
  class_id      BIGINT NULL,
  question_id   BIGINT NULL COMMENT 'NULL=自由练习',
  chapter_id    BIGINT NULL,
  point_ids     JSON NULL COMMENT '解析自 knowledge_points 逗号串',
  judge_status  VARCHAR(8) NULL COMMENT 'AC/WA/CE/RE...',
  judge_result  TINYINT NULL COMMENT '1全过/0部分/-1未判',
  passed_count  INT DEFAULT 0,
  total_count   INT DEFAULT 0,
  submitted_at  DATETIME NOT NULL,
  sync_batch    VARCHAR(32) NOT NULL,
  UNIQUE KEY uk_source (source_id),
  KEY idx_student_time (student_id, submitted_at)
) COMMENT='编程判题事实（明细层）';

-- 学习行为事实（活跃度/投入时长/学习习惯，不直接参与掌握率）
CREATE TABLE analysis_behavior_fact (
  id            BIGINT PRIMARY KEY AUTO_INCREMENT,
  source_id     BIGINT NOT NULL COMMENT 'study_behavior.id',
  student_id    BIGINT NOT NULL,
  behavior_type VARCHAR(32) NOT NULL,
  chapter_id    BIGINT NULL,
  question_id   BIGINT NULL,
  duration      INT DEFAULT 0 COMMENT '秒',
  event_time    DATETIME NOT NULL,
  sync_batch    VARCHAR(32) NOT NULL,
  UNIQUE KEY uk_source (source_id),
  KEY idx_student_time (student_id, event_time)
) COMMENT='行为事实（明细层）';
```

### 3.2 汇总层（指标，报告与页面只读这里）

```sql
-- 学生 × 知识点：掌握率核心表
CREATE TABLE analysis_student_point_stat (
  id             BIGINT PRIMARY KEY AUTO_INCREMENT,
  student_id     BIGINT NOT NULL,
  chapter_id     BIGINT NOT NULL,
  point_id       BIGINT NOT NULL,
  total_count    INT NOT NULL DEFAULT 0 COMMENT '作答次数',
  correct_count  INT NOT NULL DEFAULT 0 COMMENT '满分次数',
  score_sum      INT NOT NULL DEFAULT 0,
  full_score_sum INT NOT NULL DEFAULT 0,
  mastery        DECIMAL(5,4) NOT NULL DEFAULT 0 COMMENT '掌握率=score_sum/full_score_sum，无作答记 NULL 语义用 -1 时由查询过滤',
  last_answer_at DATETIME NULL,
  UNIQUE KEY uk_student_point (student_id, point_id),
  KEY idx_chapter (chapter_id),
  KEY idx_mastery (mastery)
) COMMENT='学生知识点掌握汇总';

-- 学生 × 章节
CREATE TABLE analysis_student_chapter_stat (
  id             BIGINT PRIMARY KEY AUTO_INCREMENT,
  student_id     BIGINT NOT NULL,
  chapter_id     BIGINT NOT NULL,
  total_count    INT NOT NULL DEFAULT 0,
  correct_count  INT NOT NULL DEFAULT 0,
  score_sum      INT NOT NULL DEFAULT 0,
  full_score_sum INT NOT NULL DEFAULT 0,
  study_duration INT NOT NULL DEFAULT 0 COMMENT '行为+判题耗时累计（秒）',
  active_days    INT NOT NULL DEFAULT 0 COMMENT '近30天活跃天数',
  last_active_at DATETIME NULL,
  UNIQUE KEY uk_student_chapter (student_id, chapter_id)
) COMMENT='学生章节汇总';

-- 班级 × 知识点（教师端排行/薄弱名单）
CREATE TABLE analysis_class_point_stat (
  id               BIGINT PRIMARY KEY AUTO_INCREMENT,
  class_id         BIGINT NOT NULL,
  chapter_id       BIGINT NOT NULL,
  point_id         BIGINT NOT NULL,
  student_count    INT NOT NULL DEFAULT 0 COMMENT '班级在册学生数',
  answered_count   INT NOT NULL DEFAULT 0 COMMENT '有作答学生数',
  avg_mastery      DECIMAL(5,4) NOT NULL DEFAULT 0,
  weak_count       INT NOT NULL DEFAULT 0 COMMENT '掌握率<阈值的作答学生数',
  updated_at       DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  UNIQUE KEY uk_class_point (class_id, point_id),
  KEY idx_chapter (chapter_id)
) COMMENT='班级知识点汇总';
```

### 3.3 维度与编排

```sql
-- 知识点字典（knowledge 拉取的本地镜像，避免报告组装时 N 次跨服务）
CREATE TABLE analysis_point_dict (
  id          BIGINT PRIMARY KEY AUTO_INCREMENT,
  point_id    BIGINT NOT NULL,
  chapter_id  BIGINT NOT NULL,
  name        VARCHAR(100) NOT NULL,
  difficulty  TINYINT DEFAULT 1,
  weight      DECIMAL(5,2) DEFAULT 1.00 COMMENT '来自 knowledge_weight_config，可空',
  updated_at  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  UNIQUE KEY uk_point (point_id),
  KEY idx_chapter (chapter_id)
) COMMENT='知识点维度镜像';

-- 同步水位
CREATE TABLE analysis_sync_cursor (
  id          BIGINT PRIMARY KEY AUTO_INCREMENT,
  entity      VARCHAR(32) NOT NULL COMMENT 'STUDY_PRACTICE/STUDY_CODE/STUDY_BEHAVIOR/EXAM_GRADING/POINT_DICT/CLASS_SNAPSHOT',
  watermark   DATETIME NOT NULL COMMENT '已同步到的源表 update_time 水位',
  last_id     BIGINT NOT NULL DEFAULT 0 COMMENT '同水位内的翻页游标',
  updated_at  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  UNIQUE KEY uk_entity (entity)
) COMMENT='增量同步水位';

-- 任务（报告生成 / 手动重建）
CREATE TABLE analysis_task (
  id          BIGINT PRIMARY KEY AUTO_INCREMENT,
  task_type   VARCHAR(16) NOT NULL COMMENT 'REPORT / REBUILD / SYNC',
  scope       VARCHAR(16) NOT NULL COMMENT 'STUDENT / CLASS',
  target_id   BIGINT NOT NULL,
  chapter_id  BIGINT NULL,
  window_start DATE NULL,
  window_end   DATE NULL,
  status      TINYINT NOT NULL DEFAULT 0 COMMENT '0待处理/1执行中/2成功/3失败',
  retry_count INT NOT NULL DEFAULT 0,
  error_msg   VARCHAR(1000) NULL,
  started_at  DATETIME NULL,
  finished_at DATETIME NULL,
  KEY idx_status (status),
  KEY idx_target (scope, target_id)
) COMMENT='学情任务表';
```

### 3.4 报告层（data-service 落库；agent-analysis 只返回 JSON，不写库）

```sql
CREATE TABLE analysis_report (
  id                   BIGINT PRIMARY KEY AUTO_INCREMENT,
  task_id              BIGINT NULL,
  scope                VARCHAR(16) NOT NULL COMMENT 'STUDENT / CLASS',
  target_id            BIGINT NOT NULL COMMENT 'student_id / class_id',
  class_id             BIGINT NULL,
  chapter_id           BIGINT NULL,
  window_start         DATE NULL,
  window_end           DATE NULL,
  master_rate          DECIMAL(5,4) NULL,
  correct_rate         DECIMAL(5,4) NULL,
  answer_count         INT NULL,
  weak_points          JSON NULL COMMENT '组装时的薄弱点快照 [{pointId,name,mastery}]',
  trend                JSON NULL COMMENT '趋势快照 [{bucket,accuracy}]',
  learning_report      LONGTEXT NULL COMMENT '学情报告 Markdown（LLM 或本地模板）',
  intervention_suggest LONGTEXT NULL COMMENT '教学干预建议 Markdown',
  source               VARCHAR(8) NOT NULL COMMENT 'LOCAL / AGENT',
  status               TINYINT NOT NULL DEFAULT 1 COMMENT '1成功/2失败',
  error_msg            VARCHAR(1000) NULL,
  model                VARCHAR(64) NULL COMMENT 'Dify 工作流/模型标识',
  version              INT NOT NULL DEFAULT 1 COMMENT '同 scope+target+chapter 递增',
  generated_at         DATETIME NOT NULL,
  KEY idx_target (scope, target_id, chapter_id),
  KEY idx_class (class_id)
) COMMENT='学情报告（智能体输出）';

CREATE TABLE analysis_report_point (
  id         BIGINT PRIMARY KEY AUTO_INCREMENT,
  report_id  BIGINT NOT NULL,
  point_id   BIGINT NOT NULL,
  point_name VARCHAR(100) NOT NULL,
  mastery    DECIMAL(5,4) NOT NULL,
  rank       INT NOT NULL COMMENT '薄弱排行（1=最薄弱）',
  diagnosis  VARCHAR(1000) NULL COMMENT 'LLM 诊断（本地降级时为空）',
  actions    JSON NULL COMMENT 'LLM 建议动作数组',
  KEY idx_report (report_id)
) COMMENT='报告内薄弱点明细';
```

**索引与容量说明**：明细层预估单校 10 万行/学期级，MySQL 足够；汇总层按 (student, point) 预聚合后行数为学生数×知识点数，查询 O(1)。

---

## 四、数据来源、口径与拉取契约

### 4.1 指标口径（确定性 SQL，LLM 不可改）

| 指标 | 口径 | 数据来源 |
|---|---|---|
| 掌握率 mastery | `score_sum / full_score_sum`（得分率；刷题客观题 score=full 或 0，作业主观题按批改得分） | answer_fact + code_fact（编程按 pass 比例计 score/full） |
| 正确率 accuracy | `correct_count / total_count`（满分次数占比），与掌握率并列展示 | 同上 |
| 薄弱点 | mastery < 阈值（默认 0.6，Nacos `analysis.weak-threshold`），按 mastery 升序取 Top N（默认 8） | student_point_stat |
| 趋势 | 近 12 周，按周分桶 accuracy；不足一周按天 | answer_fact |
| 班级聚合 | 学生均值 + 薄弱学生数 + 知识点排行（只统计「有作答学生」） | class_point_stat |
| 活跃度 | 近 30 天去重活跃天数、累计时长 | behavior_fact + code_fact |
| 错题清零 | 当前未掌握错题数（exam_wrong_question.mastered=0）+ 近期错题知识点分布 | exam 拉取（按需） |

### 4.2 新增内部拉取接口（各源服务提供，data-service 消费）

| 提供方 | 接口 | 返回要点 |
|---|---|---|
| study | `POST /internal/study/dwd/practice/pull` | `records[{id,userId,questionId,chapterId,isCorrect,score,createTime,updateTime}]` + `nextWatermark/nextLastId/hasMore`；**要求 study_practice_record 已有 update_time（现状已有）** |
| study | `POST /internal/study/dwd/code-run/pull` | `records[{id,userId,questionId,chapterId,judgeStatus,judgeResult,passedCount,totalCount,knowledgePoints,createTime}]` |
| study | `POST /internal/study/dwd/behavior/pull` | `records[{id,userId,behaviorType,chapterId,questionId,duration,createTime}]` |
| exam | `POST /internal/exam/dwd/grading/pull` | `records[{taskId,homeworkId,userId,studentScore,totalScore,scoreDetail[{questionId,score,fullScore}],updateTime}]`（只回 status=1 已完成） |
| exam | `POST /internal/exam/dwd/wrong/pull` | `records[{id,userId,snapshotId,questionId,source,wrongCount,mastered,lastWrongTime,updateTime}]`（questionId 由快照解析后给出） |
| exam | 复用 `ExamQuestionApi.getQuestionsByIds` | 题目 → `chapterId / knowledgePoints / score`（answer_fact 入包时补全） |
| knowledge | `POST /internal/knowledge/point/listByChapter` / `listByIds`（新增或复用现有） | `pointId/name/chapterId/difficulty/weight`（权重取 weight_config） |
| system | 复用 `UserApi.getStudentIdsByClass`；新增 `getClassBrief(classId)`（若无） | 班级学生清单、班级归属教师（权限校验用） |

拉取请求统一：`{sinceTime, lastId, limit<=500}`；返回统一：`{records, nextWatermark, nextLastId, hasMore}`；**records 必须包含 deleted 标记**（源删除 → 中台事实软删并重算）。
**幂等**：data-service 侧按唯一键 upsert；`sync_batch` 记录批次，失败批次整批回滚后游标不前进。

### 4.3 汇总层重算策略

1. 每批明细入库后，收集受影响 `(student_id, point_id)` 集合（通常几十到几百）；
2. 对该集合从 answer_fact + code_fact **全量重算**量（小范围 SQL）；
3. 再级联重算受影响班级的 class_point_stat（用学生集合反查 class_id）；
4. 每晚 02:00 全量校准（分批扫，避免长事务）。

**时间窗口口径**：汇总层只存全量累计；带 startDate~endDate 的报告/查询不读汇总层，直接对明细事实按 `answer_time / submitted_at` 窗口聚合（学生级 idx_student_time、班级级 idx_class_time），保证任意时间范围口径精确。指标换算的完整细则（含演算示例）见任务书 01 §4.4。

---

## 五、data-service 与 agent-analysis 接口清单

### 5.1 data-service 内部接口（Feign，`data-api`，供 teach/study/system 调用）

| 接口 | 方法 | 说明 |
|---|---|---|
| `/internal/data/stats/aggregate` | POST | **结构化指标**（不经 LLM）：个人/班级 overview、知识点列表、薄弱点、趋势 |
| `/internal/data/report/generate` | POST | 受理报告生成（秒回 taskId；同一 target 10 分钟内防重） |
| `/internal/data/report/{reportId}` | GET | 报告详情 |
| `/internal/data/task/{taskId}` | GET | 任务状态（前端轮询用） |

### 5.2 data-service 对外接口（网关，`/api/analysis/**`）

| 接口 | 方法 | 权限 | 说明 |
|---|---|---|---|
| `/api/analysis/me/overview` | GET | STUDENT | 个人概览（masterRate/correctRate/weakPoints/trend/activeDays），userId 取 token |
| `/api/analysis/me/points` | GET | STUDENT | 个人知识点掌握列表（可按 chapterId） |
| `/api/analysis/me/reports` | GET | STUDENT | 本人报告分页（含 Markdown） |
| `/api/analysis/me/reports` | POST | STUDENT | 生成个人报告（限流：同一用户每 10 分钟 1 次） |
| `/api/analysis/classes/{classId}/overview` | GET | TEACHER(本班)/ADMIN | 班级概览 |
| `/api/analysis/classes/{classId}/points` | GET | TEACHER(本班)/ADMIN | 班级知识点排行（薄弱 Top N） |
| `/api/analysis/classes/{classId}/students` | GET | TEACHER(本班)/ADMIN | 学生掌握率排行/薄弱名单（不外泄他人明细答案） |
| `/api/analysis/classes/{classId}/reports` | POST/GET | TEACHER(本班)/ADMIN | 班级报告生成/列表 |
| `/api/data/admin/rebuild` | POST | ADMIN | 全量重建汇总层（维护用，走 `/api/data/**`） |

鉴权口径：internal 走 Feign 免鉴权通道；对外 `@PreAuthorize` 到方法级；教师班级归属由 `getClassBrief.teacherId == 当前用户` 校验；学生一律不接受前端传 userId。

### 5.3 agent-analysis 内部接口（Feign，`agent-analysis-api`，**无库无落库**）

| 接口 | 方法 | 入参 | 出参 |
|---|---|---|---|
| `/internal/agent/analysis/report/generate` | POST | `StatsPayload`（§六 6.1） | `ReportDraft`（§六 6.2，4 必填字段） |

约束：

- `agent-analysis` 只接收一个 `StatsPayload`，不做任务、不做缓存、不写任何表；
- 只校验 Dify 输出的**形状**（4 字段必填、`weakPointInsights[].pointId ∈ 输入 points`）；
- Dify 调用失败/超时/JSON 不合法 → 返回明确错误码，由 data-service 决定重试与本地降级。

### 5.4 关键 DTO（规格，字段即实现契约）

```java
// 聚合请求/响应（摘要）
class StatsAggregateRequest { String scope; Long studentId; Long classId; Long chapterId; String startDate; String endDate; }
class StatsOverviewVO {
    Double masterRate; Double correctRate; Integer answerCount; Integer activeDays;
    List<PointStatVO> weakPoints; List<TrendPointVO> trend;   // weakPoints 已按 mastery 升序
}
class PointStatVO { Long pointId; String pointName; Long chapterId; Integer total; Integer correct;
                    Double accuracy; Double mastery; Double weight; Boolean weak; }
class TrendPointVO { String bucket; Double accuracy; }
class StudentRankVO { Long studentId; String studentName; Double masterRate; Integer answerCount; }

// 报告生成请求
class ReportGenerateRequest { String scope; Long targetId; Long chapterId; String startDate; String endDate; }

// 报告详情（data-service）
class ReportDetailVO {
    Long reportId; String scope; Long targetId; Long chapterId; String window; String source; Integer version;
    Double masterRate; Double correctRate; List<PointStatVO> weakPoints; List<TrendPointVO> trend;
    String learningReport; String interventionSuggest; LocalDateTime generatedAt;
}

// agent-analysis-api：智能体只收发这两个结构，不落库
class StatsPayload { String scope; String targetName; String chapterName; String window;
                     StatsOverviewVO overview; List<PointStatVO> points; List<TrendPointVO> trend;
                     List<StudentRankVO> weakStudents; List<WrongTopVO> wrongTop; }
class ReportDraft { String learningReport; String interventionSuggest;
                    List<WeakPointInsightVO> weakPointInsights; List<RecommendedResourceVO> recommendedResources; }
```

---

## 六、学情智能体（Dify）输入/输出规格

> 新建 `docs/dify_workflow/学情分析智能体.yml`（本轮交付 yml，由组长导入发布）。
> 原则：**指标由 data-service 算好传入，LLM 只写解释与建议**；`agent-analysis` 调 Dify 并返回严格 JSON（ReportDraft），**不落库**；由 data-service 校验后写 `analysis_report`。

### 6.1 工作流输入（data-service 组装的 StatsPayload）

```json
{
  "scope": "CLASS",
  "targetName": "2024级软工1班",
  "chapterName": "第8章 对象和类",
  "window": {"start": "2026-11-01", "end": "2026-12-01"},
  "overview": {
    "masterRate": 0.62,
    "correctRate": 0.58,
    "answerCount": 1834,
    "activeDays": 18,
    "studentCount": 42
  },
  "points": [
    {"pointId": 11, "pointName": "封装", "total": 210, "correct": 118,
     "accuracy": 0.56, "mastery": 0.52, "weight": 1.5, "weak": true},
    {"pointId": 12, "pointName": "继承", "total": 180, "correct": 133,
     "accuracy": 0.74, "mastery": 0.71, "weight": 1.2, "weak": false}
  ],
  "trend": [{"bucket": "2026-W46", "accuracy": 0.51}, {"bucket": "2026-W47", "accuracy": 0.63}],
  "weakStudents": [
    {"studentId": 10086, "name": "张同学", "masterRate": 0.41, "answerCount": 56}
  ],
  "wrongTop": [
    {"pointId": 11, "wrongCount": 37, "sampleQuestionIds": [2041, 2042]}
  ]
}
```

### 6.2 工作流输出（严格 JSON，落库前做 schema 校验，失败即降级）

```json
{
  "learningReport": "## 班级学情报告\n…（Markdown，含总览/趋势解读/薄弱点分析/课堂建议）",
  "interventionSuggest": "## 分层干预建议\n- 基础层（12人）：…\n- 巩固层（20人）：…\n- 拓展层（10人）：…",
  "weakPointInsights": [
    {"pointId": 11, "diagnosis": "封装得分率 52%，集中在访问修饰符与 this 使用",
     "actions": ["重讲 8.3 节封装示例", "推送 5 道错题变式", "课堂 10 分钟现场改错"]}
  ],
  "recommendedResources": [
    {"type": "CHAPTER", "refId": 124, "title": "第8章 对象和类", "reason": "…"},
    {"type": "QUESTION", "refId": 2041, "reason": "高频错题同类题"}
  ]
}
```

校验规则：4 个字段必填；`weakPointInsights[].pointId` 必须 ∈ 输入 points；`recommendedResources.refId` 仅作展示引用，不校验存在性。`agent-analysis` 只做形状校验，不合法即返回错误；由 **data-service** 重试 1 次 → 仍失败 → 本地模板报告（`source=LOCAL`）并落库。

### 6.3 本地模板兜底（无 Dify / LLM 失败时）

| 字段 | 兜底 |
|---|---|
| learningReport | 模板拼接：总览数字 + 薄弱点表格 + 趋势描述（纯文本模板，无 LLM） |
| interventionSuggest | 空 + 文案「智能体暂不可用，以下为系统自动统计」 |
| weakPointInsights | 空 |
| source | LOCAL |

---

## 七、对 01 / 02 / 03 任务书的修订口径（审核通过后照此改）

| 文档 | 原写法 | 修订为 |
|---|---|---|
| 01 §4 | "agent-analysis 本轮不建表，纯实时聚合"；`AnalysisAgentClient.learning` | **data-service 建 `javascene_data` 11 张表**（本文 §三）；analysis **零表**，只做 Dify 编排；契约拆为 `data-api`（aggregate/generate/report/task）+ `agent-analysis-api`（StatsPayload→ReportDraft）；`learning` 旧契约删除；新增同步/汇总任务、Dify 学情工作流、报告由 data-service 落库 |
| 01 §4.3/4.4 | 数据来源只写"经 study-api/exam-api 取" | 按本文 §四：明确到表、字段、拉取接口、口径公式、重算策略；消费方是 **data-service** |
| 02 §3 | `/api/study/learning/personal` 返回学情 | **删除**该端点；前端个人学情改调 `/api/analysis/me/*`（data-service）；study 只负责 §4.2 的三个拉取接口（P0 数据源契约） |
| 02 §6.2 | study-api 统计接口 | 增加 `StudyDwdApi`（practice/code-run/behavior 三拉取），保留班级进度统计；调用方标注 **data-service** |
| 03 §2 | `/api/teach/learning/class` 调 analysis 出学情 | **删除**该端点；班级学情前端直接 `/api/analysis/classes/{id}/*`（data-service）；teach 保留 `/api/teach/class/stats`（进度类，走 study-api） |
| 三份文档验收 | "上游未联调时返回 null + 提示" | 改为：中台无数据时返回空结构 + `dataReady=false` 明确语义；有数据后所有指标来自 data-service 的汇总层，可对账 |

---

## 八、分工建议（审核后分配）

| 负责人 | 任务 | 依赖 |
|---|---|---|
| 丁宇轩（data-service 负责人） | data-service：`javascene_data` DDL + 11 表；同步调度（游标/幂等/批处理）；DWS 重算；聚合接口；任务编排；报告落库；本地模板降级；权限 | 依赖下方拉取契约 |
| 丁宇轩（agent-analysis 负责人） | agent-analysis：只做 Dify 学情工作流编排、输入组装校验、ReportDraft 形状校验；不建表、不落库 | 依赖 data-service 契约 |
| 蔡剑飞（study） | StudyDwdApi 三接口（practice/code-run/behavior）；`update_time` 在写入路径保证刷新（判题/重做会更新） | 第 1 天先出契约 |
| 潘魏诚（exam） | ExamDwdApi 两接口（grading 已完成任务增量 / wrong 增量，带 questionId）；批改完成与覆写后更新 `update_time`；复用 getQuestionsByIds 补知识点 | 第 1 天先出契约 |
| 唐罗晨阳（knowledge） | 知识点按章节/按 ID 批量查询（含 weight_config 权重）内部接口 | 低复杂度，1 天 |
| 蒋佳科（teach / 前端协同） | teach 删除旧学情端点；班级学情页改接 `/api/analysis/classes/*`（data-service）；Dify 工作流联调支援 | 依赖 data-service 接口 |
| 前端 | 学生「个人学情」页、教师「班级学情」页改数据源与空态（dataReady=false 文案） | 依赖接口 |

人日估算：data-service 5（DDL/同步 2 + 汇总/接口 1.5 + 报告与降级 1 + 权限 0.5）；agent-analysis 1（Dify yml + 编排 + 出参校验）；study 1；exam 1；knowledge 0.5；teach+前端 1.5。合计约 **10.5 人日**。

---

## 九、验收标准（可测）

- [ ] `javascene_data` 11 张表落库，由 data-service 独占，init 脚本同步；重复执行幂等
- [ ] `agent-analysis` 无数据源、无 Mapper、无实体、无 `@TableName`，全仓 grep 无 `javascene_data` 引用
- [ ] 同一源记录重复拉取只入一行（uk_source）；中途失败游标不前进
- [ ] 造一个学生 10 条刷题 + 1 次作业批改，拉取后 `analysis_student_point_stat` 与手工 SQL 对账一致（掌握率=score_sum/full_score_sum）
- [ ] 班级汇总与逐人再平均结果一致（误差 ≤ 0.0001）
- [ ] 报告生成：受理秒回 taskId；Dify 正常时 data-service 落 `source=AGENT`，报告含 4 个必填字段；Dify 停掉时 data-service 落 `source=LOCAL` 且不报 500
- [ ] 报告版本递增由 data-service 写库保证；agent-analysis 同一请求重复调用不产生任何数据变更
- [ ] 同一学生重复生成受 10 分钟限流；报告 version 递增
- [ ] 学生只能看自己；教师只能看自己带的班；ADMIN 全量；跨班访问返回 403
- [ ] 前端个人/班级学情页无数据时显示空态（dataReady=false），不显示 0 误导
- [ ] 02/03 旧学情端点已删除，调用方全部改接 data-service 的 `/api/analysis/**`（全仓 grep 无残留）

---

## 十、非目标与后续演进

| 不做（本轮） | 后续 |
|---|---|
| agent-analysis 建库/建表/落库/跑同步 | 永久不做：智能体层只做 Dify 编排；数据能力一律归 data-service |
| 实时流式统计（秒级） | MQ 就绪后：拉取切换为事件上报，明细表结构不变 |
| ClickHouse/Hive 等大数据引擎 | 明细量超过 MySQL 承载（百万级/学期）再迁移，接口不变 |
| 学情大屏/导出 PDF | 报告已存 Markdown，后续加导出 |
| 跨课程/全校维度 | 表已带 chapter_id/class_id，可水平扩展 |
| 自动推送干预（消息） | 与 dialogue/消息能力结合后做 |
