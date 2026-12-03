# 开发任务书 03 · teach + agent-prepare

## 一、任务概述

| 项目 | 内容 |
|---|---|
| 任务名称 | 班级学情数据源收敛（归 analysis）+ 作业/备课链路优化 + 备课智能体教材校验接入 |
| 负责人 | 蒋佳科 |
| 涉及模块 | teach（业务）、agent-prepare（备课智能体）、teach-api / agent-prepare-api（契约）；**班级学情展示由 agent-analysis 提供（丁宇轩，任务书 01），teach 仅保留进度统计（study-api 蔡剑飞）**，备课校验依赖 knowledge（唐罗晨阳） |
| 核心功能 | ① `/api/teach/class/stats` 去占位接真实进度 ② **删除 `/api/teach/learning/class`，班级学情（正确率/掌握率/薄弱点/报告）收敛到 analysis，前端直连 `/api/analysis/classes/**`** ③ 作业发布与备课记录链路核实优化 ④ agent-prepare 接教材校验 + 输出/渲染回归 |
| 优先级 | P1。本轮只做代码级与前端改接；学情数据源为 analysis 中台（见任务书 01 §4.4） |
| 前置依赖 | teach `ClassAnalysisController` 当前为**占位数据**（代码 TODO 等 study-api）；`TeachHomeworkService`（8 方法，已 Feign）；`PrepareAgentClient.generate` 已实现且 `PrepareResponse` 已标准化；study-api 进度/统计（蔡剑飞）；analysis 对外学情接口（丁宇轩） |
| 本次新增表 | 无（复用 teach 现有备课/作业/PPT 表） |
| 内容来源 | 《微服务架构整体设计方案 (3)》§7.2.4/§7.3.6；磁盘现状脚本统计（2026-11-15） |

> **口径（全组统一）**：以磁盘现状为准；已开发接口按「优化」，新链路给到接口路径 + DTO + 数据定义层，不展开 Controller/Service 完整实现（关键算法给参考实现）。**凡需运行/学习微服务中间件（Nacos 联调、MQ、Dify 工作流）本轮延缓，放后续阶段，不砍、逐步落入。** 本机无 Nacos/Dify，跨服务与 AI 链路只做编译级验证。

---

## 二、任务 1：班级学情数据源收敛（P1）

### 2.1 现状与结论

- `/api/teach/learning/class` 为占位实现，且与 agent-analysis 的班级学情重复；开发阶段无历史包袱，**直接删除**，前端改接 analysis。
- teach 保留 `/api/teach/class/stats`（总人数 / 平均进度 / 进度分段），数据走 study-api 进度接口。
- 班级学情（正确率 / 掌握率 / 薄弱点排行 / 报告）全部由 analysis 提供：
  - GET `/api/analysis/classes/{classId}/overview`
  - GET `/api/analysis/classes/{classId}/points`
  - GET `/api/analysis/classes/{classId}/students`
  - GET/POST `/api/analysis/classes/{classId}/reports`
- 指标口径与数据源见《26.12.2.1 学情链路落地方案》与任务书 01 §4.4（掌握率=得分率、薄弱阈值 0.6、全班聚合不含无作答学生等）。

### 2.2 接口处置清单

| 接口 | 处置 | 说明 |
|---|---|---|
| /api/teach/class/stats | 保留并去占位 | 接 StudyStatisticsService 真实进度；降级 message 字段保留 |
| /api/teach/learning/class | **删除** | 前端改调 /api/analysis/classes/**；全仓 grep 无残留 |
| ClassAnalysisController 中学情相关方法与 DTO | **删除** | 不留兼容代理（开发阶段无前端历史依赖） |

### 2.3 权限与降级

- teach class/stats：TEACHER（本班）/ ADMIN；班级归属校验沿用 system（getClassBrief / isUserInClass）。
- 学情接口的权限在 analysis 侧实现（教师只能看本班，ADMIN 全部）；teach 不重复做。
- 前端空态：analysis 返回 `dataReady=false` 时展示「暂无作答数据」，不显示 0。

### 2.4 前端改造点（本任务内核对，页面开发在联调阶段完成）

| 页面 | 改造 |
|---|---|
| 教师「班级学情」页 | 数据源由 /api/teach/learning/class 改为 /api/analysis/classes/{id}/overview + points + students |
| 班级报告入口 | 新增调用 /api/analysis/classes/{id}/reports（POST 生成 → 轮询 taskId → GET 报告） |
| 空态 | 按 dataReady 渲染，不显示 0 |

---

## 三、任务 2：作业 / 备课链路优化（P1，优化）

### 3.1 接口清单（已有，核实优化）
| 接口 | 方法 | 权限 | 说明 |
|---|---|---|---|
| /api/teach/homework/publish | POST | TEACHER | 作业发布（核实 chapterId/questionIds/deadline/classIds 字段齐全，按班级下发） |
| /api/teach/prepare/generate | POST | TEACHER | 智能备课（异步，已有） |
| /api/teach/prepare/record/** | GET/POST | TEACHER | 备课记录（核实版本/状态字段） |

### 3.2 实现要点
| 要点 | 说明 |
|---|---|
| 作业发布 | `TeachHomeworkService` 已有 8 方法，核实发布→exam 链路字段完整；按班级下发调 system UserApi.getStudentIdsByClass |
| 备课记录 | PrepareRecord 版本/状态字段核实，备课异步任务状态可查 |
| 备课渲染 | 历史 commit 已修备课智能体渲染问题，本轮回归确认（前端渲染 + 出参结构） |

---

## 四、任务 3：agent-prepare 备课智能体优化（P1，优化）

### 4.1 现状与关键点
- `PrepareAgentClient.generate`（POST /internal/agent/prepare/generate）已实现，被 teach `TeachPrepareAsyncServiceImpl` 调用。
- `PrepareResponse` **已标准化**：lessonPlan/pptx/keyPoints/homework/lab/recordId（Markdown）。**本任务不重新定义 DTO**。
- 真实缺口：**教材校验未接**——当前仅 agent-qa 主代码接了 `KnowledgeChapterApi.verify`，agent-prepare 仅测试类引用，主代码未接。

### 4.2 接口清单（已有，优化）
| 接口 | 方法 | 权限 | 说明 |
|---|---|---|---|
| /internal/agent/prepare/generate | POST | 内部 Feign | 备课生成（已有），本轮补教材校验 |

### 4.3 已有 DTO（沿用，列出关键字段供核对）
```java
// PrepareRequest（已有）：chapterId, pptx/lessonPlan/homework/lab/keyPoints（开关 String "1"/"0"）,
//   userMessage, templateId, pptConfig(PptConfig), styleTokens, lessonPlanConfig, homeworkConfig
// TeachingMaterialDTO（已有，@SpringQueryMap 摊平为查询参数）：chapterSummary, conceptDefinitions,
//   codeExamples, commonMistakes, pageReferences, exercises, labTasks（多为 JSON 字符串）
// PrepareResponse（已有）：lessonPlan, pptx, keyPoints, homework, lab, recordId
```

### 4.4 实现要点
| 要点 | 说明 |
|---|---|
| 教材校验接入 | 备课输出（教案/重难点）经 `KnowledgeChapterApi.verify` 校验贴合章节，超纲拦截；入参 `KnowledgeVerifyRequest{chapterId, aiAnswer}` |
| 一个方法一个 @RequestBody | generate 已用 `@SpringQueryMap TeachingMaterialDTO` 摊平第二入参，保持不动 |
| 输出回归 | 核实 lessonPlan/keyPoints 等 Markdown 渲染正常（历史已修，回归） |
| Dify 工作流 | 备课工作流调整（docs/dify_workflow/备课智能体.yml）放后续阶段 |

---

## 五、api 模块接口补充（供跨模块调用）

teach-api 现有 `TeachHomeworkService`（8 方法，已 Feign），本轮核实不新增对外契约。
本任务书**消费**的上游契约：

| 接口 | 提供方 | 用途 |
|---|---|---|
| StudyStatisticsService.getClassStatistics | 蔡剑飞（02） | class/stats 真实进度 |
| StudyProgressApi.listProgressByUserIds | 蔡剑飞（02） | 班级进度聚合（如需明细） |
| /api/analysis/classes/{classId}/**（analysis 对外） | 丁宇轩（01） | 班级学情页数据源（前端直连，teach 不代理） |
| KnowledgeChapterApi.verify | 唐罗晨阳（04） | agent-prepare 教材校验 |
| UserApi.getStudentIdsByClass / isUserInClass | 丁宇轩（system 已交付） | 作业按班级下发 + 教师班级归属校验 |

---

## 六、涉及数据表

### 6.1 已有表（本次读写）
| 表名 | 操作 | 说明 |
|---|---|---|
| teach_prepare_record | 读写 | 备课记录（版本/状态核实） |
| teach_homework / teach_homework_class | 读写 | 作业发布与班级下发（表名以磁盘为准） |
| teach_ppt / teach_ppt_template | 读写 | PPT 与模板 |
| study_learning_progress | 只读（经 study-api） | class/stats 进度来源，不直查 |

### 6.2 本次新增表
无。

---

## 七、权限控制

| 操作 | 权限 |
|---|---|
| 班级进度查询 /api/teach/class/stats | TEACHER（自己的班）/ ADMIN（全部） |
| 作业发布 / 备课生成 / 备课记录 | TEACHER |
| /internal/agent/prepare/generate | 内部服务 Feign |

落地口径：写接口 `@PreAuthorize` 到方法级；教师班级隔离走 system UserApi 校验，不接受前端传任意 classId 越权查他人班；学情查询权限由 analysis 负责（teach 不再暴露学情端点）。

---

## 八、验收标准

- [ ] /api/teach/class/stats 去占位，接 study 统计返回真实总人数/平均进度
- [ ] /api/teach/learning/class 已删除（全仓 grep 无残留），前端改接 /api/analysis/classes/**
- [ ] /api/teach/class/stats 仍按教师本班/ADMIN 隔离，跨班 403
- [ ] analysis 未就绪时前端按 dataReady=false 渲染空态，不报 500、不显示 0
- [ ] teach 不直查 study/exam 表；学情数据全部来自 analysis（口径一致）
- [ ] 作业发布字段齐全，按班级下发正确
- [ ] agent-prepare 输出经 KnowledgeChapterApi.verify 校验，超纲被拦
- [ ] 备课渲染回归正常，PrepareResponse 结构不变
- [ ] 全部新增接口补 @Valid 与统一 Result

---

## 九、跨模块依赖与待确认事项

### 9.1 跨模块依赖
| 依赖 | 提供方 | 影响范围 | 未就绪时的处理 |
|---|---|---|---|
| study-api 统计/进度 Feign 化 | 蔡剑飞（02） | class/stats、learning/class | 先接契约 + null 降级，群里催办 |
| /api/analysis/classes/{classId}/**（analysis 对外） | 丁宇轩（01） | 班级学情页数据源（前端直连，teach 不代理） | 同上降级 |
| KnowledgeChapterApi.verify | 唐罗晨阳（04，已 Feign） | agent-prepare 校验 | 已有，直接接 |

### 9.2 待确认（写代码前群里对齐）
| 序号 | 待确认项 | 当前文档写法 |
|---|---|---|
| 1 | system /api/user/learning/class、teach class/stats 与 analysis 的分工 | system=进度分段（已交付）、teach class/stats=进度统计、analysis=学情指标/报告，三方不重复 |
| 2 | class/stats 是否保留 message 字段 | 保留，仅降级时填提示 |
| 3 | 备课记录版本/状态字段是否需扩 | 先核实磁盘实体，不足再 ALTER |
| 4 | 本轮 teach 偏轻，是否支援 analysis Dify 工作流配置 | 建议承担跨人契约对齐 + analysis 工作流支援 |

---

## 十、后续阶段（微服务中间件，逐步落入·不砍）

| 项 | 触发的中间件/能力 | 落入时机 |
|---|---|---|
| 班级学情页与 analysis 联调 | Nacos + Feign | Nacos 已可用，analysis 表就绪即联调 |
| agent-prepare Dify 备课工作流 | Dify（docs/dify_workflow/备课智能体.yml） | 起 Dify 后 |
| 分层教学干预推送 | 学情闭环 + 消息推送 | 中期 |
| 备课资源异步生成增强 | MQ | 学 MQ 后 |

---

## 十一、人日与提交提醒

- 人日：班级学情数据源收敛（删端点 / class/stats 去占位）0.5 + 班级学情页改接 0.5 + 作业/备课优化 1 + agent-prepare 优化 1 = **3 人日**。本轮偏轻，建议承担跨人契约对齐与 analysis 学情工作流联调支援。
- 重构基线未提交，先提交基线再开本轮。