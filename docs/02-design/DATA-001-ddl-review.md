---
project_id: zhishanxinli-v2
doc_id: DATA-001-DDL-REVIEW
doc_type: DATA-REVIEW
spec_version: 1.1.0
status: 草稿
owner: 架构 / 数据
updated_at: 2026-12-17
changelog:
  - 1.1.0 | 2026-12-17 | WP-2：48 表类型化 DDL 机械初稿 + MySQL 8.0.46 执行/回滚演练自检
---

# DATA-001 DDL 评审记录（WP-2 自检）

- 生成物：docs/02-design/DATA-001-ddl.sql（由 DATA-001-schema.json 的 48 实体 / 490 字段推导）。
- 在临时 MySQL 8.0.46 执行：48 CREATE TABLE；490 列；0 个 conversation_id。
- 回滚演练：DROP DATABASE → 0 表 → 重跑 DDL → 48 表成功。完整日志：docs/execution/wp2-migration-2026-12-17.log。
- 4 个关键唯一索引已建；其余唯一/普通索引与约束未系统化（需补）。
- 类型为启发式（*_cent BIGINT、*_id BIGINT、*_at DATETIME(3)、payload/snapshot JSON、文本 TEXT、其余 VARCHAR(255) 等），**未经人类评审**。
- 未建外键（SDD 约定为逻辑外键），未做数据回填（无历史数据）。
- PII 39 候选未获安全/法务再次确认。
- 尚未：写回 schema JSON 的字段类型、把 DDL 加入 sql/base/sql/full、提升 G3 正式通过。
