---
project_id: zhishanxinli-v2
doc_id: DIFF-001
doc_type: DIFF
spec_version: 0.2.0
status: 草稿
owner: 测试负责人
updated_at: 2026-12-17
changelog:
  - 0.2.0 | 2026-12-17 | 第二轮：仓库接入；G3 字段级契约 / 数据清单 / PII / 迁移；WBS 闭合；api_id 回填；CI
  - 0.1.0 | 2026-12-17 | 建立对照缺口清单模板；当前无实现可对照，未执行
---

# DIFF-001 对照缺口清单（未执行）

## 状态

- 当前阶段：**未执行**。没有实现 commit、没有可对照代码，不能生成差集。
- 一旦有第一个实现 commit，对照（自主对照阶段）必须按 full-chain-dev-docs 的 type 表生成条目并逐条闭环。
- 现有文档缺口不是实现差集，已记在 `docs/00-governance/GAP-001.md`，不得混写进本表。

## 对照输出字段（待填）

`条目 | type | id | 严重度 | 证据 | 建议动作 | 负责人 | 状态`

| 条目 | type | id | 严重度 | 证据 | 建议动作 | 负责人 | 状态 |
| --- | --- | --- | --- | --- | --- | --- | --- |
| DIFF-001-00 | 待执行 | — | — | 尚无实现 commit（git status 失败） | 建仓 → 首次实现后执行对照 | 测试负责人 | 未开始 |

## type 与处置

| type | 含义 | 处理 |
| --- | --- | --- |
| missing-impl | 有规格无实现 | 补实现或 CR 砍范围 |
| missing-spec | 有实现无规格 | 补规格并升版本或删实现 |
| mismatch | 接口/行为/文案与规格不符 | 以冻结规格为准修实现 |
| dangling-id | 引用了不存在的 ID | 补定义或修正引用 |
| untestable | 需求无场景 / 用例 | 补场景或用例 |

- 严重度：P0 阻断验收必须清零；P1 验收前清零或用户书面批准并给截止时间；P2 可排期。
- 失败行 `failure_reason` 必须引用对应 DIFF 条目。
