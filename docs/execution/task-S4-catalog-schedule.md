---
project_id: zhishanxinli-v2
doc_id: TASK-S4-CATALOG-SCHEDULE
doc_type: TASK-CARD
spec_version: 1.1.0
status: 草稿
owner: 技术负责人
updated_at: 2026-12-27
changelog:
  - 1.1.0 | 2026-12-27 | 建立 S4 商品与排期任务卡（M1 收口）：TK-011 咨询师列表/搜索/搜索历史/热门搜索/关注、TK-012 咨询师详情、TK-013 咨询商品与上下架审核、TK-014 可约时间/日程/特殊约定、TK-015 售前私聊
---

# 任务卡 S4 · 商品与排期（TK-011 / TK-012 / TK-013 / TK-014 / TK-015）

- 关联：计划 `docs/execution/plan-next-phase-2026-12-27.md` §3 S4；TK-011、TK-012、TK-013、TK-014、TK-015；API-001 API-COUNSELOR-01..05/09/10/11/15、API-PRODUCT-01/02、API-PRESALE-01；TC-007、TC-008、TC-048–054、TC-088、TC-092；EVD-148；spec_version 1.1.0
- 依赖：EVD-145（S1 持久化基线）、EVD-146（S2 地基）、EVD-147（S3 账号与咨询师）
- 事实源：API-001 为唯一契约事实源（DCF-002）；运行期表/列扩展以 V3 迁移为实库事实源（DCF-005）

## 范围

- **TK-011**：`GET /api/v1/app/counselors`（筛选：城市/分类/价格区间/咨询方式/可约时间/评分/经验/关键词；排序 `RECOMMEND`/`PRICE_ASC`/`PRICE_DESC`/`RATING_DESC`/`EXPERIENCE_DESC`；快捷标签 `NOW_AVAILABLE`(2 小时内)/`TODAY_AVAILABLE`/`PSYCHIATRIST`/`OVERSEAS`；cursor 分页 PAGE_SIZE=10，base64 `o:<offset>`）；`GET /api/v1/app/search/counselors`（关键词脱敏；写 `search_history`）；`GET /api/v1/app/search/hot`（默认 8 词 + 用户历史）；`POST/DELETE /api/v1/app/counselors/{id}/follow`（`counselor_follow` 唯一键）；可见性口径：账号 `ACTIVE` + 实名 APPROVED + 任一职业认证 APPROVED
- **TK-012**：`GET /api/v1/app/counselors/{id}`：基础资料、`serviceExperience`（认证类型/经验年/服务人次）、tab `PROFILE`/`SERVICES`/`EVALUATIONS`/`ALBUM`、`evaluationSummary.count=null` + note（随评价模块 M2）、可约摘要 `slotLabel`（今天/明天/MM-DD HH:mm，Asia/Shanghai）、关注状态
- **TK-013**：咨询师侧 `GET/POST/PATCH /api/v1/app/counselor/products`（tab + counts；校验标题 2–50、分类、说明 ≤2000、标签 ≤5×12 字、modes ≥1、价格 100–9,999,900 分、时长 15–480；`action`：`SAVE`/`SUBMIT`/`OFF_SHELF`/`RELIST`；提交需 `certState.canListProduct` 否则 403「请先完成实名认证与职业认证后再上架商品」；PENDING 不可改、ON_SALE 需先下架；RELIST 重新走审核）；用户侧 `GET /api/v1/app/counselors/{id}/products`、`GET /api/v1/app/products/{id}`（未上架/咨询师不可见 → 409 `ORDER_PRODUCT_UNAVAILABLE`）；service 层 `approve/reject/forceOffShelf`（`review_task` bizType `PRODUCT`、`task_no=RV-`+12 位；写 `review_log`；驳回/强制下架无原因 400 `REVIEW_REASON_REQUIRED`；重复审核 409 `REVIEW_STATE_CONFLICT`）
- **TK-014**：`GET /api/v1/app/counselors/{id}/slots`（仅 `AVAILABLE` 且 ≥now；默认 30 天、上限 92 天）；`GET /api/v1/app/counselor/slots`、`POST /api/v1/app/counselor/slots`（单日/批量 ≤31 天、单日 ≤20 段、≥15 分钟、内部与 DB 重叠 400、晚于当前时间）、`DELETE /api/v1/app/counselor/slots`（ids ≤200 或 date；先全量校验：BOOKED/LOCKED → 409 `ORDER_SLOT_UNAVAILABLE`，非本人 403）；`GET /api/v1/app/counselor/schedule?month=`（`MORNING` <12 / `AFTERNOON` 12–18 / `EVENING` ≥18 分组；卡片 `topic`/`visitorNickname`/`serviceMode` 为 null + note，随订单模块 M5）；`GET/PUT /api/v1/app/counselor/agreements`（平台 2 条 `CANCEL`/`DELAY` 固定 locked「提前 24 小时协商」；自拟整体替换 ≤10 条：title ≤30 必填、content ≤300、enabled、minSessions 1–20；`checkMinSessions` 文案「该咨询师要求至少预约 N 节」）
- **TK-015**：`POST /api/v1/app/counselors/{id}/presale-session`（咨询师不可见 400、不能向自己发 400、`presaleEnabled=false` → 403「该咨询师暂未开启售前私聊」、已有 OPEN 复用、只读/ENDED → 409 `SESSION_READ_ONLY`）；service 层 `sendMessage`（参与方校验、只读/ENDED → 409、文本 1–1000、用户侧每日每会话限额默认 20 → 429 `COMMON_RATE_LIMITED` 含「上限」、seq=maxSeq+1、senderRole `USER`/`COUNSELOR`）
- **持久化**：`V3__zhishan_s4_catalog_schedule.sql`：ALTER `counselor_product`（category/min_duration_min/reject_reason/force_off_reason/sort_order/created_at + 索引）、ALTER `schedule_slot`（created_at/updated_at + 索引）；新建 `counselor_special_rule`、`counselor_follow`（uk user_id+counselor_id）、`search_history`、`conversation`、`message`（uq session_id+seq）
- **测试**：新增 5 个 L1 类 29 tests（`CounselorCatalogServiceTest` 6、`CounselorProductServiceTest` 7、`ScheduleServiceTest` 6、`PresaleChatServiceTest` 5、`S4HttpControllersTest` 5）+ `S4PersistenceIT` 2 tests；全量 53 类 288 tests；`scripts/verify-l3.sh` 与 CI 纳入 S4 测试类

## 非目标

- 不做管理员审核 / 强制下架 HTTP 接口（`POST /api/v1/admin/products/{id}/force-off-shelf` 等属 admin 模块后续 TK；审核动作在 service 层已实现并有测试/IT 覆盖）
- 不做日程卡片订单信息（`topic`/`visitorNickname`/`serviceMode` 返回 null + note，随订单模块 M5）
- 不做评价明细（`evaluationSummary.count=null` + note，随评价模块 M2）
- 不做售前消息发送 HTTP（归 IM 模块 TK-022+；服务层 `sendMessage` 已实现并 IT 验证）
- 不改冻结文档口径（API-001、SDD、DATA-001、ERROR-CODES-001、MATRIX 均未改；差异登记 DCF-005）

## 交付物

| 路径 | 说明 |
| --- | --- |
| `backend/ruoyi-admin/src/main/resources/db/migration/V3__zhishan_s4_catalog_schedule.sql` | V3 迁移 |
| `backend/ruoyi-admin/src/main/java/com/ruoyi/zhishan/catalog/*.java`、`catalog/mapper/*.java` | TK-011/012/013 服务、控制器、行对象、Mapper、`ZhishanS4Configuration` |
| `backend/ruoyi-admin/src/main/java/com/ruoyi/zhishan/schedule/*.java`、`schedule/mapper/*.java` | TK-014 可约时间/日程/特殊约定服务与控制器 |
| `backend/ruoyi-admin/src/main/java/com/ruoyi/zhishan/presale/*.java`、`presale/mapper/*.java` | TK-015 售前私聊服务与控制器 |
| `backend/ruoyi-admin/src/test/java/com/ruoyi/zhishan/s4/*.java` | 5 个 L1 测试类 + `S4PersistenceIT` + 测试栈 `S4TestStack`/`S4Fakes` |
| `scripts/verify-l3.sh`、`.github/workflows/m0-smoke.yml` | L3 与 CI 纳入 S4 测试类 |
| `docs/99-assets/evidence/EVD-148/` | 证据 |
| `docs/execution/decisions.md` DCF-005 | 差异口径登记 |

## 验收命令

```bash
./scripts/verify-all.sh
cd backend && ZHISHAN_S1_IT=true mvn -q -o -pl ruoyi-admin -am -Dtest=S4PersistenceIT -Dsurefire.failIfNoSpecifiedTests=false test
```

## 结果

- EVD-148：全量 53 类 288 tests 0 failures；L3 `AuthPersistenceIT` 1/1 + `S3PersistenceIT` 2/2 + `S4PersistenceIT` 2/2；`VERIFY_ALL_PASS`
- TK-011 / TK-012 / TK-013 / TK-014 / TK-015 → 已完成
- M1（账号与商品排期）收口