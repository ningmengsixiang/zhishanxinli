---
project_id: zhishanxinli-v2
doc_id: DATA-001-MIG
doc_type: DATA-MIGRATION
spec_version: 1.1.0
status: 已冻结
frozen_at: 2026-12-17
owner: 架构 / 数据
updated_at: 2026-12-17
changelog:
  - 1.0.0 | 2026-12-17 | 用户确认“全部按建议”：冻结 1.0.0；CLAR-029–035 已确认
  - 0.2.0 | 2026-12-17 | 初始迁移与回滚步骤、验证查询、保留/回填原则（设计，未执行）
---

# DATA-001-MIG 数据迁移与回滚

> 状态：设计稿，**未执行**。没有连接数据库，没有迁移日志。不得把本文当执行证据。

## 1. 基线

- 源版本：空库（新项目无历史 schema）。目标：schema-1.0.0-draft，48 张表（DATA-001-schema.json）。
- 源：SDD §3.1 通用约定、§3.2 表字典、§3.3 的 5 段关键 DDL；DDL / 菜单 / 字典必须进入 `sql/base` 与 `sql/full` 主脚本。
- 前置：M0 工程基线就绪；建表 DDL 经架构评审；备份验证；变更冻结。

## 2. 迁移步骤（待执行）

| 步 | 动作 | 验证 | 失败回滚 |
| --- | --- | --- | --- |
| 1 | 创建空 schema / 备份校验点 | 表数=0 | 无需回滚 |
| 2 | 执行 sql/base 基础表 DDL（商品 / 枚举 / 字典） | 表数 → 48 | 在空库内 DROP 本批次对象，保留备份 |
| 3 | 执行 sql/full 全量 DDL / 菜单 / 字典（幂等） | 表数 48；核心唯一索引存在（payment_record.idempotency_key、wallet_transaction.idempotency_key、message(session_id,seq)） | 同 2，使用版本快照回滚 |
| 4 | 校验关键表列与约束：conversation、message、service_order、refund_order、admin_audit_log | 列名 / 约束与 SDD §3.2 一致；无 conversation_id | 停步，不进入下一步；归档失败日志 |
| 5 | 加载种子数据（字典 / 角色 / 配置默认值） | 69 配置键存在；角色 RBAC 种子可登录 | 按版本快照回滚种子批 |
| 6 | 冒烟：健康检查、登录、配置读取（Mock） | 冒烟通过并留 EVD | 回退到步骤 1 快照 |

## 3. 回滚

1. 停止写入（维护窗口），保存失败证据。
2. 恢复迁移前快照 / 按迁移批次版本反向回滚；禁止删改审计、资金、状态日志。
3. 回滚只允许由迁移版本号定位的对象清单执行，不能 DROP DATABASE 或按模糊匹配删除。
4. 回滚后复跑受影响 TC（至少涉及数据写入的用例），记录 EVD。
5. 回滚动作记录 REL / CR，不删历史版本。

## 4. 验证查询（草案，待实际执行）

```sql
SELECT COUNT(*) AS table_count FROM information_schema.tables WHERE table_schema = DATABASE(); -- 期望 48
SELECT index_name, table_name FROM information_schema.statistics
 WHERE table_schema = DATABASE() AND non_unique = 0
   AND (table_name, index_name) IN (('payment_record','idempotency_key'),('wallet_transaction','idempotency_key'));
```

## 5. 保留与回填

- 保留：retention.months=6（消息 / 通话 ≥6 个月）；admin.audit.retention_months=12（审计 ≥12 个月）；outbox_event 成功记录 7 天后清理；message 按月分区 / 归档。
- 回填：本轮无历史数据，无需回填；若未来 import，需先做去重键（phone_hash / order_no / idempotency_key）校验并评估 PII。
- 禁止：手工直接改余额 / 订单状态；迁移不绕过状态机（AI 主文档 §6.4）。

## 6. 未完成 / 阻断

- 未连数据库、未生成类型化 DDL、未执行迁移；**不得**声称迁移或回滚通过。
- 需要 M0 建仓库后：填具体 DDL → 在测试库执行 → 保存命令 / 输出 / 执行人 / EVD。

## 7. WP-2 执行结果（2026-12-17）

- 已在临时 MySQL 8.0.46 实例执行 `DATA-001-ddl.sql`（48 CREATE TABLE / 490 字段），`information_schema` 复核：48 表、490 列、0 个 conversation_id 列。
- 4 个关键唯一索引建立：payment_record.uq_payment_idem、payment_callback_log.uq_callback、message.uq_session_seq、wallet_transaction.uq_wallet_idem。
- 回滚演练：DROP DATABASE → 0 表 → 重新执行 DDL → 48 表成功。
- 完整日志：docs/execution/wp2-migration-2026-12-17.log。
- 限制：类型是字段名启发式推导（机械初稿），未经人类评审；无外键；PII 39 条未获安全/法务确认；本演练不等于生产迁移验收通过。
