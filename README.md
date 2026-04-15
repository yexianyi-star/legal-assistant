# 法律智能助手（最小可运行）

> **原则**：功能与验收以 `docs/` 需求文档为准，**坚持最小实现**——不做需求未写明之事；细则见 **`docs/project-context.md` §10.7**。`.github` 下 CI/Dependabot 等为既有配置，**不属于 PRD 范围**，接续开发不必围绕其扩展。

[![CI](https://github.com/yexianyi-star/legal-assistant/actions/workflows/ci.yml/badge.svg?branch=main)](https://github.com/yexianyi-star/legal-assistant/actions)

推送至 `main` 时，GitHub Actions 会执行后端 `mvn test` 与前端 `npm run build`（配置见 `.github/workflows/ci.yml`）。

依赖版本由 **Dependabot** 每周检查并可为 `pom.xml` / `frontend` 发起更新 PR（见 `.github/dependabot.yml`；若仓库未开启 Dependabot，请在 GitHub **Settings → Code security** 中启用）。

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
