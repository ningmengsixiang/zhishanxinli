---
project_id: zhishanxinli-v2
doc_id: TASK-M11-DOC-BASELINE
doc_type: TASK-CARD
spec_version: 1.1.0
status: 草稿
owner: 技术负责人
updated_at: 2026-12-28
changelog:
  - 1.1.0 | 2026-12-28 | 建立 M11-TK057 任务卡：文档族基线与 CI 校验闭环（统一 baseline 脚本 / docs-check 单步 / verify.sh Token 门禁）
---

# 任务卡 M11-TK057 · 文档族基线与 CI 校验闭环

- 关联：任务登记册 TK-057（T-91-01，原 §13.7 T-90-01）；NFR-027/NFR-028；DCF-031；EVD-174；spec_version 1.1.0
- 事实源：不修改冻结文档（API-001 / SDD / DATA-001 / ERROR-CODES-001 / MATRIX），仅新增统一校验入口并接入 CI

## 范围

- 新增 `scripts/verify-doc-baseline.sh`：5 个校验脚本 Python compile 语法检查 → `docs/verify_docs.py` → `docs/verify_selfdev.py` → `check_matrix.py draft 1.1.0` → `check_matrix.py frozen 1.1.0` → `check_api_contract.py` → `scripts/verify-tokens.py`，末尾输出 `DOC_BASELINE_PASS`
- 修改 `.github/workflows/docs-check.yml`：合并为单步 `Document family baseline (headers / IDs / traceability / API contract / tokens)` 执行 `bash scripts/verify-doc-baseline.sh`
- 修改 `scripts/verify.sh`：syntax 列表纳入 `scripts/verify-tokens.py`，`ALL_DOC_CHECKS_PASS` 前执行 Token 一致性检查
- 验收：干净库 `./scripts/verify-all.sh` rc=0；四道文档门禁 rc=0；CI docs-check 全绿

## 非目标

- 不改冻结文档与 MATRIX 既有结论；不升级 spec_version（保持 1.1.0）；不新增 API op/错误码/表结构

## 交付物

`scripts/verify-doc-baseline.sh`、`scripts/verify.sh`、`.github/workflows/docs-check.yml`、`scripts/verify-tokens.py`（TK-058 共用）、EVD-174、DCF-031。

## 验收命令

```bash
bash scripts/verify-doc-baseline.sh
./scripts/verify-all.sh
```

## 结果

- EVD-174：`DOC_BASELINE_PASS`（BASELINE_SYNTAX_PASS 5、verify_docs PASS、verify_selfdev PASS、MATRIX 332 行 0 警告、API_CONTRACT_PASS 127/120/30/294+38、TOKEN_CONSISTENCY_PASS diff=0）；干净库 `./scripts/verify-all.sh` rc=0 → L1 548 tests → L3 17 IT/21 tests → L4 20/20 → `VERIFY_ALL_PASS`
- TK-057 → 已完成；下一步 TK-058 四端 Token 同步
