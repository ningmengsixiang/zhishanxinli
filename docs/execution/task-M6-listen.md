---
project_id: zhishanxinli-v2
doc_id: TASK-M6-LISTEN
doc_type: TASK-CARD
spec_version: 1.1.0
status: 草稿
owner: 技术负责人
updated_at: 2026-12-28
changelog:
  - 1.1.0 | 2026-12-28 | 建立 M6 任务卡：TK-032~035 倾听（倾诉师目录 / 发起倾听订单 / 派单记录与接单 / 派单超时自动退款或取消）
---

# 任务卡 M6 · 倾听（TK-032 ~ TK-035）

- 关联：计划 `docs/execution/plan-next-phase-2026-12-27.md`（M5 之后顺序：M6 倾听 → 钱包 → 通知 → 测评 → 内容 → 管理端 → E2E/合规）；API-001 API-LISTEN-01（倾诉师列表）/ API-LISTEN-02（倾诉师详情）/ API-LISTEN-03（发起倾听订单）/ API-LISTEN-04（倾听师派单记录）/ API-LISTEN-05（接单）；API-ORDER-03/04（订单列表/详情 LISTENING 分支）、API-ORDER-11/12/13（评价复用）；TC-026 ~ TC-030；PRD 4.4 倾听 / 7.7 倾听服务 / 8.4 状态机；SDD §4.2 倾听订单与派单状态机、§7 任务表（dispatchTimeoutJob）、§9 配置表；EVD-153；spec_version 1.1.0
- 依赖：EVD-144~152（S1 持久化 / S2 地基 / S3 账号与咨询师 / S4 商品与排期 / M2 订单支付退款 / M3-IM / M4 在线服务运行时 / M5 评价）
- 事实源：API-001 为唯一契约事实源（DCF-002）；运行期表/列调整以 V8 迁移为实库事实源（DCF-010）；状态机以 SDD §4.2 / `StateMachineRegistry.listeningOrder()`/`dispatchRecord()` 为准

## 范围

- **TK-032 倾诉师目录（API-LISTEN-01/02）**：`listen/ListeningCatalogService`：可见口径（账号 ACTIVE + 姓名非空 + `switch_listen=1` + work_status∈ONLINE/BUSY + REAL_NAME 与 LISTENER 双认证 APPROVED，取同类型最新一条）；列表筛选/排序（COMPREHENSIVE/RECOMMEND 综合、PRICE_ASC/DESC 按最低上架包价、RATING_DESC）、gender、ageRange、specialties 多选任一命中；`cursor=l:<offset>` PAGE_SIZE=10（非法 400「cursor 不合法」）；详情聚合上架服务包（`isWelfare`）、APPROVED 证书（label 映射）、评价整包（复用 `OrderEvaluationService.list`）；不可见/不存在 400「倾诉师不存在」；responseRate、welfareCount 派生口径
- **TK-033 发起倾听订单（API-LISTEN-03）**：`listen/ListeningOrderService.createOrder`：packageId/serviceMode 校验（TEXT/VOICE/VIDEO）；包不存在/下架 400 `ORDER_PRODUCT_UNAVAILABLE`；`Idempotency-Key` → `listen:{userId}:{key}`（≤128，命中复用同一订单）；倾听师离线/忙碌 409 `ORDER_STATE_CONFLICT`；0 元公益包直接 `PENDING_SERVE` + 写支付流水 NEW→PENDING_SERVE（CREATE_FREE）+ 立即派单（60 秒超时）+ 通知倾听师 `LISTENING_DISPATCH`；付费包 `PENDING_PAY`（15 分钟）+ 流水 NEW→PENDING_PAY（CREATE_PAY），不派单；订单快照（productName/priceCent/durationMin/serviceMode/commissionRateBp=2000/refundRule/specialRules）；orderNo=`LS`+yyyyMMdd+6 位；`OrderPaidHook.afterPaid`（`PaymentService` 9 参构造接线）支付回调成功后派单
- **TK-034 派单记录与接单（API-LISTEN-04/05）**：`dispatchRecords`（非倾听师 403「当前账号不是倾听师」；status 中文/枚举/ALL；cursor=`d:<offset>`；按 id DESC 分页；聚合派单/订单/用户；canAccept=WAITING 且未超时且订单 PENDING_SERVE）；`accept()`（不存在 400；非本派单倾听师 403「无权接单该派单」；WAITING 且已超时先 failTimeout 再 409「派单已超时失败」；其他状态 409；订单非 PENDING_SERVE 409「订单当前不可接单」；CAS 成功：派单 ACCEPTED + 订单 SERVING + 创建 ORDER 会话（SERVING、started_at、base_duration_sec=durationMin×60、read_only=false）+ 状态流水 LISTENING_ORDER/DISPATCH_RECORD + 通知用户 `LISTENING_ACCEPTED`；返回 conversationId、baseDurationSec、canEnterSession=true）
- **TK-035 派单超时（dispatchTimeoutJob）**：`scanDispatchTimeouts`：WAITING 且 timeout_at≤now（≤200/批）；付费→`RefundService.fullRefund`（DISPATCH_TIMEOUT / PLATFORM / 幂等键 `refund:{orderId}:DISPATCH_TIMEOUT`）：退款成功→订单 REFUNDED + 流水 LISTENING_ORDER PENDING_SERVE→REFUNDED（DISPATCH_TIMEOUT_REFUND）+ 派单 FAILED_TIMEOUT + 通知 `LISTENING_DISPATCH_TIMEOUT`「接单超时，已自动退款」；退款失败→订单 CANCELED（退款处理中）；0 元包→订单 CANCELED（DISPATCH_TIMEOUT）+ 派单 FAILED_TIMEOUT + 通知「接单超时」；重复扫描幂等
- **复用改造**：`OrderService.cancel`（LISTENING 仅 PENDING_PAY 可取消）、`scanPayTimeouts` 支持 LISTENING；`OrderQueryService.list/detail` LISTENING 分支（tabs/counts、五步进度、取消策略）；`OrderEvaluationService` LISTENING 分支（refType/entityType=LISTENING_ORDER，评价期超时扫描含 LISTENING）；`EndService` 允许倾听双方结束，用户结束额外通知倾听师 `SERVICE_ENDED_BY_USER`；`ImMapper.insertServingOrderConversation`；`CounselorRow/Mapper` 扩展字段；`OrderMapper.markListeningPaid/Serving/Refunded`、`listListeningByUser/Counselor`；`PaymentService` 9 参构造 + `OrderPaidHook`
- **持久化**：`V8__zhishan_listening.sql`：`counselor` 增 `age_range`/`education`；新建 `listening_package`（idx `(counselor_id,status,price_cent)`）；新建 `dispatch_record`（生成列 `waiting_order_id` + `uk_dispatch_waiting_order` 活跃派单唯一 + 索引 `(order_id,status)`/`(counselor_id,status,id)`/`(status,timeout_at)`）
- **装配**：`ListeningController`（5 个 operation，路径与 API-001 一致）；`ZhishanListenConfiguration`（commission-rate-bp=2000、pay-timeout-minutes=15、dispatch-timeout-seconds=60，SystemUTC 时钟）
- **测试**：新增 `com.ruoyi.zhishan.m6`：`ListenFakes`、`M6TestStack` + `ListeningCatalogServiceTest`(2)、`ListeningOrderServiceTest`(10)、`ListeningHttpControllersTest`(4) + `ListenPersistenceIT`(1，真实 MySQL/Redis/Flyway V1→V8/HTTP + 落库断言)；`scripts/verify-l3.sh`、`.github/workflows/m0-smoke.yml` 纳入 M6 测试类与 ListenPersistenceIT；全量 70 类 432 tests

## 非目标

- 不建钱包/结算账本/佣金入账（TK-036~037）；`commission_rate_bp` 仅写入快照
- 不提供倾听师服务包维护 HTTP 接口、倾听师 ageRange/education 编辑接口（后续管理端/资料编辑承接）
- 不做倾听订单专属支付回调通道（复用 M2 `PaymentService` 回调验签/幂等）
- 不新增推送通道（仅 `notification` 站内表）
- 不改冻结文档口径（API-001、SDD、DATA-001、ERROR-CODES-001、MATRIX 均未改；新增错误码 0；差异登记 DCF-010）

## 交付物

| 路径 | 说明 |
| --- | --- |
| `backend/ruoyi-admin/src/main/resources/db/migration/V8__zhishan_listening.sql` | V8 迁移（counselor 扩展列 + listening_package + dispatch_record） |
| `backend/ruoyi-admin/src/main/java/com/ruoyi/zhishan/listen/{ListeningPackageRow,DispatchRecordRow,ListeningQuery,ListeningCatalogService,ListeningOrderService,ListeningController,ZhishanListenConfiguration}.java`、`listen/mapper/ListenMapper.java` | 倾听行对象、服务、控制器、配置、Mapper |
| `backend/ruoyi-admin/src/main/java/com/ruoyi/zhishan/order/{OrderPaidHook,PaymentService,OrderService,OrderQueryService,OrderRow}.java`、`order/mapper/OrderMapper.java`、`order/ZhishanM2Configuration.java` | 支付钩子、倾听分支订单取消/超时/列表/详情 |
| `backend/ruoyi-admin/src/main/java/com/ruoyi/zhishan/evaluation/OrderEvaluationService.java`、`serving/{ServiceTimerService,ZhishanServingConfiguration}.java`、`im/mapper/ImMapper.java`、`counselor/{CounselorRow,mapper/CounselorMapper}.java` | 倾听评价复用、结束通知、会话写入、咨询师扩展字段 |
| `backend/ruoyi-admin/src/test/java/com/ruoyi/zhishan/m6/*.java`、`s3/S3Fakes.java`、`m2/M2Fakes.java`、`m3/ImFakes.java`、`m4/M4TestStack.java` | M6 测试栈与 Fake 同步 |
| `scripts/verify-l3.sh`、`.github/workflows/m0-smoke.yml` | L3 与 CI 纳入 M6 测试类与 ListenPersistenceIT |
| `docs/99-assets/evidence/EVD-153/` | 证据 |
| `docs/execution/decisions.md` DCF-010 | 差异口径登记 |

## 验收命令

```bash
./scripts/verify-all.sh
cd backend && ZHISHAN_S1_IT=true mvn -q -o -pl ruoyi-admin -am -Dtest=ListenPersistenceIT -Dsurefire.failIfNoSpecifiedTests=false test
```

## 结果

- EVD-153：全量 70 类 432 tests 0 failures；L3 `AuthPersistenceIT` 1/1 + `S3PersistenceIT` 2/2 + `S4PersistenceIT` 2/2 + `M2PersistenceIT` 2/2 + `ImPersistenceIT` 2/2 + `ServingPersistenceIT` 1/1 + `EvaluationPersistenceIT` 1/1 + `ListenPersistenceIT` 1/1；`VERIFY_ALL_PASS`
- TK-032 / TK-033 / TK-034 / TK-035 → 已完成
- M6（倾听）收口；下一步钱包（TK-036~037）→ 通知 → 测评 → 内容 → 管理端 → E2E/合规
