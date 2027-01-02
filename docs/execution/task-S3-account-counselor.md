---
project_id: zhishanxinli-v2
doc_id: TASK-S3-ACCOUNT-COUNSELOR
doc_type: TASK-CARD
spec_version: 1.1.0
status: 草稿
owner: 技术负责人
updated_at: 2026-12-27
changelog:
  - 1.1.0 | 2026-12-27 | 建立 S3 账号与咨询师任务卡：TK-007 个人资料/账号设置/注销、TK-008 咨询师登录与六类认证提交及审核、TK-009 专业信息/执业档案/相册、TK-010 工作台/工作状态三开关/聊天设置
---

# 任务卡 S3 · 账号与咨询师（TK-007 / TK-008 / TK-009 / TK-010）

- 关联：计划 `docs/execution/plan-next-phase-2026-12-27.md` §3 S3；TK-007、TK-008、TK-009、TK-010；API-001 API-USER-01/02、API-COUNSELOR-06/07/08/12/13/14；TC-005、TC-006、TC-044–047、TC-090、TC-091、TC-096–098；EVD-147；spec_version 1.1.0
- 依赖：EVD-145（S1 持久化基线）、EVD-146（S2 地基）
- 事实源：API-001 为唯一契约事实源（DCF-002）；运行期表/列扩展以 V2 迁移为实库事实源（DCF-004）

## 范围

- **TK-007**：`GET/PATCH /api/v1/app/users/me`（昵称/头像/性别/年龄段/城市；手机号仅脱敏回显）；`POST /api/v1/app/users/me/cancel`（二次确认；未完成订单拦截 400「存在未完成订单，暂不能注销」；注销日志 `account_cancel_log`；清除 `phone_cipher`/`wechat_open_id`/头像、昵称置「已注销用户」、保留 `phone_hash`；用户级 token 失效水位 Redis `zhishan:token:user-revoked-before:<uid>`，旧 token 立即 403，同手机号再登录 403 `AUTH_ACCOUNT_CANCELED`）
- **TK-008**：咨询师与用户共用账号（API-AUTH-02 登录，token role 仍 `USER`），`/api/v1/app/counselor/**` 按 token userId 懒建档；`GET/POST /api/v1/app/counselor/certifications` 六类认证（`REAL_NAME` 实名 + `PUBLIC_WELFARE` / `LISTENER` / `COUNSELOR` / `SUPERVISOR` / `PSYCHIATRIST` 5 类职业）；实名身份证号 AES-256-GCM 密文（`idNumberCipher`，`v1:` 前缀）+ `idNumberMasked`，不落明文；提交生成 `review_task`；审核动作 `approve/reject`（service 层，乐观锁；重复审核 409 `REVIEW_STATE_CONFLICT`；驳回无原因 400 `REVIEW_REASON_REQUIRED`；写 `review_log`）；`canListProduct = canReceiveDispatch = 实名 APPROVED && 任一职业认证 APPROVED`
- **TK-009**：`GET/PATCH /api/v1/app/counselor/profile`，13 个分类（10 专业模块 `QUALIFICATION/SPECIALTY/EDUCATION/HONOR/TRAINING/CONSULTING_EXPERIENCE/SUPERVISION/WORK_EXPERIENCE/PERSONAL_EXPERIENCE/PATENT` + 3 执业档案 `PRACTICE_INTRO/PRACTICE_BASIC/PRACTICE_TITLES`）；`SPECIALTY`/`PRACTICE_INTRO` 免审直接 APPROVED，其余提交 PENDING；`PENDING` 不可改（400），`APPROVED/REJECTED` 修改后回 PENDING；通过后回写 `counselor.specialties` / `title_tags` / `name` / `avatar` / `bio`；完成度 = 非 REJECTED 模块数 ×10（仅 10 个专业模块）；统计仅计 APPROVED 条目，平台服务时长 S3 返回 0；`GET/POST/DELETE /api/v1/app/counselor/albums`（POST body `action`: `add`（默认/批量 `items`）/`sort`/`setCover`/`updateTitle`；DELETE 支持 body `{ids}` 或 query `ids=`；删封面自动回退第一张；越权 403）
- **TK-010**：`GET /api/v1/app/counselor/workbench`（greeting、三开关、accepting、certification、metrics 3 项 value/rank=null、today.todayIncomeCent/todayIncomeYuan、todos、entries 按开关过滤、commonFunctions 7 项、chatSettings）；`PATCH /api/v1/app/counselor/work-status`（`workStatus` ONLINE/BUSY/OFFLINE + 三开关，至少一项）；`PATCH /api/v1/app/counselor/chat-settings`（`presaleEnabled`/`messageNotify`）；今日预计收益 = `service_order` 当日（Asia/Shanghai）已支付 `CONSULT` 且排除 `CANCELED`/`REFUNDED` 的 `counselor_income_cent` 汇总
- **持久化**：`V2__zhishan_s3_account_counselor.sql`（`counselor.message_notify`；`counselor_cert` 审核列+索引；新建 `counselor_profile_item`、`review_task`、`review_log`、`counselor_album`、`account_cancel_log`）
- **测试**：新增 6 个 L1 类 32 tests + `S3PersistenceIT` 2 tests；全量 48 类 259 tests；`scripts/verify-l3.sh` 与 CI 纳入 S3 测试类

## 非目标

- 不做管理员审核 HTTP 接口（属后续管理端 TK；审核动作在 service 层已实现并有测试）
- 不真实计算工作台 3 项指标（依赖订单/IM/评价模块，value/rank 返回 null）与平台服务时长（依赖计时模块，返回 0）
- 不改登录角色模型（咨询师不单独发角色 token）
- 不改冻结文档口径（API-001、SDD、DATA-001、ERROR-CODES-001、MATRIX 均未改；差异登记 DCF-004）
- 不把既有业务切片切到 `StateMachineService`（留待 S4 对应模块）

## 交付物

| 路径 | 说明 |
| --- | --- |
| `backend/ruoyi-admin/src/main/resources/db/migration/V2__zhishan_s3_account_counselor.sql` | V2 迁移 |
| `backend/ruoyi-admin/src/main/java/com/ruoyi/zhishan/account/*.java`、`account/mapper/*.java` | TK-007 资料/注销 + Mapper |
| `backend/ruoyi-admin/src/main/java/com/ruoyi/zhishan/counselor/*.java`、`counselor/mapper/*.java` | TK-008/009/010 服务、控制器、行对象、Mapper、`ZhishanS3Configuration` |
| `backend/ruoyi-admin/src/main/java/com/ruoyi/zhishan/common/JsonUtil.java`、`common/web/WebSupport.java` | Jackson 工具与 Web 公共支撑 |
| `backend/ruoyi-admin/src/main/java/com/ruoyi/zhishan/auth/AppUser.java`、`auth/mapper/*`、`common/auth/AppTokenService.java`、`TokenRevocationStore.java`（及 Redis/InMemory 实现） | 资料列扩展；令牌 5 段载荷（增 `iat`）与用户级失效水位 |
| `backend/ruoyi-admin/src/test/java/com/ruoyi/zhishan/s3/*.java` | 6 个 L1 测试类 + `S3PersistenceIT` + 测试栈 `S3TestStack`/`S3Fakes` |
| `scripts/verify-l3.sh`、`.github/workflows/m0-smoke.yml` | L3 与 CI 纳入 S3 测试类 |
| `docs/99-assets/evidence/EVD-147/` | 证据 |
| `docs/execution/decisions.md` DCF-004 | 差异口径登记 |

## 验收命令

```bash
./scripts/verify-all.sh
cd backend && ZHISHAN_S1_IT=true mvn -q -o -pl ruoyi-admin -am -Dtest=S3PersistenceIT -Dsurefire.failIfNoSpecifiedTests=false test
```

## 结果

- EVD-147：全量 48 类 259 tests 0 failures；L3 `AuthPersistenceIT` 1/1 + `S3PersistenceIT` 2/2；`VERIFY_ALL_PASS`
- TK-007 / TK-008 / TK-009 / TK-010 → 已完成