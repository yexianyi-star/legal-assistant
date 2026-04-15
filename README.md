# 法律智能助手（最小可运行）

## 前置

- JDK 17、Maven、Node.js（npm）
- 本机 [Ollama](https://ollama.com)，并已拉取：`qwen2.5:7b`、`nomic-embed-text`

## 启动

**1. 后端**（项目根目录 `legal-assistant`）

```bash
mvn spring-boot:run
```

默认端口：`http://localhost:8080`

**2. 前端**（另开终端）

```bash
cd frontend
npm install
npm run dev
```

浏览器打开终端提示的本地地址（一般为 `http://localhost:5173`）。开发时前端通过代理访问 `/api`，需与后端同时运行。

## 说明

- 向量检索为内存示例片段；大模型与嵌入均走本机 Ollama（零付费方案），详见 `application.yml` 中的 `langchain4j.ollama` 配置。
- **VirtualBox 虚拟机 + Neo4j**：见 `docs/环境配置-VirtualBox与Neo4j.md`（含 `application.yml` 中 `legal.neo4j` 与网络说明）。
