---
project_name: legal-assistant
document: project-context
date: 2026-04-15
sections_completed:
  - project_overview
  - requirements_traceability
  - current_implementation_status
  - technology_stack
  - repository_layout
  - runbooks
  - configuration
  - backend_architecture
  - frontend_architecture
  - api_contract
  - critical_rules_for_agents
  - known_pitfalls
  - suggested_next_steps
  - document_index
---

# 法律智能助手（legal-assistant）— 项目上下文（供 AI / 新成员接续开发）

本文档依据 BMAD `generate-project-context` 工作流目标编写：**让后续开发者或 AI 代理在打开仓库后，能快速理解现状、约束与接续方向**。详细需求仍以 `docs` 下《需求规格说明书》《用户故事》《系统架构设计文档》为单一事实来源；**冲突时以需求文档为准**。

---

## 1. 项目概述

### 1.1 目标

面向「法律条文复杂、案例繁多」场景，提供 **自然语言法律问答**：**RAG 法规检索** + **事理图谱（案件—法条—判决）** + **大模型生成** 法条解释与初步案情分析；引用可追溯；嵌入与大模型须 **全程零付费**（本机 Ollama、免费权重等，见 PRD §1.3）；前端 **米橙色** 主题（Vue 3）。

### 1.2 仓库结构（根目录）

| 路径 | 说明 |
|------|------|
| `docs/` | 需求、架构、用户故事、**环境配置（VirtualBox + Neo4j）**、**本文档** |
| `src/main/java/com/legalassistant/` | Spring Boot 后端 |
| `src/main/resources/application.yml` | 主配置（Ollama、Neo4j、端口） |
| `frontend/` | Vue 3 + Vite 前端 |
| `pom.xml` | Maven，Java 17，Spring Boot 3.2.x |
| `README.md` | 最简启动说明 |

---

## 2. 需求与实现对应（摘要）

| 范围 | 用户故事 / 条款 | 当前实现程度 |
|------|-------------------|--------------|
| 自然语言提问 | US-101 | ✅ `POST /api/ask`，空内容 400 |
| 有据可查引用 | US-102 | ✅ JSON：`citations[]`；前端分区展示 |
| 初步案情分析 | US-103 | ✅ `preliminaryAnalysis` 字段 |
| 米橙色主题 | US-104 | ✅ CSS 变量 `--color-rice-orange` 等 |
| 零付费 LLM/嵌入 | US-303 | ✅ Ollama：`qwen2.5:7b` + `nomic-embed-text` |
| RAG 检索 | US-301～302 | ✅ 内存 `InMemoryEmbeddingStore` + 启动灌入 **4 条示例法条**；**非**持久化向量库 |
| LangChain4J | US-302 | ✅ Ollama ChatLanguageModel + 自建提示词管线（非完整 AiService 抽象） |
| Neo4j 事理图谱 | US-202、US-401 | ✅ 示例图 MERGE + `GraphQueryService` 按法条 id 查子图摘要拼入提示词；**可选**开关 |
| 端到端编排 | US-403 | ✅ `LegalAnswerService`：RAG → 图谱摘要 → LLM JSON |

**未实现 / 仅占位**：真实法规与案例 **ETL**、**持久化向量库**（Milvus/Qdrant 等）、**Neo4j 与向量侧生产级数据管线**、鉴权/限流、自动化测试矩阵。

---

## 3. 当前开发状况（截至文档日期）

### 3.1 已交付行为

- **后端**：Spring Boot 3.2.10，Java 17；`GET /api/health`；`POST /api/ask` 返回 `answer` / `citations` / `preliminaryAnalysis`。
- **大模型**：LangChain4j **0.36.2**，**ChatLanguageModel**（Ollama `qwen2.5:7b`），提示词要求模型输出 **JSON**；解析失败则整段回退为 `answer`。
- **RAG**：Ollama **EmbeddingModel**（`nomic-embed-text`），**KnowledgeBootstrap** 在应用就绪时向内存向量库写入 4 条带 `Metadata(id, title)` 的片段。
- **Neo4j**（`legal.neo4j.enabled=true` 时）：**Driver** 连接虚拟机 **Bolt**；**GraphBootstrap** 后台线程执行示例 **MERGE**；**LegalAnswerService** 用检索到的法条 id 做子图摘要。
- **前端**：Vite 6 + Vue 3.5；开发代理 `/api` → `http://localhost:8080`；米橙色顶栏与分区展示。
- **异常**：`ApiExceptionHandler` 处理校验错误与 `ResponseStatusException`（含 503 大模型不可用）。

### 3.2 环境与运维约定（团队）

- **Ollama** 运行在 **Windows 宿主机**（`localhost:11434`）。
- **Neo4j** 部署在 **VirtualBox 内 Linux 虚拟机**（示例：`bolt://192.168.56.102:7687`）；**勿**与 Neo4j Aura 下载的 txt 混用凭据。
- 虚拟机内操作偏好：**`cat << 'EOF'`** 写配置（见 `docs/环境配置-VirtualBox与Neo4j.md`）。

---

## 4. 技术栈与版本（精确）

| 类别 | 选型 | 版本 / 说明 |
|------|------|-------------|
| 语言 | Java | **17**（`pom.xml` `java.version`） |
| 后端框架 | Spring Boot | **3.2.10** |
| HTTP | spring-boot-starter-web | 随父 POM |
| 校验 | spring-boot-starter-validation | Jakarta Validation |
| LLM/RAG | LangChain4j | **0.36.2**（BOM），`langchain4j-ollama-spring-boot-starter`，`langchain4j` |
| 对话模型 API | ChatLanguageModel | Ollama：`qwen2.5:7b` |
| 嵌入 | EmbeddingModel | Ollama：`nomic-embed-text` |
| 向量存储 | InMemoryEmbeddingStore | 进程内，**重启丢失** |
| 图数据库 | Neo4j Java Driver | Spring Boot 管理的 `neo4j-java-driver` 版本 |
| 前端 | Vue + Vite | Vue **^3.5.13**，Vite **^6.0.3**，@vitejs/plugin-vue **^5.2.1** |

---

## 5. 包与类职责（后端）

| 包 / 类 | 职责 |
|---------|------|
| `com.legalassistant.LegalAssistantApplication` | 启动类 |
| `com.legalassistant.web.*` | `HealthController`，`AskController`，DTO，`ApiExceptionHandler` |
| `com.legalassistant.llm.LegalAnswerService` | 编排：RAG 检索 → 图谱摘要（可选）→ 拼 prompt → LLM → JSON 解析与引用合并 |
| `com.legalassistant.llm.dto.LlmStructuredPayload` | 与模型 JSON 对齐的解析 DTO |
| `com.legalassistant.rag.*` | `RagConfiguration`（内存 EmbeddingStore Bean），`KnowledgeBootstrap`（示例入库） |
| `com.legalassistant.graph.*` | `Neo4jProperties`，`Neo4jDriverConfiguration`（Driver + 超时），`GraphBootstrap`，`GraphQueryService`，`StartupNeo4jHint` |

---

## 6. 配置说明（`application.yml`）

| 键 | 含义 |
|----|------|
| `server.port` | 默认 **8080** |
| `langchain4j.ollama.chat-model` | `base-url`（本机 `http://localhost:11434`）、`model-name`（`qwen2.5:7b`）、`timeout` |
| `langchain4j.ollama.embedding-model` | 同上，`nomic-embed-text` |
| `legal.neo4j.enabled` | **false** 时不创建 Neo4j `Driver`，图谱全关 |
| `legal.neo4j.uri` | 示例：`bolt://<虚拟机IP>:7687`；**非** Aura 的 `neo4j+s://` |
| `legal.neo4j.username` / `password` | 通常为 `neo4j` + **浏览器中修改后的密码** |

**注意**：仓库中 **密码占位勿提交真实密码**；本地覆盖可用环境变量或私有 `application-local.yml`（若后续引入）。

---

## 7. 运行方式（开发）

### 7.1 Windows（宿主机）

1. 安装并运行 **Ollama**，已拉取 **`qwen2.5:7b`**、**`nomic-embed-text`**。  
2. 后端：`mvn spring-boot:run`（项目根目录）。  
3. 前端：`cd frontend && npm install && npm run dev`（默认 **5173**，代理 `/api` 到 8080）。  
4. 健康检查：`http://localhost:8080/api/health`。

### 7.2 Neo4j（虚拟机，可选）

- 虚拟机内 **Neo4j 5.x Community（tar）** 监听 **7687/7474**；防火墙放行。  
- `legal.neo4j.enabled=true` 且 **Bolt 从 Windows 可达** 后，后端日志应出现 **GraphBootstrap** 的 MERGE 成功或 WARN。

详见 **`docs/环境配置-VirtualBox与Neo4j.md`**、根目录 **`README.md`**。

---

## 8. API 约定

### 8.1 `GET /api/health`

返回 JSON：`status`，`service`。

### 8.2 `POST /api/ask`

- **Body**：`{ "question": "..." }`，`question` 非空（Bean Validation）。  
- **200**：`AskResponse`：`answer: string`，`citations: [{ id, title, snippet }]`，`preliminaryAnalysis: string`。  
- **400**：`{ "error": "问题内容不能为空" }` 等。  
- **503**：大模型或 Neo4j 连接失败时可能返回（`ResponseStatusException` + `error` 字段）。

---

## 9. 前端要点

- **开发代理**：`frontend/vite.config.js` 将 **`/api`** 代理到 **`http://localhost:8080`**，避免浏览器 CORS。  
- **主题**：`frontend/src/styles/theme.css` 中 **`--color-rice-orange`** 等；主按钮与顶栏使用米橙色系。  
- **页面**：`App.vue` — 健康状态、法律咨询输入、回答 / 引用 / 初步案情分析分区。

---

## 10. 给 AI / 开发者的关键实现规则（易错点）

### 10.1 Spring 条件注解

- **禁止**对依赖 Neo4j `Driver` 的组件使用 **`@ConditionalOnBean(Driver.class)`** 与 `Driver` 同时注册时的竞态：**可能早于 `Driver` 注册被跳过**，导致 **无任何 Neo4j 日志**。  
- **应使用** **`@ConditionalOnProperty(prefix = "legal.neo4j", name = "enabled", havingValue = "true")`**（与 `Neo4jDriverConfiguration` 一致）。  
- 涉及类：**`GraphBootstrap`**、**`GraphQueryService`**（已按此修正）。

### 10.2 Neo4j 启动写入

- **GraphBootstrap** 使用 **独立线程**（`Thread`，名 **`neo4j-graph-bootstrap`**）执行 MERGE，避免阻塞主线程；**勿**依赖未经验证的 `@Async` + `@EventListener` 组合。

### 10.3 LangChain4j 版本

- 当前为 **0.36.2**，对话接口为 **`ChatLanguageModel.generate(String)`**，**不是** 1.x 的 `ChatModel.chat` 新 API。升级大版本前需全量编译与联调。

### 10.4 零付费约束

- **禁止**在代码中写死未约定的**付费云厂商** API 端点；Ollama 地址与模型名以 **配置** 为准。

### 10.5 需求与 UI

- 引用区与「初步案情分析」需与 **用户故事 US-102、US-103** 字段语义对齐；占位文案须明确标注，避免被误认为真实 RAG/图谱生产数据。

### 10.6 代码风格

- 变更范围尽量小；与现有包结构、DTO record、异常处理模式保持一致；**勿**在未要求时新增大段文档文件。

### 10.7 最小实现原则（强制，AI / 开发者）

- **单一事实来源**：实现与验收以 `docs/` 下《需求规格说明书》《用户故事文档》《系统架构设计文档》及 **本文档与 PRD 一致的表述**为准；**冲突时以 PRD / 用户故事为准**。  
- **最小范围**：只交付当前需求或已记录的「建议后续步骤」中**明确采纳**的条目；**禁止**为「更完善」「更工程化」而主动加入需求文档**未提及**的能力（例如额外平台集成、监控体系、文档膨胀、与业务无关的运维自动化等）。  
- **仓库中已有但 PRD 未写的内容**（如 `.github` 下 CI、Dependabot 等）：**保留即可，不作为产品功能范围**；接续开发时**不必**再扩展、讲解或依赖这些来完成需求验收。  
- **接到任务时**：若用户强调「最小实现」，则**默认**仅改与需求直接相关的最少文件与最少代码路径。

---

## 11. 已知坑（排障）

| 现象 | 可能原因 |
|------|----------|
| Windows 无法连虚拟机 7687 | 虚拟机 **firewalld/iptables** 未放行；已解决后 `Test-NetConnection` 应为 True |
| Neo4j Browser 认证失败 | 默认 `neo4j`/`neo4j` 需 **首次改密**；与 Aura txt **不是**同一套账号 |
| 后端无 GraphBootstrap 日志 | 曾由 `@ConditionalOnBean(Driver)` 导致；现改为 `@ConditionalOnProperty` |
| `java -version` 仍为 8 | `PATH` 中 **`/home/lmt/jdk1.8`** 优先；需固定 **JAVA_HOME** 为 OpenJDK 17 路径（见环境文档） |
| RAG 无结果 | Ollama 未拉 **`nomic-embed-text`** 或嵌入失败（日志 WARN） |

---

## 12. 建议的后续开发顺序（与需求对齐）

1. **持久化向量库** + 法规/案例 **ETL**（US-201、US-203），替换内存 `InMemoryEmbeddingStore`。  
2. **LangChain4J** 侧更规范的 **Retriever / AiService** 抽象（US-302），便于换模型与 Top-K。  
3. **Neo4j** 图模型与生产数据 **MERGE 策略**、与向量库 **id 对齐**（US-202）。  
4. **测试**：至少对 `POST /api/ask`、健康检查、配置关闭 Neo4j 路径做集成测试。  
5. **非功能**：配置外置、密钥管理、可选 `application-local.yml` 模板。

---

## 13. `docs` 文档索引

| 文件 | 内容 |
|------|------|
| `原需求文档.md` | 实习项目简介与关键技术 |
| `需求规格说明书.md` | PRD，含零付费与米橙色约束 |
| `用户故事文档.md` | US-101～US-403 验收标准 |
| `系统架构设计文档.md` | 逻辑/技术架构 |
| `环境配置-VirtualBox与Neo4j.md` | VirtualBox、Neo4j、PATH/Java、`cat`/`EOF` 偏好 |
| **`project-context.md`** | **本文档**：接续开发与 AI 上下文 |

---

## 14. 变更记录

| 日期 | 说明 |
|------|------|
| 2026-04-15 | 初版：汇总实现状况、技术栈、关键规则与坑 |
| 2026-04-15 | 增补 §10.7最小实现原则（与 PRD 对齐、禁止无文档扩 scope） |

---

*生成说明：对齐 BMAD `generate-project-context` 工作流意图；输出路径为 `docs/project-context.md`，便于与需求文档同目录维护。*
