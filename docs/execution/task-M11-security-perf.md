---
project_id: zhishanxinli-v2
doc_id: TASK-M11-SECURITY-PERF
doc_type: TASK-CARD
spec_version: 1.1.0
status: 草稿
owner: 技术负责人
updated_at: 2026-12-28
changelog:
  - 1.1.0 | 2026-12-28 | 建立 M11-TK052 任务卡：性能冒烟与安全自检（TC-PERM-01 越权 404、敏感数据、日志脱敏、100 并发下单、10 并发消息、8.4 性能基线）
---

# 任务卡 M11-TK052 · 性能冒烟与安全自检：越权、敏感数据、日志脱敏、并发下单

- 关联：任务登记册 TK-052（T-90-02）；PRD 8.3 安全合规 / 8.4 性能基线 / 第 9 章 / 第 10 章日志；TC-PERM-01；DCF-026；EVD-169；spec_version 1.1.0
- 事实源：API-001 为唯一契约事实源（DCF-002）；本卡不新增 API op/迁移/固定 30 错误码/20 审计动作，不改冻结文档；差异与口径以 DCF-026 为准

## 范围

- **TC-PERM-01 越权访问统一 404**：用户 B / 无服务关系咨询师 B 访问用户 A 的订单详情、会话详情、消息列表、发送消息（以及咨询记录、评价、订单操作等他人对象）统一返回 HTTP 404 且响应不含手机号/问题描述/消息正文；角色不符（订单本人执行咨询师动作、用户回复评价、咨询师撤回用户消息、咨询师本人不能自我响应加时等）保持 403 AUTH_FORBIDDEN；不泄露对象是否存在
- **错误码口径**：固定 30 个错误码不含 NOT_FOUND；新增 `ApiException.hiddenNotFound()` 复用固定错误码 `AUTH_FORBIDDEN` + HTTP 404 + 消息「资源不存在」，不新增第 31 个错误码、不改 ErrorCode 枚举与 API-001
- **同会话并发消息修复**：`ImMessageService.send` 首条 SQL 先 `SELECT ... FROM conversation WHERE id = ? FOR UPDATE`（`ImMapper.lockConversation`）锁会话行，再取 `MAX(seq)+1`，同会话并发发送串行化、seq 不重不漏，修复 InnoDB 并发写入 duplicate seq 引发的 deadlock；`ImFakes.ImMapperFake` 补 `lockConversation` 实现
- **日志脱敏**：`application.yml` 的 `logging.level.com.ruoyi` 由 `debug` 改为 `info`，避免 MyBatis SQL 参数/消息正文/PII 明文进入日志；SecurityPerfIT 挂 Logback root `ListAppender` 捕获流程日志并断言不含明文手机号、身份证号、问题描述、消息正文
- **新增 `SecurityPerfIT`**（`backend/ruoyi-admin/src/test/java/com/ruoyi/zhishan/nfr/SecurityPerfIT.java`）：单测方法 `tcPerm01AndPerfBaselineSelfCheck` 覆盖：资料手机号脱敏；8 个越权请求 404 且不泄露敏感内容/不落库；100 并发同一时段下单仅 1 成功其余 99 个 409 ORDER_SLOT_UNAVAILABLE；同会话 10 并发消息 10 个唯一 seq；50 条消息列表；订单详情/消息列表/发送可见性 P95 上限（300/500/1000ms）；日志脱敏
- **脚本与 CI**：`scripts/verify-l3.sh` 的 IT 名单追加 `SecurityPerfIT`（13→14 个 IT，17→18 tests）；`.github/workflows/m0-smoke.yml` 的 `s1-persistence-it` 同步追加；`scripts/verify-e2e.sh` 注释更新；`docs/03-quality/E2E-REGRESSION-001.md` 升至 1.1.0（新增第 14 项 SecurityPerfIT 回归行与 TK-052 说明）
- **既有测试断言更新**：仅将「越权访问他人对象」相关 403 状态期望改为 404（M2HttpControllersTest 2 处、ImHttpControllersTest 2 处、ServingHttpControllersTest 1 处、ImPersistenceIT 1 处、ServingPersistenceIT 2 处、EvaluationPersistenceIT 1 处）；角色不符与自有对象上的角色权限断言保持 403，不删用例、不放宽安全断言
- **证据**：`docs/99-assets/evidence/EVD-169/`（EVD-169.md、junit-summary.txt、full-suite.txt、verify-all.txt、security-perf.txt、l3-integration-full.txt、invariant-patrol.txt、contract-check.txt、doc-gates.txt）

## 非目标

- 不实现 TK-053~061（运营管理端端到端验收、来访管理、内容安全与消息留存、意见反馈与关于我们、文档族基线、四端 Token 同步、运营后台品牌主题、PDD 走查、图灵标准合规审计）；不改表结构/迁移、API op、固定 30 错误码、20 审计动作；不改冻结文档（API-001/SDD/DATA-001/ERROR-CODES-001/MATRIX）；不修改 MATRIX 既有 332 行通过结论

## 交付物

`SecurityPerfIT.java`、`ApiException.java`、`SessionGuard.java`、`ImMessageService.java`、`ImMapper.java`、`OrderQueryService.java`、`OrderService.java`、`PaymentService.java`、`EndService.java`、`OrderEvaluationService.java`、`ImSessionService.java`、`ImFakes.java`、`application.yml`、相关 HTTP/IT 断言更新、`scripts/verify-l3.sh`、`scripts/verify-e2e.sh`、`.github/workflows/m0-smoke.yml`、`docs/03-quality/E2E-REGRESSION-001.md`、`EVD-169/`、`DCF-026`、任务卡/交接/状态/dev-log。

## 验收命令

```bash
# 干净库前置
/opt/homebrew/opt/mysql@8.0/bin/mysql -h127.0.0.1 -P3307 -uroot -e "DROP DATABASE IF EXISTS zhishanxinli; CREATE DATABASE zhishanxinli DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;"
./scripts/dev-deps.sh init-db
./scripts/verify-all.sh
python3 docs/verify_docs.py
python3 docs/verify_selfdev.py
python3 docs/03-quality/tools/check_matrix.py docs/03-quality/MATRIX.csv --docs docs --stage draft --version 1.0.0
python3 docs/03-quality/tools/check_api_contract.py
```

## 结果

- EVD-169：干净库 `./scripts/verify-all.sh` rc=0（`ALL_DOC_CHECKS_PASS` → L1 534 tests 0 failures/0 errors → `API_CONTRACT_PASS` 127/120/30/294+38 → `L2_CONTRACT_PASS` → `L3_INTEGRATION_PASS` 14 IT 18 tests → `L4_INVARIANTS_PASS: 20/20 项 0 违例` → `VERIFY_ALL_PASS`）；四道文档门禁 rc=0（MATRIX 332 行 0 警告）。
- SELFCHECK_PERF：orderDetailP95=4.23ms、messageList50P95=3.88ms、messageSendP95=4.84ms；100 并发下单 ok=1 / conflict=99；10 并发消息 uniqueSeq=10；日志脱敏通过（logEvents=1 无敏感明文）。
- 调试记录：① 首跑 TC-PERM-01 订单详情返回 403 AUTH_FORBIDDEN → 改为越权对象统一 404（`ApiException.hiddenNotFound`），保留角色不符 403；② 100 并发测试线程池 32 导致前 32 个任务等待 go、后续排队自锁 → 线程池 128 + 本轮唯一前缀查回 100 用户；③ 10 并发消息出现 InnoDB deadlock（同 seq 冲突）→ `lockConversation` 行锁串行化；④ 消息列表默认 limit=20 只返 20 条 → 按 8.4 口径请求 `?limit=50` 并断言 total/items=50；⑤ L1/L3 旧越权断言 403 改 404，角色 403 保留。
- TK-052 → 已完成；下一步 TK-053 运营管理端端到端验收 → TK-054~061
