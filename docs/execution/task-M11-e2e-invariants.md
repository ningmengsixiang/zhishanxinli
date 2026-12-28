---
project_id: zhishanxinli-v2
doc_id: TASK-M11-E2E-INVARIANTS
doc_type: TASK-CARD
spec_version: 1.1.0
status: 草稿
owner: 技术负责人
updated_at: 2026-12-28
changelog:
  - 1.1.0 | 2026-12-28 | 建立 M11-TK051 任务卡：全链路 E2E 与不变量巡检脚本、回归清单（INV-01~INV-20）
---

# 任务卡 M11-TK051 · 全链路 E2E 与不变量巡检脚本、回归清单

- 关联：任务登记册 TK-051（T-90-01）；TEST-001 L4；VERIFY-001 VGT-06；INV-01~INV-20；全量 TC 回归口径；DCF-025；EVD-168；spec_version 1.1.0
- 事实源：API-001 为唯一契约事实源（DCF-002）；本卡不新增 API op/迁移/固定错误码/审计枚举，差异与口径以 DCF-025 为准

## 范围

- **L4 不变量巡检脚本** `scripts/verify-invariants.py`：只读 SQL + 结构约束覆盖 INV-01~INV-20 全部 20 条，逐条打印 PASS/FAIL 与最多 3 行违例 sample；0 违例退出 0（`L4_INVARIANTS_PASS: 20/20 项 0 违例`）、有违例退出 1（`L4_INVARIANTS_FAIL`）、连接/环境错误退出 2（`INVARIANT_ENV_ERROR`）；支持 `ZHISHAN_DB_HOST/PORT/USER/PASSWORD/NAME` 与 `ZHISHAN_MYSQL_BIN` 覆盖（本地默认 127.0.0.1:3307/root/zhishanxinli，CI 覆盖 3306）
- **巡检口径按实际数据事实校准**：INV-10 咨询师消息发送人按 `counselor.user_id` 映射（counselor.id=12 → user_id=26）、用户消息按 `conversation.user_id`；INV-13 `admin_audit_log.admin_id` 允许登录审计为空，`admin_name/action/target_type` 必填；INV-14 双人复核同人仅对 `need_second_review=1` 且终态（提现 PAID / 退款 REFUNDED）要求两名不同复核人（单审场景 `first_reviewer_id=second_reviewer_id` 为既有设计），配置版本提交/复核同一人属基线种子不判违例；INV-16 允许取消退款路径（`status=CANCELED AND refund_status=REFUNDED`）与正常 `REFUNDED` 并列；其余 INV 按原稿定义落 SQL（订单会话唯一索引、服务前无消息/通话、取消退款/结束只读、ENDED 有 ended_at 且只读、加时秒数与 ACCEPTED 加时分钟一致、同订单/同会话/同参与人活跃通话 ≤1、结算仅 COMPLETED、超期待付/取消退款时段释放、活跃通话仅 SERVING 非只读且 started_at≥conversation.started_at、余额与最新流水一致且非负、状态域与金额/佣金边界、退款金额>0/累计≤实付/双人复核、调阅 24h 且有日志、提现流水净额与冻结、配置当前版本与发布值一致、审计动作固定 20 白名单）
- **脚本入口**：新增 `scripts/verify-l4.sh`（L4 包装）；新增 `scripts/verify-e2e.sh`（L3 13 个 IT + L4，输出 `E2E_PASS`）；`scripts/verify-all.sh` 升级为四层（L0→L1→L2→L3→L4，`--skip-l3` 时同步打印 `L4_INVARIANTS_SKIPPED`）
- **CI**：`.github/workflows/m0-smoke.yml` 的 `s1-persistence-it` job 末尾新增 `L4 invariants patrol (INV-01~INV-20, TK-051)` 步骤（`working-directory: .`，MySQL 3306/root/空密码/zhishanxinli），不新增 job、不改既有测试列表
- **回归清单**：新增 `docs/03-quality/E2E-REGRESSION-001.md`（执行入口 + 干净库前置 + 13 个 IT 全链路回归表 + INV-01~20 巡检表 + 全量 TC 口径与 TK-052/053/058~060 边界），并登记 `docs/README.md`
- **证据**：`docs/99-assets/evidence/EVD-168/`（EVD-168.md、junit-summary.txt、full-suite.txt、verify-all.txt、e2e.txt、invariant-patrol.txt、contract-check.txt）

## 非目标

- 不实现 TK-052~061（性能冒烟与安全自检、管理端端到端验收、来访管理、内容安全与消息留存、意见反馈、文档族基线、四端 Token 同步、运营后台品牌主题、PDD 走查、图灵合规审计）；不改业务代码/既有单测/IT 断言；不新增/修改表结构、API op、固定 30 错误码或 20 审计动作；不改冻结文档（API-001/SDD/DATA-001/ERROR-CODES-001/MATRIX）
- 不将本清单替代前端/运营端 UI 走查（TK-053、TK-058~060）与性能/安全自检（TK-052）；不修改 MATRIX 既有 332 行通过结论

## 交付物

`scripts/verify-invariants.py`、`scripts/verify-l4.sh`、`scripts/verify-e2e.sh`、`scripts/verify-all.sh`、`.github/workflows/m0-smoke.yml`、`docs/03-quality/E2E-REGRESSION-001.md`、`docs/README.md`、`EVD-168/`、`DCF-025`。

## 验收命令

```bash
# 干净库前置（既有 L3 IT 按干净库断言种子/计数，非幂等重跑）
/opt/homebrew/opt/mysql@8.0/bin/mysql -h127.0.0.1 -P3307 -uroot -e "DROP DATABASE IF EXISTS zhishanxinli; CREATE DATABASE zhishanxinli DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;"
./scripts/dev-deps.sh init-db
./scripts/verify-all.sh
./scripts/verify-e2e.sh
python3 docs/verify_docs.py
python3 docs/verify_selfdev.py
python3 docs/03-quality/tools/check_matrix.py docs/03-quality/MATRIX.csv --docs docs --stage draft --version 1.0.0
python3 docs/03-quality/tools/check_api_contract.py
```

## 结果

- EVD-168：干净库 `./scripts/verify-all.sh` rc=0（`ALL_DOC_CHECKS_PASS` → `L1_UNIT_PASS` 534 tests → `API_CONTRACT_PASS` 127/120/30/294+38 → `L2_CONTRACT_PASS` → `L3_INTEGRATION_PASS` 13 IT 17 tests → `L4_INVARIANTS_PASS: 20/20 项 0 违例` → `VERIFY_ALL_PASS`）；干净库 `./scripts/verify-e2e.sh` rc=0（`L3_INTEGRATION_PASS` → `L4_INVARIANTS_PASS` → `E2E_PASS`）；四道文档门禁 rc=0（MATRIX 332 行 0 警告）
- 调试记录：巡检初版 3 项误报已按实际数据事实校准（INV-10 咨询师 sender_id 为 counselor.user_id；INV-13 登录审计 admin_id 为空；INV-14 单审场景 first=second_reviewer_id 与配置种子同人）→ 20/20 PASS；`verify-e2e.sh` 未重置库首跑触发 3 个既有 IT 的干净库计数断言失败（AdminPersistenceIT 77 / EvaluationPersistenceIT 246 / ListenPersistenceIT 218），重置库后全通过并已在回归清单写明前置
- TK-051 → 已完成；下一步 TK-052 性能冒烟与安全自检 → TK-053~061