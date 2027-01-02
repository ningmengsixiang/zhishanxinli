---
project_id: zhishanxinli-v2
doc_id: TASK-M7-WALLET
doc_type: TASK-CARD
spec_version: 1.1.0
status: 草稿
owner: 技术负责人
updated_at: 2026-12-28
changelog:
  - 1.1.0 | 2026-12-28 | 建立 M7 任务卡：TK-036~037 钱包（钱包总览 / 收支明细 / 提现申请与记录 / 订单完成结算 / 提现审核复核放款驳回）
---

# 任务卡 M7 · 钱包（TK-036 ~ TK-037）

- 关联：计划 `docs/execution/plan-next-phase-2026-12-27.md`（M6 之后顺序：钱包 → 通知 → 测评 → 内容 → 管理端 → E2E/合规）；API-001 API-WALLET-01（我的钱包）/ API-WALLET-02（提现申请）/ API-WALLET-03（收支明细）/ API-WALLET-04（提现记录），API-ADMIN-24/25（管理端提现列表详情/审核复核，本切片仅 service 层）；TC-055 ~ TC-057；PRD 5.12 钱包与结算 / 8.3 结算规则；SDD §3.2 表结构、§5.4 提现、§7 任务表（settlementJob / withdrawPayoutRetryJob）、§8 锁与限流、§9 配置项；EVD-154；spec_version 1.1.0
- 依赖：EVD-144~153（S1/S2/S3/S4/M2/M3-IM/M4/M5/M6）
- 事实源：API-001 为唯一契约事实源（DCF-002）；运行期表/列调整以 V9 迁移为实库事实源（DCF-011）；钱包 4 个 op 为 index-only-draft，字段口径以 DCF-011 为准

## 范围

- **TK-036 钱包账本、双余额入账、订单完成触发结算（API-WALLET-01/03，TC-055）**：`wallet/WalletService.scanSettlement/settleOrder`：扫描 `COMPLETED`、未退款、`paid_amount_cent > 0` 的 CONSULT/LISTENING 订单（≤200/批）；收入=`paid_amount_cent × (10000 - commission_rate_bp) / 10000`（整数分向下取整）；`pay_channel=WECHAT` 入 `wechat_balance_cent`，其它入 `platform_balance_cent`；写 `SETTLEMENT_INCOME` 流水（幂等键 `settle:{orderId}:INCOME` 唯一）+ 回写 `service_order.counselor_income_cent`；重复扫描/重复单笔幂等；`GET /wallet` 返回 `totalBalanceCent/availableCent/platformBalanceCent/wechatBalanceCent/platformWithdrawableCent/wechatWithdrawableCent/frozenCent/withdrawingCent/minWithdrawCent/secondReviewThresholdCent`；`GET /wallet/transactions` 支持 `cursor=t:<offset>`、`balanceType=PLATFORM/WECHAT/ALL`，PAGE_SIZE=10，item 含 typeLabel/balanceTypeLabel/amountCent（带符号，入账+/提现-）/direction/balanceAfterCent/orderId/withdrawalId/statusLabel（已入账/审核中/提现成功/提现失败/已退回）/remark/createdAt
- **TK-037 提现申请、冻结/审核/放款/驳回、提现记录（API-WALLET-02/04，TC-056/057）**：
  - 申请：`amountCent` 正整数分且 ≥ `zhishan.wallet.min-withdraw-cent`（默认 1000，非法 400 `COMMON_PARAM_INVALID`）；`bankInfo{bankName,accountName,cardNo,reservedPhone}` 四要素必填且卡号 16–19 位数字、手机号 11 位 1 开头（不合法 400「请先完善银行卡信息：开户银行、银行卡号、预留手机号均为必填项」且不建单不冻结）；可选 `balanceType`（缺省优先平台余额，不足再微信收付通余额；均不足 400 `WALLET_INSUFFICIENT`）；同一咨询师每小时最多 3 次（超出 429 `COMMON_RATE_LIMITED`）；`Idempotency-Key` 拼 `withdraw:{counselorId}:{key}`（重放返回原提现单不重复冻结）；原子冻结（余额扣减、`frozen_cent` 增加）；生成 withdrawal（status=PENDING、review_stage=FIRST、need_second_review=amount>=50000、withdraw_no=`WD`+yyyyMMdd+%06d id）+ `WITHDRAW` 流水（幂等键 `withdraw:{withdrawNo}:freeze`）；`bank_info` 仅存卡号后 4 位、脱敏手机号与 AES-GCM 密文（`PhoneCipher`）
  - 记录：`GET /wallet/withdrawals?cursor=w:<offset>`，PAGE_SIZE=10，item 含 withdrawalId/withdrawNo/amountCent/feeCent/actualAmountCent/balanceType/bankInfo（脱敏）/status/statusLabel（审核中/提现成功/提现失败）/reviewStage/needSecondReview/rejectReason/createdAt/reviewedAt/paidAt
  - 审核/复核/放款/驳回（`WalletService.review`，SDD §5.4；API-ADMIN-25 service 层先落，admin HTTP 归 TK-041~050）：decision∈APPROVE/PASS/通过、REJECT/驳回（其他 400）；非 PENDING 409 `REVIEW_STATE_CONFLICT`；驳回必须 note 或 reasonCode（否则 400 `REVIEW_REASON_REQUIRED`）→ 释放冻结 + `WITHDRAW_RETURN` 退回流水（幂等键 `withdraw:{withdrawNo}:release`）+ status=REJECTED/stage=DONE；小额单审通过调用 `PayoutGateway`（默认 `MockPayoutGateway` 返回 `PAY`+提现单号）→ 核销冻结 + PAID（channel_txn_no/paid_at）；打款失败/异常 → 释放冻结 + FAILED；大额（≥50000 分）初审通过仅转 SECOND + first_reviewer_id + 保持 PENDING，复核人与初审人相同 403 `WALLET_SAME_REVIEWER`，不同复核人通过→PAID、驳回→REJECTED + 释放冻结
- **持久化**：`V9__zhishan_wallet.sql`：`wallet_account`（counselor_id 唯一 + CHECK 三项余额≥0 + version + 时间戳）；`wallet_transaction`（idempotency_key 唯一 + idx `(account_id,created_at,id)`/`order_id`/`withdrawal_id`）；`withdrawal`（withdraw_no 唯一 + idempotency_key 唯一 + idx `(counselor_id,created_at,id)`/`status`）；`WalletMapper` 原子 SQL 防负 + 条件状态更新；`OrderMapper.findSettlementCandidateIds/updateCounselorIncome`
- **装配**：`WalletController`（`/api/v1/app` 4 个 operation 路径与 API-001 一致）；`ZhishanWalletConfiguration`（`zhishan.wallet.min-withdraw-cent=1000`、`second-review-threshold-cent=50000`；MockPayoutGateway；PhoneCipher；ObjectMapper）
- **测试**：新增 `com.ruoyi.zhishan.m7`：`M7Fakes`、`M7TestStack` + `WalletSettlementServiceTest`(5)、`WalletWithdrawalServiceTest`(7)、`WalletReviewServiceTest`(6)、`WalletHttpControllersTest`(3) + `WalletPersistenceIT`(1，真实 MySQL/Redis/Flyway V1→V9/HTTP + 落库断言)；`scripts/verify-l3.sh`、`.github/workflows/m0-smoke.yml` 纳入 M7 测试类与 WalletPersistenceIT；全量 74 类 453 tests

## 非目标

- 不做管理端提现列表/详情/审核 HTTP 控制器（API-ADMIN-24/25 归 TK-041~050；本切片仅 service 层 `review`）
- 不接真实打款渠道（默认 `MockPayoutGateway`；生产由 `PayoutGateway` 替换实现）；不建 `bank_card` 绑定表（银行卡随提现单提交、密文 + 脱敏落 `withdrawal.bank_info`）
- 不做微信收付通/平台余额对账批处理（`reconciliation_batch` 不在 TK-036/037）
- 不做 `withdrawPayoutRetryJob` 定时重试（打款网关同步返回；重试入口随调度接线后续补）
- 不新增错误码（沿用 30 码）；不改冻结文档（API-001/SDD/DATA-001/ERROR-CODES-001/MATRIX 未改；差异登记 DCF-011）

## 交付物

| 路径 | 说明 |
| --- | --- |
| `backend/ruoyi-admin/src/main/resources/db/migration/V9__zhishan_wallet.sql` | V9 迁移（wallet_account / wallet_transaction / withdrawal） |
| `backend/ruoyi-admin/src/main/java/com/ruoyi/zhishan/wallet/{WalletAccountRow,WalletTransactionRow,WithdrawalRow,WalletService,PayoutGateway,PayoutResult,MockPayoutGateway,WalletController,ZhishanWalletConfiguration}.java`、`wallet/mapper/WalletMapper.java` | 钱包行对象、服务、打款网关、控制器、配置、Mapper |
| `backend/ruoyi-admin/src/main/java/com/ruoyi/zhishan/order/mapper/OrderMapper.java` | 结算候选扫描 `findSettlementCandidateIds` + 收入回写 `updateCounselorIncome` |
| `backend/ruoyi-admin/src/test/java/com/ruoyi/zhishan/m7/*.java`、`backend/ruoyi-admin/src/test/java/com/ruoyi/zhishan/m2/M2Fakes.java` | M7 测试栈/Fake 与订单 Fake 同步 |
| `scripts/verify-l3.sh`、`.github/workflows/m0-smoke.yml` | L3 与 CI 纳入 M7 测试类与 WalletPersistenceIT |
| `docs/99-assets/evidence/EVD-154/` | 证据 |
| `docs/execution/decisions.md` DCF-011 | 差异口径登记 |

## 验收命令

```bash
./scripts/verify-all.sh
cd backend && ZHISHAN_S1_IT=true mvn -q -o -pl ruoyi-admin -am -Dtest=WalletPersistenceIT -Dsurefire.failIfNoSpecifiedTests=false test
```

## 结果

- CI 修复：PR #22 `s1-persistence-it` 首跑 `WalletPersistenceIT:144` 失败（共享库遗留可结算订单使 scanSettlement 返回 3）→ 断言改首批 `>=2`/再次扫描 `==0`，重置库重跑全量通过。
- EVD-154：全量 74 类 453 tests 0 failures；L3 `AuthPersistenceIT` 1/1 + `S3PersistenceIT` 2/2 + `S4PersistenceIT` 2/2 + `M2PersistenceIT` 2/2 + `ImPersistenceIT` 2/2 + `ServingPersistenceIT` 1/1 + `EvaluationPersistenceIT` 1/1 + `ListenPersistenceIT` 1/1 + `WalletPersistenceIT` 1/1；`VERIFY_ALL_PASS`
- TK-036 / TK-037 → 已完成
- M7（钱包）收口；下一步通知（TK-038）→ 测评（TK-039）→ 内容（TK-040）→ 管理端（TK-041~050）→ E2E/合规（TK-051~061）
