---
project_id: zhishanxinli-v2
doc_id: REL-001
doc_type: REL
spec_version: 1.0.0
status: 已冻结
frozen_at: 2026-12-17
owner: 技术管理
updated_at: 2026-12-17
changelog:
  - 1.0.0 | 2026-12-17 | 用户确认“全部按建议”：冻结 1.0.0；CLAR-029–035 已确认
  - 0.2.0 | 2026-12-17 | 第二轮：仓库接入；G3 字段级契约 / 数据清单 / PII / 迁移；WBS 闭合；api_id 回填；CI
  - 0.1.0 | 2026-12-17 | 发布规格模板（本轮未发布，逐项待填）
---

# REL-001 发布规格（模板 · 未发布）

| 字段 | 当前 |
| --- | --- |
| 发布版本 | 【待填】 |
| spec_version | 【待填】 |
| 环境 | dev / test / staging / prod |
| 状态 | 未发布（模板） |

## 发布步骤（待填）

1. 执行 sql/base + sql/full 兼容变更，确认迁移版本与回滚点。
2. 后端滚动发布 → 健康检查 /actuator/health。
3. 前端发布 → 清 CDN 缓存 → 冒烟登录、首页、下单（Mock）、发消息、审核、配置读取。
4. 配置变更走 config_version，不直接改库。
5. 记录版本、commit、证据索引与发布审批。

## 回滚步骤

- 版本回滚：保留上一版构建产物，按发布流水回退。
- 数据回滚：确认迁移回滚脚本或补偿查询；不得直接删审计、资金流水、状态日志。
- 开关回滚：通过 config_version 回滚（生成新版本，不删历史）；记录 REL。
- 回滚后必须复跑 L0/L3 相关 TC，并记录 EVD。

## 开关 / 灰度 / 监控

- 配置默认值见 AI 主文档 §7.3；关键开关：consult.instant_enabled=false、coupon.enabled=false、admin.mfa.enabled=false、admin.outbound_call.enabled=false、admin.payout.channel=mock 等。
- 告警：支付回调失败率>1%、支付成功未确认超时、退款失败、提现打款失败、定时任务连续失败、状态不一致、高风险内容未处理、调阅异常、审计写入失败。

## 发布检查单（待填）

- [ ] 同一 spec_version 的验收结论 ACCEPT-001 通过；- [ ] CI 全绿；- [ ] 数据迁移演练；- [ ] 回滚路径演练；- [ ] 监控/告警就绪；- [ ] 用户签署。
