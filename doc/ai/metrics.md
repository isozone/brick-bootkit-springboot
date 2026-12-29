# AI 模块可观测性

指标前缀 `brick.ai.*`（Micrometer）。需 classpath 存在 Micrometer；缺失时 `AiMetrics` 为无害空实现。

## 指标
| 指标 | 类型 | 标签 | 含义 |
|---|---|---|---|
| `brick.ai.request` | Timer | `capability`(CHAT/EMBEDDING/STREAMING)、`provider`、`outcome`(ok/AUTH/CLIENT/RETRYABLE/UNSUPPORTED/PARSE/INTERRUPTED) | 每次 provider 调用耗时与结果分布 |
| `brick.ai.failover` | Counter | `capability` | 跨 provider 降级次数 |

## 健康
- Actuator：`/actuator/health` 含组件 `ai`（UP / DOWN / 状态 `NO_PROVIDER`）。需 classpath 存在 spring-boot-actuator，否则不装配。
- 由每个 provider 的 `healthCheck()` 聚合。

## 常用 PromQL
- 调用速率：`rate(brick_ai_request_seconds_count[5m])`
- P95 延迟：`histogram_quantile(0.95, sum by (le, capability) (rate(brick_ai_request_seconds_bucket[5m])))`
- 错误率：`sum by (provider) (rate(brick_ai_request_seconds_count{outcome!="ok"}[5m])) / sum by (provider) (rate(brick_ai_request_seconds_count[5m]))`
- 降级率：`rate(brick_ai_failover_total[5m])`

## Grafana
`grafana-brick-ai-dashboard.json` 为可直接导入的仪表盘（4 个面板：QPS、P95、错误率、降级）。导入：Dashboards → Import → 粘贴 JSON，选择 Prometheus 数据源，按需在 `datasource` 处替换为你的数据源 UID。
