---
project_name: legal-assistant
document: project-context
date: 2026-04-19
sections_completed:
  - project_overview
  - agent_quick_reference
  - quick_start
  - repository_layout
  - requirements_traceability
  - current_implementation_status
  - technology_stack
  - runbooks
  - configuration
  - backend_architecture
  - frontend_architecture
  - api_contract
  - data_and_persistence
  - critical_rules_for_agents
  - known_pitfalls
  - suggested_next_steps
  - document_index
  - changelog
---

# 法律智能助手（legal-assistant）— 项目上下文与接续开发手册

本文档是 **接续开发的首选入口**：后续开发者或 AI 助手拿到仓库后，**应优先阅读本文档**，再结合 `docs/` 下 PRD、用户故事与架构文档做实现。  
**需求与验收的单一事实来源**仍是 `docs/需求规格说明书.md`、`docs/用户故事文档.md`；**若与本文档冲突，以 PRD/用户故事为准**。

> **与 BMAD `generate-project-context` 工作流对齐**：下文 **§0** 汇总「代理易忽略但必须遵守」的实现规则；全文保留面向人类的目录、API、排障与 **§3 当前开发状况**（截至本文档日期的真实代码状态）。

---

## 0. 面向 AI 代理与协作的要点（易忽略规则速查）

以下内容对应 BMAD 工作流中 *project context* 的定位：**把 LLM 容易写错、与仓库约定不一致的点写死**，减少返工。

| 类别 | 必须遵守 |
|------|----------|
| **需求边界** | 功能范围以 `docs/` 为准；**最小实现**，不做 PRD 未写的「大重构 / 通用平台化」。`.github` CI/Dependabot 为既有配置，**不必为接需求而扩展**。 |
| **LangChain4j** | 版本以 `pom.xml` BOM 为准（**0.36.x**）。**禁止**与 1.x API 混用。 |
| **Neo4j 条件装配** | Bean 使用 **`@ConditionalOnProperty(prefix = "legal.neo4j", name = "enabled", havingValue = "true")`**。**不要**以 `@ConditionalOnBean(Driver.class)` 作为主要开关（与代码注释、历史踩坑一致）。 |
| **RAG 本地数据** | `data/legal-embeddings.json`、`.fragcount` 在 **`.gitignore`**，**不提交**。新克隆无 `data/` 时需灌库或拷贝，见 **§5.3**。 |
| **零付费推理** | 嵌入与聊天须为 **Ollama 等可配置零付费路径**；勿将未约定的付费云作为唯一依赖。 |
| **前端入口** | 业务 UI 集中在 **`frontend/src/App.vue`**（单页）；开发时 **`/api` 走 Vite 代理** 到后端，见 **`frontend/vite.config.js`**。 |
| **交付前自检** | 后端：在根目录（示例 **`D:\legal-assistant`**）执行 **`mvn test`**；涉及前端变更：**`cd D:\legal-assistant\frontend && npm run build`**（与 GitHub Actions 一致）。 |
| **主按钮可访问名** | 「提交问题」按钮**不要**写死冗长 `aria-label`，以免覆盖加载态可见文案「提交中…」。 |

---

## 文档导读（读法建议）

| 你是谁 | 建议阅读顺序 |
|---|---|
| **新接手后端** | §1 概述 → §3 当前状况 → §5 配置与 §5.3 RAG 策略 → §4 后端模块 → §6 API → §10 排障 |
| **新接手前端** | §1 → §3 → §7 前端 → §6 API 契约 → §5（CORS/代理在 `frontend/vite.config.js`） |
| **AI 代理 / 快速改代码** | **§0** → §9 强制规则 → §3.4 前端迭代清单 → §7 |
| **要部署到另一台机器** | §5.3（RAG 灌库 vs 磁盘加载）→ `README.md` → `docs/部署指南-零基础.md` → `docs/环境配置-VirtualBox与Neo4j.md`（若用 Neo4j） |
| **只跑通项目** | 仓库根目录 **`启动方式.txt`** 或下文 **§1.3 十分钟跑通** |

---

## 1. 项目概述

### 1.1 项目目标与边界

面向「法律条文复杂、案例繁多」场景，提供 **自然语言法律问答**（演示级数据）：

| 能力 | 说明 |
|---|---|
| **RAG 法规检索** | 基于 LangChain4j + 本机嵌入，对可配置 JSON 法规片段做向量检索 |
| **事理图谱（可选）** | Neo4j 存储「案件—法条—判决」示例关系；由 **`legal.neo4j.enabled`** 控制，开启后参与子图摘要（部署见 **`docs/部署指南-零基础.md`**） |
| **生成** | Ollama 聊天模型输出结构化 JSON：`answer`、`citations`、`preliminaryAnalysis`；并返回 `graphSummary` |
| **前端** | Vue 3，**米橙色**主题；开发时通过 Vite 代理访问 `/api` |
| **成本约束（PRD）** | 嵌入与推理须 **零付费方案**（本仓库约定为 **本机 Ollama**） |

**非目标（当前未承诺）**：生产级法规/案例 ETL、独立向量数据库集群、鉴权与审计、付费云 LLM 等。

### 1.2 技术栈与版本（以仓库为准）

| 类别 | 选型 | 版本/说明 |
|---|---|---|
| Java | OpenJDK | **17**（`pom.xml`） |
| 后端 | Spring Boot | **3.2.10** |
| LLM/RAG | LangChain4j | **0.36.2**（BOM），勿与 1.x API 混用 |
| 聊天模型 | Ollama | `qwen2.5:7b`（`application.yml` 可改） |
| 嵌入模型 | Ollama | `nomic-embed-text` |
| 向量存储 | `InMemoryEmbeddingStore` | 进程内；可选 **`embedding-store-file`** 落盘序列化，**非**独立 Milvus 等服务 |
| 图数据库 | Neo4j Java Driver | `legal.neo4j.enabled=true` 时启用 |
| 前端 | Vue **3.5.x** + Vite **6.x** | 见 `frontend/package.json` |
| 测试 | JUnit 5 + Spring Test | `mvn test` |

### 1.3 十分钟跑通（本地）

**前置**：JDK 17、Maven、Node.js；本机安装 [Ollama](https://ollama.com) 并执行：`ollama pull qwen2.5:7b` 与 `ollama pull nomic-embed-text`。

1. **后端**（仓库根目录；文档约定示例路径 **`D:\legal-assistant`**）  
   `cd D:\legal-assistant` → `mvn spring-boot:run`  
   默认 `http://localhost:8080`。

2. **前端**（另开终端）  
   `cd D:\legal-assistant\frontend && npm install && npm run dev`  
   浏览器打开终端提示地址（一般为 `http://localhost:5173`）。`vite.config.js` 已将 `/api` 代理到 `localhost:8080`。

3. **RAG 索引（重要）**  
   仓库默认 **`legal.rag.bootstrap-enabled: false`**，依赖 **`data/legal-embeddings.json`** 与同目录 **`*.fragcount`**（由 `gitignore` 忽略，**不随 Git 提交**）。  
   - **若你本机尚无 `data/`**：将 `application.yml` 中 **`bootstrap-enabled` 临时改为 `true`**，启动一次完成灌库，再改回 `false`；或向团队拷贝 `data/` 两文件。  
   - 详见 **§5.3**。

4. **健康检查**  
   `GET http://localhost:8080/api/health`、`GET http://localhost:8080/api/rag/status`，确认 `fragmentCount > 0` 且无 `bootstrapError`（在索引就绪时）。

5. **测试**  
   - 后端：在 **`D:\legal-assistant`**（示例路径）执行 `mvn test` 应 **BUILD SUCCESS**。  
   - 前端有改动时：`cd D:\legal-assistant\frontend && npm run build`（与 CI 一致）。

### 1.4 仓库目录（关键路径）

```
D:\legal-assistant\   （示例根路径；与 README、部署文档约定一致）
├── 启动方式.txt                   # 纯文本启动步骤（无 Markdown）
├── docs/                          # 需求、架构、环境、本文档
├── frontend/                      # Vue 3 + Vite（主界面见 src/App.vue）
│   ├── index.html                 # meta/OG/JSON-LD 等（无界面变化）
│   └── src/
│       ├── App.vue                # 单页主界面（咨询 + 状态 + 无障碍与交互）
│       ├── main.js
│       └── styles/theme.css       # 全局主题色、:focus-visible、color-scheme
├── src/main/java/com/legalassistant/
│   ├── LegalAssistantApplication.java
│   ├── config/                    # LegalApiProperties 等
│   ├── graph/                     # Neo4j：GraphQueryService、GraphBootstrap、Neo4j*Configuration
│   ├── llm/                       # LegalAnswerService、结构化 DTO
│   ├── rag/                       # RAG：RagConfiguration、KnowledgeBootstrap、RagRetrievalService、LawSnippetParser
│   └── web/                       # REST：Ask、Health、RagStatus；dto；ApiExceptionHandler
├── src/main/resources/
│   ├── application.yml            # 主配置（可本地用 application-local.yml 覆盖，见 .gitignore）
│   └── rag/sample-laws.json       # 示例法规片段（id/title/text）
├── src/test/java/                 # 单元测试与 WebMvcTest
├── data/                          # 本地向量索引（gitignore，不提交）
├── pom.xml
└── README.md
```

---

## 2. 需求映射与当前实现（用户故事 US）

| 用户故事 | 要求摘要 | 当前状态 | 备注 |
|---|---|---|---|
| US-101 | 自然语言提问、提交 | ✅ 已实现 | `POST /api/ask`，前后端校验；前端含快捷键、错误中文提示、加载语义 |
| US-102 | 有据可查引用展示 | ✅ 已实现 | `citations[]` + 前端分区；`graphSummary`；**响应含 `question` 回显与 `answeredAt`** |
| US-103 | 初步案情分析 | ✅ 已实现 | `preliminaryAnalysis`；图谱缺失有降级说明 |
| US-104 | 米橙色主题 | ✅ 已实现 | 顶栏、主按钮、强调色；`theme.css` 与设计令牌 |
| US-201 | 条文与案例结构化 | ✅ 最小实现 | JSON + `LawSnippetParser`；解析测试见 `LawSnippetParserTest` |
| US-202 | Neo4j 事理图谱 | ⚠️ 示例级 | 示例 MERGE + Cypher；可选启用 |
| US-203 | 向量侧入库与检索 | ⚠️ 示例级 | InMemory + 可选落盘；非独立向量库服务 |
| US-301 | 嵌入 + Top-K | ✅ 已实现 | `top-k`、`min-score` 可配置并校验 |
| US-302 | LangChain4j RAG 上下文 | ✅ 已实现 | `RagRetrievalService` |
| US-303 | 零付费嵌入与生成 | ✅ 已实现 | Ollama 配置在 `application.yml` |
| US-401 | 图谱子图参与推理 | ⚠️ 条件实现 | `legal.neo4j.enabled=true` |
| US-402 | 融合生成 | ✅ 已实现 | `LegalAnswerService` |
| US-403 | Spring Boot 编排 API | ✅ 已实现 | 同步 `POST /api/ask`；**响应字段含受理问题与时间戳** |

---

## 3. 当前开发状况（截至 2026-04-19）

### 3.1 已交付且可运行的能力

**后端 HTTP**

| 端点 | 作用 |
|---|---|
| `GET /api/health` | `status`、`neo4jEnabled`、`maxQuestionLength`、`ragTopK`、`ragMinScore` |
| `GET /api/rag/status` | 资源路径、`fragmentCount`、`bootstrapEnabled`、`embeddingStoreFile`、`bootstrapError` 等 |
| `POST /api/ask` | 请求体 `{ "question": "..." }`；响应见 **§6.3**（含 **`question`、`answeredAt`**） |

**RAG 管线**

- 法规来源：`legal.rag.knowledge-resource` + `additional-knowledge-resources`（多文件合并，`LawSnippetParser` 按 **id 去重**）。
- **默认运行模式**：`bootstrap-enabled: false` + `embedding-store-file: data/legal-embeddings.json` → **从磁盘加载**已序列化的 `InMemoryEmbeddingStore`，**启动不调用嵌入**（需本地已有 `data/` 文件，见 §5.3）。
- 若 `bootstrap-enabled: true`：启动时从 JSON **嵌入灌库**，成功后可 **序列化**到 `embedding-store-file` 并写 **`.fragcount`** 条数文件。

**生成与编排**

- `LegalAnswerService`：RAG →（可选）`GraphQueryService` → Ollama 生成 JSON；失败降级；引用合并与 **条款一致性后处理**；成功响应写入 **`Instant answeredAt`**（UTC，JSON ISO-8601）。

**前端（`frontend/src/App.vue` + `theme.css` + `index.html`）**

- 咨询：输入、**Ctrl+Enter / ⌘+Enter** 提交、**提交中**按钮态（`aria-busy`）。  
- 结果区：**本次提问**（优先展示 API 返回的 `question`）、**本机提交时间**、**服务端 `answeredAt`（浏览器本地时区格式化）**；回答 / 依据 / 图谱摘要 / 初步分析。  
- 滚动：成功滚至结果区；失败滚至错误行；尊重 **`prefers-reduced-motion`**（平滑 vs 即时）。  
- 状态卡片：**后端连接状态**、**重新检测**；加载与结果区 **`aria-live` / `aria-busy` / `role="status"`** 等。  
- 错误：常见英文网络错误（如 `Failed to fetch`）与 HTTP 占位文案 **中文化**（仍保留 HTTP 状态码便于排查）；**后端返回的 `data.error` 优先**。  
- 无障碍：跳过顶栏链接、`main`/`section`/`textarea`/`button` 等与读屏相关的 **ARIA**、结果区 **`id="answer-output"`** 与 **`aria-controls`**、后端结果 **`id="backend-status-result"`** 等（见 §7）。  
- **SEO / 机器可读（无界面改动）**：`index.html` 含 `description`、`theme-color`、`application-name`、`referrer`、Open Graph、Twitter Card、JSON-LD（`WebApplication`）；`theme.css` 含 **`color-scheme: light`** 与按钮 **`:focus-visible`**；站点标题 **`h1#site-title`**，主内容 **`main#main-content`**。

### 3.2 仍为示例、弱化或未做的部分

| 类别 | 说明 |
|---|---|
| 数据 | 真实法规/裁判文书 ETL、大规模生产数据 **未做** |
| 向量库 | **非**独立向量数据库服务；当前为内存实现 + 可选本地 JSON 快照 |
| 图谱 | 生产级图模型、主键合并策略 **未做**；Neo4j 为演示种子 |
| 非功能 | 鉴权、限流、审计、多租户 **未做** |
| 分享图 | **未配置** `og:url` / `og:image`（无固定生产域名与素材时不宜硬编码） |

### 3.3 端到端数据流（简图）

```
用户问题
  → EmbeddingModel（仅灌库或检索时需要嵌入；bootstrap=false 且已加载磁盘索引时启动不灌库）
  → EmbeddingStore.search（Top-K / min-score）
  →（可选）Neo4j GraphQueryService.summarizeSubgraph
  → ChatLanguageModel（JSON：answer / citations / preliminaryAnalysis）
  → 后处理与返回（含 graphSummary、question、answeredAt）
```

### 3.4 近期前端迭代清单（供排障与继续开发对照）

| 主题 | 说明 |
|---|---|
| 交互 | 快捷键提交；结果/错误自动滚动；`prefers-reduced-motion` |
| 可追溯 UI | 本次提问 + 本机时间 + 服务端应答时间 |
| 错误文案 | `humanizeNetworkError` + 中文 HTTP fallback；保留服务端 `error` 字段 |
| 无障碍 | 见 §7.2；**勿**给主提交按钮加固定 `aria-label` 覆盖「提交中…」 |
| 静态页 | `index.html` meta / OG / JSON-LD；**上线有域名后再补 og:url、og:image** |

---

## 4. 核心后端模块与类

| 职责 | 关键类 | 说明 |
|---|---|---|
| API | `AskController`、`HealthController`、`RagStatusController` | REST 入口 |
| DTO | `AskRequest`、`AskResponse`（含 **`question`、`answeredAt`**）、`CitationItem` | 与 JSON 契约一致 |
| 异常 | `ApiExceptionHandler` | 统一错误体 |
| 编排 | `LegalAnswerService` | RAG + 图谱 + LLM + 引用清洗；返回时写入 **`answeredAt`** |
| RAG 检索 | `RagRetrievalService` | 向量检索与上下文拼装 |
| RAG 灌库/持久化 | `KnowledgeBootstrap`、`RagConfiguration`、`LawSnippetParser` | 启动事件灌库、Bean 创建 `InMemoryEmbeddingStore`、JSON 行解析 |
| 图谱 | `GraphQueryService`、`GraphBootstrap`、`Neo4jDriverConfiguration` | 条件装配；勿用 `@ConditionalOnBean(Driver)` |
| 配置 | `LegalApiProperties`、`LegalRagProperties`、`Neo4jProperties` | 与 `application.yml` 绑定 |

---

## 5. 配置说明（`application.yml`）

### 5.1 关键配置键

| 键 | 作用 |
|---|---|
| `legal.api.max-question-length` | 问题最大长度（100~50000） |
| `legal.rag.knowledge-resource` | 主法规 JSON（classpath: 或 file:） |
| `legal.rag.additional-knowledge-resources` | 附加 JSON 列表 |
| `legal.rag.top-k` | 检索条数 1~100 |
| `legal.rag.min-score` | 相似度阈值 0~1 |
| `legal.rag.bootstrap-enabled` | `true`：启动嵌入灌库；`false`：若存在落盘索引则仅加载 |
| `legal.rag.embedding-store-file` | 向量索引落盘路径（如 `data/legal-embeddings.json`） |
| `langchain4j.ollama.*` | Ollama 基址与模型名（零付费约束） |
| `legal.neo4j.*` | 图谱开关与 Bolt 连接 |

**本地覆盖**：可将敏感项放在 **`application-local.yml`**（已在 `.gitignore`，勿提交）。

### 5.2 默认行为摘要

- `additional-knowledge-resources: []` 时仅主资源。
- 附加资源路径错误时，`bootstrapError` 有摘要。
- `neo4j.enabled=false` 时图谱分支为空；前端会提示未开启 Neo4j。
- 配置 `embedding-store-file` 且灌库成功时，写入 **索引 JSON** + **`.fragcount`**。

### 5.3 开发环境 vs 部署到另一台电脑（RAG）

仓库 **默认**为开发便利：**`bootstrap-enabled: false`** + **`embedding-store-file`**，从磁盘加载，**不重复嵌入**。

| 场景 | 建议 |
|---|---|
| 本机日常开发（法规 JSON 少改） | 保持 `false`，本地维护 `data/legal-embeddings.json` 与 `.fragcount`（不提交 Git）。 |
| 修改了 `rag/*.json` 或需重算向量 | 临时 `bootstrap-enabled: true` 启动一次（需 Ollama），再改回 `false`。 |
| 新克隆、无 `data/` | 首次 **`bootstrap-enabled: true`** 灌库；或拷贝可信 `data/`（嵌入模型须一致）。 |
| 另一台电脑 | 可 **`bootstrap-enabled: true`** 重装 Ollama 与模型后从 JSON **重新灌库**；或拷贝 `data/` 两文件 + `false`（模型须一致）。 |
| 交付文档 | 写清采用「每次灌库」还是「拷贝索引」之一，避免 RAG 为空。 |

---

## 6. API 契约摘要

### 6.1 `GET /api/health`

```json
{
  "status": "UP",
  "service": "legal-assistant",
  "neo4jEnabled": false,
  "maxQuestionLength": 4000,
  "ragTopK": 4,
  "ragMinScore": 0.32
}
```

### 6.2 `GET /api/rag/status`

```json
{
  "knowledgeResource": "classpath:rag/sample-laws.json",
  "fragmentCount": 5,
  "bootstrapEnabled": false,
  "resourceCount": 1,
  "additionalKnowledgeResources": [],
  "embeddingStoreFile": "data/legal-embeddings.json",
  "bootstrapError": ""
}
```

### 6.3 `POST /api/ask`

**请求**：`{ "question": "..." }`（服务端对 `question` **trim**；超长由 `legal.api.max-question-length` 校验）

**响应**（`AskResponse`，JSON 字段名与 Java record 一致；**`answeredAt` 为 ISO-8601 UTC**）：

```json
{
  "question": "（与后端受理文本一致，trim 后）",
  "answer": "……",
  "citations": [
    { "id": "law-xxx", "title": "《……》", "snippet": "……" }
  ],
  "preliminaryAnalysis": "……",
  "graphSummary": "……",
  "answeredAt": "2026-04-19T04:35:12.345Z"
}
```

- **`question`**：与请求体一致，便于前端与日志对齐（见 `AskResponse` 注释）。  
- **`answeredAt`**：后端完成编排、即将返回前的 **`Instant.now()`**（UTC）。  
- 错误时由 **`ApiExceptionHandler`** 返回统一错误体（前端优先展示 `error` 字段）。

---

## 7. 前端架构（`frontend/`）

### 7.1 构建与代理

- **开发**：`npm run dev`；**`vite.config.js`** 将 **`/api`** 代理到 **`http://localhost:8080`**（或等价配置）。  
- **生产构建**：`npm run build`，产出 `frontend/dist`；若由 Spring Boot 静态资源托管，需单独集成（当前默认前后端分离开发）。

### 7.2 主界面与文件职责

| 文件 | 职责 |
|---|---|
| **`src/App.vue`** | 法律咨询表单、结果展示、后端状态、**网络请求**、**无障碍属性**、**错误中文化**、滚动与快捷键逻辑 |
| **`src/styles/theme.css`** | `:root` 米橙色变量、**`color-scheme: light`**、`body`、按钮 **`:focus-visible`**；输入框聚焦样式在 **`App.vue` scoped** 中与 **`:focus-visible`** 拆分 |
| **`index.html`** | `lang="zh-CN"`、viewport、**meta/OG/Twitter/JSON-LD** 等 |

### 7.3 与后端的契约要点

- 问题长度上限：来自 **`GET /api/health`** 的 **`maxQuestionLength`**（未加载前前端有默认上限）。  
- 展示 **「本次提问」**：优先 **`data.question`**，缺失时回退为当次提交的 trim 文本。  
- **时间**：本机 **`Date`** 记录提交时刻；**`answeredAt`** 用 **`new Date(iso)`** 格式化为 **`zh-CN`** 显示。

### 7.4 无障碍与语义（实现要点摘要）

- **地标**：`header[role=banner]`、`main#main-content[aria-label]`、咨询/状态 **`section[aria-labelledby]`**、结果 **`#answer-output[role=region]`**。  
- **跳过链接**：首条 Tab 可达 **「跳过顶栏，前往主内容」**（`#main-content`）。  
- **表单**：`textarea` 的 **`aria-describedby`** 关联字数与快捷键说明；**`autocomplete="off"`**、**`spellcheck="false"`**（减少中文法律用语误标）。  
- **动态区**：咨询错误 **`role=alert`**；后端不可达、RAG 告警 **`role=alert`**；加载 **「正在检测…」** **`role=status`**；结果区 **`aria-live=polite`**。  
- **控件关系**：提交按钮 **`aria-controls=answer-output`**（有结果时）；重新检测 **`aria-controls=backend-status-result`**（状态区展示时）；两按钮均支持 **`aria-busy`**。  
- **引用列表**：**`ul[aria-label]`** 说明列表语义。  
- **小节标题**：结果区内 **`h3#heading-echo`** 等 id，便于锚点与扩展。

---

## 8. 测试与协作约定

### 8.1 测试类一览

| 测试类 | 覆盖点 |
|---|---|
| `AskControllerTest` | 成功、空问题、超长；**`$.question`、`$.answeredAt`** |
| `HealthControllerTest` / `HealthControllerNeo4jEnabledTest` | 健康检查、Neo4j 开关 |
| `RagStatusControllerTest` | RAG 状态 JSON |
| `LawSnippetParserTest` | JSON 行解析与去重 |
| `LegalRagPropertiesValidationTest` | top-k / min-score 等校验 |
| `LegalAnswerServiceTest` | 引用合并与条款后处理；**`question` / `answeredAt`** |
| `RagRetrievalServiceTest` | 检索成功与嵌入失败降级 |
| `GraphQueryServiceTest` | Neo4j 查询异常降级 |

执行：`mvn test`。

### 8.2 接续开发约定

- **每一批代码变更交付前**：在示例根目录 **`D:\legal-assistant`** 执行后端 **`mvn test` 且 BUILD SUCCESS**。  
- **涉及前端变更**：**`cd D:\legal-assistant\frontend && npm run build`**（与 `.github/workflows/ci.yml` 一致）。  
- Ollama/Neo4j **真机联调**以手工或接口验证为主；自动化不依赖付费云。

---

## 9. 强制规则（必须遵守）

1. Neo4j Bean 使用 **`@ConditionalOnProperty(prefix = "legal.neo4j", name = "enabled", havingValue = "true")`**，**不要**用 `@ConditionalOnBean(Driver.class)` 作为主要条件（与 `project-context` / 代码注释一致）。
2. LangChain4j 保持 **0.36.x** 用法，不混用 1.x API。
3. **零付费**：不将未约定的付费云推理作为唯一依赖。
4. 功能范围以 **`docs/` 需求**为准；最小实现，避免无关大重构。
5. **API 契约变更**（如 `AskResponse` 字段）须同步 **§6**、**前端 `App.vue`** 与 **`AskControllerTest` / `LegalAnswerServiceTest`**。

---

## 10. 已知问题与排障

| 现象 | 处理 |
|---|---|
| `fragmentCount: 0` 或 RAG 无命中 | 若 `bootstrap-enabled: false`，检查 **`data/legal-embeddings.json`** 与 **`.fragcount`** 是否存在；否则改为 `true` 灌库一次 |
| `bootstrapError` 非空 | 检查 JSON 路径、格式；嵌入失败时查 Ollama 是否运行、`nomic-embed-text` 是否已拉取 |
| 端口占用 | 修改 `server.port` 或结束占用进程 |
| Neo4j 连不上 | Bolt 地址、防火墙、虚拟机网卡；`docs/环境配置-VirtualBox与Neo4j.md` |
| 条款与引用不一致 | 先看 `citations` 质量；`LegalAnswerService` 含后处理 |
| 前端只见 **Failed to fetch** | 确认后端已启动且 Vite 代理指向 **8080**；现前端会尽量显示 **中文网络提示** |
| **`aria-controls` 找不到目标 id** | **`answer-output` / `backend-status-result`** 仅在对应 **`v-if`** 为真时存在于 DOM |

---

## 11. 后续可演进方向（非必须）

1. Neo4j 真机或 Testcontainers 集成测试（在现有 Mock 之外）。  
2. 独立持久向量库（Milvus/PGVector 等）——需单独立项与运维约定。  
3. 真实 ETL 与图谱对齐策略。  
4. 有固定 **生产域名 / 分享图** 后，补全 **`og:url`、`og:image`、`canonical`**。  
5. 前端路由拆分（多页）时，复用现有 **`theme.css` 令牌**与 **API 层**，避免重复造配置读取逻辑。

---

## 12. 文档索引

| 文件 | 用途 |
|---|---|
| `docs/需求规格说明书.md` | PRD |
| `docs/用户故事文档.md` | US-101 ~ US-403 |
| `docs/系统架构设计文档.md` | 架构基线 |
| `docs/原需求文档.md` | 实习项目原始一句话需求 |
| `docs/环境配置-VirtualBox与Neo4j.md` | Windows + 虚拟机 Neo4j |
| `docs/部署指南-零基础.md` | Windows 零基础部署（命令与路径约定 **`D:\legal-assistant`**） |
| `启动方式.txt`（仓库根目录） | 仅启动步骤的纯文本说明 |
| `docs/project-context.md` | **本文档（接续开发）** |
| `README.md` | 快速启动与指向本文档 §5.3 |
| `_bmad/bmm/workflows/generate-project-context/`（若使用 BMAD） | 生成/维护 *project context* 的工作流与模板（BMAD 工具链可能与项目不在同一目录） |

---

## 13. 变更记录

| 日期 | 说明 |
|---|---|
| 2026-04-15 | 初版 |
| 2026-04-16 | 接口/配置/测试与规则对齐代码 |
| 2026-04-19 | health 增加 ragTopK/ragMinScore；RAG 落盘与 `embeddingStoreFile`；默认磁盘加载与 §5.3 |
| 2026-04-19 | 接续开发手册：导读、快速上手、目录结构、数据流、与部署相关 RAG 策略合并 |
| **2026-04-19** | **本版**：融合 BMAD *generate-project-context* 意图（**§0 代理速查**）；更新 **§3 现状**、**§6.3 `question`/`answeredAt`**、**§7 前端全量说明**、**§8.2 前端构建**、排障与变更记录；反映前端无障碍/SEO/错误文案等迭代 |
| 2026-04-19 | 文档约定项目根路径 **`D:\legal-assistant`**；新增 **`docs/部署指南-零基础.md`**、根目录 **`启动方式.txt`**；更新 **README**、§1.3/§1.4、§12 文档索引与 Neo4j 表述 |

---

*本文档随代码演进更新；实现以仓库与 `application.yml` 为准。*
