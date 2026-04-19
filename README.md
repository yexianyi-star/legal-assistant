# 面向自然语言咨询的法律智能助手系统（最小可运行实现）

## 摘要

针对法律条文结构复杂、案例规模庞大背景下非专业人员难以有效检索与理解的问题，本仓库实现了一个**最小可运行**的法律智能助手原型系统。系统采用检索增强生成（Retrieval-Augmented Generation, RAG）对法规文本片段进行向量相似度检索，并可选用 Neo4j 事理图谱对「案件—法条—判决」类关系进行子图摘要；生成阶段通过 LangChain4J 调用本机零付费推理后端（默认 Ollama），输出包含回答正文、引用片段、初步案情分析及图谱摘要等结构化字段。前端基于 Vue 3 实现人机交互，界面主题色遵循需求规格中的米橙色约束。本文档从**可复现**角度给出运行环境、依赖版本与启动步骤；功能边界与验收依据以 `docs/` 目录下需求与用户故事文档为准。

**关键词**：法律智能问答；检索增强生成；事理图谱；LangChain4J；Spring Boot；Vue 3；零付费推理；Neo4j

---

## 1 引言与问题陈述

法律信息的有效获取与理解依赖专业术语与体系化检索，普通用户往往难以将自然语言问题准确映射为可检索的法条与判例要点。本系统在**课程或原型演示**尺度上，将「自然语言提问—法规片段检索—（可选）图谱关联—大语言模型生成」串联为可运行闭环，以验证技术路线的可行性；**不构成正式法律意见或替代执业律师服务**，输出仅供学习与研究参考。

---

## 2 研究目标与实现范围（与需求文档对齐）

依据《项目需求规格说明书》与《用户故事文档》，本仓库交付范围包括但不限于：

1. 法规数据的结构化表示与（演示级）向量侧入库与检索；
2. 基于嵌入与 Top-K 的 RAG 管线及 LangChain4J 上下文拼装；
3. 可选 Neo4j 事理图谱的写入与查询参与生成；
4. Spring Boot 统一 REST API 与 Vue 3 前端展示（含引用分区、米橙色主题）。

**非目标**（除非另行立项）：生产级法规全量 ETL、独立向量数据库集群、鉴权审计与多租户、付费云大模型作为唯一依赖等。详见 `docs/project-context.md` 中「非目标」表述。

---

## 3 技术路线与架构要点（简述）

| 层次 | 技术选型 | 说明 |
| --- | --- | --- |
| 前端 | Vue 3、Vite | 开发态通过代理访问后端 `/api` |
| 后端 | Spring Boot 3.x、Java 17 | 提供问答、健康检查、RAG 状态等 HTTP 接口 |
| 检索与编排 | LangChain4j 0.36.x | RAG 上下文组织与模型调用抽象 |
| 嵌入与对话 | Ollama（可配置） | 默认 `nomic-embed-text`、`qwen2.5:7b`，须符合零付费约束 |
| 向量存储 | 进程内嵌入库 + 可选本地文件持久化 | 非独立 Milvus 等服务 |
| 图谱（可选） | Neo4j Bolt | 由 `legal.neo4j.enabled` 控制 |

更完整的模块划分、API 契约与数据流见 `docs/系统架构设计文档.md` 与 `docs/project-context.md`。

---

## 4 运行环境与依赖

复现实验需满足：

- **JDK** 17；
- **Apache Maven**（与 `pom.xml` 兼容的 3.x 版本）；
- **Node.js** 与 **npm**（用于前端构建与开发服务器）；
- **Ollama** 本机服务，并已拉取与 `application.yml` 中一致的聊天模型与嵌入模型（默认：`qwen2.5:7b`、`nomic-embed-text`）。

**路径约定**：下文命令以 Windows 下项目根目录 **`D:\legal-assistant`** 为例；若实际路径不同，请在等价目录下执行对应命令。

---

## 5 系统启动与复现步骤

### 5.1 最短步骤（纯文本）

仓库根目录提供 **`启动方式.txt`**（无 Markdown 排版），仅列启动顺序与命令行，便于对照操作。

### 5.2 分步部署（含首次向量索引与 Neo4j）

零基础分步说明（含 PowerShell 命令、首次灌库、Neo4j 网络检测）见 **`docs/部署指南-零基础.md`**。

### 5.3 开发态典型启动序列

在已具备 `data/legal-embeddings.json` 等索引文件或已完成灌库的前提下：

**（1）后端**

```bash
cd D:\legal-assistant
mvn spring-boot:run
```

默认服务地址：`http://localhost:8080`。

**（2）前端**（独立终端）

```bash
cd D:\legal-assistant\frontend
npm install
npm run dev
```

浏览器访问终端提示的本地地址（通常为 `http://localhost:5173`）。前后端需同时运行；前端通过 Vite 将 `/api` 代理至后端。

### 5.4 向量索引说明（RAG）

默认配置下，系统优先从磁盘加载已序列化的向量索引以缩短启动时间；首次克隆若无 `data/` 目录下索引文件，需按 `docs/project-context.md` §5.3 进行一次灌库或拷贝合规索引文件。嵌入与模型须与生成环境一致，否则检索结果不可复现。

---

## 6 验证与质量保证

- **接口探测**：`GET /api/health`、`GET /api/rag/status` 可用于检查服务状态与片段数量；
- **自动化测试**：后端 `mvn test`；前端变更后建议 `cd D:\legal-assistant\frontend && npm run build`，与持续集成配置一致；
- **持续集成**：主分支推送至远程时，GitHub Actions 执行上述测试与构建（见 `.github/workflows/ci.yml`）。

[![CI](https://github.com/yexianyi-star/legal-assistant/actions/workflows/ci.yml/badge.svg?branch=main)](https://github.com/yexianyi-star/legal-assistant/actions)

依赖更新可由 Dependabot 对 `pom.xml` 与 `frontend` 发起拉取请求（见 `.github/dependabot.yml`；若仓库未启用，需在平台设置中开启相关安全与依赖功能）。

---

## 7 相关文献与文档索引（本仓库内）

| 文献/文档 | 用途 |
| --- | --- |
| `docs/需求规格说明书.md` | 项目需求与约束 |
| `docs/用户故事文档.md` | 用户故事与验收追溯 |
| `docs/系统架构设计文档.md` | 逻辑与技术架构基线 |
| `docs/project-context.md` | 接续开发、配置键、API 摘要与排障 |
| `docs/部署指南-零基础.md` | Windows 部署与命令级复现 |
| `docs/环境配置-VirtualBox与Neo4j.md` | 虚拟机与 Neo4j 网络配置 |
| `启动方式.txt` | 纯文本启动命令 |

需求与验收的**单一事实来源**以 `docs/需求规格说明书.md`、`docs/用户故事文档.md` 为准；若与代码或本文档表述冲突，以前二者为准。

---

## 8 声明与伦理限制

本系统使用演示级法规片段与可选示例图谱，**输出仅供参考**，不得作为诉讼、签约或行政决策的唯一依据。正式法律问题应咨询具有执业资格的律师或权威法律渠道。

---

*本文档描述之实现版本以仓库内 `pom.xml`、`frontend/package.json` 及 `src/main/resources/application.yml` 为准；修订时建议同步更新 `docs/project-context.md` 变更记录。*
