# 开发任务书 04 · knowledge + agent-qa（+ dialogue）

## 一、任务概述

| 项目 | 内容 |
|---|---|
| 任务名称 | 教材校验规则补全与契约清理 + 知识库上传链容错加固 + 知识点精准检索 + 答疑智能体优化 + 学生 RAG 链路（可选） |
| 负责人 | 唐罗晨阳 |
| 涉及模块 | knowledge（业务）、agent-qa（答疑智能体）、dialogue（答疑对话/RAG，归并）、knowledge-api / agent-qa-api / dialogue-api（契约） |
| 核心功能 | ① verify 白名单/超纲规则补全 + 重复 DTO 清理 ② 上传链索引校验/失败清理/重试容错加固 ③ 面向智能体的知识点精准检索 + **供 analysis 学情中台的批量知识点契约（4.5）** ④ 答疑章节定点/教材溯源/超纲兜底核实 ⑤ dialogue 学生 RAG 跨服务契约（可选） |
| 优先级 | P0（上传链容错）+ P1（verify/检索/qa）+ P2（dialogue RAG）。本轮只做代码级，编译级验证 |
| 前置依赖 | `KnowledgeChapterApi.verify` 已 Feign 且校验已按章节维度标准化（命中率+贴合+原文+建议）；`QAAgentClient.createDocumentByFile/ByText` 已配 `SpringFormEncoder`（编译级通）；agent-qa 已接 verify，**code/question/score/prepare 主代码未接**（由各自任务书接，本任务书提供契约） |
| 本次新增表 | 无（复用 knowledge_* 表；检索若需缓存放后续） |
| 内容来源 | 《微服务架构整体设计方案 (3)》§7.2.2/§7.3.1/§7.4；磁盘现状脚本统计（2026-11-15） |

> **口径（全组统一）**：以磁盘现状为准；已开发接口按「优化」，新链路给到接口路径 + DTO + 数据定义层，不展开 Controller/Service 完整实现。**凡需运行/学习微服务中间件（Nacos 联调、Dify 工作流、上传链运行时验证、Redis 缓存）本轮延缓，放后续阶段，不砍、逐步落入。** 本机无 Nacos/Dify/Milvus，上传与答疑只做编译级验证。
> 归并说明：dialogue（答疑对话/学生 RAG）与 qa 强耦合，未单独点名，归本任务书。

---

## 二、任务 1：教材校验规则补全与契约清理（P1，优化·各 agent 上游）

### 2.1 现状与关键点
- `POST /api/knowledge/verify/content`（TEACHER/ADMIN）已委托 `KnowledgeChapterApi.verify`，校验已按章节维度落地（取代早期全局关键词匹配）。
- 智能体侧走 `KnowledgeChapterApi.verify`（服务内 Feign），不经 HTTP 校验接口。
- **真实缺口**：① 白名单/超纲拦截规则需补全（方案 §7.4）② `KnowledgeVerifyRequest` 在 `dto/request` 与 `dto/response` 各有一份（**重复且后者放错包**），需清理 ③ 仅 agent-qa 接了 verify，code/question/score/prepare 未接（各自任务书接，本任务书保证契约稳定）。

### 2.2 接口清单（已有，优化）
| 接口 | 方法 | 权限 | 说明 |
|---|---|---|---|
| /api/knowledge/verify/content | POST | TEACHER/ADMIN | 教材内容校验（已有，补白名单规则） |
| /internal/knowledge/chapter/verify | POST | 内部 Feign | KnowledgeChapterApi.verify（智能体侧调用，已有） |

### 2.3 已有 DTO（沿用 + 清理）
```java
// KnowledgeVerifyRequest（保留 dto.request 包，删除 dto.response 下的重复份）：
package com.amlve.knowledgeapi.dto.request;
import lombok.Data;
@Data
public class KnowledgeVerifyRequest {
    private Long chapterId;   // 校验归属章节
    private String aiAnswer;  // 待校验 AI 生成内容（教案/出题/批改解析等）
}
```
```java
// KnowledgeVerifyResponse（已有，沿用）：
// isMatch(Boolean), hitRate(Double), standardAnswer(String), suggestRevision(String)
```

### 2.4 实现要点
| 要点 | 说明 |
|---|---|
| 白名单规则 | 方案 §7.4：仅允许教材知识点输出，拦截超纲；核实 hitRate 阈值与 isMatch 判定逻辑，补超纲关键词/章节范围约束 |
| 重复 DTO 清理 | 删除 `dto.response.KnowledgeVerifyRequest`，统一 import `dto.request`，通知调用方 |
| 契约稳定 | verify 入出参本轮不破坏性变更，保障 code/question/score/prepare 接入 |
| 兜底 | 知识库降级时禁止 AI 自由生成，仅展示教材静态资源（方案 §7.6，运行时放后续） |

---

## 三、任务 2：知识库上传链容错加固（P0，优化）

### 3.1 现状与关键点
- `QAAgentClient.createDocumentByFile`（multipart，`@RequestPart File`）/ `createDocumentByText` 已实现，`FeignConfig` 已配 `SpringFormEncoder`，编译级已通。
- 已有索引校验 + 失败清理：建档后轮询 Dify 索引状态，completed 且分段>0 才算成功；error/空壳/超时三态先删异常文档再抛业务异常。
- **本轮做代码级核实与加固；真实上传需起 Dify 验证，放后续阶段。**

### 3.2 接口清单（已有，优化）
| 接口 | 方法 | 权限 | 说明 |
|---|---|---|---|
| /internal/agent/qa/createDocumentByFile | POST(multipart) | 内部 Feign | 文件建档（已有，容错加固） |
| /internal/agent/qa/createDocumentByText | POST | 内部 Feign | 文本建档（已有） |
| /internal/agent/qa/updateDocumentMetadata | POST | 内部 Feign | 元数据更新（已有） |

### 3.3 实现要点
| 要点 | 说明 |
|---|---|
| 三态容错 | 核实 error/空壳(分段0)/超时三分支均先删异常文档再抛业务异常，避免「接口成功但知识库无内容」假成功 |
| 文件名 | Dify 以上传文件名为文档名，传入 File 必须保留原始文件名（已有注释口径，回归核实） |
| 重试/超时 | 核实轮询超时时长与重试次数，补可配置；网络抖动重试不重复建档 |
| 元数据 | chapter_id/chapter_name 元数据写入核实，供检索按章节过滤 |
| 旧类清理 | `QAAgentClientTODelete` 待删除（确认无引用后） |

---

## 四、任务 3：知识点精准检索（P1，新建/核实）

### 4.1 现状与关键点
- 现有 `/api/knowledge/point/list`（GET）、`/save`（POST）偏管理端；agent-qa 有 `DifyRetrieveRequest/Response`（走 Dify 检索）。
- 方案 §7.2.2 要求面向智能体的精准检索 `/api/knowledge/query`。**先核实是否已由 qa retrieve 覆盖**，避免重复建。

### 4.2 接口清单
| 接口 | 方法 | 权限 | 说明 |
|---|---|---|---|
| /api/knowledge/query | POST | TEACHER/ADMIN/内部 | **新增**：知识点精准检索（keyword + chapterId + knowledgeType） |

### 4.3 请求 / 响应 DTO
```java
package com.amlve.knowledgeapi.dto.request;

import lombok.Data;

@Data
public class KnowledgeQueryRequest {
    private String keyword;
    private Long chapterId;
    /** 知识点类型：concept / syntax / example / exercise 等，落地对齐现有枚举 */
    private String knowledgeType;
}
```
```java
package com.amlve.knowledgeapi.dto.response;

import lombok.Data;
import java.util.List;

@Data
public class KnowledgeQueryVO {
    private Long pointId;
    private String definition;     // 知识点定义
    private String source;         // 教材出处（章节+页码）
    private String easyError;      // 易错点
    private List<String> codeCase; // 配套代码案例
}
```

### 4.4 实现要点
| 要点 | 说明 |
|---|---|
| 去重核实 | 若 qa retrieve 已满足智能体检索，则本接口面向管理端/教师，标准化出参即可，不重复造检索逻辑 |
| 数据来源 | knowledge_point / knowledge_content 本模块表，可直查 |
| 章节过滤 | chapterId 限定检索范围，防超纲 |

### 4.5 供 analysis 学情中台的批量知识点契约（新增，P1）

> analysis 数据中台需要知识点维度镜像（名称/难度/权重）做报告组装与薄弱点命名；knowledge 提供只读批量接口，不承担检索职责。

| 接口 | 方法 | 权限 | 说明 |
|---|---|---|---|
| /internal/knowledge/point/listByChapter | POST | 内部 Feign | 按 chapterId 取该章全部知识点：pointId / chapterId / name / difficulty / pageRef / pageOrder / weight |
| /internal/knowledge/point/listByIds | POST | 内部 Feign | 按 pointId 批量取（≤500，超限 PARAM_ERROR），返回字段同上 |

口径：

- weight 取自 `knowledge_weight_config`（无配置回退 1.00）；
- 已删除知识点不返回；按 page_order 升序返回；
- 供 analysis 维度镜像（`analysis_point_dict`）与报告展示；**analysis 不直查 knowledge 表**。

---

---

## 五、任务 4：agent-qa 答疑智能体优化（P1，优化）

### 5.1 现状与关键点
- agent-qa 17 端点（对外 10 + 内部 7）；`/api/qa/answer/stream`（GET SSE，question/chapterId/sessionId）已实现；出参已有 `QAResponse` / `QaWorkflowAnswerVO`。**本任务不重新定义出参 DTO**。
- agent-qa 已接 verify（QaAgentImpl）。

### 5.2 接口清单（已有，优化）
| 接口 | 方法 | 权限 | 说明 |
|---|---|---|---|
| /api/qa/answer/stream | GET(SSE) | STUDENT | 流式答疑（已有，稳定性优化） |
| /api/qa/session/** | GET/POST | STUDENT | 答疑会话/历史（已有 QaHistoryVO） |

### 5.3 方案要求字段核实（对照 QAResponse / QaWorkflowAnswerVO）
| 方案 §7.3.1 要求 | 核实点 |
|---|---|
| answerContent | 解答正文是否有 |
| knowledgePoint | 知识点标签是否有 |
| referenceText | 教材原文引用是否有 |
| isTextbookMatch | 是否完全匹配教材标识是否有 |
| 章节定点 | chapterId 限定作答范围，防超前知识点泄露 |
| 超纲兜底 | 超出教材统一回复兜底文案（方案 §7.2.1） |

### 5.4 实现要点
| 要点 | 说明 |
|---|---|
| 字段补全 | 上表缺失字段在 QAResponse/QaWorkflowAnswerVO 补全（只增不改），前端同步 |
| SSE 稳定性 | answerStream 超时/断连/异常兜底，SSE 不走 Feign（留在本地实现） |
| 防代写 | 方案 §7.4：答疑禁止输出完整可运行解题代码，仅思路与片段 |
| Dify 工作流 | 答疑工作流调整（docs/dify_workflow/答疑智能体.yml）放后续 |

---

## 六、任务 5：dialogue 学生 RAG 链路（P2，可选·新建契约）

### 6.1 现状与关键点
- dialogue `/api/chat/streamChat`（SSE）已实现；`RagService.addContent(List<StudentRagInsertDTO>)` 仅 dialogue 本地，跨服务未接。
- 本轮定契约 + 本地实现，运行时联调放后续。

### 6.2 接口清单
| 接口 | 方法 | 权限 | 说明 |
|---|---|---|---|
| /internal/dialogue/rag/addContent | POST | 内部 Feign | **新增**：学生个性化 RAG 内容写入（knowledge/exam → dialogue） |

### 6.3 Feign 契约 + 已有 DTO
```java
package com.amlve.dialogueapi.service;

import com.amlve.common.request.Result;
import com.amlve.common.web.feign.FeignConfig;
import com.amlve.dialogueapi.dto.api.StudentRagInsertDTO;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import java.util.List;

@FeignClient(name = "dialogue-service", path = "/internal/dialogue/rag", configuration = FeignConfig.class)
public interface RagApi {
    @PostMapping("/addContent")
    Result<Void> addContent(@RequestBody List<StudentRagInsertDTO> ragInsertDTOs);
}
```
```java
// StudentRagInsertDTO（已有，沿用）：
// userId(String), taskId(String), text(String), score(Float), studentId(String),
// commentJson(CommentJson), submitTime(Long), semester(String)
```

### 6.4 实现要点
| 要点 | 说明 |
|---|---|
| 调用方 | knowledge / exam 把学生作答/批改内容写入 dialogue 个性化 RAG |
| 异步 | 写入失败不影响主流程，参照行为上报守护线程池 |
| 本轮范围 | 定契约 + dialogue 本地实现，跨服务联调放后续 |

---

## 七、api 模块接口补充（供跨模块调用）

knowledge-api 现有 `KnowledgeChapterApi`（7 方法，已 Feign）、`KnowledgeService`（2 方法）。本轮新增/稳定契约：

| 接口 | 方法 | 调用方 |
|---|---|---|
| KnowledgeChapterApi.verify | POST /internal/knowledge/chapter/verify | agent-code（02）/question、score（05）/prepare（03）/qa |
| KnowledgeQueryApi.query（新增） | POST /api/knowledge/query | 教师端 / 智能体 |
| RagApi.addContent（新增，可选） | POST /internal/dialogue/rag/addContent | knowledge / exam |

> verify 入出参本轮不破坏性变更，保障各 agent 接入；重复 KnowledgeVerifyRequest 清理后通知调用方改 import。

---

## 八、涉及数据表

### 8.1 已有表（本次读写）
| 表名 | 操作 | 说明 |
|---|---|---|
| knowledge_chapter / knowledge_point / knowledge_content | 读写 | 章节/知识点/内容，检索数据源 |
| knowledge_dataset / knowledge_document | 读写 | 数据集与文档（上传链，表名以磁盘为准） |
| knowledge_weight_config | 只读 | 知识点权重（供 analysis/question 命题） |

### 8.2 本次新增表
无（检索缓存 Redis 放后续）。

---

## 九、权限控制

| 操作 | 权限 |
|---|---|
| /api/knowledge/verify/content、/api/knowledge/query | TEACHER/ADMIN |
| 知识库维护（章节/知识点/内容/数据集） | TEACHER/ADMIN |
| /internal/knowledge/**、/internal/agent/qa/**、/internal/dialogue/** | 内部服务 Feign |
| /api/qa/answer/stream、/api/chat/streamChat | STUDENT |

落地口径：写接口 `@PreAuthorize` 到方法级（九月静态测试已把只用 isAuthenticated() 列为 knowledge 缺陷，本轮回归）；internal 不对外。

---

## 十、验收标准

- [ ] 知识点批量接口（listByChapter / listByIds）按 4.5 口径返回，含 weight 且 ≤500 批量、超限拒绝

- [ ] verify 白名单/超纲规则补全，hitRate/isMatch 判定正确
- [ ] 重复 KnowledgeVerifyRequest 清理，调用方 import 统一，编译通过
- [ ] 上传链三态（error/空壳/超时）均先删异常文档再抛业务异常，无假成功
- [ ] 上传 File 保留原始文件名；重试不重复建档
- [ ] /api/knowledge/query 按 keyword+chapterId 检索返回定义/出处/易错点/案例（或核实已由 retrieve 覆盖）
- [ ] QAResponse/QaWorkflowAnswerVO 含 answerContent/knowledgePoint/referenceText/isTextbookMatch
- [ ] 答疑章节定点生效，超纲返回兜底文案，不输出完整可运行代码
- [ ] answerStream SSE 超时/断连兜底不报 500
- [ ] （可选）RagApi 契约编译通过，dialogue 本地实现就绪
- [ ] 全部新增接口补 @Valid 与统一 Result

---

## 十一、跨模块依赖与待确认事项

### 11.1 跨模块依赖
| 依赖 | 提供方 | 影响范围 | 未就绪时的处理 |
|---|---|---|---|
| Dify 知识库服务 | 运维（本机未起） | 上传链/检索/答疑运行时 | 本轮编译级，运行时放后续 |
| 各 agent 接 verify | 蔡剑飞/蒋佳科/潘魏诚 | 教材校验闭环 | 本任务书保证契约稳定，各自接入 |

### 11.2 待确认（写代码前群里对齐）
| 序号 | 待确认项 | 当前文档写法 |
|---|---|---|
| 1 | /api/knowledge/query 是否与 qa retrieve 重复 | 先核实，重复则面向管理端标准化出参 |
| 2 | knowledgeType 枚举取值 | 对齐现有知识点类型枚举 |
| 3 | 上传轮询超时/重试默认值 | 核实磁盘配置，补可配置 |
| 4 | dialogue RAG 本轮做不做（P2） | 可选，时间紧则只定契约 |
| 5 | QAResponse 缺失字段补全是否影响前端 | 只增不改，群里通知前端 |

---

## 十二、后续阶段（微服务中间件，逐步落入·不砍）

| 项 | 触发的中间件/能力 | 落入时机 |
|---|---|---|
| 上传链 Dify 运行时验证 | Dify + Milvus | 起 Dify 后 |
| qa / dialogue Dify 工作流 | Dify（答疑智能体.yml） | 起 Dify 后 |
| knowledge/qa/dialogue 跨服务联调 | Nacos + Feign | 起 Nacos 后 |
| 知识库高频知识点缓存 | Redis | 学缓存后 |
| 教材内容批量校验异步 | MQ | 学 MQ 后 |

---

## 十三、人日与提交提醒

- 人日：verify 补全 1 + 上传容错 0.5 + 精准检索 1 + **知识点批量契约 0.5** + qa 优化 1 = **4 人日**（含可选 dialogue RAG 1.5 则 5.5）。
- 重构基线未提交，先提交基线再开本轮；重复 DTO 清理单独 commit 并通知调用方。