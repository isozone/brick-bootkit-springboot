# host-ai-demo

演示可选模块 `spring-boot3-brick-bootkit-ai`：宿主注入 `AiGateway` 直接调用大模型（对话 / 向量 / 流式 / tool-use）。

## 运行
1. 先安装框架到本地仓库（含 ai 模块）：在仓库根执行 `mvn -pl spring-boot3-brick-bootkit-ai -am install -DskipTests`。
2. 设置密钥：`export OPENAI_API_KEY=...`（或改 `application.yml` 里的 `plugin.ai.openai.api-key`）。
3. 启动：`mvn spring-boot:run`。
4. 调用：`curl "http://localhost:8080/ai/ask?q=你好"`。

## 说明
- 版本对齐：AI 模块自 **4.0.14** 起发布；在此之前本模板把 `brick-bootkit.version` 设为 `4.0.13-SNAPSHOT`，需先本地 `install`。
- `AiGateway` 由本模块自带的自动配置装配（`plugin.ai.enabled=true`，默认开）。
- 想换/加 provider（如 ollama 本地模型）：设 `plugin.ai.ollama.enabled=true`，或自己提供一个 `AiProvider` bean，会自动进入链。
