---
project_id: zhishanxinli-v2
doc_id: OPS-001
doc_type: OPS
spec_version: 0.2.0
status: 草稿
owner: 运营 / 技术管理
updated_at: 2026-12-17
changelog:
  - 0.2.0 | 2026-12-17 | 第二轮：仓库接入；G3 字段级契约 / 数据清单 / PII / 迁移；WBS 闭合；api_id 回填；CI
  - 0.1.0 | 2026-12-17 | 运营规格模板（上线前补指标口径、告警与值班）
---

# OPS-001 运营规格（模板）

## 指标与口径（待确认）

- 订单支付率、确认时长、服务完成率、退款率、投诉工单 SLA、审核 SLA、提现时效、IM 消息送达。
- 指标口径须唯一，禁止一指标多口径；依据 PRD §10 与 AI 主文档 §10.2/10.3 埋点表。

## SLA / 告警（源：AI 主文档 §7.3 与 §8.4，待用户确认）

| 项 | 默认阈值 | 来源 |
| --- | --- | --- |
| 认证审核 | 48h | admin.review.sla_cert_hours |
| 资料 / 商品 / 内容审核 | 24h | admin.review.sla_item_hours |
| 工单首响 / 办结 | 24h / 72h | admin.ticket.* |
| 提现审核 | 24h | withdrawal.review_hours |
| 看板统计延迟 | ≤5 分钟 | PRD §9 |
| 管理员登录失败 | 5 次锁 15 分钟 | admin.login.* |

## 值班与处置

- 告警责任人、升级路径、值班表（待填）；每次告警记录 RCA / 处置 / 时间线。
- 数据看板与导出必须受控：导出填原因、水印、审计。
- 上线前未完成 OPS 需用户书面批准（不得默认通过）。
