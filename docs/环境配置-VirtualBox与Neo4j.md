# 环境配置说明（VirtualBox + 本机）

本文档记录本项目**当前约定**：在 **Windows 宿主机** 运行后端、前端与 Ollama；在 **VirtualBox 内的 Linux 虚拟机**（如 openEuler）中自行安装并运行 **Neo4j 图数据库**。与 `src/main/resources/application.yml` 中的配置项保持一致。

**项目路径约定（与 README、`docs/部署指南-零基础.md` 一致）**：Windows 上仓库根目录示例为 **`D:\legal-assistant`**。最短启动命令见仓库根目录 **`启动方式.txt`**。

---

## 1. 架构分工

| 组件 | 运行位置 | 说明 |
|------|----------|------|
| Spring Boot 后端 | Windows，`localhost:8080` | `mvn spring-boot:run` |
| Vue 前端 | Windows，`localhost:5173` | `frontend` 目录下 `npm run dev` |
| Ollama（对话 + 嵌入） | Windows，`localhost:11434` | 模型：`qwen2.5:7b`、`nomic-embed-text` |
| Neo4j（事理图谱，可选） | VirtualBox 虚拟机内 | Bolt 端口默认 **7687**，浏览器界面默认 **7474** |

---

## 2. 应用内配置摘录（与代码一致）

以下键名来自 `application.yml`，修改后需**重启后端**。

### 2.1 Ollama（本机）

```yaml
langchain4j:
  ollama:
    chat-model:
      base-url: http://localhost:11434
      model-name: qwen2.5:7b
      timeout: 120s
    embedding-model:
      base-url: http://localhost:11434
      model-name: nomic-embed-text
      timeout: 120s
```

### 2.2 Neo4j（虚拟机）

默认关闭；在虚拟机中安装并**启动** Neo4j 后，再改为启用并填写连接信息：

```yaml
legal:
  neo4j:
    enabled: true
    uri: bolt://<虚拟机局域网IP>:7687
    username: neo4j
    password: <你在虚拟机中为 Neo4j 设置的密码>
```

示例：若虚拟机 Host-Only 网卡地址为 `192.168.56.102`，则：

- `uri: bolt://192.168.56.102:7687`

**注意**：`uri` 须与虚拟机内 Neo4j 实际监听地址一致；若 Neo4j 仅监听 `127.0.0.1`，需在虚拟机内修改 Neo4j 配置，使 Bolt 对外网卡可达（否则 Windows 无法连接）。

---

## 3. VirtualBox 与网络

- 使用 **Host-Only** 或 **桥接** 等固定局域网 IP，便于在 Windows 的 `application.yml` 中填写稳定 `bolt://` 地址。
- 在 **Windows** 上测试端口是否可达（示例 IP 请换成你的虚拟机 IP）：
  - PowerShell：`Test-NetConnection -ComputerName <虚拟机IP> -Port 7687`
- 虚拟机内 **防火墙** 需放行 **7687**（及如需浏览器访问 Neo4j 界面则 **7474**）。

---

## 4. 虚拟机内安装 Neo4j（自管理图数据库）

在 openEuler（或同类 Linux）虚拟机内：

1. 从 Neo4j 官网获取 **自管理「Neo4j 图数据库」** 对应 Linux 的安装方式（RPM 或 tar 包等），按官方文档完成安装。
2. 设置数据库用户密码（常见用户名为 `neo4j`）。
3. 确认服务已启动，且从 **Windows** 能访问 `bolt://<虚拟机IP>:7687`。

（不使用云端 Aura 时，以虚拟机内实例为准。）

---

## 5. 启动顺序建议

1. 启动 **VirtualBox** 中的虚拟机，并确保其中 **Neo4j 已运行**（若启用 `legal.neo4j`）。
2. Windows 上启动 **Ollama**（保证本机 `11434` 可用）。
3. 启动 **后端**：项目根目录 `mvn spring-boot:run`。
4. 启动 **前端**：`cd frontend` → `npm run dev`。

---

## 6. 验证要点

- 后端健康检查：`http://localhost:8080/api/health`
- 启用 Neo4j 且连接成功时，后端日志中可出现 **Neo4j 示例事理图谱已 MERGE** 相关成功信息；若仅使用 RAG + 大模型，可将 `legal.neo4j.enabled` 保持为 `false`。

---

## 7. 虚拟机操作偏好：`cat` + `EOF` 写入文件

在虚拟机里改配置时，约定优先使用 **重定向 +  Here Document**，便于复制粘贴、避免交互编辑器误操作：

- 使用 **`cat << 'EOF' > 目标文件`**（单引号包住 `EOF`，避免 shell 展开变量）。
- 写入前先 **备份** 原文件（`cp` 带时间戳）。
- 需要追加时用 **`cat << 'EOF' >> 目标文件`**。

后续与本项目相关的虚拟机操作说明，默认按此方式给出示例命令。

---

## 8. 示例：用 `cat`/`EOF` 重写 `/root/.bashrc`（固定 Java 17，去掉 `which java` 探测）

**背景**：原先若存在 `JAVA_HOME=$(dirname $(dirname $(readlink -f $(which java))))`，在 `which java` 指向 `/home/lmt/jdk1.8.0_162` 时会把 `JAVA_HOME` 锁死为 JDK 8。下面示例删除该探测，并在 Hadoop 之后固定 **OpenJDK 17**（供 Neo4j 5 使用）。

### 8.1 先确认本机 Java 17 的真实目录（不要假设一定是 `java-17-openjdk`）

在 openEuler 等系统上，目录名常为 **`java-17-openjdk-<版本号>.<架构>`**，可能没有 **`/usr/lib/jvm/java-17-openjdk`** 这一短路径。请先执行：

```bash
ls -la /usr/lib/jvm/
rpm -ql java-17-openjdk-headless 2>/dev/null | grep '/bin/java$'
```

或：

```bash
find /usr/lib/jvm -maxdepth 2 -type f -path '*/bin/java' 2>/dev/null
/usr/lib/jvm/java-17-openjdk-*/bin/java -version
```

记下能输出 **openjdk 17** 的那条路径，其 **`JAVA_HOME` = 去掉末尾 `/bin/java` 后再去掉 `/bin`**（即 `bin` 的上一级目录）。

若尚未安装，先执行：`dnf install -y java-17-openjdk-headless`。

### 8.2 从 PATH 去掉旧 JDK 8，再写入 `.bashrc`（把 `<JAVA_HOME_17>` 换成 8.1 得到的目录）

在虚拟机 **root** 下执行（**整段里只改 `<JAVA_HOME_17>` 一处**）：

```bash
cp /root/.bashrc /root/.bashrc.bak.$(date +%Y%m%d%H%M%S)

cat << 'EOF' > /root/.bashrc
# .bashrc

alias rm='rm -i'
alias cp='cp -i'
alias mv='mv -i'

if [ -f /etc/bashrc ]; then
        . /etc/bashrc
fi

export PATH=$(echo "$PATH" | tr ':' '\n' | grep -v '/home/lmt/jdk1.8' | paste -sd: -)

export HADOOP_HOME=/opt/hadoop
export PATH=$HADOOP_HOME/bin:$HADOOP_HOME/sbin:$PATH

export JAVA_HOME=<JAVA_HOME_17>
export PATH="$JAVA_HOME/bin:$PATH"
EOF
```

将文件中的 **`<JAVA_HOME_17>`** 替换为实际路径后再写入。可用 **sed 一步替换**（把下面示例路径改成你的真实目录）：

```bash
sed -i 's|<JAVA_HOME_17>|/usr/lib/jvm/java-17-openjdk-17.0.18.8-8.oe2403sp3.x86_64|g' /root/.bashrc
```

然后：

```bash
hash -r
source /root/.bashrc
which java
java -version
```

若 Hadoop 必须继续使用 JDK 8，请在 `$HADOOP_HOME/etc/hadoop/hadoop-env.sh` 中单独设置该组件的 `JAVA_HOME`，勿再在 `.bashrc` 里用 `which java` 自动探测全局 `JAVA_HOME`。

---

*文档随部署环境变更时请同步更新；需求基线仍以 `docs` 目录下需求与架构文档为准。*
