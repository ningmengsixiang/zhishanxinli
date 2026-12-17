---
project_id: zhishanxinli-v2
doc_id: MATRIX-001
doc_type: MATRIX
spec_version: 1.1.0
status: 已冻结
frozen_at: 2026-12-17
owner: 测试负责人
updated_at: 2026-12-17
changelog:
  - 1.0.0 | 2026-12-17 | 用户确认“全部按建议”：冻结 1.0.0；CLAR-029–035 已确认
  - 0.2.0 | 2026-12-17 | 第二轮：仓库接入；G3 字段级契约 / 数据清单 / PII / 迁移；WBS 闭合；api_id 回填；CI
  - 0.1.0 | 2026-12-17 | 建立 13 列验收矩阵：332 行（61 REQ、100 SC、134 TC、34 NFR），全部 result=未执行
---

# MATRIX-001 验收矩阵（元数据与说明）

> 数据文件：`docs/03-quality/MATRIX.csv`（UTF-8，13 列）。本文件承载矩阵元数据（MATRIX.csv 不带 YAML 头）。

## 1. 元数据

| 字段 | 值 |
| --- | --- |
| spec_version（当前） | 1.0.0（草稿） |
| 矩阵状态 | 草稿，未冻结 |
| current_version 行 | 332 行全部为 1.0.0 |
| 历史版本行 | 无 |
| 数据文件 | docs/03-quality/MATRIX.csv |
| 用例定义 | docs/03-quality/TC-001-acceptance-cases.md |
| 场景定义 | docs/03-quality/bdd/*.feature |
| 需求定义 | docs/01-requirements/REQ-001-requirements-register.md；NFR-001-nonfunctional-requirements.md |
| 生成日期 | 2026-12-17 |
| result 分布 | 未执行 326；通过 6（TC-001–TC-006）；失败 0；阻塞 0；不适用 0 |
| core 分布 | 是 298；否 34 |
| priority 分布 | P0 278；P1 54 |

## 2. 列定义（13 列）

| 列 | 含义 | 本版填法 |
| --- | --- | --- |
| req_id | 需求或非功能需求 | REQ-001–061 或 NFR-001–034 |
| us_id | 关联故事 | 每条 REQ 行填 US；NFR 行为空 |
| sc_id | 场景 | REQ 行必填（SC-001–100）；NFR 行为空（无 BDD 场景） |
| api_id | 契约 x-api-id | 1.0.0 已回填 294/332（REQ→任务→API 的粗粒度映射）；34 NFR + REQ-001 3 行 + REQ-033 1 行为空 |
| tc_id | 用例 | REQ 行 TC-001–100；NFR 行 TC-201–234 |
| priority | 优先级 | 继承 REQ/NFR 优先级（P0/P1） |
| core | 是否核心 | 298 条 REQ 行全部为“是”（保守口径）；34 条 NFR 行为“否” |
| result | 结果 | 332 条全为“未执行” |
| evd_id | 证据 | 空（尚未执行） |
| spec_version | 所属基线 | 1.0.0 |
| executor | 执行人 | 空（尚未执行） |
| executed_at | 执行时间 | 空（尚未执行） |
| failure_reason | 失败 / 阻塞 / 不适用原因 | 空（无失败 / 阻塞 / 不适用） |

## 3. 生成关系

- 一行 = 一个 (REQ/NFR, SC, TC) 验收关系；同一 SC 可覆盖多个 REQ，因此 100 个 SC 产生了 298 条 REQ 关联行。
- TC 与 SC 同尾号一一对应（TC-001↔SC-001 … TC-100↔SC-100）。
- NFR 行无 sc_id，TC-201–234 对应 NFR-001–034；TC 中写明「无 BDD 场景，验证对象为 NFR-xxx」。
- 1.0.0 已回填 api_id 294/332（由 REQ→任务→API 的粗粒度映射）；34 NFR 行 + REQ-001 3 行 + REQ-033 1 行为空（无对应 API）。此映射不是逐接口精确绑定，需评审。

## 4. 机器预检结果（2026-12-17）

```text
python3 docs/03-quality/tools/check_matrix.py docs/03-quality/MATRIX.csv --docs docs --stage draft --version 1.0.0
→ 通过：332 行，0 个警告
python3 docs/03-quality/tools/check_matrix.py docs/03-quality/MATRIX.csv --docs docs --stage frozen --version 1.0.0
→ 通过：332 行，0 个警告（仅为规则预演，不代表已冻结）
```

注意：预演通过依赖当前 docs 中有 REQ/NFR/US/TC/.feature 定义。所有 ID 仍为草稿；用户未确认前不得称为冻结矩阵。

## 5. 冻结前还差

1. 用户确认冻结（CLAR-030）并升 spec_version 1.0.0；2. 评审 api_id 映射（粗粒度）、补 4 行空 api_id；3. 完成 G3 schema / DATA 类型化 DDL 评审；4. 冻结前在 DIFF-001 中记录 P0 清零；5. 保留所有 result=未执行，不得伪造结果。

## 6. 1.0.0 更新

- MATRIX.csv 中 332 行的 spec_version 全部更新为 1.0.0；result 仍 332 未执行。
- api_id 回填 294/332；check_matrix frozen 预演通过（332 行 0 警告）。
- 任务数据：61 REQ 全部有 WBS 任务（1.0.0 闭合）。
