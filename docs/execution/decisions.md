---
project_id: zhishanxinli-v2
doc_id: DECISIONS-001
doc_type: EXECUTION-LOG
spec_version: 1.1.0
status: 已冻结
frozen_at: 2026-12-17
owner: 项目负责人
updated_at: 2026-12-17
changelog:
  - 1.0.0 | 2026-12-17 | 用户确认“全部按建议”：冻结 1.0.0；CLAR-029–035 已确认
  - 0.2.0 | 2026-12-17 | 第二轮：仓库接入；G3 字段级契约 / 数据清单 / PII / 迁移；WBS 闭合；api_id 回填；CI
  - 0.1.0 | 2026-12-17 | 建立执行日志文件
---
# decisions.md · DCF / ADR 登记

> 来源：AI 主文档 V3.0 §14.4（DCF）与 TDD §11（ADR）。本批无已批准 ADR；新增 DCF 必须先登记，状态未决的不得自行裁决。

## DCF-001 · T-90-01~03 一号两义（1.0.0 已按建议解决，待用户追认）

| 字段 | 内容 |
| --- | --- |
| dcf_id | DCF-001 |
| 日期 | 2026-12-17 |
| 类型 | id-conflict |
| 发现 | AI 主文档 §5.2 的 WBS 任务 T-90-01/02/03 与 §13.7「文档 / 设计专项任务」的 T-90-01/02/03 内容不同；T-90-04/05 只在 §13.7 出现 |
| 证据 | AI 主文档 XML：两处任务表；docs/06_AI自驱动与自验证开发手册_V3.0.md §9 采用 §13.7 版本 |
| 影响 | TK 登记、任务卡、PR 的 Ref、验收证据归属 |
| 建议 | 把 §13.7 五个文档/设计专项改号为 T-91-01–T-91-05（待确认）；WBS 的 T-90-01~03 保留 |
| 状态 | 已解决（1.0.0）：按建议执行；待用户追认（CLAR-029） |
| 负责人 | 技术负责人 |
| 结论 | 采纳：§13.7 五个文档/设计专项改号为 T-91-01–T-91-05；§5.2 的 T-90-01–03 恢复唯一 E2E 语义；如用户不同意可回退 |

## 其他记录

- 本轮没有修改已有架构决策（ADR）。
- 原 SDD 中提到 DCR 与主文档 DCF 用词不一致；本轮统一用 DCF（冲突）与 CR（变更）两类，不新增 DCF。


## 1.0.0 处置

- 用户 2026-12-17「继续完善全部不完整的」视为授权按建议推进 DCF-001；记录待追认。
- TK 重排为 TK-001–061；REQ 全量 WBS 任务关联（61/61）已写下。

## DCF-002 · 登录接口路径 SDD §5.1 与 API-001 不一致（2026-12-27 用户确认：以 API-001 为唯一事实源）

| 字段 | 内容 |
| --- | --- |
| dcf_id | DCF-002 |
| 日期 | 2026-12-27 |
| 类型 | contract-conflict |
| 发现 | SDD §5.1 写 `POST /api/v1/app/auth/login`，响应 `token + expiresIn + user`；API-001 的 API-AUTH-02 为 `POST /auth/login/sms`，响应字段 `accessToken + user`；旧 L2 HTTP 切片（EVD-022–025，`ZhishanAuthController`）按 SDD 使用 `/login` |
| 证据 | docs/05_SDD_系统详细设计文档_V1.0.md:352；docs/02-design/API-001.openapi.yaml:194；docs/02-design/API-001-ids.md:72 |
| 影响 | API-AUTH-02 的路径与响应字段名；TK-006 真实实现；TC-002 的 HTTP 断言 |
| 建议 | 以 API-001 为准：主路径 `/api/v1/app/auth/login/sms`，保留 `/api/v1/app/auth/login` 作为同一处理器的别名；响应 data 同时带 `token`、`accessToken`、`expiresIn`、`user` 等字段，兼容两处写法 |
| 状态 | **已确认（2026-12-27 猛爷拍板）**：以 API-001 为唯一事实源；`/login/sms` 为唯一主路径，`/login` 标注 deprecated（`@Deprecated` + SDD 注记）仅保留兼容至 M2 结束；SDD §5.1 已加口径注记；不升冻结版本号，走 CR 记录（本表） |
| 负责人 | 技术负责人 |
| 结论 | 已收口：API-001 主路径 `/api/v1/app/auth/login/sms`；兼容别名 `/api/v1/app/auth/login`（deprecated，M2 结束移除）；响应 `data` 含 `token`/`accessToken`（同值）、`expiresIn`、`isNew`、`home`、`profileGuide`、`loginLogCount`、`user{id,nickname,isNew}` |

## DCF-003 · DATA-001 DDL 与 SDD/API 认证字段口径不一致（2026-12-27，S1 实施中记录，按建议推进）

| 字段 | 内容 |
| --- | --- |
| dcf_id | DCF-003 |
| 日期 | 2026-12-27 |
| 类型 | data-schema-mismatch |
| 发现 | ① `user` 表无 `wechat_open_id` 列（API-AUTH-03 App 微信登录无账号绑定字段）；② `user` 表 `phone_hash` 无唯一键（SDD §3.2 明确「phone_hash 唯一」）；③ `user_login_log` 无 `created_at` 列（SDD §3.2 要求索引 `user_id, created_at`）；④ `consent_record.version` 为 INT NOT NULL DEFAULT 0，而 SDD §5.1 `privacyVersion` 为字符串（如 `2026-12`），且无 (user_id,doc_type,version) 唯一键（SDD §3.2 要求）；⑤ `counselor.user_id`、`counselor_cert(counselor_id,type)`、`service_order.order_no` 等 SDD 约定唯一/索引在 DDL 中缺失 |
| 证据 | docs/02-design/DATA-001-ddl.sql（user / user_login_log / consent_record / counselor / counselor_cert / service_order）；docs/05_SDD_系统详细设计文档_V1.0.md:111-123 |
| 影响 | S1 持久化写入（微信登录、登录日志、协议同意） |
| 建议 | 以 SDD §3.2/§5.1 语义为准，Flyway `V1__zhishan_m1_base.sql` 在 DATA-001 DDL 基础上做最小对齐：user 增 `wechat_open_id` + 唯一键、`uk_user_phone_hash`；user_login_log 增 `created_at` + `idx_user_login_log_user_created`；consent_record.version 改 `VARCHAR(32)` + `uk_consent_user_doc_version`；补齐 counselor / counselor_cert / service_order / schedule_slot / counselor_product / state_transition_log 的唯一键与索引。冻结文档 DATA-001-ddl.sql 不改，差异记录在本表 |
| 状态 | **已确认（2026-12-27 猛爷指示「解决这些问题，然后把这个问题先解决完了之后再推行下一个」→ 按建议实施并追认）**；S1 收尾已同步完成 `phone_cipher` 加密落库（EVD-145） |
| 负责人 | 技术负责人 |
| 结论 | `V1__zhishan_m1_base.sql` 为实库事实源；`user.phone_cipher` 写入 AES-256-GCM 密文（`v1:` 前缀，密钥 `zhishan.pii.enc-key` / 环境变量 `PII_ENC_KEY`，本地未配置时用开发默认密钥并告警），检索仍走 `phone_hash`；`user_login_log.ua` 对应 Java `userAgent` |

## DCF-004 · S3 账号与咨询师运行期表/列扩展与认证口径（2026-12-27，S3 实施中记录，按建议推进）

| 字段 | 内容 |
| --- | --- |
| dcf_id | DCF-004 |
| 日期 | 2026-12-27 |
| 类型 | data-schema-mismatch + contract-clarification |
| 发现 | ① `counselor_profile_item`、`review_task`、`review_log` 在 DATA-001 DDL 有定义但 V1 未建，S3 需要实表；`counselor` 无 `message_notify` 列、`counselor_cert` 缺审核原因码/关联原申请/通知/审核时间列、`counselor_profile_item` 缺驳回原因与时间戳、无相册表与注销日志表（API-COUNSELOR-08/13/14、API-USER-02）；② PRD 5.1「六类认证」与 TK-008「5 类职业认证」表述口径差异；③ 注销后无「用户级 token 失效」机制（原 `AppTokenService` 仅 jti 黑名单，载荷 4 段）；④ 相册排序 / 改封面 / 改标题在 API-COUNSELOR-14 仅定义 `POST /albums` 与 `DELETE /albums`，无 PATCH 子资源 |
| 证据 | docs/02-design/DATA-001-ddl.sql:48-100,547-577；docs/02-design/API-001.openapi.yaml（API-USER-02、API-COUNSELOR-06/07/08/12/13/14）；docs/01-requirements/TK-001-task-register.md:28-31；backend/ruoyi-admin/src/main/resources/db/migration/V1__zhishan_m1_base.sql |
| 影响 | S3 持久化表结构、注销会话失效、认证类型枚举与相册接口复用方式 |
| 建议 | ① 以 `V2__zhishan_s3_account_counselor.sql` 为实库事实源：ALTER `counselor` 增 `message_notify`、ALTER `counselor_cert` 补审核列与索引；按 DATA-001 定义新建 `counselor_profile_item`（含驳回列）、`review_task`、`review_log`；新建 `counselor_album`、`account_cancel_log`；冻结 DATA-001 不改，差异记本表；② 认证类型统一为「实名 `REAL_NAME` + 5 类职业（`PUBLIC_WELFARE`/`LISTENER`/`COUNSELOR`/`SUPERVISOR`/`PSYCHIATRIST`）= 六类认证」；③ 令牌载荷扩为 `uid|role|exp|jti|iat`，`TokenRevocationStore` 增用户级失效水位（Redis `zhishan:token:user-revoked-before:<uid>`，TTL=令牌有效期），注销时 `iat <= 水位` 的 token 立即失效（旧 4 段 token 需重登）；④ 相册排序 / 改封面 / 改标题复用 `POST /api/v1/app/counselor/albums`，由 body `action` 区分（`add` 默认 / `sort` / `setCover` / `updateTitle`），不新增 PATCH 路径；⑤ 咨询师与用户共用账号（token role 仍 `USER`），`/api/v1/app/counselor/**` 按 userId 懒建档 |
| 状态 | **按建议实施并追认**（2026-12-27，猛爷指示「以 API-001 为唯一事实源，按计划顺序推进」）；S3 实施记录，待猛爷复核 |
| 负责人 | 技术负责人 |
| 结论 | V2 迁移为 S3 实库事实源；认证口径 = 实名 + 5 类职业；注销保留 `phone_hash` 以拦住同手机号再登录（`AUTH_ACCOUNT_CANCELED`），清除 `phone_cipher`/`wechat_open_id`/头像，昵称置「已注销用户」，写 `account_cancel_log`；相册 `action` 复用 POST；EVD-147 |

## DCF-005 · S4 商品与排期运行期表/列扩展与模块边界口径（2026-12-27，S4 实施中记录，按建议推进）

| 字段 | 内容 |
| --- | --- |
| dcf_id | DCF-005 |
| 日期 | 2026-12-27 |
| 类型 | data-schema-mismatch + contract-clarification |
| 发现 | ① DATA-001 无 `counselor_follow`、`search_history`、`counselor_special_rule` 表，V1 未建 `conversation`/`message`；V1 的 `counselor_product` 缺 `category`/`min_duration_min`/`reject_reason`/`force_off_reason`/`sort_order`/`created_at`、`schedule_slot` 缺 `created_at`/`updated_at`（API-COUNSELOR-01..05/09/10/11/15、API-PRODUCT-01/02、API-PRESALE-01）；② `ERROR-CODES-001` 30 码无 `NOT_FOUND`，资源不存在用 `COMMON_PARAM_INVALID` 或业务码（不可约/商品不可用 `ORDER_SLOT_UNAVAILABLE`/`ORDER_PRODUCT_UNAVAILABLE`、只读会话 `SESSION_READ_ONLY`）；③ 商品审核 / 强制下架在 API-001 中 admin 路径为 `POST /admin/products/{id}/force-off-shelf`（admin 模块）；④ 日程卡片订单字段（topic/visitorNickname/serviceMode）与评价明细依赖订单 / 评价模块；⑤ 售前消息发送 HTTP 归 IM 模块 |
| 证据 | docs/02-design/API-001.openapi.yaml（/counselors、/counselors/{id}、/counselors/{id}/follow、/counselors/{id}/slots、/counselors/{id}/products、/products/{id}、/counselor/schedule、/counselor/slots、/counselor/agreements、/counselor/products、/counselors/{id}/presale-session）；docs/01-requirements/PRD-V2.0（4.3.1–4.3.4、5.7、5.14、5.15、7.1–7.2）；backend/ruoyi-admin/src/main/resources/db/migration/V1__zhishan_m1_base.sql |
| 影响 | S4 持久化表结构、商品状态机口径、日程/评价/售前模块边界 |
| 建议 | ① 以 `V3__zhishan_s4_catalog_schedule.sql` 为实库事实源：ALTER `counselor_product` / `schedule_slot` 补列与索引；新建 `counselor_special_rule`、`counselor_follow`（uk user_id+counselor_id）、`search_history`、`conversation`、`message`（uq session_id+seq）；冻结 DATA-001 不改，差异记本表；② 商品生命周期：`DRAFT → PENDING_REVIEW → ON_SALE / OFF_SHELF / REJECTED`；`ON_SALE` 需先下架才能改；`RELIST` 重新走审核；提交上架需 `certState.canListProduct`；审核动作（approve/reject/forceOffShelf）在 service 层实现（`review_task` bizType `PRODUCT`、写 `review_log`），admin HTTP 属后续 TK；③ 售前每日每会话条数默认 20，可配 `zhishan.presale.daily-message-limit`（IT 用 3 验证）；④ 日程卡片 `topic`/`visitorNickname`/`serviceMode` 返回 null + note 待订单模块（M5）；`evaluationSummary.count=null` + note 待评价模块（M2）；⑤ 售前 `sendMessage` 为 service 层（HTTP 归 IM TK-022+）；⑥ 快捷标签 `NOW_AVAILABLE` = 2 小时内；热门搜索默认 8 词；`category` 入参用于困扰/擅长筛选；资源不存在用 `COMMON_PARAM_INVALID` / 业务码，不新增错误码 |
| 状态 | **按建议实施**（2026-12-27，猛爷指示「以 API-001 为唯一事实源，按计划顺序推进」「全部开发完再汇报」）；S4 实施记录，待猛爷复核 |
| 负责人 | 技术负责人 |
| 结论 | V3 迁移为 S4 实库事实源；商品审核/强制下架 service 层实现（HTTP 属 admin TK）；日程/评价占位字段返回 null + note；售前消息发送 HTTP 归 IM；EVD-148 |

## DCF-006 · M2 订单/支付/退款运行期表/列扩展、支付回调公开路径与状态口径（2026-12-28，M2 实施中记录，按建议推进）

| 字段 | 内容 |
| --- | --- |
| dcf_id | DCF-006 |
| 日期 | 2026-12-28 |
| 类型 | data-schema-mismatch + contract-clarification |
| 发现 | ① DATA-001 定义的 `order_snapshot` / `order_appointment` / `payment_record` / `payment_callback_log` / `refund_order` / `notification` 在 V1 未建，`service_order` 缺 `contact_name`/`question_desc`/`cancel_reason_code`/`idempotency_key`/`created_at`/`updated_at`（API-ORDER-01..08、API-PAY-01）；② API-PAY-01 支付回调由第三方渠道服务器调用，无用户 token，`AuthContextFilter` 默认对非公开 `/api/v1/**` 返回 403；③ SDD §4.1 状态机表 `PENDING_CONFIRM` 仅有咨询师确认 / 拒单 / 超时，无用户取消事件，TC-022 只定义「待咨询且距开始不足 24h 需协商」，未定义待确认阶段的用户取消；④ 咨询师视角列表二级 tab「待确认」与一级 tab `PENDING_CONFIRM` 同名，需明确计数口径；⑤ 本地无微信/支付宝商户能力，无法真实下单与验签 |
| 证据 | docs/02-design/API-001.openapi.yaml（API-ORDER-01..08、API-PAY-01）；docs/05_SDD_系统详细设计文档_V1.0.md §4.1（L292-308）、§7 定时任务、§9 配置；docs/03-quality/TC-001-acceptance-cases.md（TC-009~015、TC-021、TC-022、TC-093、TC-094）；backend/ruoyi-admin/src/main/resources/db/migration/V1__zhishan_m1_base.sql |
| 影响 | M2 持久化表结构、支付回调鉴权、订单取消口径、列表计数、本地验证方式 |
| 建议 | ① 以 `V4__zhishan_m2_order_payment_refund.sql` 为实库事实源：ALTER `service_order` 补 6 列 + uk `idempotency_key` + 索引 `(status,pay_expire_at)`/`(status,paid_at)`；新建 `order_snapshot`（uk order_id）、`order_appointment`（uk order_id+seq）、`payment_record`（uk payment_no/channel_trade_no/idempotency_key）、`payment_callback_log`（uk channel+callback_no）、`refund_order`（uk refund_no/idempotency_key）、`notification`；ALTER `conversation` 增 uk `order_id`；冻结 DATA-001 不改，差异记本表；② `AuthContextFilter` 放行 `/api/v1/payments/callback/` 前缀，以 `PaymentSigner` HMAC-SHA256（canonical `channel|paymentNo|channelTradeNo|tradeState|amountCent`，密钥 `zhishan.payment.callback-secret`，本地默认 `zhishan-local-pay-secret`、IT 用 `s1-it-pay-secret`）作为身份校验；③ 退款网关本地 `MockRefundGateway`（同步受理成功，`channelRefundNo=CHNRF-`+refundNo）；真实微信/支付宝下单与验签在渠道接入时替换实现；④ 待确认阶段用户不可自助取消：`cancel()` 返回 409 `ORDER_STATE_CONFLICT`「订单待咨询师确认，暂不支持自助取消；如需取消请联系客服」，`cancelPolicy.selfCancelAllowed=false`，详情 `permissions.canCancel=false`；待咨询阶段 `now <= 最早有效预约开始 - 24h` 可自助取消并全额退款（责任 PLATFORM，幂等键 `refund:{orderId}:CANCEL`）；不足 24h 409 含「24 小时/协商/客服」；⑤ 咨询师列表 `subCounts`/`subTab=PENDING_CONFIRM` 同时计入 `status=PENDING_CONFIRM` 的待确认订单与待咨询下预约待确认的订单，列表项 `subStatus` 仍按待咨询服务口径返回；⑥ 回调原始日志（验签失败/金额不符/成功/关单后到账/重复）以独立新事务 `PROPAGATION_REQUIRES_NEW` 落库，避免异常回滚丢失审计；⑦ 超时参数按 SDD §9 默认：支付 15 分钟、确认 24 小时、免费取消 24 小时、平台佣金 2000bp；`scanPayTimeouts()`/`scanConfirmTimeouts()` 已实现并 L1+L3 验证，调度触发随 `DeterministicScheduler` 接线；⑧ 拒绝 `PENDING_CONFIRM` 之外的确认/拒单/追加预约均 409 `ORDER_STATE_CONFLICT`，资源不存在用 `COMMON_PARAM_INVALID`，不新增错误码 |
| 状态 | **按建议实施**（2026-12-28，猛爷指示「以现在目前的 API-001 为唯一事实源，按顺序直接推进计划」「全部开发完再汇报」）；M2 实施记录，待猛爷复核 |
| 负责人 | 技术负责人 |
| 结论 | V4 迁移为 M2 实库事实源；支付回调公开 + HMAC 验签 + Mock 退款网关；待确认阶段用户不可自助取消；回调日志独立事务落库；定时扫描 service 已实现；EVD-149 |

## DCF-007 · M3-IM 运行期表/列调整、消息分页与会话口径（2026-12-28，IM 实施中记录，按建议推进）

| 字段 | 内容 |
| --- | --- |
| dcf_id | DCF-007 |
| 日期 | 2026-12-28 |
| 类型 | data-schema-mismatch + contract-clarification |
| 发现 | ① DATA-001/V3 中 `message.client_msg_id` 为 BIGINT，而 API-SESSION-04 入参 `clientMsgId` 为客户端字符串幂等键（如 `c-123`），且缺会话内唯一键；`message_read` 表在 DATA-001 有定义但 V3 未建（API-SESSION-06 标记已读 / 未读数）；② API-001 的 IM 6 个 op 为 `index-only-draft`（仅摘要），消息列表分页方向（cursor / seq / limit）与返回字段未细化；③ 撤回审计无专表；④ SDD §8 建议的「消息发送每用户每秒 3 条」限流尚无中间件依赖；⑤ 订单会话 PENDING（服务尚未开始）阶段是否可发消息：PRD 7.3 为「仅展示预约信息与『服务尚未开始』」且 TC-037/TC-040 要求服务时段外拒绝；⑥ 售前私聊消息既有 `PresaleChatService.sendMessage`（S4 服务层）与 IM 发送接口 API-SESSION-04 并存 |
| 证据 | docs/02-design/API-001.openapi.yaml（API-SESSION-01..06）；docs/05_SDD_系统详细设计文档_V1.0.md §4.3（L322-328）、§5.3（L398-413）、§7、§8、§9；docs/03-quality/TC-001-acceptance-cases.md TC-034~TC-037；docs/02-design/DATA-001-ddl.sql（message_read L322）；backend/ruoyi-admin/src/main/resources/db/migration/V3__zhishan_s4_catalog_schedule.sql |
| 影响 | IM 持久化表结构、消息分页与字段口径、撤回审计、售前/订单会话发送守卫 |
| 建议 | ① 以 `V5__zhishan_im_session_message.sql` 为实库事实源：`message.client_msg_id` 改 `VARCHAR(128) NULL` + 唯一键 `uq_message_client(session_id, client_msg_id)`；新建 `message_read`（唯一 `uk_message_read_session_user(session_id, user_id)`，`last_read_seq` 只增不减，写入 `ON DUPLICATE KEY UPDATE last_read_seq = GREATEST(...)`）；冻结 DATA-001 不改，差异记本表；② 消息列表：默认返回最新 `limit` 条（默认 20、最大 50）按 seq 升序；`cursor=m:<seq>` 取更早消息（降序取再升序返回）；`seq=<n>` 为增量拉取（seq 之后升序，用于弱网重连补偿）；`nextCursor=m:<最小seq>`（有更早时）；返回 `sessionId/items/total/limit/latestSeq/hasMore/nextCursor`；消息视图含 `messageId/sessionId/seq/senderId/senderRole/type/recalled/content/displayText/clientMsgId/createdAt/recalledAt/duplicate`；③ 撤回：仅发送者、2 分钟内（`zhishan.im.recall-minutes` 默认 2）、仅 TEXT/IMAGE/VOICE；`recalled_at` 置位保留原文，对外 `content=null`、`displayText=对方撤回了一条消息`；审计复用 `state_transition_log`（`entity_type='MESSAGE'`、`SENT→RECALLED`、`reason='RECALL'`），重复撤回幂等不重复留痕；④ 会话列表：`GET /sessions?type=ORDER|PRESALE|ALL&cursor=s:<offset>`，`PAGE_SIZE=20`，当前账号作为用户（`user_id`）与咨询师（`counselor_id=本人档案`）的全部会话，按 `updated_at DESC, id DESC`；返回 `items/total/nextCursor/pageSize/type/counts{ORDER,PRESALE}/unreadTotal`；会话项含 `sessionId/type/typeLabel/title/avatar/peerRole/peer/viewerRole/status/statusLabel/readOnly/remainingSec/unread/lastReadSeq/lastMessage/lastMessageAt/inputEnabled/inputDisabledReason/order`；⑤ 会话详情（API-SESSION-02）：仅参与方可见（非参与方 403 `AUTH_FORBIDDEN`，不存在 400 `COMMON_PARAM_INVALID`），在会话项基础上补 `recallMinutes/latestSeq/totalMessages/unsupportedMessageTypes` 与订单摘要（`orderNo/status/statusLabel/subStatus/serviceMode/serviceModeLabel/productTitle/durationMin/quantity/appointment/remainingSec`）；`remainingSec`：订单会话 SERVING 且 `started_at` 非空 = `max(0, base_duration_sec + extra_duration_sec − 已用秒)`（base 缺省回退订单快照 `duration_min×60`），PENDING 为 null，ENDED/只读为 0，售前私聊恒为 null；⑥ 发送守卫：非参与方 403 → 只读/ENDED 409 `SESSION_READ_ONLY` → 订单会话非 SERVING 409 `CALL_OUTSIDE_SERVICE`（PENDING 阶段仅可查看预约信息，不可发消息）；售前 OPEN 可发；售前用户侧每日每会话 TEXT 上限沿用 DCF-005 默认 20（`zhishan.presale.daily-message-limit`，按 `sender_role='USER' AND type='TEXT'` 计数），超出 429 `COMMON_RATE_LIMITED`；⑦ 发送幂等：`clientMsgId`（缺省取 `Idempotency-Key` 请求头）会话内唯一，重发返回首次结果 `duplicate=true` 不产生第二条；`seq=MAX(seq)+1`，唯一键冲突重试至多 3 次；⑧ 消息类型：用户/咨询师可发 TEXT（1–1000 字，trim 后存储）、IMAGE（`content.urls` 1–9 张 http(s) URL，存 JSON）、VOICE（`content.url` + `durationSec` 1–60 秒，存 JSON）；CALL_RECORD/ORDER_CARD/SYSTEM_TIP 仅系统写入，发送接口拒绝；图片/语音仅校验 URL 前缀与长度（媒体上传模块未建）；⑨ 限流「每用户每秒 3 条」本轮未实现（无 Redis 限流中间件接线，已于 dev-log 记为待办）；售前 `PresaleChatService.sendMessage` 保留为 S4 服务层实现（其 `openSession` 与 IM 读取同一 `conversation`/`message` 表，V5 后 `client_msg_id` 可空兼容），IM 控制器统一承载 HTTP 发送；⑩ 不新增错误码（沿用 SESSION_READ_ONLY/CALL_OUTSIDE_SERVICE/MESSAGE_RECALL_EXPIRED/COMMON_RATE_LIMITED 等 30 码） |
| 状态 | **按建议实施**（2026-12-28，猛爷指示「以现在目前的 API-001 为唯一事实源，按顺序直接推进计划」「继续开发直到所有需求全部开发完整」）；M3-IM 实施记录，待猛爷复核 |
| 负责人 | 技术负责人 |
| 结论 | V5 迁移为 M3-IM 实库事实源；消息 `client_msg_id VARCHAR(128)` + `uq_message_client`；新建 `message_read`；撤回审计落 `state_transition_log`；订单 PENDING 阶段拒发（CALL_OUTSIDE_SERVICE）；消息分页 cursor/seq/limit 口径如上；每用户每秒 3 条限流未实现记待办；EVD-150 |

## DCF-008 · M4 在线服务运行时表/列、RTC 凭证、冲突错误码与加时费用口径（2026-12-28，M4 实施中记录，按建议推进）

| 字段 | 内容 |
| --- | --- |
| dcf_id | DCF-008 |
| 日期 | 2026-12-28 |
| 类型 | data-schema-mismatch + contract-clarification |
| 发现 | ① DATA-001 定义的 `call_record` / `extra_time_request` / `counseling_record` 在 V1 未建，`conversation` 缺剩余 5 分钟提醒防重列；② API-001 未定义真实 RTC 厂商/凭证格式，本地无 RTC 服务；③ API-SESSION 组 `x-error-codes` 未列 `ORDER_STATE_CONFLICT`（通话状态非法迁移），同订单活跃通话冲突无专用码；④ 加时费用（15/30 分钟）与佣金/结算关系未定，无独立费用流水表；⑤ API-001 无手动「开始咨询」接口，服务开始时机（预约到点）与到期、提醒由 SDD §7 定时任务 + 接口懒校验支撑；⑥ 通话/加时/剩余提醒是否发推送未明确；⑦ `counseling_record` 无唯一键，同预约重复提交需应用层防重；⑧ `ImSessionService` 列表/详情在 M4 前不触发计时状态变更 |
| 证据 | docs/02-design/API-001.openapi.yaml（API-SESSION-07..13、API-ORDER-09..10）；docs/05_SDD_系统详细设计文档_V1.0.md §4.3（L322-328）、§7 任务表、§9 配置表；docs/02-design/DATA-001-ddl.sql L332/L348/L360；docs/01-requirements/PRD-V2.0 7.4 / 7.5 / 7.6、5.4.3；docs/03-quality/TC-001-acceptance-cases.md TC-038~040；backend/ruoyi-admin/src/main/resources/db/migration/V1__zhishan_m1_base.sql |
| 影响 | M4 持久化表结构、RTC 凭证、活跃通话冲突/状态冲突错误码、加时计费口径、定时任务接线、IM 读取懒校验 |
| 建议 | ① 以 `V6__zhishan_service_runtime.sql` 为实库事实源：ALTER `conversation` 增 `remaining_notified TINYINT(1)`；新建 `call_record`、`extra_time_request`（含 `created_at`）、`counseling_record`（字段名与 DATA-001-ddl 对齐，均 NOT NULL 兜底 + 索引；`counseling_record` 不建唯一键，应用层按 `(order_id, appointment_id)` 查重）；冻结 DATA-001 不改，差异记本表；② RTC 适配层本地以 mock 凭证实现：`rtcToken="mock-rtc-{callId}-{userId}"`，返回 `ringTimeoutSeconds`（`zhishan.call.ring-timeout-seconds` 默认 60）与 `expiresAt`；真实厂商 SDK/凭证在渠道接入时替换实现；③ 同订单同刻仅 1 路活跃通话（RINGING/ACCEPTED），冲突用 429 `COMMON_RATE_LIMITED`「当前已有进行中的通话，请稍后再试」（若既有 RINGING 已超时先转 MISSED）；通话状态非法迁移用 409 `ORDER_STATE_CONFLICT`（枚举已登记，契约检查只校验已登记码）；不新增错误码（30 码不变）；④ 加时仅 15/30 分钟两档（`minutes ∈ {15,30}`，否则 400 `COMMON_PARAM_INVALID`），默认单价 1500 分/15 分钟（`zhishan.extra-time.price-per-15min-cent` 可配），`amount_cent = 单价 × (minutes/15)`；响应超时 120 秒（`zhishan.extra-time.response-timeout-seconds`）；费用仅记 `extra_time_request.amount_cent`，不建独立费用流水表，支付/结算/佣金随 M5 评价结算承接；⑤ 服务开始仅自动触发（预约到 `start_at` 时：`serviceStartJob` 扫描 + 接口读取懒校验 `ServiceTimerService.refresh`），不提供手动「开始咨询」接口；开始写 `started_at=预约 start_at`、`base_duration_sec=快照 duration_min×60`（缺省回退预约时段时长，再缺省 50 分钟）；到期 = `started_at + base + extra + grace`（`zhishan.service.grace-seconds` 默认 5）；剩余 ≤300 秒一次 5 分钟提醒（`conversation.remaining_notified` 会话级防重）；到期 `TIME_EXHAUSTED` 自动结束；⑥ 通话/加时/剩余提醒仅写会话内 `SYSTEM_TIP`，不发站外推送；`notification` 仅 SERVICE_END / SERVICE_ENDED；⑦ 结束服务：`/sessions/{id}/end` 仅 ORDER 会话、CONSULT 仅咨询师、`endReason ∈ COUNSELOR_ENDED/USER_ENDED` 调 `finishService`；`/consult-orders/{id}/records` 仅本单咨询师，订单须 `PENDING_CONSULT` 或 `PENDING_EVALUATE`（否则 409 `ORDER_STATE_CONFLICT`），同预约重复 409「该预约已提交咨询记录，请勿重复提交」，payload 12 字段必填非空（`clientName/gender/age/occupation/maritalStatus/familyBackground/problemDesc/summary` 等，`topic` 可选）缺项 400 `COMMON_PARAM_INVALID`「咨询记录缺少必填项：key」；若订单仍 `PENDING_CONSULT` 则在提交记录时结束服务并转 `PENDING_EVALUATE`；`GET /orders/{id}/records` 仅订单用户或本单咨询师；⑧ `ImSessionService.list/detail` 改为 `@Transactional` 并在读前对 ORDER 会话执行 `ServiceTimerService.refresh(c)`（懒开始/懒到期），`ImSessionService` 新增 8 参构造（旧 7 参构造保留委托 timer=null 兼容历史测试）；`listCalls` 亦先 refresh 懒校验；⑨ 定时任务 service（`scanServiceStart`/`scanServiceExpire`/`scanRemainingNotify`/`scanRingTimeouts`/`scanTimeouts`）已实现并 L1+L3 验证，调度触发随 `DeterministicScheduler` 接线 |
| 状态 | **按建议实施**（2026-12-28，猛爷指示「以现在目前的 API-001 为唯一事实源，按顺序直接推进计划」「继续开发直到所有需求全部开发完整」）；M4 实施记录，待猛爷复核 |
| 负责人 | 技术负责人 |
| 结论 | V6 迁移为 M4 实库事实源；RTC mock 凭证；活跃通话冲突 429 COMMON_RATE_LIMITED、状态冲突 409 ORDER_STATE_CONFLICT（不新增错误码）；加时 1500 分/15 分钟可配、仅记 extra_time_request.amount_cent；仅自动开始服务；通话/加时/提醒仅会话内 SYSTEM_TIP；ImSessionService 读前懒校验；EVD-151 |

## DCF-009 · M5 评价表结构、评价期起点、重复/已回复冲突码、结算衔接与匿名口径（2026-12-28，M5 实施中记录，按建议推进）

| 字段 | 内容 |
| --- | --- |
| dcf_id | DCF-009 |
| 日期 | 2026-12-28 |
| 类型 | data-schema-mismatch + contract-clarification |
| 发现 | ① DATA-001/SDD §3.2 的 `evaluation` 表在 V1 未建（V1 只建 9 张基础表）；DATA-001 中 `rating VARCHAR(255) NULL` 与 SDD「rating 1–5」的数值口径不一致，`tags` 为 JSON；② 评价期（默认 7 天）起算字段 SDD/DATA-001 未定义（`service_order` 无 `pending_evaluate_at`）；③ API-001 评价三项（API-ORDER-11/12/13）无字段级示例，重复评价/已回复无专用错误码；④ 「订单进入结算」与 TK-036 钱包/结算账本（`wallet_account`/`wallet_transaction`/结算任务）边界未定；⑤ 评价后 `counselor.rating` 聚合口径未定；⑥ 列表分页字段/好评·中评·差评口径未定；⑦ 匿名在列表与回复响应中的脱敏范围未定；⑧ `CatalogService.evaluationSummary` 仍为 S4 占位（count=null + note） |
| 证据 | docs/02-design/API-001.openapi.yaml（API-ORDER-11/12/13）；docs/05_SDD_系统详细设计文档_V1.0.md §3.2 evaluation（L81）、§4.1 咨询订单状态机（L26）、§4.3 状态机、§7 任务表（L557-580，评价期 7 天自动完成）、§9 配置表；docs/02-design/DATA-001-ddl.sql L366-380；docs/01-requirements/PRD-V2.0 4.3.7、5.13、8.4；docs/03-quality/TC-001-acceptance-cases.md TC-023/024/025；docs/03-quality/LEGACY-TC-MAP-001.md TC-EVA-02；backend/ruoyi-admin/src/main/resources/db/migration/V1__zhishan_m1_base.sql |
| 影响 | M5 持久化（evaluation / service_order 索引）、提交校验、重复与已回复冲突码、评价期扫描、结算衔接、咨询师评分更新、列表返回结构 |
| 建议 | ① 以 `V7__zhishan_evaluation.sql` 为实库事实源：新建 `evaluation`（id/order_id/user_id/counselor_id/rating TINYINT 1–5/tags JSON/content TEXT/anonymous TINYINT(1)/reply_content TEXT/replied_at/created_at，`uk_evaluation_order(order_id)` 一单一评，`idx_evaluation_counselor_created(counselor_id, created_at, id)`）；`service_order` 增 `idx_service_order_status_updated(status, updated_at)`；`rating` 按 SDD 用 TINYINT 而非 DATA-001 的 VARCHAR(255)，冻结文档不改、差异记本表；② 评价期起点用 `service_order.updated_at`（进入 `PENDING_EVALUATE` 时由 `markPendingEvaluate`/`markPendingListeningEvaluate` 置为当时时间；不新增列）；到期扫描 `type='CONSULT' AND status='PENDING_EVALUATE' AND updated_at <= now - periodDays`，默认 7 天（`zhishan.evaluation.period-days` 可配）；③ 提交评价：仅订单用户（否则 403 `AUTH_FORBIDDEN`）；订单须 `PENDING_EVALUATE` 否则 409 `ORDER_STATE_CONFLICT`「订单当前不可评价」；一单一评（先查 `evaluation.order_id`，重复 409「该订单已评价」，`DuplicateKeyException` 兜底并发）；已回复再回复 409 `ORDER_STATE_CONFLICT`「该评价已回复」；不新增错误码（30 码不变）；④ 参数口径：`rating` 必填 1–5 整数（否则 400「评分需为 1-5 的整数」）；`tags` 可选字符串数组、最多 9 个、每个 ≤20 字；`content` 可空、trim 后 ≤500 字（PRD 4.3.7 提交后不可修改，不提供编辑/删除）；`anonymous` 可选布尔默认 false；不合法均 400 `COMMON_PARAM_INVALID`；⑤ 结算边界：M5 提交评价与到期自动完成仅把订单 CAS 置 `COMPLETED` + `completed_at` + 状态流水（`EVALUATE` / `EVALUATION_TIMEOUT`）+ 通知咨询师（`EVALUATION_RECEIVED` / `EVALUATION_TIMEOUT`）；不建钱包/结算表、不计算佣金与 `counselor_income_cent`（保持 0）；TK-036 钱包/结算任务扫描 `COMPLETED` 未结算订单入账；⑥ 提交成功后回写 `counselor.rating = AVG(rating)`（保留 2 位小数字符串，与 S4 catalog 排序兼容）；⑦ 列表（API-ORDER-13）：`cursor=e:<offset>`（非法 400「cursor 不合法」），PAGE_SIZE=10，按 `created_at DESC, id DESC`；返回 `counselorId`/`averageRating`（2 位小数）/`total`/`counts{ALL,GOOD(≥4),MEDIUM(=3),BAD(≤2)}`/`items`/`pageSize`/`nextCursor`（满页 `e:<offset+size>`）；咨询师不存在 400「咨询师不存在」；⑧ 匿名口径：列表与咨询师回复响应中匿名评价 `userName=「匿名用户」`、`userAvatar=null`；本人提交响应不脱敏；非匿名列表返回用户昵称/头像；`CatalogService.evaluationSummary` 保持 S4 占位不改（避免改 S4 既有断言）；⑨ 评价期定时任务 service 已实现并 L1+L3 验证，调度触发随 `DeterministicScheduler` 接线 |
| 状态 | **按建议实施**（2026-12-28，猛爷指示「以现在目前的 API-001 为唯一事实源，按顺序直接推进计划」「继续开发直到所有需求全部开发完整」）；M5 实施记录，待猛爷复核 |
| 负责人 | 技术负责人 |
| 结论 | V7 迁移为 M5 实库事实源；评价期以 updated_at 起算 7 天；重复评价/已回复用 409 ORDER_STATE_CONFLICT；结算随 TK-036；counselor.rating 回写均分；列表 e:<offset> PAGE_SIZE=10 + counts 三档；匿名脱敏；EVD-152 |

## DCF-010 · M6 倾听表结构（listening_package / dispatch_record / counselor 扩展列）、活跃派单唯一、倾听配置与响应口径（2026-12-28，M6 实施中记录，按建议推进）

| 字段 | 内容 |
| --- | --- |
| dcf_id | DCF-010 |
| 日期 | 2026-12-28 |
| 类型 | data-schema-mismatch + contract-clarification |
| 发现 | ① DATA-001 的 `listening_package` / `dispatch_record` 在 V1 未建；`counselor` 缺 `age_range`/`education`（API-LISTEN-01/02 返回 ageRange/education）；② 倾听订单与普通咨询订单共用 `service_order`，但 API-001 倾听 5 个 op 为字段级草稿（响应结构/错误文案未细化）；③ 同一订单同一时刻仅应有一条 WAITING 派单，应用层查重无法防并发；④ 派单超时后付费包需自动全额退款、0 元包自动取消；⑤ `responseRate`/`welfareCount`/`canInitiate` 为派生字段；⑥ 倾听评价复用 M5 三接口（无独立倾听评价 API）；⑦ 倾听师结束/用户结束复用 M4 会话结束，但用户单方结束需通知倾听师；⑧ 本地无真实调度器接线（与 M2/M4/M5 同） |
| 证据 | docs/02-design/API-001.openapi.yaml（API-LISTEN-01..05、API-ORDER-03/04/11/12/13）；docs/05_SDD_系统详细设计文档_V1.0.md §4.2 倾听订单/派单状态机、§7 任务表（dispatchTimeoutJob）、§9 配置表；docs/02-design/DATA-001-ddl.sql；docs/01-requirements/PRD-V2.0 4.4、7.7、8.4；docs/03-quality/TC-001-acceptance-cases.md TC-026~030；backend/ruoyi-admin/src/main/resources/db/migration/V1__zhishan_m1_base.sql |
| 影响 | M6 持久化、倾听目录/详情口径、订单创建与派单、接单与会话计时、派单超时退款/取消、通知字段、订单查询倾听分支 |
| 建议 | ① 以 `V8__zhishan_listening.sql` 为实库事实源：`ALTER TABLE counselor ADD age_range VARCHAR(32) NULL, ADD education VARCHAR(64) NULL`；新建 `listening_package(id, counselor_id, name, price_cent, duration_min, is_welfare TINYINT(1), status)`（无时间戳列，`idx_listening_package_counselor_status_price(counselor_id,status,price_cent)`）；新建 `dispatch_record(id, order_id, counselor_id, status, timeout_at, accepted_at, fail_reason, created_at, waiting_order_id BIGINT GENERATED ALWAYS AS (IF(status='WAITING', order_id, NULL)) STORED, UNIQUE uk_dispatch_waiting_order(waiting_order_id), KEY(order_id,status), KEY(counselor_id,status,id), KEY(status,timeout_at))`；冻结 DATA-001 不改、差异记本表；② 目录（API-LISTEN-01/02）：可见口径=账号 ACTIVE + 姓名非空 + switch_listen=1 + work_status∈ONLINE/BUSY + REAL_NAME 与 LISTENER 双认证 APPROVED；sort 默认 `COMPREHENSIVE`（`RECOMMEND` 同义：ONLINE 优先→rating→serviceCount）、`PRICE_ASC`/`PRICE_DESC`（按最低上架包价）、`RATING_DESC`；gender 支持枚举与 男/女；specialties 逗号分隔多选任一命中（≤10 个、每个≤20 字）；`cursor=l:<offset>`（非法 400「cursor 不合法」）；PAGE_SIZE=10；item 字段 counselorId,name,avatar,bio,workStatus,workStatusLabel(在线/忙碌中/离线),canInitiate(ONLINE 且有上架包),gender,ageRange,education,city,yearsExp,auditBadgeYear,rating,serviceCount,responseRate(accepted/(accepted+failedTimeout) 四舍五入百分比，无记录 null),welfareCount(该倾听师 COMPLETED 且 paid_amount_cent=0 的 LISTENING 订单数),titleTags/specialties/tags,priceCent/durationMin(最低上架包),packageCount；详情不存在/不可见 400「倾诉师不存在」，packages 按 price/id 升序（packageId,name,priceCent,durationMin,isWelfare,status），certificates 仅 APPROVED 去重（label：REAL_NAME 实名认证 / LISTENER 倾听师 / COUNSELOR 心理咨询师 / SUPERVISOR 督导师 / PSYCHIATRIST 精神科医师 / PUBLIC_WELFARE 公益咨询师），evaluations 复用 `OrderEvaluationService.list(counselorId,null)` 整包；ageRange/education 暂无写入接口（后续管理端/资料编辑承接）；③ 订单（API-LISTEN-03）：参数非法 400；包不存在/OFF_SHELF/时长≤0/价格<0 → 400 `ORDER_PRODUCT_UNAVAILABLE`「服务包已下架或不存在」；`Idempotency-Key` 拼 `listen:{userId}:{key}` 写入 `service_order.idempotency_key`（>128 400「Idempotency-Key 过长」，命中复用同一订单）；离线/忙碌 409 `ORDER_STATE_CONFLICT`；0 元包直接 `PENDING_SERVE`（paid_amount_cent=0、pay_expire_at=null、流水 LISTENING_ORDER NEW→PENDING_SERVE CREATE_FREE）并派单，付费包 `PENDING_PAY`（pay_expire_at=now+15min、流水 NEW→PENDING_PAY CREATE_PAY）不派单；orderNo=`LS`+yyyyMMdd+%06d id；快照 productName=包名、priceCent、durationMin、serviceMode、commissionRateBp=2000（`zhishan.listen.commission-rate-bp`）、refundRule（公益「公益服务：接单超时自动取消」/付费「接单超时自动全额退款」）、specialRules(WELFARE/PAID)；返回 orderId,orderNo,type=LISTENING,status,statusLabel,packageId,counselorId,serviceMode,serviceModeLabel(图文/语音/视频),priceCent,paidAmountCent,needPay,payExpireAt,conversationId=null,createdAt,dispatch(PENDING_SERVE 时 {dispatchId,status,statusLabel,timeoutAt,createdAt} 否则 null)；④ 支付回调：`OrderPaidHook.afterPaid` 在 `PaymentService` 回调 LISTENING 分支 `markListeningPaid`（PENDING_PAY→PENDING_SERVE）成功后建派单+通知；重复/关单后回调沿用 M2 幂等/自动退款；⑤ 派单：`dispatch_record` 插入 WAITING（timeout_at=now+60s，`zhishan.listen.dispatch-timeout-seconds`），通知倾听师（userType COUNSELOR、type LISTENING_DISPATCH、title「收到新倾诉派单」、body「倾诉订单 {orderNo} 等待接单，请在 60 秒内接单」、refType LISTENING_ORDER）；生成列唯一键保证同一订单仅一条 WAITING；⑥ 派单记录（API-LISTEN-04）：非倾听师 403「当前账号不是倾听师」；status 空/ALL/全部 不筛选，支持 等待接单→WAITING、接单成功→ACCEPTED、接单失败/接单失败：超时接单/超时接单→FAILED_TIMEOUT、已取消→CANCELED 或枚举，非法 400；`cursor=d:<offset>` 非法 400；按 id DESC 分页；item 含 dispatchId,orderId,orderNo,status,statusLabel(等待接单/接单成功/接单失败：超时接单/已取消),timeoutAt,acceptedAt,failReason,createdAt,userId,userNickname(无昵称「用户」),userAvatar,serviceMode,serviceModeLabel,packageId,packageName,priceCent(=paidAmountCent),durationMin,orderStatus,orderStatusLabel,canAccept(WAITING 且 now<timeoutAt 且订单 PENDING_SERVE)；⑦ 接单（API-LISTEN-05）：不存在 400「派单记录不存在」；非本派单倾听师 403「无权接单该派单」；WAITING 且已超时先 `failTimeout` 再 409「派单已超时失败」；FAILED_TIMEOUT→409「派单已超时失败」、ACCEPTED→409「该派单已接单」、CANCELED→409「该派单已取消」、其他→409「派单当前不可接单」；订单非 LISTENING/PENDING_SERVE→409「订单当前不可接单」；CAS 成功：`listeningOrder().fire(PENDING_SERVE, ACCEPT_DISPATCH)` + `dispatchRecord().fire(WAITING, ACCEPT)`，`markDispatchAccepted`/`markListeningServing` CAS 失败→409「派单已被处理」/「订单当前不可接单」；创建 ORDER 会话（SERVING、read_only=false、started_at=now、base_duration_sec=durationMin×60 缺省 25 分钟、extra_duration_sec=0）；流水 LISTENING_ORDER ACCEPT_DISPATCH（COUNSELOR）+ DISPATCH_RECORD ACCEPT（COUNSELOR）；通知用户 LISTENING_ACCEPTED「倾听师已接单」；返回 dispatchId,dispatchStatus=ACCEPTED,dispatchStatusLabel=接单成功,orderId,orderNo,orderStatus=SERVING,orderStatusLabel=服务中,conversationId,startedAt,baseDurationSec,durationMin,serviceMode,serviceModeLabel,acceptedAt,canEnterSession=true；⑧ 派单超时（`scanDispatchTimeouts`，≤200/批）：WAITING 且 timeout_at<=now 逐个 failTimeout（CAS markDispatchTimeout，"TIMEOUT"）：付费→`RefundService.fullRefund`（TYPE_FULL、PLATFORM、DISPATCH_TIMEOUT、「超时未接单，自动全额退款」、幂等键 `refund:{orderId}:DISPATCH_TIMEOUT`）；退款成功→`listeningOrder().fire(PENDING_SERVE, REFUND_SUCCESS)` + `markListeningRefunded`（REFUNDED/refund_status=REFUNDED）+ 流水 PENDING_SERVE→REFUNDED（DISPATCH_TIMEOUT_REFUND）+ 派单 WAITING→FAILED_TIMEOUT + 通知用户 LISTENING_DISPATCH_TIMEOUT「接单超时，已自动退款」；退款失败→`fire(DISPATCH_TIMEOUT)` + `markCanceled`（CANCELED, DISPATCH_TIMEOUT，「超时未接单，退款处理中」）+ 流水 + 通知「接单超时」；0 元→`fire(DISPATCH_TIMEOUT)` + CANCELED（DISPATCH_TIMEOUT，「超时未接单，自动取消」）+ 流水 + 通知「接单超时」；重复扫描幂等；⑨ 复用：用户取消仅 LISTENING PENDING_PAY 可取消（其余 409「当前状态不可取消」）；支付超时 `scanPayTimeouts` 扫 CONSULT+LISTENING（PENDING_PAY→CANCELED「支付超时自动关闭」）；订单列表/详情（API-ORDER-03/04）type=LISTENING 分支：tabs/counts、item 增 packageId/durationMin、详情进度 待付款/待服务/服务中/待评价/已完成（LISTENING_PROGRESS_STEPS）、取消策略（PENDING_PAY 可取消，PENDING_SERVE 等待接单中不支持自助取消，其他不可取消）；评价/回复/列表复用 M5 三接口，LISTENING 通知/流水 refType/entityType=LISTENING_ORDER，评价期超时扫描含 LISTENING；结束服务 EndService 允许倾听双方结束，用户结束额外通知倾听师 SERVICE_ENDED_BY_USER（userType COUNSELOR、refType 由 ServingSupport 统一写入）；⑩ 不新增错误码（沿用 30 码）；配置 `zhishan.listen.commission-rate-bp=2000`、`pay-timeout-minutes=15`、`dispatch-timeout-seconds=60`；调度触发随 `DeterministicScheduler` 接线 |
| 状态 | **按建议实施**（2026-12-28，猛爷指示「以现在目前的 API-001 为唯一事实源，按顺序直接推进计划」「继续开发直到所有需求全部开发完整」）；M6 实施记录，待猛爷复核 |
| 负责人 | 技术负责人 |
| 结论 | V8 迁移为 M6 实库事实源；`dispatch_record` 生成列 + 唯一键保证单一活跃派单；倾听订单 0 元直接 PENDING_SERVE/付费 PENDING_PAY 15 分钟；派单 60 秒超时（付费全额退款 REFUNDED / 0 元 CANCELED）；目录/详情/订单列表/详情/评价复用口径如上；EVD-153 |


## DCF-011 · M7 钱包表结构（wallet_account / wallet_transaction / withdrawal）、结算幂等、提现字段与审核复核口径（2026-12-28，M7 实施中记录，按建议推进）

| 字段 | 内容 |
| --- | --- |
| dcf_id | DCF-011 |
| 日期 | 2026-12-28 |
| 类型 | data-schema-mismatch + contract-clarification |
| 发现 | ① DATA-001/SDD 的 `wallet_account` / `wallet_transaction` / `withdrawal` 在 V1 未建（V1 仅 9 张基础表）；② API-001 用户钱包 4 个 op 为 index-only-draft（`POST /wallet/withdrawals` 摘要仅列 `amountCent, bankInfo`，未定义 bankInfo 子字段、balanceType、cursor 前缀与响应结构）；③ `service_order` 无「已结算」列，订单完成与结算任务解耦需要幂等判定；④ 银行卡信息（卡号、预留手机号）为用户敏感信息，不能明文落库/回传；⑤ `bank_card` 绑定表在 TK-036/037 无绑定/列表 API，需决定提现是否必须预绑卡；⑥ 提现限流每小时 3 次（SDD §8 建议）；⑦ 管理端提现列表/详情/审核 HTTP（API-ADMIN-24/25）不在用户主线切片内；⑧ 双人复核阈值与最低提现额需落配置；⑨ 提现流水状态（审核中/提现成功/提现失败）需与提现单状态联动 |
| 证据 | docs/02-design/API-001.openapi.yaml（API-WALLET-01..04 L4916-5160、API-ADMIN-24/25 L8734-9020）；docs/05_SDD_系统详细设计文档_V1.0.md §3.2 钱包表（L141-142）、§5.4 提现（L410-450）、§7 任务表（L555-580）、§8 锁/限流、§9 配置项（L555-625）；docs/02-design/DATA-001-ddl.sql L460-525；docs/01-requirements/PRD-V2.0 5.12 / 8.3；docs/03-quality/TC-001-acceptance-cases.md TC-055/056/057（L509-535）；backend/ruoyi-admin/src/main/resources/db/migration/V1__zhishan_m1_base.sql |
| 影响 | M7 持久化、结算入账与幂等、钱包总览/流水字段、提现申请校验/冻结/脱敏、提现记录、审核复核放款驳回、限流 |
| 建议 | ① 以 `V9__zhishan_wallet.sql` 为实库事实源：新建 `wallet_account(id, counselor_id UNIQUE, platform_balance_cent, wechat_balance_cent, frozen_cent, version, created_at, updated_at, CHECK 三项≥0)`；`wallet_transaction(id, account_id, counselor_id, biz_type, balance_type, amount_cent, balance_after_cent, order_id, withdrawal_id, remark, idempotency_key UNIQUE, created_at, KEY(account_id,created_at,id), KEY(order_id), KEY(withdrawal_id))`；`withdrawal(id, withdraw_no UNIQUE, counselor_id, account_id, balance_type, amount_cent, fee_cent, actual_amount_cent, bank_info JSON, status, review_stage, need_second_review TINYINT(1), first_reviewer_id, second_reviewer_id, reject_reason, channel_txn_no, idempotency_key UNIQUE, created_at, reviewed_at, paid_at, KEY(counselor_id,created_at,id), KEY(status))`；冻结 DATA-001 不改、差异记本表；② 结算：只处理 `status='COMPLETED'`、`refund_status != REFUNDED`、`paid_amount_cent > 0` 的 CONSULT/LISTENING 订单（≤200/批）；收入=`paid_amount_cent × (10000 - commission_rate_bp) / 10000` 向下取整；`pay_channel=WECHAT` 入微信收付通余额，其它入平台余额；流水 `biz_type=SETTLEMENT_INCOME`、幂等键 `settle:{orderId}:INCOME`（唯一键保证重复扫描不重复入账，不改 `service_order` 加 settled 列），同时回写 `service_order.counselor_income_cent`；`scanSettlement`/`settleOrder` 服务入口已实现，T+1 02:00 调度随 DeterministicScheduler 接线；③ 钱包总览（API-WALLET-01）：仅咨询师可访问（否则 403 `AUTH_FORBIDDEN`「仅咨询师可访问钱包」）；返回 `counselorId,totalBalanceCent(=平台+微信+冻结),availableCent(=平台+微信),platformBalanceCent,wechatBalanceCent,platformWithdrawableCent,wechatWithdrawableCent,frozenCent,withdrawingCent,minWithdrawCent,secondReviewThresholdCent`；④ 收支明细（API-WALLET-03）：`cursor=t:<offset>`（非法 400 `COMMON_PARAM_INVALID`「cursor 不合法」）；`balanceType∈PLATFORM/WECHAT/ALL`（兼容中文，非法 400）；PAGE_SIZE=10，按 created_at DESC,id DESC；item：`transactionId,bizType,typeLabel(SETTLEMENT_INCOME=咨询订单-分账收入 / WITHDRAW=提现 / WITHDRAW_RETURN=提现退回),balanceType,balanceTypeLabel,amountCent(带符号),direction(IN/OUT),balanceAfterCent,orderId,withdrawalId,statusLabel(已入账/审核中/提现成功/提现失败/已退回),remark,createdAt`；提现流水状态随 withdrawal.status 联动；⑤ 提现申请（API-WALLET-02）：`amountCent` 正整数分且 ≥ `zhishan.wallet.min-withdraw-cent`（默认 1000，否则 400）；`bankInfo` 必填 `bankName/accountName/cardNo(16–19 位数字)/reservedPhone(11 位 1 开头)`，缺失/不合法 400「请先完善银行卡信息：开户银行、银行卡号、预留手机号均为必填项」且不生成提现单、不冻结（TC-057）；可选 `balanceType`（PLATFORM/WECHAT，缺省优先平台余额不足再微信收付通余额；均不足 400 `WALLET_INSUFFICIENT`）；同一咨询师每小时最多 3 次申请（超出 429 `COMMON_RATE_LIMITED`）；`Idempotency-Key` 拼 `withdraw:{counselorId}:{key}` 存 `withdrawal.idempotency_key`，重放返回原提现单；原子 SQL 扣减余额并增加 `frozen_cent`，生成 `status=PENDING,review_stage=FIRST,need_second_review=(amount>=50000),withdraw_no=WD+yyyyMMdd+%06d id` 提现单 + `WITHDRAW` 流水（-amount，幂等键 `withdraw:{withdrawNo}:freeze`）；`bank_info` JSON 仅存 `bankName,accountName,cardNoTail,cardNoCipher,reservedPhoneMasked,reservedPhoneCipher`（`PhoneCipher` AES-GCM v1:），任何响应只返回脱敏 `cardNoTail/cardNoMasked/reservedPhoneMasked`；⑥ 提现记录（API-WALLET-04）：`cursor=w:<offset>`（非法 400），PAGE_SIZE=10，item 含 `withdrawalId,withdrawNo,amountCent,feeCent(=0),actualAmountCent,balanceType,balanceTypeLabel,bankInfo(脱敏),status,statusLabel(审核中/提现成功/提现失败),reviewStage,needSecondReview,rejectReason,createdAt,reviewedAt,paidAt`；⑦ 审核/复核/放款/驳回（`WalletService.review`，SDD §5.4；API-ADMIN-25 service 层先落，admin HTTP 归 TK-041~050）：decision∈APPROVE/PASS/通过、REJECT/驳回（其他 400）；非 PENDING 409 `REVIEW_STATE_CONFLICT`；驳回必须 note 或 reasonCode（否则 400 `REVIEW_REASON_REQUIRED`），释放冻结（余额恢复、frozen 减少）并写 `WITHDRAW_RETURN` 流水（+amount，幂等键 `withdraw:{withdrawNo}:release`），状态 REJECTED/stage=DONE；小额单（need_second_review=0）初审通过调用 `PayoutGateway`（默认 `MockPayoutGateway` 同步成功返回 `PAY`+提现单号），成功核销冻结并置 PAID（记录 channel_txn_no/paid_at），失败/异常释放冻结并置 FAILED；大额单初审通过仅转 `review_stage=SECOND`、first_reviewer_id=初审人、保持 PENDING，复核人与初审人相同 403 `WALLET_SAME_REVIEWER`「初审人不能复核该申请」，不同复核人通过→放款 PAID、驳回→释放冻结并 REJECTED；⑧ 不新增错误码（沿用 30 码）；配置 `zhishan.wallet.min-withdraw-cent=1000`、`zhishan.wallet.second-review-threshold-cent=50000`；⑨ 旧内存 mock `wallet/WalletSettlementService` 保留未删 |
| 状态 | **按建议实施**（2026-12-28，猛爷指示「以现在目前的 API-001 为唯一事实源，按顺序直接推进计划」「继续开发直到所有需求全部开发完整」）；M7 实施记录，待猛爷复核 |
| 负责人 | 技术负责人 |
| 结论 | V9 迁移为 M7 实库事实源；结算以唯一幂等键 `settle:{orderId}:INCOME` 防重；API-WALLET 4 op 字段与请求/响应口径如上；提现即时冻结 + 脱敏密文存储 + 每小时 3 次限流 + 大额双人复核；admin 提现 HTTP 归 TK-041~050；EVD-154 |


## DCF-012 · M8 通知中心（API-NOTIFY-01 列表/已读口径、outbox_event event_id 与通知渠道占位）（2026-12-28，按建议推进）

| 字段 | 内容 |
| --- | --- |
| dcf_id | DCF-012 |
| 日期 | 2026-12-28 |
| 类型 | contract-clarification + data-schema-mismatch + scope-boundary |
| 发现 | ① API-001 的 API-NOTIFY-01（`GET /notifications`，摘要「通知列表与已读」）为 index-only-draft，输入仅列 `userType,cursor`，无「已读」操作路径与字段定义；② `notification` 表 V1/V4 已有但缺 `(user_id,user_type,created_at,id)` 组合索引，未建 `outbox_event`；③ DATA-001 `outbox_event.event_id` 为 BIGINT，无法承载并发安全的事件幂等键；④ CLAR-011 要求站内通知全量、短信仅咨询师确认接单（`notify.sms.events=["CONSULT_CONFIRMED"]`）、App/小程序推送覆盖支付成功/确认/新消息/来电/服务结束且 `notify.push.enabled=true`，但未定义占位端口与事件落库方式；⑤ 短信需解密手机号但不可落明文/写日志；⑥ 消息/通话事件此前无 notification 写入，需独立事件出口，不改 IM/通话既有通知口径；⑦ 既有 M2–M7 测试栈直接 `new` 业务服务，构造器加依赖需兼容 |
| 证据 | docs/02-design/API-001.openapi.yaml（API-NOTIFY-01 L5160 附近；x-input-output userType,cursor；x-error-codes AUTH_FORBIDDEN/COMMON_PARAM_INVALID/COMMON_RATE_LIMITED/SYSTEM_INTERNAL_ERROR）；docs/02-design/DATA-001-ddl.sql L725-738（outbox_event）；docs/00-governance/CLAR-REG-001.md CLAR-011；docs/05_SDD_系统详细设计文档_V1.0.md §3.2 notification/outbox_event、§5.6、§7 notificationDispatchJob；docs/03-quality/TC-001-acceptance-cases.md TC-096（通知设置/新消息提醒） |
| 影响 | 通知列表分页/字段/已读交互、用户与咨询师通知箱隔离、事件 outbox 表与幂等键、推送/确认短信占位、业务事件打点、测试装配 |
| 建议 | ① 通知列表与已读：`GET /api/v1/app/notifications`，登录后可访问；`userType∈USER/COUNSELOR`（缺省按登录角色，非法 400 `COMMON_PARAM_INVALID`「userType 不合法」）；`cursor=n:<offset>`（缺省 0，非法 400「cursor 不合法」）；PAGE_SIZE=20，按 `created_at DESC,id DESC`；返回 `userType,items,total,unreadTotal,updatedCount,pageSize,hasMore,nextCursor`；item 含 `notificationId,type,title,body,refType,refId,read,readAt,createdAt`；同一 GET 支持可选 `markRead=true` 将当前页未读置为已读（幂等，`read_at=now`，返回 updatedCount），不新增独立 op/路径（不改 API-001 op 计数），默认不改状态；② V10 迁移：按 DATA-001 建 `outbox_event`（id,event_id,event_type,aggregate_type,aggregate_id,payload,status,retry_count,next_retry_at,created_at；event_id 调整为 VARCHAR(64) 唯一 UUID 幂等键；索引 `(status,next_retry_at,id)`、`(aggregate_type,aggregate_id)`），`notification` 增组合索引 `idx_notification_user_created(user_id,user_type,created_at,id)`；③ 推送占位：`PushGateway` / `MockPushGateway`（本地占位不调外部渠道）；`zhishan.notify.push.enabled` 默认 true；覆盖 `PAYMENT_SUCCESS`（支付成功）、`CONSULT_CONFIRMED`（确认）、`NEW_MESSAGE`（新消息）、`CALL_RINGING`（来电）、`SERVICE_ENDED`（服务结束）；通过 `NotifyEventPublisher`（`NotificationService` 实现）在 OrderService.confirm / PaymentService.notifyCounselor / ImMessageService.send 首次入库 / CallService.startCall / EndService & ServiceTimerService 服务结束后写 outbox_event；旧构造器保留 noop 兼容 M2–M7 测试栈；④ 确认短信：`NotifySmsGateway` / `MockNotifySmsGateway`；仅 `CONSULT_CONFIRMED` 且 `zhishan.notify.sms.events` 包含时发送（CLAR-011 默认 `CONSULT_CONFIRMED`）；`UserPhoneLookup`/`AppUserPhoneLookup` 用 `AppUserMapper.findById` + `PhoneCipher.decrypt` 解密 `phone_cipher`（只在授权发送时使用、不落日志）；内容「您的咨询订单 {orderNo} 已由咨询师确认，请按预约时间进行咨询。」；无手机号跳过短信仍推送；其它事件不发短信；⑤ `NotificationService.dispatchPending(limit)`：消费 PENDING（或 FAILED 且 next_retry_at<=now）；先确认短信后推送占位，成功置 SENT；异常置 FAILED、retry_count+1、next_retry_at=now+60s*retry_count；返回 processed/sent/failed/smsSent/pushSent；定时任务 `notificationDispatchJob` 触发随 `DeterministicScheduler` 统一接入；⑥ 站内通知全量沿用既有业务写入，不改 M2–M7 通知类型/文案；⑦ 不新增错误码（沿用 30 码）；通知设置开关咨询师新消息提醒沿用 S3 API-COUNSELOR-07 |
| 状态 | **按建议实施**（2026-12-28）；M8 实施记录，待猛爷复核 |
| 负责人 | 技术负责人 |
| 结论 | API-NOTIFY-01 口径：分页 20、`n:<offset>`、`markRead=true` 当前页已读、USER/COUNSELOR 隔离；V10 outbox_event（event_id UUID 唯一）+ notification 索引为实库事实源；5 类推送占位 + 仅 CONSULT_CONFIRMED 确认短信；EVD-155 |


## DCF-013 · M9 在线测评（API-ASSESS-01/02/03 字段与断点口径、V11 表列扩展、本地直接支付受理与预置测评）（2026-12-28，按建议推进）

| 字段 | 内容 |
| --- | --- |
| dcf_id | DCF-013 |
| 日期 | 2026-12-28 |
| 类型 | contract-clarification + data-schema-mismatch + scope-boundary |
| 发现 | ① API-001 的 API-ASSESS-01（`GET /assessments` 列表、`GET /assessments/{id}` 详情）、API-ASSESS-02（`POST /assessment-orders`）、API-ASSESS-03（`POST /assessment-orders/{id}/submit`）均为 index-only-draft：无请求/响应字段 schema，且无独立「保存断点」op，但 PDD 5.5 要求答题进度 21/96、自动保存与刷新恢复；② DATA-001 的 `assessment_definition` / `assessment_question` / `assessment_order` 在 V1 未建，且 `assessment_order` 无 order_no/payment_no/amount_cent/pay_channel/progress INT（DATA-001 progress 为 VARCHAR）/report 之外的支付与进度列；③ 本地无微信/支付宝商户能力，无法真实下单与异步回调；④ 预置测评题库无写入入口（运营端 TK-045 未到）；⑤ 已完成测评重复提交、非本人操作、非法 answers 的错误码归属未定义；⑥ 题目 options 含 score 分值属于判分规则，不应下发给答题端；⑦ 报告解读依赖 result_template 等级区间，缺省/无匹配时需兜底；⑧ 求助热线/紧急电话口径需与 PDD 5.13 一致（12356 / 120·110） |
| 证据 | docs/02-design/API-001.openapi.yaml（API-ASSESS-01/02/03）；docs/01-requirements/PRD-V2.0 4.5；docs/02-design/PDD 5.5、5.13；docs/05_SDD_系统详细设计文档_V1.0.md §3.2 状态枚举；docs/03-quality/TC-001-acceptance-cases.md TC-031~033；docs/03-quality/bdd F-ASM-01；docs/02-design/DATA-001-ddl.sql；backend/ruoyi-admin/src/main/resources/db/migration/V1__zhishan_m1_base.sql |
| 影响 | M9 持久化表结构、测评接口请求/响应字段、答题断点保存/恢复方式、支付受理口径、预置测评数据、错误码与测试装配 |
| 建议 | ① 不新增 API op/路径：断点保存复用 `POST /assessment-orders/{id}/submit` 传部分题目答案（`answers` 支持 map<seq,key> 或 list），未答完保持 IN_PROGRESS 并返回 `progress{answeredCount,questionCount,currentQuestion,percent,answers}`（已答 n<总题数时 currentQuestion=n+1，20/96 → 21），刷新恢复由详情 `GET /assessments/{id}` 返回当前用户 `myOrder`（含断点进度或已完成报告，无则 null）实现；② 以 `V11__zhishan_assessment.sql` 为实库事实源：新建 `assessment_definition`（title/description/price_cent/question_count/estimated_minutes/status PUBLISHED·DRAFT·OFFLINE/disclaimer/result_template JSON/sort/created_at/updated_at + idx status,sort,id）、`assessment_question`（assessment_id/seq/type SINGLE/title/options JSON[{key,label,score}]/score_rule SUM/created_at + uk assessment_id+seq）、`assessment_order`（order_no 唯一、order_id、user_id、assessment_id、status PENDING_PAY/IN_PROGRESS/COMPLETED/CANCELED/REFUNDED、answers JSON、report JSON、progress INT、amount_cent、pay_channel、payment_no 唯一、paid_at、submitted_at、created_at、updated_at + idx user_id+assessment_id+id、status）；冻结 DATA-001 不改、差异记本表；③ 预置 2 个演示测评（id=1「情绪状态快速自评」990 分、id=2「压力与睡眠自评」1990 分，各 3 题 A/B/C/D 0/1/2/3 分，3 档 result_template 0-3/4-6/7-9），后续运营端 TK-045 承接上下架与题库管理；④ 本地直接支付受理：`POST /assessment-orders` 校验 assessmentId 正整数、channel∈WECHAT/ALIPAY，非法 400 `COMMON_PARAM_INVALID`；测评不存在/下架/无题 400；若同用户同测评已有 IN_PROGRESS 订单则复用返回 `reused=true`（不重复收费）；否则直接置 IN_PROGRESS + paid_at=now + amount_cent=价格 + pay_channel + payment_no=`ASMPAY`+yyyyMMdd+%06d id、order_no=`ASM`+yyyyMMdd+%06d id，返回 `reused=false`；不接外部支付回调，真实渠道接入时替换实现；下架测评不允许新建订单，但已购/进行中用户详情仍可看；⑤ 题目接口不下发 `score`（options 仅 key/label），判分在服务端按题目 options.score 求和；⑥ 全部作答后总分 SUM 并按 `result_template.levels` minScore/maxScore 匹配 level/interpretation/suggestions；无匹配按 maxScore 比例兜底（≤34% 状态平稳、≤67% 有一定压力、其余 压力偏高）；报告含 assessmentOrderId/orderNo/assessmentId/title/totalScore/maxScore/level/interpretation/suggestions/disclaimer/helpEntry{title「寻求专业帮助」,hotline「全国心理援助热线 12356」,emergency「紧急情况请拨打 120 / 110」}/generatedAt，免责声明默认「本测评不替代专业医疗诊断，如有需要请寻求专业医生或心理咨询师帮助」，落 assessment_order.report；⑦ 错误码（不新增，沿用 30 码）：订单不存在/参数非法/未知题目/非法选项/空 answers → 400 `COMMON_PARAM_INVALID`；非本人订单 → 403 `AUTH_FORBIDDEN`「无权操作该测评订单」；非 IN_PROGRESS/COMPLETED 状态 → 409 `ORDER_STATE_CONFLICT`「当前测评订单状态不可提交」；已完成订单再次 submit 幂等返回 `completed=true, alreadyCompleted=true`（不重复计分/不覆盖 submitted_at）；⑧ 测试：新增 `com.ruoyi.zhishan.m9` 2 个 L1/L2 类 11 tests（OnlineAssessmentServiceTest 6、AssessmentHttpControllersTest 5）+ `AssessmentPersistenceIT` 1 test（真实 MySQL/Redis/Flyway V1→V11/HTTP + 落库断言），CI 单测/IT 列表与 verify-l3.sh 同步登记；不新增错误码、不改冻结文档 |
| 状态 | **按建议实施**（2026-12-28，猛爷指示「以现在目前的 API-001 为唯一这个事实，按顺序直接推进计划」「解决完再推进下一个」「全部开发完再汇报」）；M9 实施记录，待猛爷复核 |
| 负责人 | 技术负责人 |
| 结论 | 以 API-001 为唯一契约事实源，不新增 op/错误码；断点保存复用 submit 部分答案语义，详情 myOrder 恢复；V11 迁移为 M9 实库事实源（3 表 + 2 预置测评）；本地直接支付受理 + 同用户同测评 IN_PROGRESS 复用；题目不下发 score，报告按 result_template 分级并含免责声明与 12356/120·110 求助入口；EVD-156 |


## DCF-014 · M10 心理百科与首页运营位（API-CONTENT-01 字段/分页口径、V12 表列扩展、API-ADMIN-13/14 服务层边界与预置内容）（2026-12-28，按建议推进）

| 字段 | 内容 |
| --- | --- |
| dcf_id | DCF-014 |
| 日期 | 2026-12-28 |
| 类型 | contract-clarification + data-schema-mismatch + scope-boundary |
| 发现 | ① API-001 唯一下发内容的 op 是 API-CONTENT-01 `GET /meditations`（摘要仅「首页与心理百科内容」，index-only-draft，无 type/category/cursor 入参与响应字段）；② DATA-001 的 `content_item` / `home_slot` 在 V1 未建，且无 created_at/updated_at、无查询索引；③ 首页运营位（banner/四大服务入口/咨询指南/推荐内容）与心理百科四类内容（文章/视频/课程/冥想）需同时可由一个用户端接口承载，PRD 4.2/4.6 与 PDD 5.1 有展示与分类分页/播放要求但无字段 schema；④ API-ADMIN-13（GET/PUT `/admin/home-slots`）与 API-ADMIN-14（GET `/admin/contents`、POST `/admin/contents/{id}/status`）属管理端路径，但管理端鉴权/RBAC/审计底座 TK-041 未开始；⑤ 运营位生效时间窗口（start_at/end_at）与上下线状态过滤需明确；⑥ 内容详情/我的课程无独立 API op；⑦ 内容上下架 reason 与首发 published_at 口径未定 |
| 证据 | docs/02-design/API-001.openapi.yaml（API-CONTENT-01 L5550-5600；API-ADMIN-13/14）；PRD/智善心理在线v2.0_PRD.xml 4.2 首页 / 4.6 心理百科；docs/02_PDD_产品详细设计文档_V1.0.md 5.1 PD-U-02；docs/05_SDD_系统详细设计文档_V1.0.md §3.2 content_item/home_slot；docs/03-quality/TC-001-acceptance-cases.md TC-086/087/089；docs/03-quality/bdd/BDD-001-f-content-01.feature；docs/02-design/DATA-001-ddl.sql L389-420 |
| 影响 | M10 持久化表结构、内容接口字段/分页/筛选、首页运营位与百科可见性、运营位与内容上下架服务层边界、预置数据与测试装配 |
| 建议 | ① 不新增 API op/路径：用户端仅 `GET /api/v1/app/meditations`（登录可访问，未登录 403 `AUTH_FORBIDDEN`）；query：`type∈ARTICLE/VIDEO/COURSE/MEDITATION`（兼容 文章/视频/课程/冥想，非法 400 `COMMON_PARAM_INVALID`「type 不合法」）、`category` 精准筛选、`cursor=c:<offset>`（缺省 0、非法 400「cursor 不合法」）、PAGE_SIZE=10；响应：`home{banners,services,guides,recommendations}`（生效运营位，按 sort,id）、`homeSlots`、`questionCategories`（恋爱情感/婚姻家庭/情绪压力/人际关系/个人成长）、`tabs`（ALL+4 类型含已发布计数）、`categories`（分类计数降序）、`items`（contentId/type/typeLabel/title/summary/coverUrl/bodyUrl/durationMin/category/status/sort/publishedAt；冥想 bodyUrl 为音频 URL）、`total/pageSize/hasMore/nextCursor`；仅 status=PUBLISHED 可见；② 以 `V12__zhishan_content.sql` 为实库事实源：`content_item` 按 DATA-001 列定义 + `created_at`/`updated_at` NOT NULL，建 `idx_content_status_type_sort(status,type,sort,id)`、`idx_content_status_category_sort(status,category,sort,id)`；`home_slot` 按 DATA-001 列定义 + `created_at`/`updated_at`，建 `idx_home_slot_code_status(slot_code,status)`、`idx_home_slot_status_sort(status,sort,id)`；冻结 DATA-001 不改、差异记本表；③ 预置数据：9 个运营位（BANNER×2、SERVICE_ENTRY×4：心理咨询/情绪自测/倾诉热线/心理百科、GUIDE×1「什么样的咨询师适合我？」、RECOMMEND×2）与 13 条内容（ARTICLE 4、VIDEO 2、COURSE 2、MEDITATION 3 = 11 条 PUBLISHED；ARTICLE DRAFT 1 + MEDITATION OFFLINE 1 用于过滤验证）；图片/音频为占位 CDN URL；④ API-ADMIN-13 服务层（`ContentService`）：`adminListHomeSlots(cursor=s:<offset>)` PAGE_SIZE=20 返回 items/total/pageSize/hasMore/nextCursor；`adminUpdateHomeSlot(id, body)` 支持按需更新 title（非空≤255）/imageUrl≤1024/linkType≤32/linkValue≤255/status∈DRAFT·PUBLISHED·OFFLINE（非法 400「status 不合法」）/sort 整数（非法 400「sort 不合法」）/startAt/endAt（ISO offset 或本地日期时间，非法 400「startAt/endAt 时间格式不合法」；同时存在须 endAt>startAt 否则 400「生效时间不合法」；空串清空），不存在 400「运营位不存在」；用户端运营位按 status=PUBLISHED 且 now∈[start_at,end_at]（空为不设限）实时过滤；⑤ API-ADMIN-14 服务层：`adminListContents(type,status,cursor=c:<offset>)` PAGE_SIZE=20（status∈DRAFT·PUBLISHED·OFFLINE 非法 400「status 不合法」）；`adminUpdateContentStatus(id, body)` action∈PUBLISH/OFFLINE（非法 400「action 不合法」）、reason 可选≤255（超长 400「reason 不能超过 255 字」）、不存在 400「内容不存在」；PUBLISH 置 PUBLISHED 且 published_at 为空时写 now（重复上架保留首发时间），OFFLINE 置 OFFLINE；⑥ 管理端 HTTP 路径（`/api/v1/admin/home-slots`、`/api/v1/admin/contents`）、RBAC 与操作审计不纳入 M10，随 TK-041 底座与 TK-045 暴露；本切片落 `ContentService` 服务层并 L1/L3 验证；⑦ 不新增错误码（沿用 30 码）；内容详情/我的课程无独立 op，前端使用列表项字段/本地状态呈现；TC-087 首页加载失败占位与重试为前端职责；⑧ 测试：新增 `com.ruoyi.zhishan.m10` 2 个 L1/L2 类 7 tests（ContentServiceTest 4、ContentHttpControllersTest 3）+ `ContentPersistenceIT` 1 test（真实 MySQL/Redis/Flyway V1→V12/HTTP + 落库断言） |
| 状态 | **按建议实施**（2026-12-28，猛爷指示「按顺序直接推进计划」「全部开发完再汇报」）；M10 实施记录，待猛爷复核 |
| 负责人 | 技术负责人 |
| 结论 | 以 API-001 为唯一契约事实源，不新增 op/错误码；`GET /meditations` 承载首页运营位+心理百科类型/分类分页；V12 迁移为 M10 实库事实源（2 表 + 4 索引 + 9 运营位 + 13 内容）；API-ADMIN-13/14 本切片为服务层，admin HTTP/RBAC/审计归 TK-041~045；EVD-157 |


## DCF-015 · M11-TK041 管理端底座（/admin/** 路径鉴权、本地验证码 8888、V13 admin_* 表与初始超管）（2026-12-28，按建议推进）

| 字段 | 内容 |
| --- | --- |
| dcf_id | DCF-015 |
| 日期 | 2026-12-28 |
| 类型 | contract-clarification + data-schema-mismatch + local-dev-boundary |
| 发现 | ① API-001 管理端路径为 `/admin/**`（非 `/api/v1`），现有 AuthContextFilter 只拦 `/api/v1/*`，SecurityConfig `.anyRequest().authenticated()` 会拦截管理端；② API-ADMIN-01 入参 captcha 必填但本地无图形验证码/短信服务；③ DATA-001（1.0.0 冻结）无 admin_role/admin_user/admin_audit_log/admin_login_log 表；④ API-ADMIN-01/02/30/31/32 均 index-only-draft，无字段 schema；⑤ 管理端令牌与用户 token 共用 secret 会导致越权串用；⑥ 登录失败计数若随异常事务回滚会无法锁定；⑦ 初始超管账号与密码无来源 |
| 证据 | docs/02-design/API-001.openapi.yaml（/admin/auth/login、/admin/auth/logout、/admin/auth/me、/admin/audit-logs、/admin/admins、/admin/roles）；docs/05_SDD_系统详细设计文档_V1.0.md §2 AdminRoleType/AdminAuditAction；docs/03-quality/TC-001-acceptance-cases.md TC-ADMIN-01/02/11；backend/ruoyi-framework/src/main/java/com/ruoyi/framework/config/SecurityConfig.java |
| 影响 | 管理端鉴权链路、V13 表结构、登录锁定、RBAC 权限点、审计日志、初始账号 |
| 建议 | ① `/admin/**` 在 SecurityConfig permitAll 后由 `AdminAuthFilter`（除 `/admin/auth/login` 外）统一校验 Bearer 管理端令牌，缺失/失效/伪造返回 403 AUTH_FORBIDDEN；管理端令牌由 `AdminTokenService` 以独立 secret（`token.secret + ":admin"`）签发 8h，与用户 token 互不通用；② 本地验证码固定 `8888`（DCF 本地开发口径，生产接图形验证码服务替换）；登录连续 5 次错密写 failed_count 并 locked_until=now+15min，登录方法 `@Transactional(noRollbackFor = ApiException.class)` 保证失败计数/审计落库；DISABLED 账号拒绝；③ V13 建 `admin_role`（id/code 唯一/name/permissions JSON 文本/时间戳）、`admin_user`（id/login_name 唯一/password_hash PBKDF2WithHmacSHA256 120000 迭代/display_name/role_id/status ACTIVE·DISABLED/failed_count/locked_until/last_login_at/时间戳 + idx role_id）、`admin_audit_log`（id/admin_id 可空/admin_name/action/target_type/target_id/detail/trace_id/created_at + 3 索引）、`admin_login_log`（id/login_name/success/created_at + idx）；冻结 DATA-001 不改；④ 预置 6 角色：SUPER_ADMIN `["*"]`、OPERATOR、REVIEWER、CS（无 CONFIG_*/ADMIN_*/AUDIT_READ，TC-ADMIN-01 客服不可访问系统配置）、FINANCE、RISK；初始超管 loginName=`admin`、密码 `Admin@123456`（PBKDF2 哈希入库，上线前改密）；⑤ API-ADMIN-01：入 loginName/password/captcha；校验失败 400 COMMON_PARAM_INVALID「验证码错误」/字段必填；未知账号/密码错 403 AUTH_FORBIDDEN「账号或密码错误」，第 5 次及锁定期间 403「账号已锁定 15 分钟」；成功返回 adminToken/admin/menus 并写 LOGIN 审计+登录日志；⑥ API-ADMIN-02：logout 撤销令牌写 LOGOUT 审计；me 返回 admin/menus；⑦ API-ADMIN-30：`GET /admin/audit-logs`（AUDIT_READ；action∈AdminAuditAction 非法 400「action 不合法」；adminName 过滤；cursor=a:<offset> PAGE_SIZE=20）；⑧ API-ADMIN-31：`GET /admin/admins`（ADMIN_READ，u:<offset> PAGE_SIZE=20）、`POST /admin/admins`（ADMIN_WRITE；loginName≤64/password≥8/displayName≤64/roleCode 存在；重复 400「登录名已存在」）、`POST /admin/admins/{id}/status`（ACTIVE/DISABLED、reason≤255、不能禁用当前登录账号 400、不存在 400「管理员不存在」；ROLE_UPDATE 审计 subAction ADMIN_STATUS）；⑨ API-ADMIN-32：`GET /admin/roles`（ADMIN_READ，r:<offset> PAGE_SIZE=20）、`POST /admin/roles`（ROLE_WRITE；code 大写 1-32 唯一、name≤64、permissions 数组≤64 去重；重复 400「角色编码已存在」）、`PUT /admin/roles/{id}/permissions`（不存在 400「角色不存在」、缺 permissions 400；ROLE_UPDATE 审计）；⑩ RBAC：角色 permissions 含 `*` 或权限点方可访问，否则 403 AUTH_FORBIDDEN；admin HTTP 仅覆盖 TK-041 五组接口，TK-042~050 复用同一过滤器与 requirePermission；不新增错误码（沿用 30 码）；不改冻结文档；⑪ 测试：`com.ruoyi.zhishan.m11` AdminFoundationTest(5) + AdminPersistenceIT(1) |
| 状态 | **按建议实施**（2026-12-28，猛爷指示按顺序推进、全部开发完再汇报）；TK-041 实施记录，待猛爷复核 |
| 负责人 | 技术负责人 |
| 结论 | 管理端独立令牌过滤器 `/admin/**` + 本地验证码 8888 + V13 四表/6 角色/初始超管 admin/Admin@123456 + PBKDF2 + 5 次锁 15 分钟 + RBAC/审计闭环；EVD-158；下一步 TK-042 |


## DCF-016 · M11-TK042 管理工作台（API-ADMIN-03 字段/权限裁剪/SLA 口径 + 可选过滤参数）（2026-12-28，按建议推进）

| 字段 | 内容 |
| --- | --- |
| dcf_id | DCF-016 |
| 日期 | 2026-12-28 |
| 类型 | contract-clarification + permission-scope |
| 发现 | ① API-ADMIN-03 仅 index-only-draft（入参无声明，出参仅 todos[]/overview{} 字符串占位），PRD 6.2 要求待办含业务类型/对象/提交时间/剩余处理时限与 SLA 置顶标红、按角色显示指标卡片、不同角色仅显示有权限入口；② 现有角色权限点无独立指标权限（仅 DASHBOARD_READ 及业务域 ORDER_READ/USER_READ/COUNSELOR_READ/REVIEW_READ/CONTENT_READ/TICKET_READ/WITHDRAWAL_READ）；③ 工单表尚未落地（TK-047），无法聚合 TICKET 待办；④ `user` 无 created_at，「今日新增用户」需可回查口径；⑤ 待办 SLA 默认值分散于 PRD 6.4/6.7/6.12，提现/退款未明示，需定默认；⑥ 派单异常以 dispatch_record FAILED_TIMEOUT 或 WAITING 超时判定；⑦ 过滤参数与分页未定义 |
| 证据 | docs/02-design/API-001.openapi.yaml（/admin/dashboard L5932-6000）；PRD/智善心理在线v2.0_PRD.xml 6.2/6.4/6.7/6.8/6.10/6.12；docs/03-quality/TC-001-acceptance-cases.md TC-100；docs/03-quality/TC-001-acceptance-cases.md TC-081；docs/05_SDD_系统详细设计文档_V1.0.md §3；V1/V2/V4/V8/V9/V11/V12 表结构 |
| 影响 | API-ADMIN-03 响应字段、指标/待办/入口权限裁剪、SLA 计算、工作台排序与过滤、测试装配 |
| 建议 | ① 不新增 API op/迁移/错误码：`GET /admin/dashboard`（DASHBOARD_READ 必需，否则 403 AUTH_FORBIDDEN）；可选 `type∈CERT/PROFILE/PRODUCT/CONTENT/TICKET/WITHDRAWAL/REFUND/DISPATCH`、`urgency∈ALL/URGENT/OVERDUE/NORMAL`（大小写不敏感，非法 400 COMMON_PARAM_INVALID「type 不合法」/「urgency 不合法」）；② `overview{}` 字段与权限：ORDER_READ→todayOrders（service_order.created_at 今日）/todayPaidAmountCent+todayPaidAmountYuan（payment_record SUCCESS.paid_at 今日 sum）/todayRefundAmountCent+todayRefundAmountYuan（refund_order REFUNDED.updated_at 今日 sum）；USER_READ→todayNewUsers（user_login_log 首个记录在今日的去重 user_id）；COUNSELOR_READ→onlineCounselors（counselor.account_status=ACTIVE 且 work_status=ONLINE）/onlineListeners（倾听师可见口径 + work_status=ONLINE）；始终含 `date`（Asia/Shanghai）；无权限键不返回；③ `todos[]` 结构：todoId=`<TYPE>-<id>`、type、typeLabel、targetType、targetId、title、submittedAt、slaDeadline、remainingSeconds、slaHours、urgency、urgent、overdue、link；来源与 SLA：CERT（counselor_cert.status=PENDING，COALESCE(submitted_at,created_at)，48h）、PROFILE（counselor_profile_item.audit_status=PENDING，COALESCE(updated_at,created_at)，24h）、PRODUCT（counselor_product.status=PENDING_REVIEW，COALESCE(updated_at,created_at)，24h）、CONTENT（content_item.status=DRAFT，COALESCE(updated_at,created_at)，24h）、WITHDRAWAL（withdrawal.status=PENDING，created_at，24h）、REFUND（refund_order.status=PENDING_REVIEW，created_at，24h）、DISPATCH（dispatch_record.status=FAILED_TIMEOUT 或 status=WAITING 且 timeout_at<=now，deadline=timeout_at）、TICKET（工单表待 TK-047，当前 todoSummary.TICKET=0 且无明细）；④ urgency 口径：remainingSeconds≤0→OVERDUE；0<remainingSeconds≤20%总SLA→URGENT；其余 NORMAL；排序 OVERDUE→URGENT→NORMAL，再按 submittedAt 升序，最多 50 条；每类明细最多取 100 条；⑤ `todoSummary{}`：可见类型计数 + total/urgentCount/overdueCount（按当前权限可见范围统计，不随 type/urgency 过滤变化）；⑥ `entries[]` 快捷入口按权限：ORDER_READ→ORDER_QUERY `/admin/orders`、REVIEW_READ→REVIEW_QUEUE `/admin/reviews`、TICKET_READ→TICKET_CREATE `/admin/tickets`、WITHDRAWAL_READ→WITHDRAWAL_REVIEW `/admin/withdrawals`、ACCESS_APPLY→ACCESS_APPLY `/admin/conversation-access/apply`、CONFIG_READ→CONFIG_VIEW `/admin/configs`；⑦ 权限裁剪：REVIEW_READ→CERT/PROFILE/PRODUCT；CONTENT_READ→CONTENT；TICKET_READ→TICKET；WITHDRAWAL_READ→WITHDRAWAL；ORDER_READ→REFUND/DISPATCH；`*` 全量；新增 `AdminService.hasPermission` 复用当前管理员 ACTIVE 校验；⑧ 不改冻结契约，不新增错误码；⑨ 测试：`AdminDashboardTest`(5) + `AdminPersistenceIT` 工作台断言（真实库超级管理员/财务角色），`m0-smoke.yml` 单测列表登记 `AdminDashboardTest` |
| 状态 | **按建议实施**（2026-12-28，猛爷指示按顺序推进、全部开发完再汇报）；TK-042 实施记录，待猛爷复核 |
| 负责人 | 技术负责人 |
| 结论 | API-ADMIN-03 工作台按权限裁剪概览/待办/入口，SLA 置顶标红与过滤闭环；TICKET 计数为 0 待 TK-047；EVD-159；下一步 TK-043 |


## DCF-017 · M11-TK043 用户与咨询师管理（API-ADMIN-04~08 字段脱敏/权限复用/状态迁移口径）（2026-12-28，按建议推进）

| 字段 | 内容 |
| --- | --- |
| dcf_id | DCF-017 |
| 日期 | 2026-12-28 |
| 类型 | contract-clarification + permission-scope |
| 发现 | ① API-ADMIN-04/05/06/07/08 均 index-only-draft：入参/出参仅摘要，无 page 大小/脱敏口径/详情结构/tabs 列表；② 用户手机号仅存 phone_cipher（AES）与 phone_hash，phoneSuffix 无法走哈希检索；③ V13 角色权限无 COUNSELOR_WRITE，OPERATOR 仅有 USER_WRITE；④ 用户/咨询师状态迁移规则未定义；⑤ 用户无 created_at，注册时间取 user_login_log 最早记录；⑥ 咨询师详情 tabs 归集 7 块但无字段 schema；⑦ 限制接单需不影响进行中订单（TC-065），需明确状态语义 |
| 证据 | docs/02-design/API-001.openapi.yaml（/admin/users、/admin/users/{id}、/admin/users/{id}/status、/admin/counselors、/admin/counselors/{id}、/admin/counselors/{id}/restrict）；PRD 6.3/6.4；docs/03-quality/TC-001-acceptance-cases.md TC-064/TC-065；V2/V3/V4/V7/V9 表；V13 权限种子 |
| 影响 | 用户/咨询师管理接口字段、脱敏与筛选、状态迁移、权限点、审计 detail |
| 建议 | ① 不新增 API op/表/错误码：`GET /admin/users`（USER_READ）：keyword 模糊 nickname/id/city（≤64）、phoneSuffix 4-11 位数字（解密后匹配，非法 400「phoneSuffix 不合法」）、status∈ACTIVE·FROZEN（非法 400「status 不合法」）、page 正整数默认 1（非法 400「page 不合法」），PAGE_SIZE=20，返回 items/total/page/pageSize/hasMore；item 仅返回 phoneMasked（3+****+后4），永不返回 phoneCipher/phoneHash/明文；② `GET /admin/users/{id}`（USER_READ）：不存在 400「用户不存在」；返回 user + orders{total,items≤20}/assessments{total,items≤20}/evaluations{total,items≤20}/loginLogs≤20（registeredAt 取 user_login_log 最早记录）；③ `POST /admin/users/{id}/status`（USER_WRITE）：action∈FREEZE·UNFREEZE（非法 400「action 不合法」）、reasonCode≤64/reasonNote≤255 必填（缺失 400「reasonCode/reasonNote 不能为空」、超长 400「不能超过 N 字」）；FREEZE 仅 ACTIVE→FROZEN 写 frozen_reason=`reasonCode:reasonNote`，UNFREEZE 仅 FROZEN→ACTIVE 清空；非法迁移 409 REVIEW_STATE_CONFLICT「用户状态不允许该操作」；审计 USER_FREEZE/USER_UNFREEZE detail{reasonCode,reasonNote,before,after}；④ `GET /admin/counselors`（COUNSELOR_READ）：certType∈六类认证（APPROVED 过滤，非法 400「certType 不合法」）、accountStatus∈ACTIVE·RESTRICTED·FROZEN（非法 400「accountStatus 不合法」）、page，PAGE_SIZE=20；item 返回 counselorId/userId/name/avatar/gender/ageRange/city/yearsExp/education/bio/rating/serviceCount/workStatus/accountStatus/certs[{type,status}]（每类最新一条）；`GET /admin/counselors/{id}` 不存在 400「咨询师不存在」；返回 counselor + tabs=[BASIC,CERT,PROFILE,PRODUCT,ORDER,EVALUATION,WALLET] + certs（不含 payload 敏感资料）+ profileItems（不含 payload）+ products + orders{total,items≤20}+ evaluations{total,averageRating,items≤20}+ wallet；⑤ `POST /admin/counselors/{id}/restrict`：复用 USER_WRITE（V13 无 COUNSELOR_WRITE；OPERATOR/USER_WRITE 可操作，CS 无 USER_WRITE 403），action∈RESTRICT·UNRESTRICT·FREEZE·UNFREEZE（非法 400「action 不合法」）、reasonCode/reasonNote 必填；迁移 ACTIVE→RESTRICTED→ACTIVE、ACTIVE/RESTRICTED→FROZEN→ACTIVE，非法 409 REVIEW_STATE_CONFLICT「咨询师账号状态不允许该操作」；审计 COUNSELOR_RESTRICT detail{subAction,reasonCode,reasonNote,before,after}；⑥ 状态语义：RESTRICTED 不修改既有订单数据（进行中订单可继续履约结算），FROZEN 由 CounselorAccountService 阻断咨询师端访问；新订单/派单对 RESTRICTED 的前置拦截由订单/派单域后续切片读取该状态补强；⑦ 不改冻结契约；⑧ 测试：`AdminAccountTest`(5) + `AdminPersistenceIT` 真实库断言；`m0-smoke.yml` 登记 |
| 状态 | **按建议实施**（2026-12-28，猛爷指示按顺序推进、全部开发完再汇报）；TK-043 实施记录，待猛爷复核 |
| 负责人 | 技术负责人 |
| 结论 | 用户/咨询师管理五组接口脱敏、详情、状态处置与审计闭环；EVD-160；下一步 TK-044 审核队列 |


## DCF-018 · M11-TK044 审核队列（API-ADMIN-09~11 队列来源/复合 ID/签名 URL/驳回口径）（2026-12-28，按建议推进）

| 字段 | 内容 |
| --- | --- |
| dcf_id | DCF-018 |
| 日期 | 2026-12-28 |
| 类型 | contract-clarification + security-privacy |
| 发现 | ① API-ADMIN-09/10/11 均 index-only-draft：queue 仅给 targetType/status/page 与 items/total/slaDueAt；详情仅 id；决定仅 decision/reasonCode/note 且「驳回说明≥10字」；② review_task 仅认证/档案/商品提交时生成，内容草稿无任务，且 review_task 无 created_at/SLA 字段；③ 路径 id 为 string 未定义格式；工作台链接为 `/admin/reviews?type=CERT&id={bizId}`；④ 材料签名 URL 无既有对象存储签名服务；⑤ 管理员操作审计枚举含 REVIEW_APPROVE/REVIEW_REJECT，但既有业务服务只写 review_log |
| 证据 | docs/02-design/API-001.openapi.yaml（/admin/reviews、/admin/reviews/{id}、/admin/reviews/{id}/decision）；PRD 6.3–6.5；TC-001 TC-045/046/047/053/058/062/063；V1/V2/V12 表；V13 权限种子；T-85-04 |
| 影响 | 审核队列接口字段、ID 口径、SLA、签名 URL、驳回校验、内容审核落库与审计 |
| 建议 | ① 不新增表/迁移/op/错误码：队列以业务表为唯一事实源（认证/专业信息/执业档案/商品/内容，与工作台待办同源），id 采用复合串 `CERT-{id}`/`PROFILE-{id}`/`PRODUCT-{id}`/`CONTENT-{id}`；`GET /admin/reviews`（REVIEW_READ）：targetType∈6 类（非法 400「targetType 不合法」）、status∈PENDING/APPROVED/REJECTED/ALL 默认 PENDING（非法 400「status 不合法」）、page 默认 1（非法 400「page 不合法」），兼容 type∈CERT/PROFILE/PRODUCT/CONTENT 与 id（数字配 type 或复合串）；返回 items/total/page/pageSize=20/hasMore/slaDueAt/generatedAt；SLA 认证 48h、其余 24h，逾期 overdue=status PENDING 且 remainingSeconds≤0；② `GET /admin/reviews/{id}`（REVIEW_READ）：非法/不存在 400「审核记录不存在」；返回 review（含最新 taskId/taskNo/assigneeAdminId/submitterId/version）、snapshot（认证剔除 idNumberCipher，仅保留已脱敏 idNumberMasked/材料 URL）、signedUrls（从快照 URL 字段与 certImages 生成，5 分钟有效 `expiresAt=now+300s`，URL 带 reviewSign/expires 与「仅供审核」水印，本地审查参数模拟签名）、history（review_task→review_log 全量，含 adminName/前后快照）；③ `POST /admin/reviews/{id}/decision`（REVIEW_WRITE）：decision∈APPROVE/REJECT（非法 400「decision 不合法」）；REJECT 缺 reasonCode/note → 400 REVIEW_REASON_REQUIRED；note<10 字 → 400「驳回说明不能少于 10 字」；note>500 或 reasonCode>64 → 400；非 PENDING → 409 REVIEW_STATE_CONFLICT「该记录已被处理，请刷新」；认证/档案/商品复用既有服务；内容 APPROVE→PUBLISHED、REJECT→OFFLINE，并确保 CONTENT review_task 创建/关闭 + review_log 写入；每次决定写管理员审计 REVIEW_APPROVE/REVIEW_REJECT；④ 权限不新增：REVIEW_READ 读（REVIEWER/OPERATOR/RISK/CS 可读）、REVIEW_WRITE 写（REVIEWER/OPERATOR；CS 写 403）；⑤ 不改冻结契约；⑥ 测试：`AdminReviewTest` 5 + `AdminPersistenceIT` 实库断言；`m0-smoke.yml` 登记 |
| 状态 | **按建议实施**（2026-12-28，猛爷指示按顺序推进、全部开发完再汇报）；TK-044 实施记录，待猛爷复核 |
| 负责人 | 技术负责人 |
| 结论 | 审核队列跨 5 类业务统一、详情与审核历史闭环、通过/驳回与内容处置落库；EVD-161；下一步 TK-045 商品内容测评管理 |


## DCF-019 · M11-TK045 商品内容测评管理（API-ADMIN-12~15 权限/审计/字段口径）（2026-12-28，按建议推进）

| 字段 | 内容 |
| --- | --- |
| dcf_id | DCF-019 |
| 日期 | 2026-12-28 |
| 类型 | contract-clarification + permission-scope |
| 发现 | ① API-ADMIN-12/13/14/15 均 index-only-draft：强制下架仅摘要原因，home-slots 更新 body 为 payload 占位，contents/assessments 状态接口参数/返回/分页未定义；② V13 权限点无 PRODUCT_WRITE，仅有 CONTENT_READ/CONTENT_WRITE 与 ASSESSMENT_READ/ASSESSMENT_WRITE；③ AdminAuditAction 无 ASSESSMENT_* 独立动作，仅有 PRODUCT_FORCE_OFF/CONTENT_STATUS；④ 测评定义表状态为 DRAFT/PUBLISHED/OFFLINE，未定义上下架前置状态与下架是否需原因；⑤ 内容与测评无既有分页游标约定；⑥ 首页运营位 body 的 payload 字段未声明结构，既有 ContentService 使用 imageUrl/linkType/linkValue 字段 |
| 证据 | docs/02-design/API-001.openapi.yaml（/admin/products/{id}/force-off-shelf、/admin/home-slots、/admin/home-slots/{id}、/admin/contents、/admin/contents/{id}/status、/admin/assessments、/admin/assessments/{id}/status）；PRD 6.4–6.8；TC-053/054/058/063/TC-ADMIN-01；V1/V3/V11/V12/V13 表与权限种子 |
| 影响 | 管理端商品强制下架/运营位/百科/测评接口字段、权限点选择、审计 detail、状态迁移与冲突 |
| 建议 | ① 不新增表/迁移/op/错误码：强制下架/运营位更新/内容上下架复用 CONTENT_READ/CONTENT_WRITE（OPERATOR、REVIEWER 具备，CS 仅 CONTENT_READ 写 403）；测评列表/上下架使用 ASSESSMENT_READ/ASSESSMENT_WRITE（V13 已含）；② API-ADMIN-12：`POST /admin/products/{id}/force-off-shelf`，reasonCode≤64、note≤255（超长 400「reasonCode/note 不能超过 N 字」），商品不存在 400「商品不存在」，缺原因 400 REVIEW_REASON_REQUIRED「请填写强制下架原因」，非 ON_SALE 409 REVIEW_STATE_CONFLICT；委托 `CounselorProductService.forceOffShelf`，写审计 PRODUCT_FORCE_OFF detail{productId,reasonCode,note,status}，返回 `{productId,status:"OFF_SHELF"}`；③ API-ADMIN-13：`GET /admin/home-slots?cursor=` 透传 `ContentService.adminListHomeSlots`；`PUT /admin/home-slots/{id}` 透传 `ContentService.adminUpdateHomeSlot`（body 的 payload 内容映射为既有 imageUrl/linkType/linkValue/title/status/sort/startAt/endAt），写审计 CONTENT_STATUS targetType HOME_SLOT detail{subAction:HOME_SLOT_UPDATE,slotId,title,status,sort,startAt,endAt}；④ API-ADMIN-14：`GET /admin/contents?type=&status=&cursor=` 透传 `ContentService.adminListContents`；`POST /admin/contents/{id}/status`：不存在 400「内容不存在」、action∈PUBLISH/OFFLINE 非法 400「action 不合法」、reason≤255；状态机 PUBLISH 仅非 PUBLISHED、OFFLINE 仅 PUBLISHED，否则 409 REVIEW_STATE_CONFLICT「内容状态不允许该操作」；委托 `ContentService.adminUpdateContentStatus`；写审计 CONTENT_STATUS targetType CONTENT detail{subAction:CONTENT_PUBLISH\|CONTENT_OFFLINE,contentId,before,status,reason}；返回 `{contentId,status}`；⑤ API-ADMIN-15：`GET /admin/assessments?status=&cursor=`：status∈DRAFT/PUBLISHED/OFFLINE/ALL 默认 ALL（非法 400「status 不合法」），cursor 为 `a:{offset}`（非法 400「cursor 不合法」），pageSize=20，返回 items[assessmentId,title,description,priceCent,priceYuan,questionCount,estimatedMinutes,status,disclaimer,hasDisclaimer,sort,createdAt,updatedAt]/total/hasMore/nextCursor；`POST /admin/assessments/{id}/status`：不存在 400「测评不存在」、action 非法 400「action 不合法」、OFFLINE 缺 reason 400 REVIEW_REASON_REQUIRED「请填写下架原因」、reason≤255；PUBLISH 仅非 PUBLISHED、OFFLINE 仅 PUBLISHED 否则 409 REVIEW_STATE_CONFLICT「测评状态不允许该操作」，乐观 WHERE status 更新；写审计 CONTENT_STATUS targetType ASSESSMENT detail{subAction:ASSESSMENT_PUBLISH\|ASSESSMENT_OFFLINE,assessmentId,before,status,reason}（复用 CONTENT_STATUS，不扩枚举）；⑥ 不改冻结契约；⑦ 测试：`AdminCatalogTest`(5) + `AdminPersistenceIT` 实库断言（造数结束清理）；`m0-smoke.yml` 登记 |
| 状态 | **按建议实施**（2026-12-28，猛爷指示按顺序推进、全部开发完再汇报）；TK-045 实施记录，待猛爷复核 |
| 负责人 | 技术负责人 |
| 结论 | 商品强制下架/运营位/百科/测评四组管理接口对接既有业务服务并补齐状态机、分页、审计与权限；EVD-162；下一步 TK-046 订单退款派单 |

## DCF-020 · M11-TK046 订单退款派单管理（API-ADMIN-16~19 ID 约定/权限/双人复核/状态联动）（2026-12-28，按建议推进）

| 字段 | 内容 |
| --- | --- |
| dcf_id | DCF-020 |
| 日期 | 2026-12-28 |
| 类型 | contract-clarification + schema-extension + permission-scope |
| 发现 | ① API-ADMIN-16/17/18/19 均为 index-only-draft：订单列表/详情字段、退款申请/复核入参与返回、派单筛选与输出未在契约细化；② 订单域存在 service_order 与 assessment_order 两张表且 id 可能撞号，契约未约定统一订单标识；③ V4 refund_order 无业务域列，无法区分同 id 的两类订单退款；④ V13 权限种子中仅 RISK/SUPER_ADMIN 有 REFUND_REVIEW，PRD 6.12 要求财务参与退款复核；⑤ ErrorCode 固定为 `REFUND_SAME_REVIEWER(403,"初审人不能复核该申请")`，与 API-001 操作描述「同人复核 409」的 HTTP 状态不一致；⑥ 审计枚举固定，无独立 ORDER_* 动作，仅有 REFUND_APPLY/REFUND_REVIEW；⑦ 派单记录无筛选枚举约定；⑧ 管理端无审批结果站内通知通道（notification 仅 USER/COUNSELOR 两类） |
| 证据 | docs/02-design/API-001.openapi.yaml（API-ADMIN-16~19，行 7661–8250）；PRD 6.6/6.12；TC-066/067/068/069/215；V4 refund_order、V8 dispatch_record、V11 assessment_order、V13 权限种子；ErrorCode.java / AdminAuditAction.java |
| 影响 | 订单/退款/派单管理接口字段与分页、订单 ID 编码、退款单跨域区分、财务角色权限、退款双人复核阈值与联动状态、审计留痕 |
| 建议 | ① V14 迁移：`refund_order` 增 `order_type VARCHAR(32) NOT NULL DEFAULT 'SERVICE'` 与索引 `idx_refund_order_type(order_id,order_type)`；给 `admin_role` FINANCE 追加 `REFUND_REVIEW`（JSON 幂等）；② 订单 ID 约定：咨询/倾听订单为数字串（兼容 C/L 前缀），测评订单列表/详情输出 `A{id}`；详情路径同时接受数字、`A{id}`、`C/L{id}`、`ASSESSMENT-{id}`、`ASSESSMENT:{id}`（纯数字先查 service_order 再查 assessment_order）；`POST /admin/refunds` 的 orderId 支持数字或 `A{id}`/`ASSESSMENT-`/`ASSESSMENT:`；③ API-ADMIN-16：ORDER_READ；`type∈CONSULT/LISTENING/ASSESSMENT`、`status` 按域合法状态并集、`phoneSuffix` 4–11 位数字、`page` 正整数（非法 400 对应提示）；pageSize=20；合并两类订单按 createdAt 倒序（同时间按 orderId 倒序）分页，手机号仅输出 `phoneMasked`（前 3+****+后 4）；详情返回 `order`（含 refunds[]）/`payment`/`records`/`evaluation`/`timeline`/`conversation`（仅 conversationId/type/status/readOnly/messageCount/callCount/startedAt/endedAt，不返回消息正文）；④ API-ADMIN-17：复用 ORDER_READ；校验订单存在、已支付且非 REFUNDED/CANCELED/PENDING_PAY、无 PENDING_REVIEW 退款（409 REFUND_STATE_CONFLICT）、responsibility∈PLATFORM/COUNSELOR/USER、refundType∈FULL/PARTIAL、amountCent>0 且 ≤ 实付−已 REFUNDED 合计、FULL 须等于可退余额、reason 必填≤500、attachments≤9 条各≤500 存 snapshot；阈值默认 `50000 分` 与 `实付×0.5`（配置项 `zhishan.admin.refund.dual-review-cent` / `dual-review-ratio`），`needSecond = amount>=50000 || amount>=paid*ratio`：小额直接 NEW→PENDING_REVIEW→APPROVED→调 `RefundGateway.refund`→REFUNDED/FAILED 并联动；大额插入 PENDING_REVIEW（review_stage=PENDING_SECOND，first_reviewer_id=申请人）等待复核；refundNo=`RF{yyyyMMdd}{%06d}`；写 REFUND_ORDER 流水与 REFUND_APPLY 审计；⑤ API-ADMIN-18：REFUND_REVIEW（V14 后 FINANCE/RISK/SUPER_ADMIN 具备）；APPROVE/REJECT 之外 400；REJECT 缺 reasonCode 或 note 400 REVIEW_REASON_REQUIRED，reasonCode≤64、note≤500；退款单不存在 400；非 PENDING_REVIEW 409 REFUND_STATE_CONFLICT；`firstReviewerId==当前管理员` 返回固定错误码 `REFUND_SAME_REVIEWER`（ErrorCode.java 固定 HTTP 403，遵循「不新增/不改动固定错误码」红线，HTTP 状态以固定错误码映射为准；契约描述「同人复核 409」留待 CR 统一文字）；驳回：PENDING_REVIEW→REJECTED（second_reviewer_id=复核人、review_stage=DONE），写 REFUND_ORDER 流水与 REFUND_REVIEW 审计（detail 含 decision/REJECT/reasonCode/note/status），不调用渠道、不改订单；通过：PENDING_REVIEW→APPROVED→调渠道成功→REFUNDED（channel_refund_no），订单置 REFUNDED/refund_status=REFUNDED（service 同时取消 PENDING_CONFIRM/CONFIRMED 预约、释放 LOCKED/BOOKED 时段、结束订单会话 read_only=1/status=ENDED/end_reason=ORDER_REFUNDED、通知用户与咨询师 ORDER_REFUNDED、写 CONSULT/LISTENING/ASSESSMENT_ORDER 状态流水；assessment 订单置 REFUNDED、通知用户）；渠道失败→APPROVED→FAILED，service_order.refund_status=FAILED 并通知用户；状态迁移均带 WHERE 旧状态实现幂等，重复复核 409；写 REFUND_REVIEW 审计；⑥ API-ADMIN-19：ORDER_READ；status∈WAITING/ACCEPTED/FAILED_TIMEOUT/CANCELED、counselorId 正整数、timeRange∈TODAY/7D/30D/ALL（默认 ALL；TODAY=Asia/Shanghai 当日 0 点，7D/30D=now−7/30 天）、page 正整数；pageSize=20；输出 items[dispatchId,orderId,orderNo,counselorId,counselorName,status,statusLabel,waitSeconds,timeoutAt,acceptedAt,failReason,abnormal,createdAt]/total/page/pageSize/hasMore；statusLabel=WAITING「等待接单」/ACCEPTED「接单成功」/FAILED_TIMEOUT「接单失败：超时接单」/CANCELED「已取消」；abnormal=FAILED_TIMEOUT 或（WAITING 且 timeoutAt≤now）；⑦ 不新增 API op/错误码/审计枚举；不改冻结文档；⑧ 测试：`AdminOrderTest` 5 + `AdminPersistenceIT` 5b-6 真实 MySQL/HTTP 断言（含造数清理）；`m0-smoke.yml` 登记 `AdminOrderTest` 并更新 IT 描述为 Flyway V1→V14；⑨ 失败结果通知申请人：notification 仅 USER/COUNSELOR 两态，不新增管理员通知表/列，申请与复核结果以 refund_order + state_transition_log + admin_audit_log 留痕，客服/财务通过订单详情 refunds[] 查看；如后续要求管理员站内信另行立 CR |
| 状态 | **按建议实施**（2026-12-28，猛爷指示按顺序推进、全部开发完再汇报；DCF-013~019 均按建议实施）；TK-046 实施记录，待猛爷复核 |
| 负责人 | 技术负责人 |
| 结论 | 订单/退款/派单四组管理接口落地：统一订单查询与详情、退款单跨域区分与双人复核联动、派单异常监管；EVD-163；下一步 TK-047 工单与会话调阅 |
