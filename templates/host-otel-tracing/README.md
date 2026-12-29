# host-otel-tracing

演示 brick-bootkit AI 调用的端到端分布式追踪（OpenTelemetry）。

## 原理
- 库层 `AiGateway.chat/embed` 经 `AiTracing`（Micrometer Observation）产生 `brick.ai.request` 观测；
- 本模板引入 `micrometer-tracing-bridge-otel` + `opentelemetry-exporter-otlp`，把 Observation 变成 OTel span 并导出到 OTLP collector；
- 上游（如 CosmosBot 在 MCP `streamable-http` 请求头带 `traceparent`）时，`McpHttpController` 读取并关联 → Electron ↔ Java 同一条链路。

## 运行
1. 起一个 OTLP 接收端（如 `otel-collector` 或 Jaeger all-in-one，`4318`）。
2. `mvn -pl spring-boot3-brick-bootkit-ai -am install -DskipTests`（本地先装框架）。
3. `export OPENAI_API_KEY=...`，`mvn spring-boot:run`。
4. 日志会打印 `[app,traceId,spanId]`；collector/Jaeger 里可看到 `brick.ai.request` span。

## 版本
AI 模块自 4.0.14 起发布；在此之前 `brick-bootkit.version` 用 `4.0.13-SNAPSHOT` 且需先本地 install。
