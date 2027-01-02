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

## DCF-021 · M11-TK047 工单与会话调阅（API-ADMIN-20~23 表结构/权限/调阅范围与脱敏口径）（2026-12-28，按建议推进）

| 字段 | 内容 |
| --- | --- |
| dcf_id | DCF-021 |
| 日期 | 2026-12-28 |
| 类型 | contract-clarification + schema-extension + permission-scope |
| 发现 | ① API-ADMIN-20~23 均为 index-only-draft：工单列表筛选/返回、actions 各 action 的必填与状态迁移、调阅申请/审批/查看的字段与错误码未细化；② DATA-001（1.0.0 冻结）无 complaint_ticket / ticket_event / conversation_access_request / conversation_access_log 表，SDD 3.2 仅给字段清单；③ V13 权限种子 RISK 有 ACCESS_REVIEW 但无 ACCESS_APPLY，而 PRD 6.7/6.12 规定客服或风控均可发起调阅；④ 固定 30 个错误码无「调阅同人审批」专用码，可用 AUTH_FORBIDDEN；⑤ 契约 POST /admin/conversation-access 仅含 ticketId/orderId/reason/scope/timeRange，无 sessionId，需由订单解析 ORDER 会话；⑥ 契约 GET messages 响应 messages 被草稿为 string，实际需数组；⑦ 原始 IMAGE/VOICE content 存原始 URL，而 SDD 5.5/PRD 6.7 要求响应不下发原始媒体下载地址、仅水印/短时签名媒体；⑧ 调阅到期后状态 EXPIRED 需在查看时惰性落库，若在同一事务抛异常会回滚；⑨ API-001 无调阅申请撤销 op，无工单创建 op（用户端 API-SESSION-13 属 TK-055） |
| 证据 | docs/02-design/API-001.openapi.yaml（/admin/tickets、/admin/tickets/{id}/actions、/admin/conversation-access、/admin/conversation-access/{id}/review、/admin/conversations/{id}/messages）；PRD 6.7/6.12/6.13；SDD 3.2/5.5/6.3；TC-ADMIN-07/08/01；V1/V3/V4/V13 表与权限种子；ErrorCode.java / AdminAuditAction.java |
| 影响 | 管理端工单处理与调阅接口字段、表结构、RISK 权限、调阅可见人与脱敏策略、状态机与错误码映射、审计与访问日志留痕 |
| 建议 | ① V15 迁移：按 SDD 3.2 新增 `complaint_ticket`（含 reply_text/replied_at/sla_first_response_at/sla_resolve_at/first_responded_at/resolved_at/closed_at/updated_at）、`ticket_event`（只追加）、`conversation_access_request`（含 review_note/approver_id/approved_at/expires_at）、`conversation_access_log`（只追加）；`admin_role` RISK 幂等追加 `ACCESS_APPLY`（复核权限仍为 ACCESS_REVIEW，申请人不可自审）；② 工单：`GET /admin/tickets`（TICKET_READ）支持 status/type/sourceType/orderId/page，pageSize=20，items 含基础字段+SLA 截止/超时标记+events 时间线；`POST /admin/tickets/{id}/actions`（TICKET_WRITE）action∈ACCEPT/RESOLVE/REJECT/CLOSE/REPLY；ACCEPT 仅 OPEN→PROCESSING；RESOLVE/REJECT 仅 PROCESSING（需 conclusion+note；REJECT 缺任一项 400 REVIEW_REASON_REQUIRED）；CLOSE 允许 OPEN/RESOLVED/REJECTED 且必填 note；REPLY 仅非 CLOSED 且必填 reply；其余 409 REVIEW_STATE_CONFLICT；工单不存在 400；event 只追加 + TICKET_ACTION 审计；有 user_id 且带回复或 RESOLVE/REJECT 时写 notification（TICKET_REPLY/TICKET_RESULT，ref_type=TICKET）；③ 调阅申请：`POST /admin/conversation-access`（ACCESS_APPLY）ticketId 支持 id 或 ticket_no、orderId 支持数字或 C/L 前缀（须属 service_order；工单已关联订单则须一致；订单须有 ORDER 会话），reason 必填≤500，scope∈TEXT/IMAGE/VOICE/CALL（数组或逗号串，ALL 展开四项），timeRange∈ALL/24H/7D/30D；同工单+订单已有 REQUESTED 409 REVIEW_STATE_CONFLICT；requestNo=`AR{yyyyMMdd}{%06d}`、status=REQUESTED，写 ACCESS_APPLY 审计；④ 审批：`POST /admin/conversation-access/{id}/review`（ACCESS_REVIEW，RISK/SUPER_ADMIN）；decision∈APPROVE/REJECT；REJECT 缺 note 400 REVIEW_REASON_REQUIRED；非 REQUESTED 409 REVIEW_STATE_CONFLICT；申请人自审 403 AUTH_FORBIDDEN（不新增错误码）；APPROVE→APPROVED、expires_at=now+24h（`zhishan.admin.access.expire-hours` 默认 24），REJECT→REJECTED 无 expiresAt；写 ACCESS_REVIEW 审计；⑤ 查看：`GET /admin/conversations/{id}/messages?requestId=`（ACCESS_APPLY）requestId 必填且支持 id/申请单号；REQUESTED/REJECTED/REVOKED 403 ACCESS_NOT_APPROVED；APPROVED 过期则置 EXPIRED 并 410 ACCESS_EXPIRED（服务方法 @Transactional(noRollbackFor=ApiException.class) 保证状态落库）；仅申请人可查看（其他管理员含审批人 403 AUTH_FORBIDDEN）；会话须与申请 session_id/order_id 匹配；按 scope 映射消息类型（TEXT→TEXT/SYSTEM_TIP/ORDER_CARD；IMAGE/VOICE/CALL→IMAGE/VOICE/CALL_RECORD）和 timeRange 过滤，最多 500 条 truncated=true；响应 readOnly=true、watermarkToken=`WM.{requestId}.{adminId}.{millis}.{rand}`、watermarkText=`姓名(账号) yyyy-MM-dd HH:mm:ss 申请单号`、messages；TEXT 原文/撤回消息保留原文并 recalled=true；IMAGE/VOICE 不下发原始 URL，仅 `mediaRestricted=true` + content=JSON{type,mediaAccess:"WATERMARK_ONLY",imageCount 或 durationSec}（短时签名媒体网关后续 CR 实现）；每次查看写 conversation_access_log（VIEW/seqFrom/seqTo/IP/UA）+ ACCESS_VIEW 审计（targetType ACCESS_REQUEST）；⑥ 不新增 API op/错误码/审计枚举；不改冻结文档；⑦ 测试：`AdminTicketTest` 5 + `AdminPersistenceIT` 5b-7 真实 MySQL/HTTP 断言（含造数清理）；`m0-smoke.yml` 登记 `AdminTicketTest` 并将 IT 描述更新为 V1→V15；⑧ 用户端投诉提交入口不属 TK-047（由 TK-055/API-SESSION-13 落地），本卡不新增该 op；工单来自 user 端/客服代建时按同表结构写入 |
| 状态 | **按建议实施**（2026-12-28，猛爷指示按顺序推进、全部开发完再汇报；DCF-013~020 均按建议实施）；TK-047 实施记录，待猛爷复核 |
| 负责人 | 技术负责人 |
| 结论 | 工单处理与会话调阅闭环落地：V15 四表 + RISK ACCESS_APPLY，工单状态机/通知/审计、调阅申请/审批/自审拦截/24h 到期/只读水印/原始媒体 URL 不下发/访问日志与审计；EVD-164；下一步 TK-048 提现审核与财务对账导出 |

## DCF-022 · M11-TK048 提现审核、财务对账与受控导出（API-ADMIN-24~27 表结构/阈值/权限与导出口径）（2026-12-28，按建议推进）

| 字段 | 内容 |
| --- | --- |
| dcf_id | DCF-022 |
| 日期 | 2026-12-28 |
| 类型 | contract-clarification + schema-extension + permission-scope |
| 发现 | ① API-ADMIN-24-GET/25/26/27 均为 index-only-draft：列表/详情返回字段、审核入参、对账 summary/diffs、导出返回与错误映射未细化；② DATA-001（1.0.0 冻结）无 reconciliation_batch / reconciliation_diff / export_task 表，SDD 3.2 仅给字段清单；③ SDD §5.4 提现审核要求双人复核且复核人≠初审人，PRD 6.8/6.12 阈值 5000 元（500000 分），SDD §9 示例 `withdrawal.second_review_threshold_cent=50000`，M7 已按 `zhishan.wallet.second-review-threshold-cent=50000` 落地且 Wallet 单测硬断言 50000；④ 固定 20 个审计动作有 WITHDRAWAL_REVIEW/EXPORT，固定 30 个错误码有 AUTH_FORBIDDEN / WALLET_SAME_REVIEWER / REVIEW_STATE_CONFLICT / REVIEW_REASON_REQUIRED / COMMON_RATE_LIMITED；⑤ V13 权限种子 FINANCE 有 WITHDRAWAL_READ/WITHDRAWAL_REVIEW/RECONCILIATION_READ/EXPORT 但无 REVIEW_READ，RISK 无 WITHDRAWAL_READ（PRD 6.13 要求财务与风控可见脱敏卡号）；⑥ 尚无财务负责人独立角色，大额复核需收敛至 SUPER_ADMIN；⑦ 无真实支付渠道账单来源，对账需可替换的渠道账单适配器；⑧ API-001 无导出文件下载/查询 op，导出需同步返回内容；⑨ 钱包侧（M7）时间字段采用 UTC 墙钟，订单/对账采用上海墙钟；⑩ 列表契约未含金额区间参数（PRD 6.8 要求按金额区间筛选） |
| 证据 | docs/02-design/API-001.openapi.yaml（/admin/withdrawals、/admin/withdrawals/{id}、/admin/withdrawals/{id}/review、/admin/finance/reconciliation、/admin/exports）；PRD 6.8/6.12/6.13；SDD 5.4/7/9；TC-ADMIN-09/12；V1/V3/V6/V9/V13 表与权限种子；WalletService/WalletMapper/WithdrawalRow；ErrorCode.java / AdminAuditAction.java |
| 影响 | 管理端财务模块接口字段、V16 表结构、RISK 权限、提现双人复核角色门槛与阈值口径、对账汇总口径、导出权限/限流/水印/截断与审计留痕 |
| 建议 | ① V16 迁移：新增 `reconciliation_batch`（batch_no 唯一、channel、biz_date、period_type、total_count、total_amount_cent、local_amount_cent、channel_amount_cent、diff_count、status MATCHED/DIFF、created_at，唯一键 (channel,biz_date,period_type)）、`reconciliation_diff`（batch_id、ref_type、ref_no、expected_amount_cent、actual_amount_cent、diff_type∈MISSING_IN_CHANNEL/EXTRA_IN_CHANNEL/AMOUNT_MISMATCH、status OPEN、created_at）、`export_task`（task_no 唯一、report_type、filters JSON、reason、requested_by/requested_by_name、status、file_name、row_count、truncated、watermark、content MEDIUMTEXT、created_at、finished_at）；`admin_role` RISK 幂等追加 `WITHDRAWAL_READ`；不新增 API op/错误码/审计枚举；不改冻结文档；② 提现列表 `GET /admin/withdrawals`（WITHDRAWAL_READ）：status∈PENDING/PAID/REJECTED/FAILED、timeRange∈TODAY/7D/30D/ALL（since 按 UTC 墙钟换算，TODAY 取上海日初转 UTC）、page≥1（pageSize=20 按 created_at DESC,id DESC）；补充 minAmountCent/maxAmountCent（非负且 min≤max，非法 400）满足 PRD 6.8 金额区间筛选；③ 提现详情 `GET /admin/withdrawals/{id}`：id 支持数字或单号，不存在 400「提现单不存在」；返回 withdrawal + counselor + wallet（platform/wechat/frozen/available/ total）+ transactions（≤20 条账变）+ withdrawalHistory（≤10 条）；bankInfo 仅 bankName/cardNoTail/cardNoMasked=`**** **** **** {后4位}`，不带 accountName、手机号、密文；④ 提现审核 `POST /admin/withdrawals/{id}/review`（WITHDRAWAL_REVIEW）：decision∈APPROVE/REJECT；reasonCode≤64、note≤500；REJECT 需 reasonCode+note 同时必填（缺 400 REVIEW_REASON_REQUIRED）；非 PENDING 或 stage∉FIRST/SECOND → 409 REVIEW_STATE_CONFLICT；大额（沿用 M7/SDD 默认 50000 分，比 PRD 500000 分更严格，可通过 `zhishan.wallet.second-review-threshold-cent` 调为 500000，待猛爷复核）初审通过转 SECOND；stage=SECOND 仅 SUPER_ADMIN 可复核（其他角色 403 AUTH_FORBIDDEN「仅超级管理员可复核大额提现」），且复核人≠初审人（同人 403 WALLET_SAME_REVIEWER）；执行复用 `WalletService.review`（Mock 打款返回 `PAY{withdrawNo}` 核销冻结；驳回释放冻结并写 WITHDRAW_RETURN 流水；reject_reason 存 note、原因码入审计 detail）；写 WITHDRAWAL_REVIEW 审计（targetType WITHDRAWAL）；⑤ 对账 `GET /admin/finance/reconciliation`（RECONCILIATION_READ）：channel∈ALL(默认)/WECHAT/ALIPAY；period 缺省=上海今天，`yyyy-MM-dd`→DAY，`yyyy-MM`→MONTH（from=月初, to=min(月末,今天)）；非法/未来 400；每次查询对 [from,to] 每日×各渠道若 `findReconBatch(ch,d,'DAY')` 为空则 `runDailyReconciliation` 懒生成（幂等，batch_no=`RC{yyyyMMdd}{W|A}{id6}`）；本地 `payment_record(SUCCESS, paid_at)` + `refund_order(REFUNDED, updated_at)` 组成本地账单，与 `ChannelBillGateway.fetch` 比对（默认 `MockChannelBillGateway` 以本地账为渠道账，正常恒一致；真实渠道账单后续 CR）；差异三类 MISSING_IN_CHANNEL(expected=local,actual=0)/EXTRA_IN_CHANNEL(expected=0,actual=channel)/AMOUNT_MISMATCH；summary 含 orderIncomeCent（支付实收）、extraTimeIncomeCent（ACCEPTED 加时，responded_at 窗口）、refundCent、commissionCent（已支付有效订单 paid−counselor_income）、withdrawalCent（PAID 且 paid_at 在窗口，UTC 换算）、platformBalanceCent（wallet platform+wechat+frozen）与 localNetCent/channelBillAmountCent/diffAmountCent/totalCount/batchCount/diffCount；⑥ 受控导出 `POST /admin/exports`（EXPORT 且按报表再校验对应读权限防绕过：DASHBOARD→DASHBOARD_READ+工作台口径、RECONCILIATION→RECONCILIATION_READ+对账口径、REVIEW_STATS→REVIEW_READ+review_task 按 biz_type/status 统计）：reportType 非法 400；reason 必填≤500；filters 可空/Map/JSON 串≤2000；同管理员 5 次/分钟限流 429 COMMON_RATE_LIMITED（`zhishan.admin.export.rate-per-minute`）；同步生成 CSV（头尾水印 `姓名(账号) yyyy-MM-dd HH:mm:ss` + 导出原因/时间，分节 `## 经营概览/待办汇总`、`## 对账汇总/差异清单`、`## 审核统计`），行数上限 `zhishan.admin.export.max-rows` 默认 10000 超出 truncated=true，fileName=`export_{type}_{yyyyMMddHHmmss}.csv`，task_no=`EX{yyyyMMdd}{id6}`；写 export_task 与 EXPORT 审计（targetType EXPORT_TASK）；返回 exportTaskId/taskNo/reportType/.../content；导出不含会话原文；⑦ 导出文件下载/异步任务 API-001 无对应 op，留后续 CR；⑧ 测试：`AdminFinanceTest` 5 + `AdminPersistenceIT` 5b-8 真实 MySQL/HTTP 断言（含造数清理）；`m0-smoke.yml` 登记 `AdminFinanceTest` 且 IT 描述更新为 V1→V16 |
| 状态 | **按建议实施**（2026-12-28，猛爷指示按顺序推进、全部开发完再汇报；DCF-013~021 均按建议实施）；TK-048 实施记录，待猛爷复核 |
| 负责人 | 技术负责人 |
| 结论 | 提现审核/财务对账/受控导出闭环落地：V16 三表 + RISK WITHDRAWAL_READ；提现脱敏与双人复核（超管复核、同人拦截）、对账日批次幂等与差异清单、三类报表导出权限/水印/限流/截断/审计；EVD-165；下一步 TK-049 系统配置 |

## DCF-023 · M11-TK049 系统配置（API-ADMIN-28~29 表结构/权限/草稿发布复核与回滚口径）（2026-12-28，按建议推进）

| 字段 | 内容 |
| --- | --- |
| dcf_id | DCF-023 |
| 日期 | 2026-12-28 |
| 类型 | contract-clarification + schema-extension + permission-scope |
| 发现 | ① API-ADMIN-28-GET/PUT、API-ADMIN-29（publish/rollback 共用 api-id）为 index-only-draft：list 返回字段、PUT/publish/rollback 入参与返回、错误映射未细化；② DATA-001（1.0.0 冻结）无 config_item / config_version 表，SDD 3.2 仅给字段清单；③ API-ADMIN-28-GET 契约列出 query 参数 value/reason，语义不适用于读取，需忽略；④ 固定 20 个审计动作仅有 CONFIG_PUBLISH/CONFIG_ROLLBACK，无 CONFIG_DRAFT/CONFIG_REVIEW，草稿保存与复核驳回无对应动作；⑤ PRD 6.12 要求风控合规为系统配置发布复核人，但 V13 权限种子 RISK 无 CONFIG_READ/CONFIG_REVIEW（且不应有 CONFIG_WRITE/CONFIG_PUBLISH）；⑥ SDD 状态枚举 ConfigStatus 仅 DRAFT/PUBLISHED/ROLLED_BACK，无 ARCHIVED，历史保留由只追加版本表表达；⑦ 契约 publish 返回 `version` 字段为 string，需约定为版本号字符串；⑧ API-001 无草稿删除/查询版本列表专用 op，版本历史挂入 GET /admin/configs items[].versions；⑨ 涉敏发布待复核需返回 202 并持久化待复核记录，事务不能因业务异常回滚；⑩ 内容审核分组（retention 留存与内容审核）与优惠券占位（PRD 6.9 默认关闭）需在读取响应中显式呈现 |
| 证据 | docs/02-design/API-001.openapi.yaml（/admin/configs、/admin/configs/{id}、/admin/configs/{id}/publish、/admin/configs/{id}/rollback）；PRD 6.9/6.11/6.12；SDD 3.2/5.5/6.4/9/11；BDD F-ADM-06；PDD 281；TC-ADMIN-10；V13 权限种子；ConfigStatus.java / ErrorCode.java / AdminAuditAction.java |
| 影响 | 管理端系统配置接口字段、V17 表结构与种子数据、RISK 权限、草稿/发布/复核/回滚状态机、审计留痕、优惠券占位呈现 |
| 建议 | ① V17 迁移：新增 `config_item`（id、config_key 唯一、config_group、config_name、value VARCHAR(1000)、default_value、value_type INT/BOOL/JSON/STRING、need_review TINYINT、scope、current_version、updated_by/updated_by_name、published_at、created_at、updated_at，KEY config_group）与 `config_version`（id、config_key、version_no、value、status 默认 DRAFT、approval_status 默认 NONE、submitted_by/name/at、reviewed_by/name/at、review_note、published_by/name/at、change_reason、rollback_from_version、created_at；UNIQUE(config_key,version_no)、KEY(config_key,status)、KEY(created_at)）；种子 28 个配置项 9 分组：trade 交易 5（consult.pay_timeout_minutes=15、consult.confirm_timeout_hours=24、order.cancel_free_hours=24、admin.refund.dual_review_cent=50000、admin.refund.dual_review_ratio=0.5）、service 服务计时 5（service.grace_seconds=5、call.ring_timeout_seconds=60、extra_time.response_timeout_seconds=120、extra_time.supported_minutes=[15,30]、extra_time.price_per_15min_cent=1500）、message 消息 1（message.recall_minutes=2）、dispatch 派单 1（dispatch.timeout_seconds=60）、evaluation 评价 1（evaluation.period_days=7）、settlement 结算与提现 4（withdrawal.min_amount_cent=1000、withdrawal.second_review_threshold_cent=50000、refund.second_review_threshold_cent=50000、admin.export.max_rows=10000）、retention 留存与内容审核 7（retention.months=6、admin.audit.retention_months=12、access.expire_hours=24、moderation.text=true、moderation.image_ocr=false、moderation.voice_asr=false、promotion 独立组）、promotion 营销占位 1（promotion.enabled=false）、admin 管理后台 4（admin.login.max_failures=5、admin.login.lock_minutes=15、admin.idle_timeout_minutes=30、admin.config.dual_review=true）；每项 config_item INSERT…SELECT 生成 V1 PUBLISHED/APPROVED 初始版本（submitted/published=admin id=1「系统初始化」，change_reason「系统初始化默认配置」）；`admin_role` RISK 幂等 JSON_ARRAY_APPEND 追加 `CONFIG_READ`、`CONFIG_REVIEW`（不授予 CONFIG_WRITE/CONFIG_PUBLISH）；不新增 API op/错误码/审计枚举；不改冻结文档；② GET /admin/configs（CONFIG_READ）：忽略契约上不适用的 value/reason 查询参数；返回 `config`（已发布 key→value map 的 JSON 字符串）、`versionDraft`（最新 DRAFT 版本 id 字符串，无则 ""）、`total`、`groups:[{group,label,items}]`（9 组标签：交易/服务计时/消息/派单/评价/结算与提现/留存与内容审核/营销占位/管理后台）、`items`（configId/configKey/configName/group/groupLabel/value/defaultValue/valueType/needReview/scope/currentVersion/updatedBy/updatedByName/publishedAt/createdAt/updatedAt + versions[]：versionId/versionNo/value/status/statusLabel 草稿·已发布·已回滚/approvalStatus/approvalStatusLabel 未提交复核·待复核·已通过·已驳回/submitted*/reviewed*/reviewNote/published*/changeReason/rollbackFromVersion/createdAt）、`couponPlaceholder:{enabled:false,status:"PLACEHOLDER",note:"优惠券 / 红包配置为占位，功能开关默认关闭，不参与本期结算",fields:[name/type/faceValue/threshold/scope/validity/totalQuota/perUserLimit]}`；权限：SUPER_ADMIN `*`、OPERATOR CONFIG_READ、RISK CONFIG_READ/CONFIG_REVIEW 可读；CS/FINANCE 403 AUTH_FORBIDDEN；③ PUT /admin/configs/{id}（CONFIG_WRITE）：id 支持数字 configId 或 configKey（不存在 400「配置项不存在」）；body {value,reason} 必填；value 按 value_type 校验：INT 非负整数≤1e9（400「配置值必须为非负整数」）、BOOL true/false 小写归一（400「配置值必须为 true 或 false」）、JSON 合法（Map/List 自动序列化，否则 400「配置值必须为合法 JSON」）、STRING≤1000；reason 必填≤500（缺 400「请填写修改原因」，超长 400「修改原因不能超过500字」）；对 config_item 行锁（SELECT … FOR UPDATE）后 version_no=max+1 新增 DRAFT/NONE 版本（不合并旧草稿），不改 config_item 线上值；不写审计（固定枚举无 CONFIG_DRAFT，原因落 config_version.change_reason）；返回 {config: configKey, versionDraft: 版本 id 字符串, item, draft}；④ POST /admin/configs/{id}/publish（按 decision 分权：SUBMIT 需 CONFIG_PUBLISH，APPROVE/REJECT 需 CONFIG_REVIEW）：body {versionId,decision,reason} 必填；decision 非 SUBMIT/APPROVE/REJECT → 400「decision 不合法」；reason 缺失 400「请填写修改原因」/超长 400；versionId 支持版本行 id 或数字/`V{n}` 版本号（找不到 400「配置版本不存在」）；SUBMIT：版本须 DRAFT、approvalStatus 非 PENDING_REVIEW/REJECTED、versionNo=max（否则 409 CONFIG_VERSION_CONFLICT）；`requiresReview` = config_item.need_review=1 且全局 `admin.config.dual_review` 值不为 "false"；需复核 → 版本置 approval_status=PENDING_REVIEW、submitted_*=当前管理员、change_reason=reason、review_note=null 后抛 `ApiException(CONFIG_APPROVAL_REQUIRED)`（HTTP 202，服务方法 `@Transactional(noRollbackFor = ApiException.class)` 保留待复核记录）；无需复核 → 直接 PUBLISHED/APPROVED 并更新 config_item；APPROVE/REJECT：版本须 DRAFT 且 PENDING_REVIEW（否则 409 CONFIG_VERSION_CONFLICT）；复核人 adminId==submittedBy → 403 AUTH_FORBIDDEN「复核人不可与提交人相同」；REJECT → approval_status=REJECTED、reviewed_by/name/at、review_note=reason，不改线上值、不写审计；APPROVE → 同发布路径（published_by=复核人，写审计）；发布写 CONFIG_PUBLISH 审计（targetType CONFIG，targetId=configKey，detail 含 configKey/decision/versionId/versionNo/prevVersion/prevValue/value/needReview/reason/submittedBy/reviewedBy/rollbackFromVersion）；返回 version（版本号字符串）/versionId/versionNo/config/configKey/configName/value/status/statusLabel/approvalStatus/approvalStatusLabel/reviewNote/publishedAt/currentVersion/item/versionDetail + decision/prevValue/prevVersion；⑤ POST /admin/configs/{id}/rollback（CONFIG_PUBLISH）：body {versionId,decision?,reason}，decision 可省默认 ROLLBACK 或 ROLLBACK/CONFIRM/APPROVE（其他 400「decision 不合法」）；reason 必填；目标版本须 status=PUBLISHED 且 versionNo≠current_version（否则 409 CONFIG_VERSION_CONFLICT「只能回滚至历史已发布版本」）；当前版本行置 ROLLED_BACK（WHERE status='PUBLISHED'），以目标版本值新建 max+1 版本 PUBLISHED/APPROVED（rollback_from_version=目标版本号、change_reason=reason、review_note「回滚生成新版本」），更新 config_item 当前值/版本，写 CONFIG_ROLLBACK 审计（targetType CONFIG，detail 含 configKey/decision/fromVersion/toVersion/newVersion/versionId/prevValue/value/reason）；返回 resultBase + decision=ROLLBACK + rollbackFromVersion；⑥ 状态枚举沿用 ConfigStatus（DRAFT/PUBLISHED/ROLLED_BACK），不使用 SDD 未落地的 ARCHIVED；历史版本永久保留、只追加不改；发布/回滚后仅对新请求/新订单生效（服务端不回溯订单快照）；时间采用 Asia/Shanghai 墙钟；⑦ 测试：`AdminConfigTest` 5 + `AdminPersistenceIT` 5b-9 真实 MySQL/HTTP 断言（含恢复基线与清理）；`m0-smoke.yml` 登记 `AdminConfigTest` 且 IT 描述更新为 V1→V17 |
| 状态 | **按建议实施**（2026-12-28，猛爷指示按顺序推进、全部开发完再汇报；DCF-013~022 均按建议实施）；TK-049 实施记录，待猛爷复核 |
| 负责人 | 技术负责人 |
| 结论 | 系统配置草稿/发布/双人复核/版本/回滚闭环落地：V17 两表 + 28 项基线种子 + RISK CONFIG_READ/CONFIG_REVIEW；草稿校验不生效、涉敏 202 待复核、同人复核拦截、驳回不改线上值、回滚生成新版本历史保留、发布/回滚审计、优惠券占位；EVD-166；下一步 TK-050 看板口径与受控导出 |

## DCF-024 · M11-TK050 运营数据看板、指标口径、权限数据范围与受控导出（API-ADMIN-03 / API-ADMIN-27 扩展口径）（2026-12-28，按建议推进）

| 字段 | 内容 |
| --- | --- |
| dcf_id | DCF-024 |
| 日期 | 2026-12-28 |
| 类型 | contract-clarification + response-extension + permission-scope |
| 发现 | ① API-001 无「看板指标/专项看板/筛选」专用 op，仅有 `GET /admin/dashboard`（API-ADMIN-03，index-only-draft，原 I/O `出：todos[], overview{}`）与 `POST /admin/exports`（API-ADMIN-27，已含 DASHBOARD）；② PRD 6.10 要求经营概览 14 项指标、今日/近 7 日/近 30 日/自定义区间、五类专项看板（订单/咨询师/倾听/评价与投诉/财务）与业务类型/时间/渠道/服务方式筛选，但 service_order 仅有支付渠道 `pay_channel`（WECHAT/ALIPAY），无「客户端渠道 App/小程序」字段；③ PRD 6.10/6.13 导出限运营/财务/风控，PRD 6.13 要求最小权限与数据范围（页面/接口/字段三级）；④ V13 权限种子：OPERATOR 有 DASHBOARD_READ/ORDER_READ/TICKET_READ/COUNSELOR_READ/USER_READ/EXPORT 但无 WITHDRAWAL_READ/RECONCILIATION_READ；FINANCE 有 DASHBOARD_READ/ORDER_READ/WITHDRAWAL_READ/RECONCILIATION_READ/EXPORT 但无 COUNSELOR_READ/TICKET_READ；⑤ 数据表无 `counselor.created_at`（用 counselor_cert.submitted_at/created_at 统计周期认证申请）；⑥ 固定 30 个错误码/20 个审计动作/无新迁移：TK-050 不新增 API op、不改固定枚举、不新增 V18；⑦ 客服（CS）无 EXPORT 仍可查看其数据范围内的部分看板；⑧ 现有「今日概览」旧字段被既有单测/IT 断言依赖，需向后兼容 |
| 证据 | docs/02-design/API-001.openapi.yaml（API-ADMIN-03 GET /admin/dashboard、API-ADMIN-27 POST /admin/exports）；PRD 6.10/6.13；TC-ADMIN-13；V1 service_order / V3 counselor、counselor_cert / V4 refund_order、evaluation、dispatch_record / V6 withdrawal / V13 admin_role / V15 complaint_ticket / V16 export_task、reconciliation_diff / V17 config_item；AdminRole 权限种子；AdminFinanceService、AdminDashboardService |
| 影响 | 管理端经营看板响应结构、指标口径、筛选参数、专项看板角色数据范围、DASHBOARD 导出内容与权限裁剪；不新增表/迁移/API op/错误码/审计枚举 |
| 建议 | ① 复用 API-ADMIN-03，不新增 op：`GET /admin/dashboard` 原有 `type/urgency` 之外新增 optional 查询参数 `range`（TODAY/7D/30D/CUSTOM，默认 TODAY）、`from`/`to`（yyyy-MM-dd；CUSTOM 必填且 from≤to、to≤今天、跨度≤366 天；7D=今天−6..今天，30D=今天−29..今天，按 Asia/Shanghai 自然日换算 [from 00:00, to+1 00:00) 传入 Mapper）；`bizType`（CONSULT/LISTENING，ALL/缺省=null）、`serviceMode`（TEXT/VOICE/VIDEO）、`channel`。PRD 的「渠道 App/小程序」当前数据模型无客户端渠道字段，不伪造数据：`channel` 落地为支付渠道 WECHAT/ALIPAY 过滤，并在 `metricDefinitions.channel` 明确说明；非法枚举/非法日期/未来日期/超 366 天返回 400 COMMON_PARAM_INVALID；② 响应在保留旧字段（overview.today*、todos、todoSummary、entries、generatedAt）基础上新增：`range`（key/label/fromDate/toDate/fromAt/toAt）、`filters`（range/bizType/serviceMode/channel，未指定为 "ALL"，含 fromDate/toDate）、`metrics`、`boards`、`restrictedBoards`、`metricDefinitions`（口径说明，服务端口径为唯一来源，卡片与明细同源）；③ 14 项经营指标及口径：按 ORDER_READ 输出 `gmvCent/Yuan`（窗口内创建订单 total_amount_cent 合计）、`paidAmountCent/Yuan`（paid_at 窗口且 paid_amount_cent>0 且状态非待支付/取消）、`paidOrderCount`、`avgOrderValueCent/Yuan`（实付/支付订单数四舍五入到分，分母 0 返回 0）、`orderTotalCount`、`canceledOrderCount`、`cancelRate`（取消数/创建总数）、`refundCount/refundAmountCent/refundRate`（refund_order order_type=SERVICE 且 REFUNDED，金额/实付，排除取消单）、`consultOrderCount`、`listeningOrderCount`、`reviewCount`、`avgRating`（2 位）、`goodReviewRate`（≥4 星/评价数）、`listeningDispatchCount`、`listeningAcceptRate`（ACCEPTED/派单总量）、`avgFirstResponseSeconds`（倾听派单 accepted_at−created_at 平均值，1 位）、`complaintCount`（TICKET_READ）、`complaintRate`（投诉数/创建订单总数，同时有 ORDER_READ+TICKET_READ）、`newUsers`（USER_READ，复用 countTodayNewUsers 语义按区间）、`onlineCounselors`/`onlineListeners`（COUNSELOR_READ，当前快照非区间）、`withdrawalSuccessRate`（WITHDRAWAL_READ，PAID/(PAID+REJECTED+FAILED)，按申请 created_at 落在区间）；比率统一 0..1 保留 4 位小数，分母为 0 一律返回 0.0，不输出 NaN/Infinity；④ 五类专项看板与最小权限数据范围（无权限的看板不返回并计入 `restrictedBoards[]`，看板内无权子块不返回并记 `restrictedParts[]`）：`orders`（ORDER_READ：totalOrders/gmv/paid/byType/byStatus/byServiceMode，维度项 {value,label,count,amountCent}；状态标签 待支付/待确认/待服务/服务中/待评价/已完成/已取消/已退款，业务类型 咨询订单/倾听订单，服务方式 图文/语音/视频/未指定）、`listening`（ORDER_READ：totalDispatches/accepted/failedTimeout/canceled/waiting/successRate/timeoutRate/avgAcceptSeconds）、`counselors`（COUNSELOR_READ：totalCounselors、certApps/certApproved/certRejected/certPending（counselor_cert 周期提交）、certApprovalRate=approved/(approved+rejected)、avgRating、avgResponseSeconds、topCounselors（ORDER_READ 时 Top10 已支付订单数/实付/评分，否则记 restrictedParts=["topCounselors"]））、`evaluationsComplaints`（evaluation 子块需 ORDER_READ：total/avgRating/goodCount/goodRate/distribution[1..5 星]；complaint 子块需 TICKET_READ：total/resolvedCount/openCount/closedRate/byType 类型标签 服务问题/退款问题/咨询师问题/其他；均无权限不返回该看板）、`finance`（RECONCILIATION_READ：incomeCent/Yuan=实付、commissionCent/Yuan=实付−实付×(10000−bp)/10000 排除已退款、refundCent/Yuan（需 ORDER_READ 否则记 restrictedParts）、withdrawalCent/Yuan（PAID 提现按申请 created_at）、reconDiffCount/reconDiffAmountCent（OPEN 且 DAY 批次 biz_date 落在区间，diff=SUM(ABS(expected−actual))））；实际角色效果：OPERATOR 可见 orders/counselors/listening/evaluationsComplaints，finance 受限；FINANCE 可见 orders/listening/finance/evaluation，counselors 受限、complaint 子块受限；仅 DASHBOARD_READ 时全部专项看板受限，仍返回 range/filters/metricDefinitions；⑤ 受控导出复用 API-ADMIN-27 `POST /admin/exports`（reportType=DASHBOARD，需 EXPORT 且按现有规则校验 DASHBOARD_READ）：`filters` 支持 range/from/to/bizType/serviceMode/channel，非法筛选值返回 400；导出调用与页面相同的 `dashboardService.dashboard(type, urgency, range, from, to, bizType, serviceMode, channel)`，按当前管理员权限同源裁剪，不绕过数据范围；CSV 在原有「经营概览」「待办汇总」之间追加「经营指标」「筛选范围」段，并在待办后按权限追加「订单看板/咨询师看板/倾听看板/评价看板/投诉看板/财务看板」段；头尾水印（操作人姓名(账号)+时间+原因）、导出原因、限流（5 次/分钟）、行数上限（10000 截断）、export_task 落库与 EXPORT 审计（targetType EXPORT_TASK）逻辑不变；导出不含会话原文；⑥ 既有 `AdminFinanceTest` 的 DASHBOARD mock 更新为 8 参重载并校验筛选透传；新增 `AdminDashboardMetricsTest`（4 tests：区间/筛选校验与边界透传；OPERATOR 指标/五看板与 finance 受限；FINANCE 与仅 DASHBOARD_READ 的最小权限裁剪；零分母返回 0 不出现 NaN/Infinity）；`AdminPersistenceIT` 插入 5b-10（真实 MySQL/HTTP：非法参数 400、7D 结构、历史 2024-01-01 造数（CONSULT/VIDEO/ALIPAY 50000 分+20% 佣金+部分退款 5000+评价 5 星+投诉 1+提现 10000 + LISTENING/VOICE 已取消派单 10 秒接单）带筛选/不带筛选精确核对指标与看板、OPERATOR/FINANCE 实库权限裁剪、超管带筛选 DASHBOARD 导出含各段+水印+原因+审计、非法筛选导出 400、造数/导出任务/临时管理员清理）；`m0-smoke.yml` 登记 `AdminDashboardMetricsTest`，IT 描述维持 Flyway V1→V17；⑦ 不新增 API op、不新增/改动固定错误码与审计动作、不新增迁移、不改冻结文档（API-001/SDD/DATA-001/ERROR-CODES-001/MATRIX）；后续若需按「客户端渠道 App/小程序」筛选须先补客户端渠道采集字段与契约 CR；⑧ 单测/IT 通过后重置库跑全量 `./scripts/verify-all.sh` 并产出 EVD-167、任务卡、dev-log、handoff、state.json、提交推送与 PR #22 更新 |
| 状态 | **按建议实施**（2026-12-28，猛爷指示按顺序推进、全部开发完再汇报；DCF-013~023 均按建议实施）；TK-050 实施记录，待猛爷复核 |
| 负责人 | 技术负责人 |
| 结论 | 运营数据看板 14 项指标与五类专项看板按角色最小数据范围落地，DASHBOARD 导出与页面同源并带水印/原因/审计；不新增 op/迁移/固定枚举，channel 暂按支付渠道过滤并留客户端渠道缺口说明；EVD-167；下一步 TK-051 全链路 E2E 与不变量巡检 |

## DCF-025 · M11-TK051 全链路 E2E 与不变量巡检（INV-01~INV-20 口径校准 / 干净库前置 / L4 门禁接入）（2026-12-28，按建议推进）

| 字段 | 内容 |
| --- | --- |
| dcf_id | DCF-025 |
| 日期 | 2026-12-28 |
| 类型 | verification-scope + invariant-calibration |
| 发现 | ① TEST-001 / VERIFY-001 VGT-06 已定义 INV-01~INV-20，但未接入自动化（原目标命令 `pnpm verify:invariants` 无对应脚本/根包）；② 原稿不变量为业务语义描述，直接落 SQL 需按实库数据事实校准：咨询师消息 `sender_id` 存 `counselor.user_id`（counselor.id=12 → user_id=26）；登录审计 `admin_audit_log.admin_id` 可为 NULL（`admin_name/action/target_type` 有值）；单审提现 `first_reviewer_id=second_reviewer_id`（id1/id3）为既有设计，双人复核仅 `need_second_review=1` 时要求不同人；配置 V1 种子 `submitted_by=reviewed_by=1`；取消/超时/拒单退款路径订单为 `status=CANCELED AND refund_status=REFUNDED`（订单 20/22/23/25）而非 `status=REFUNDED`；③ 既有 13 个 L3 IT 按干净库断言种子/精确计数（非幂等重跑），`verify-e2e.sh` 首跑未重置库触发 3 个既有 IT 计数断言失败；④ L4 不变量需在本地 verify-all 与 CI `s1-persistence-it` 同时生效 |
| 证据 | docs/03-quality/TEST-001-test-design.md（L4 行：INV-01~20，`pnpm verify:invariants`）；docs/03-quality/VERIFY-001-verification-goals.md（VGT-06）；PRD XML §1.7 INV-01~20 原文；`scripts/verify-invariants.py`；`scripts/verify-l4.sh`；`scripts/verify-e2e.sh`；`scripts/verify-all.sh`；`.github/workflows/m0-smoke.yml`；`docs/03-quality/E2E-REGRESSION-001.md`；EVD-168 |
| 影响 | 验证门禁与回归清单；不改 API/表结构/错误码/审计枚举/冻结文档；不影响 MATRIX 既有 332 行通过结论 |
| 建议 | ① 新增 `scripts/verify-invariants.py` 以只读 SQL+结构约束巡检 INV-01~20（支持 `ZHISHAN_DB_*` 环境变量覆盖；0 违例 0 退出，违例 1，环境错误 2），并映射原稿 `pnpm verify:invariants` 目标为 `scripts/verify-l4.sh`；② 口径校准：INV-10 咨询师按 `counselor.user_id` 校验、用户按 `conversation.user_id`；INV-13 `admin_id` 允许 NULL 但 `admin_name/action/target_type` 必填；INV-14 双人复核仅对 `need_second_review=1` 且终态（提现 PAID/退款 REFUNDED）要求两名不同复核人，配置版本同人属种子不判违例；INV-16 允许 `status='REFUNDED' OR (status='CANCELED' AND refund_status='REFUNDED')`；③ 新增 `scripts/verify-e2e.sh`（L3 13 IT + L4，输出 `E2E_PASS`）与 `scripts/verify-l4.sh`；`scripts/verify-all.sh` 接入 L4（`--skip-l3` 同步跳过 L4 并显式打印）；CI `s1-persistence-it` 末尾追加 L4 步骤（3306/root/空密码/zhishanxinli）；④ 新增 `docs/03-quality/E2E-REGRESSION-001.md` 回归清单并登记 docs/README，写明 L3 干净库前置（重置库命令）与全量 TC 边界；⑤ 不新增/改 API op、迁移、固定错误码/审计枚举，不改冻结文档 |
| 状态 | **按建议实施**（2026-12-28，猛爷指示按顺序推进、全部开发完再汇报；DCF-013~024 均按建议实施）；TK-051 实施记录，待猛爷复核 |
| 负责人 | 技术负责人 |
| 结论 | 全链路 E2E 与不变量巡检落地：INV-01~20 20/20 PASS 0 违例接入 verify-all/CI；`verify-e2e.sh` 输出 E2E_PASS；回归清单与 EVD-168 落盘；下一步 TK-052 性能冒烟与安全自检 |

## DCF-026 · M11-TK052 性能冒烟与安全自检：越权访问统一 404、并发消息行锁、日志脱敏与性能基线（2026-12-28，按建议推进）

| 字段 | 内容 |
| --- | --- |
| dcf_id | DCF-026 |
| 日期 | 2026-12-28 |
| 类型 | security-contract-clarification + concurrency-fix + logging-hardening |
| 发现 | ① PRD TC-PERM-01 要求用户 A 访问用户 B 的订单、会话、消息、记录及咨询师访问无服务关系会话「全部 404，不泄露对象是否存在」，PRD 8.3 同样要求越权统一 404；但既有实现使用 403 AUTH_FORBIDDEN（`OrderQueryService.detail`、`SessionGuard.requireParticipant`、`OrderService`/`PaymentService` 订单归属、`EndService.listRecords`、`OrderEvaluationService` 越权分支），既有单测/IT 按 403 断言；② 固定 30 个错误码（API-001）无 NOT_FOUND/404 专用码；③ 同会话 10 并发发送消息时 `ImMessageService.send` 取 `MAX(seq)+1` 并发写 `message` 触发 InnoDB deadlock（duplicate key/锁升级），部分请求 500 级异常，违反 PRD 8.4「10 并发发送不丢消息且 seq 无重复」；④ `application.yml` 的 `logging.level.com.ruoyi: debug` 会输出 MyBatis SQL 参数，存在明文手机号/消息正文入日志风险（PRD 8.3/10.1）；⑤ L3 `verify-l3.sh` 与 CI 的 13 个 IT 列表未包含性能/安全自检；⑥ 消息列表默认 `limit=20`，PRD 8.4「会话消息列表（50 条）」需显式 `?limit=50` 口径 |
| 证据 | PRD TC-PERM-01 / 8.3 / 8.4 / 10.1；`docs/02-design/API-001.openapi.yaml` info.x-error-codes（30 个固定错误码）；`ApiException.java`、`SessionGuard.java`、`OrderQueryService.java`、`OrderService.java`、`PaymentService.java`、`EndService.java`、`OrderEvaluationService.java`、`ImMessageService.java`、`ImMapper.java`、`application.yml`；`SecurityPerfIT.java`；EVD-169 |
| 影响 | 越权对象访问的 HTTP 状态码由 403 改为 404（错误码仍为固定枚举 `AUTH_FORBIDDEN`，消息统一「资源不存在」）；角色不符保持 403；订单详情/会话详情/消息/记录/评价等越权接口行为；并发发消息串行化与 seq 分配；运行日志级别；L3/CI 测试名单与回归清单 |
| 建议 | ① 新增 `ApiException.hiddenNotFound()` = `new ApiException(ErrorCode.AUTH_FORBIDDEN.name(), 404, "资源不存在")`，复用固定 30 错误码、不新增错误码/不改 API-001，凡「非本人/无服务关系访问他人订单、会话、消息、记录、评价」统一走该异常；② 角色不符仍 403 AUTH_FORBIDDEN：订单本人/非咨询师执行咨询师拒单等动作（`OrderService.requireCounselorOwner`）、非咨询师回复评价（`OrderEvaluationService.reply`）、咨询师撤回用户消息（`ImMessageService.recall`）、咨询师/发起人角色限制动作保持；③ `SessionGuard.requireParticipant` 非参与方改为 404；`OrderQueryService.detail` 非订单双方改 404；`OrderService.cancel/addAppointment` 非订单本人改 404；`PaymentService.payParams` 非本人改 404；`EndService.listRecords` 非订单双方改 404；`OrderEvaluationService.submit` 非订单本人改 404；④ 并发消息：`ImMessageService.send` 事务内首条 SQL 调用 `ImMapper.lockConversation(sessionId)`（`SELECT ... FROM conversation WHERE id = #{id} FOR UPDATE`）锁会话行，再 `guard.requireParticipant` 与 `MAX(seq)+1`，保证同会话并发发送串行化、seq 不重不漏、避免 InnoDB deadlock；`ImFakes.ImMapperFake` 补 `lockConversation` 委托；⑤ `application.yml` 的 `logging.level.com.ruoyi` 由 `debug` 改 `info`，避免 SQL 参数打印敏感明文；SecurityPerfIT 挂 Logback root `ListAppender` 断言流程日志无明文手机号/身份证号/问题描述/消息正文；⑥ 新增 `SecurityPerfIT` 单测方法 `tcPerm01AndPerfBaselineSelfCheck`：资料手机号脱敏、8 个越权请求 404+无敏感泄露+不落库、100 并发同 slot 仅 1 成功其余 99 个 409 ORDER_SLOT_UNAVAILABLE、10 并发同会话消息 seq 唯一 10 条、50 条消息列表（`?limit=50`，total=50/items=50）、订单详情 P95≤300ms / 50 条列表 P95≤500ms / 发送可见 P95≤1s（真实 HTTP + 接收方可见最新消息）、日志脱敏；⑦ 测试工具：并发线程池 128、并发用户以本轮唯一 `runPrefix` 查回 100 个 id；⑧ 仅将既有单测/IT 中越权对象访问的 403 状态断言改为 404（M2Http 2、ImHttp 2、ServingHttp 1、ImPersistenceIT 1、ServingPersistenceIT 2、EvaluationPersistenceIT 1），角色 403 断言保持；⑨ `scripts/verify-l3.sh`、`.github/workflows/m0-smoke.yml` 的 IT 名单追加 `SecurityPerfIT`，`scripts/verify-e2e.sh` 与 `docs/03-quality/E2E-REGRESSION-001.md` 更新为 14 IT / 18 tests；不改表结构/迁移/API op/固定错误码/审计枚举/冻结文档 |
| 状态 | **按建议实施**（2026-12-28，猛爷指示按顺序推进、全部开发完再汇报；DCF-013~025 均按建议实施）；TK-052 实施记录，待猛爷复核 |
| 负责人 | 技术负责人 |
| 结论 | 越权对象统一 HTTP 404（沿用固定错误码 AUTH_FORBIDDEN，不新增错误码），角色不符保持 403；同会话并发消息用 conversation 行锁串行化修复 InnoDB 死锁，10 并发 seq 唯一；日志级别 info 并完成日志脱敏断言；8.4 性能基线实测 P95 均低于阈值；SecurityPerfIT 并入 L3/CI；EVD-169；下一步 TK-053 运营管理端端到端验收 |

## DCF-027 · M11-TK053 运营管理端端到端验收：RBAC 无权限统一 404、审计只追加返回真实 405（2026-12-28，按建议推进）

| 字段 | 内容 |
| --- | --- |
| dcf_id | DCF-027 |
| 日期 | 2026-12-28 |
| 类型 | permission-scope + http-status-fix + acceptance |
| 发现 | ① PRD TC-ADMIN-02 要求无权限访问退款复核等接口返回 404 NOT_FOUND、不返回资源信息；TC-ADMIN-12 要求非财务角色请求对账导出返回 404；但 `AdminService.requirePermission` 对权限点缺失返回 403 AUTH_FORBIDDEN，且固定 30 个错误码无 NOT_FOUND；② PRD TC-ADMIN-11 要求审计日志只追加，尝试修改/删除接口应无接口（405/404）；实际对 `POST /admin/audit-logs` 返回 HTTP 200 + body `{"code":500,"msg":"Request method 'POST' is not supported"}`（若依 `GlobalExceptionHandler` 把 `HttpRequestMethodNotSupportedException` 包成 HTTP 200），不满足 405/404 且暴露 500 语义；③ 管理端既有 L1/IT 断言按 403 编写，缺 TC-ADMIN-02/12/13 审核员越权 404、看板字段裁剪、审计只追加方法与字段完整性断言；④ 管理员不存在/禁用、同人复核、自审、仅申请人、调阅未审批等业务角色限制已有 403 语义，不能一并改 404 |
| 证据 | PRD TC-ADMIN-01~14（TC-ADMIN-02/11/12/13 重点）；`docs/02-design/API-001.openapi.yaml`（固定 30 错误码）；`AdminService.requirePermission`；`ApiException.hiddenNotFound`；`ApiExceptionHandler`；若依 `GlobalExceptionHandler.handleHttpRequestMethodNotSupported`；`AdminPersistenceIT`；`docs/99-assets/evidence/EVD-170` |
| 影响 | 管理端无权限接口 HTTP 状态 403→404（错误码仍为固定 `AUTH_FORBIDDEN`，消息「资源不存在」）；对只读审计日志的非支持方法返回真实 HTTP 405（错误码沿用 `COMMON_PARAM_INVALID`，消息「请求方式不支持」）；管理端 L1/IT 状态断言与新增审核员验收断言 |
| 建议 | ① `AdminService.requirePermission` 权限点缺失分支改为 `throw ApiException.hiddenNotFound()`（HTTP 404 + `AUTH_FORBIDDEN` + 「资源不存在」），复用固定 30 错误码、不新增 NOT_FOUND；`admin==null||DISABLED` 保持 403；同人复核 `REFUND_SAME_REVIEWER`/`WALLET_SAME_REVIEWER`、自审 403、仅申请人 403、`ACCESS_NOT_APPROVED`/`ACCESS_EXPIRED`、仅超管复核大额提现 403 等业务角色限制保持不变；② `ApiExceptionHandler` 加 `@Order(Ordered.HIGHEST_PRECEDENCE)` 并新增 `@ExceptionHandler(HttpRequestMethodNotSupportedException.class)` 返回 `ResponseEntity.status(405)` + `ApiResponse.error(COMMON_PARAM_INVALID, "请求方式不支持", traceId)`，确保优先于若依 `GlobalExceptionHandler`（仅方法不支持场景改变 HTTP 状态，其余异常处理不变）；③ m11 9 个测试类中仅「权限点缺失」断言改 404 与消息「资源不存在」，业务角色 403 断言保留；④ `AdminPersistenceIT` 新增：审计只追加 POST/PUT/DELETE 探针 405 且审计表行数不变、审计字段 adminName/action/targetType/targetId/detail（before/after/reason）/traceId 完整；REVIEWER 临时账号 rev8 验证提现列表/退款复核/对账/对账导出 404 且不泄露 `****`/卡号/`WD`；REVIEWER temp rev10 验证 `/admin/dashboard?range=CUSTOM&from=2024-01-01&to=2024-01-01` 200、metrics 不含 `gmvCent/paidAmountCent/withdrawalSuccessRate`、boards 不含 orders/finance、restrictedBoards 含 orders+finance；清理临时账号；⑤ 不新增 API op/迁移/固定错误码/审计动作，不改冻结文档（API-001/SDD/DATA-001/ERROR-CODES-001/MATRIX） |
| 状态 | **按建议实施**（2026-12-28，猛爷指示按顺序推进、全部开发完再汇报；DCF-013~026 均按建议实施）；TK-053 实施记录，待猛爷复核 |
| 负责人 | 技术负责人 |
| 结论 | 管理端 RBAC 无权限统一 404 隐藏（沿用固定错误码 AUTH_FORBIDDEN），业务角色限制保持 403；审计日志非支持方法返回真实 405 且不落库不改表；TC-ADMIN-01~14 真实库/HTTP 全量回归通过；EVD-170；下一步 TK-054 来访管理 |

## DCF-028 · M11-TK054 来访管理：API-COUNSELOR-16 单 op 双用（列表/来访主页）、有服务关系口径与筛选标签枚举（2026-12-28，按建议推进）

| 字段 | 内容 |
| --- | --- |
| dcf_id | DCF-028 |
| 日期 | 2026-12-28 |
| 类型 | contract-clarification + response-extension + relation-guard |
| 发现 | ① API-001 仅登记 `GET /counselor/visitors`（API-COUNSELOR-16，index-only-draft，`x-input-output 检索、标签、历史；P1`），无来访主页/详情第二个 op，也无查询参数与响应字段级定义；② PRD 模块地图仅标注来访管理 P1 与接口表，未给 5.5 字段细则；BDD-001-f-visit-01.feature / TC-095 要求：仅展示有服务关系来访者、按履约进度/距上一次服务/快捷标签筛选、卡片展示昵称/总订单数/业务类型标签；③ NFR-002 要求咨询师仅可访问有服务关系对象，越权统一 404 不泄露存在性；④ 固定 30 错误码无 NOT_FOUND（既有 `ApiException.hiddenNotFound()` = HTTP 404 + AUTH_FORBIDDEN「资源不存在」）；⑤ service_order 无「服务关系」字段，同一来访者可能既有当前咨询师订单也有其他咨询师订单、未支付取消订单；⑥ MyBatis 未开启 mapUnderscoreToCamelCase，聚合列需显式 camelCase 别名/@Results；⑦ 新增真实库 IT 会使 L3 由 14→15 IT、18→19 tests，需同步验证脚本/CI/回归清单 |
| 证据 | docs/02-design/API-001.openapi.yaml（第 4869 行 `/counselor/visitors`）；docs/03-quality/bdd/BDD-001-f-visit-01.feature；docs/03-quality/TC-001-acceptance-cases.md TC-095；docs/01-requirements/NFR-001 NFR-002；docs/03-quality/MATRIX.csv 第 294 行；V1/V4/V6/V7 表结构；`VisitorService.java`、`VisitorMapper.java`、`VisitorPersistenceIT.java`；EVD-171 |
| 影响 | 来访管理 HTTP 契约（单 op 参数/响应结构）、有服务关系定义与访问状态码（非咨询师 403、无关系来访者主页 404 隐藏）、履约进度与快捷标签口径、L3/CI/回归清单 IT 计数；不新增表/迁移/API op/错误码/审计动作 |
| 建议 | ① 复用 API-COUNSELOR-16 不新增 op：`GET /api/v1/app/counselor/visitors` 无 `visitorId`（无 `userId`）时为列表；传 `visitorId`（可选别名 `userId`，String 接收手工 parse，非法 400）时为来访主页；② 列表参数：`keyword`（trim 后昵称子串不区分大小写或来访者 ID 精确，长度≤50，空视为未传，>50 返回 400）、`progress`（ALL/PENDING_SERVICE/SERVING/PENDING_EVALUATE/COMPLETED/CLOSED，默认 ALL）、`lastService`（ALL/7D/30D/ABOVE_30D/NEVER，默认 ALL；7D=≤7 天、30D=≤30 天、ABOVE_30D=>30 天、NEVER=无完成服务）、`tag`（ALL/IN_SERVICE/PENDING_SERVICE/REPEAT_VISITOR/NEW_VISITOR/RECENT_SERVICE/LONG_TIME_NO_SEE/NEVER_COMPLETED，默认 ALL）、`sort`（LAST_SERVICE_DESC 默认 / LAST_SERVICE_ASC / TOTAL_ORDERS_DESC / TOTAL_ORDERS_ASC / LAST_ORDER_DESC）、`cursor`（`v:<offset>`，PAGE_SIZE=20）；非法枚举/游标/关键字 400 COMMON_PARAM_INVALID；排序空值统一置后；③ 有服务关系口径：`service_order.counselor_id = 当前咨询师` 且 `user_id` 非空，并满足 `paid_at IS NOT NULL OR status IN ('PENDING_CONFIRM','PENDING_CONSULT','PENDING_SERVE','SERVING','PENDING_EVALUATE','COMPLETED')`；未支付即取消/待付款订单不形成服务关系；列表、主页统计、订单历史/咨询记录/评价均按当前咨询师+来访者过滤，其他咨询师订单不计入不展示；④ 身份校验：当前用户无 counselor 记录 → 403 AUTH_FORBIDDEN「仅咨询师可访问来访管理」；无服务关系来访者主页 → `ApiException.hiddenNotFound()`（HTTP 404 + 固定 AUTH_FORBIDDEN +「资源不存在」，复用固定错误码不新增 NOT_FOUND），不返回昵称/订单；未登录按既有鉴权过滤器 403；⑤ 进度优先级 SERVING > PENDING_SERVICE > PENDING_EVALUATE > COMPLETED > CLOSED；快捷标签 IN_SERVICE(serving>0)/PENDING_SERVICE(pending>0)/NEW_VISITOR(totalOrders==1)/REPEAT_VISITOR(totalOrders≥2)/RECENT_SERVICE(lastServiceDays≤30)/LONG_TIME_NO_SEE(>30)/NEVER_COMPLETED(lastServiceAt==null)；`lastServiceAt` 取 COMPLETED 订单 `COALESCE(completed_at, updated_at)` 最大值，`lastOrderAt` 取 `COALESCE(paid_at, created_at)` 最大值，均以 Asia/Shanghai +08:00 ISO 输出；lastServiceLabel：null「暂无服务记录」/0「今天」/N「N天前」；⑥ 列表响应：items/total/pageSize=20/nextCursor/sort/filters/keyword,progress,lastService,tag/quickTags（ALL+7 标签全量计数，不受当前筛选影响）；卡片含 visitorId/userId 别名、nickname、avatar、gender、city、ageRange、totalOrders、bizTypes、bizTypeLabels、consult/listening/completed/serving/pending/pendingEvaluate/canceled/refunded 订单数、progress/progressLabel、lastServiceAt/lastServiceDays/lastServiceLabel、lastOrderAt、quickTags[{key,label}]；⑦ 主页响应：visitorId/profile{nickname,avatar,gender,city,ageRange}/stats{聚合计数+totalPaidCent+bizTypes+bizTypeLabels}/progress/progressLabel/lastService/lastOrderAt/quickTags/orders≤50（orderId/orderNo/type/typeLabel/serviceMode/serviceModeLabel/status/statusLabel/refundStatus/paidAmountCent/createdAt/paidAt/completedAt/evaluationRating；状态标签 待付款/待确认/待咨询/待服务/服务中/待评价/已完成/已取消/已退款，模式 图文/语音/视频）/records≤50（recordId/orderId/submittedAt）/evaluations≤50（evaluationId/orderId/rating/tags 数组/content/anonymous 布尔/createdAt）/generatedAt；响应不含手机号等 PII；⑧ 新增 `VisitorMapper` 只读聚合 SQL + `VisitorService`/`VisitorController`/`ZhishanVisitConfiguration` + 4 个 Row 类；不新增表/迁移/op/错误码/审计枚举；⑨ 测试：`VisitorServiceTest` 3 tests（筛选/排序/分页/快捷标签、非法参数 400、非咨询师 403、详情字段/记录/评价/无关系 404）；`VisitorPersistenceIT` 1 test（真实 MySQL/HTTP：两位来访者其中一位仅未支付取消单 → 仅展示有服务关系者；其他咨询师订单不计入；筛选/关键词/主页/越权 404/400/403/PII 不泄露；清理本轮造数）；同步 `scripts/verify-l3.sh`、`.github/workflows/m0-smoke.yml`、`scripts/verify-e2e.sh` 与 `docs/03-quality/E2E-REGRESSION-001.md`（L3 15 IT / 19 tests，版本保持基线 1.1.0 并追加 changelog）；不改冻结文档/矩阵既有通过结论 |
| 状态 | **按建议实施**（2026-12-28，猛爷指示以 API-001 为唯一事实源按顺序推进、全部开发完再汇报；DCF-013~027 均按建议实施）；TK-054 实施记录，待猛爷复核 |
| 负责人 | 技术负责人 |
| 结论 | 来访管理以单 op 双用落地列表与主页，严格按当前咨询师有服务关系隔离（排除未支付取消单与其他咨询师订单），无关系主页 404 隐藏、非咨询师 403、非法参数 400；TC-095 单测+真实库 IT 全绿，EVD-171；下一步 TK-055 内容安全与消息留存 |

## DCF-029 · M11-TK055 内容安全与消息留存：V18 内容安全事件表、危机/站外/敏感词策略、API-SESSION-13 投诉举报与留存清理（2026-12-28，按建议推进）

| 字段 | 内容 |
| --- | --- |
| dcf_id | DCF-029 |
| 日期 | 2026-12-28 |
| 类型 | data-supplement + policy-clarification + contract-mapping |
| 发现 | ① 任务登记册 TK-055 的 TC 列写 `TC-041、TC-042、TC-055、TC-056`，但 TC-055/TC-056 实为钱包结算/提现冻结用例（历史错配），内容安全真实对应用例为 TC-041（危机干预）/TC-042（站外导流），已完成的 TC-043 会话调阅属 TK-047；② PRD 7.8 / 8.6 要求内容审核（文本敏感词；图片 OCR/语音转写是否接入待确认）、高风险自伤/自杀展示求助热线与危机干预入口、禁止站外导流（手机号/微信号/二维码提示或拦截，策略待确认）、消息与通话留存不少于 6 个月、会话页投诉/举报入口；③ DATA-001（1.0.0 冻结）与既有 V1~V17 无内容安全事件表，SDD 3.2 有 `complaint_ticket`/`ticket_event` 但无内容安全事件表；④ API-001 仅登记 `POST /sessions/{id}/complaints`（API-SESSION-13，index-only-draft，I/O `reason, evidence；P1`），无内容安全事件管理端查询 op；⑤ 固定 30 错误码无内容审核专用码，需复用既有码；⑥ M0 骨架已有 `ContentSafetyService`（final、无参构造、handle/Result、默认开关常量）被既有 `SafetyAndCertTest`/`CoverageClosureTest` 依赖，直接改签名会回归；⑦ `moderation.text=true`、`moderation.image_ocr=false`、`moderation.voice_asr=false`、`retention.months=6` 已在 V17 config_item 种子存在（need_review=1）；⑧ 图片 OCR / 语音转写无第三方服务接入，默认关闭；⑨ 留存清理无既有定时基础设施（无 @EnableScheduling/@Scheduled） |
| 证据 | docs/01-requirements/TK-001-task-register.md（TK-055 行）；PRD XML §7.8、§8.6、§6.7；docs/03-quality/bdd/BDD-001-f-im-03.feature（SC-041/SC-042）；docs/03-quality/TC-001-acceptance-cases.md TC-041/TC-042；docs/02-design/API-001.openapi.yaml `/sessions/{id}/complaints`（API-SESSION-13）；docs/05_SDD_系统详细设计文档_V1.0.md（配置键、complaint_ticket/ticket_event）；V15/V17 迁移；`ImMessageService`/`ImController`/`AdminTicketService`；`ContentSafetyService`（M0 骨架）；EVD-172 |
| 影响 | 新增 V18 `content_safety_event` 表（运行期补充，不改既有表）；IM 发送/消息列表响应新增 `safety`/`crisisCard` 字段（仅在命中/存在事件时返回，向后兼容）；TEXT 消息命中站外/敏感词由原入库改为 400 拦截 + 违规事件；API-SESSION-13 落地并复用 complaint_ticket/ticket_event；每日 03:30 留存清理；L3 16 IT / 20 tests |
| 建议 | ① 新增 `V18__zhishan_content_safety.sql` 仅建 `content_safety_event`（id/session_id/message_id/order_id/sender_id/sender_role/target_user_id/event_type/rule_code/matched_text/action/content_excerpt/detail/status/reviewed_by/reviewed_at/created_at；event_type=CRISIS/OFF_SITE/SENSITIVE；action=ALLOW_WITH_CRISIS_CARD/BLOCK；status 默认 OPEN），不改既有表；② 文本策略优先级 CRISIS（自伤/自杀高风险词）→ 放行消息（不阻断求助）+ 响应 `safety{type,ruleCode,action=ALLOW_WITH_CRISIS_CARD,eventId,prompt,createdAt,crisisCard}` 与 `crisisCard{type=CRISIS_INTERVENTION,title,message,hotlines[12356/120/110],helpEntry{label=查看求助资源,action=OPEN_HELP,path=/pages/help/index},eventId,createdAt}` + 记录 CRISIS 事件（同事务，message_id 关联）；消息列表读取会话最近 CRISIS 事件并附 `crisisCard`（刷新仍展示）；OFF_SITE（手机号/微信号/QQ/二维码/站外联系引导/外链）→ 拦截返回 400 `COMMON_PARAM_INVALID`「消息包含站外联系方式或导流内容，已被内容安全策略拦截，请勿引导站外交易或交换联系方式。」且消息不落库，事件以 `REQUIRES_NEW` 独立事务落库（action=BLOCK、message_id=NULL、status=OPEN），事件摘要脱敏（手机号/微信号/QQ/链接占位，不含明文）；SENSITIVE（赌博/毒品/色情/刷单/办证/枪支等内置词库）→ 拦截 400 + 事件；仅 TEXT 生效；`moderation.text` 读取 config_item 已发布值（默认 true），关闭时不拦截不提示；`moderation.image_ocr`/`moderation.voice_asr` 默认 false 且口径与 PRD 7.3/V17 一致（不接入外部 OCR/ASR，开启开关也暂无外部识别服务调用，按既有消息流放行——本期不做外部供应商接入）；③ 保留 `ContentSafetyService()` 无参构造与 `handle()/Result/CRISIS_CARD/DEFAULT_*` 常量兼容 M0 骨架单测，去掉 final 以支持 Spring 事务/定时代理；`ImMessageService` 旧 5/6 参构造保留（safety=null 等价关闭）；④ API-SESSION-13 `POST /api/v1/app/sessions/{id}/complaints`：仅会话参与方 `SessionGuard.requireParticipant`（非参与方 404 `hiddenNotFound`、未登录 403）；body `reason` 必填 ≤500 字、`evidence` 可选（字符串或 ≤9 条字符串数组、每条 ≤500，存 JSON 数组）、`sourceType` 默认 USER_COMPLAINT（可 USER_REPORT）、`type` 默认 CONTENT_VIOLATION（允许 AdminTicketService.TICKET_TYPES 五类）；落 `complaint_ticket`（ticket_no=`TC`+yyyyMMddHHmmss+6 位随机十六进制，唯一键冲突重试 3 次；source_type、order_id 取自会话、session_id、status=OPEN、sla_first_response_at=+24h、sla_resolve_at=+72h 沿用 `zhishan.admin.ticket.first-response-hours/resolve-hours`）+ `ticket_event`（action=SUBMIT、operator_type=USER、operator_id=当前用户、content=reason、attachments=evidence JSON）；返回 ticketId/ticketNo/sessionId/orderId/sourceType/sourceTypeLabel/type/typeLabel/title/reason/evidence/status=OPEN/statusLabel=待处理/createdAt/slaFirstResponseAt/slaResolveAt/progress[{status,label,at}]；每人每 24h 最多 10 次（超限 429 COMMON_RATE_LIMITED）；不新增 API op/错误码；PRD「提交后可查看处理进度」当前 API-001 无用户端工单查询 op，本次在提交响应返回 progress 初始节点，后续如需独立查询需在 API-001 增补 op（CR）；⑤ 留存：`retention.months` 读取 config_item，默认 6、下限 6 个月（配置 3 按 6 处理，大于 6 按配置）；`cleanupRetention()` 删除 `message.created_at < cutoff` 与 `call_record.started_at < cutoff`，保留 conversation/order/content_safety_event；`ZhishanSafetyConfiguration` 开启 `@EnableScheduling`，`@Scheduled(cron="${zhishan.retention.cleanup-cron:0 30 3 * * *}")` 每日 03:30 执行（异常仅告警不抛出）；⑥ 测试：`ContentSafetyServiceTest` 6 tests（词库/脱敏、开关默认口径、危机事件与卡片、拦截事件、投诉校验与落库、留存阈值与清理）；`ContentSafetyPersistenceIT` 1 test（真实 MySQL V1→V18 + Redis + Spring + HTTP：TC-041 危机求助消息放行+卡片+事件+列表刷新；TC-042 咨询师手机号/微信号/敏感词拦截+事件明文脱敏+消息不入库；投诉/举报/越权 404/参数 400/未登录 403/config开关/留存清理/造数清理）；⑦ 同步 `scripts/verify-l3.sh`、`.github/workflows/m0-smoke.yml`、`scripts/verify-e2e.sh` 与 `docs/03-quality/E2E-REGRESSION-001.md`（L3 15→16 IT、19→20 tests，版本保持 1.1.0 追加 changelog）；⑧ 不新增固定 30 错误码、20 审计动作、API op；不改冻结文档；DCF 记录 TK-055 登记册 TC 列错配以 TC-041/TC-042 为准；⑨ 单测/IT 通过后重置干净库跑 `./scripts/verify-all.sh` 并产出 EVD-172、任务卡、dev-log、handoff、state.json、提交推送与 PR #22 更新 |
| 状态 | **按建议实施**（2026-12-28，猛爷指示以 API-001 为唯一事实源按顺序推进、全部开发完再汇报；DCF-013~028 均按建议实施）；TK-055 实施记录，待猛爷复核 |
| 负责人 | 技术负责人 |
| 结论 | 内容安全与消息留存落地：V18 内容安全事件表、危机词放行+干预卡片、站外/敏感词拦截+脱敏违规事件、API-SESSION-13 投诉/举报复用工单表、默认开关口径一致、留存清理每日定时；TC-041/TC-042/NFR-010 单测+真实库 IT 全绿；EVD-172；下一步 TK-056 |

## DCF-030 · M11-TK056 意见反馈与关于我们：API-001 无对应 op 的运行期补充、复用 complaint_ticket 与联系人字段、反馈类型/记录口径（2026-12-28，按建议推进）

| 字段 | 内容 |
| --- | --- |
| dcf_id | DCF-030 |
| 日期 | 2026-12-28 |
| 类型 | contract-supplement + data-supplement + policy-clarification |
| 发现 | ① API-001（1.0.0 冻结）无意见反馈 / 关于我们 / 帮助入口任一 op，MATRIX TC-099 行 api_id 留空（38 行豁免之一）；② PRD 5.16 要求投诉及意见反馈可切换「意见反馈 / 投诉建议」，输入反馈内容、上传图片（可选）、姓名、联系方式并提交；关于我们展示品牌 logo、版本号（心理咨询 V1.0）、品牌介绍、客服电话（0537-2215666）、工作日（9:00–17:00）、注销您的账号入口；③ 任务登记册 TK-056 要求反馈提交、反馈记录、关于我们与帮助入口；PRD 6.7 要求用户端意见反馈进入管理端工单处理并可在意见反馈中查看进度与处理结果；④ DATA-001（1.0.0 冻结）与 V1~V18 无反馈表，既有 V15 complaint_ticket（source_type/type/title/content/attachments/status/SLA/reply/conclusion）与 ticket_event（时间线）可承载反馈工单，但无联系人姓名/联系方式字段；⑤ 既有 AdminTicketService SOURCE_TYPES 仅 USER_COMPLAINT/USER_REPORT/ORDER_DISPUTE/CS_CREATED，无法区分意见反馈/投诉建议；⑥ 固定 30 错误码无专用错误码，无用户端反馈查询 op；⑦ 现有 /api/v1/** 鉴权过滤器除 /auth 与支付回调外均需登录，关于我们按登录后「我的」页面访问处理；⑧ 新增真实库 IT 使 L3 16→17 IT、20→21 tests |
| 证据 | PRD 5.16（意见反馈与关于我们）、6.7（工单来源/处理/用户端进度）；BDD-001-f-feedback-01.feature（SC-099）、BDD-001-f-cmine-01.feature（意见反馈/关于我们入口）；TC-099；REQ-033；V15 complaint_ticket/ticket_event；AdminTicketService；EVD-173 |
| 影响 | 新增运行期接口 `POST/GET /api/v1/app/feedback`、`GET /api/v1/app/feedback/{id}`、`GET /api/v1/app/about`（不改 API-001 文档/op 计数）；V19 给 complaint_ticket 增 contact_name/contact_contact；新增 source_type=USER_FEEDBACK/USER_SUGGESTION 并扩展管理端来源筛选标签；L3 17 IT / 21 tests |
| 建议 | ① 经 DCF 记录运行期补充，不改冻结 API-001：`POST /api/v1/app/feedback`（提交）、`GET /api/v1/app/feedback?page=`（本人反馈记录分页 PAGE_SIZE=20）、`GET /api/v1/app/feedback/{id}`（本人记录详情）、`GET /api/v1/app/about`（关于我们与帮助入口）；全部走既有鉴权过滤器，未登录 403；不新增固定 30 错误码/20 审计动作；② 复用 complaint_ticket + ticket_event：type=FEEDBACK→source_type=USER_FEEDBACK、type=COMPLAINT_SUGGESTION→source_type=USER_SUGGESTION（兼容 COMPLAINT/SUGGESTION 别名）；ticket type=OTHER、title=意见反馈/投诉建议、ticket_no=FB+yyyyMMddHHmmss+6 位随机（唯一冲突重试 3 次）、order_id/session_id=NULL、status=OPEN、SLA 24h/72h（沿用 zhishan.admin.ticket.first-response-hours/resolve-hours），ticket_event 记 SUBMIT/USER；管理端 AdminTicketService.SOURCE_TYPES 追加 USER_FEEDBACK（意见反馈）/USER_SUGGESTION（投诉建议），既有工单列表/处理/回复/时间线复用，用户反馈记录读取同一工单状态/结论/回复/事件并拼接进度；③ V19 仅对 complaint_ticket 增 `contact_name VARCHAR(64) NULL`、`contact_contact VARCHAR(128) NULL`（运行期补充，不改既有列）；提交时 name 可选≤50（缺省用户昵称，无则「用户」）、contact 可选≤100；响应只返回 `contactMasked`（11 位手机号 138****1234、邮箱 u***r@example.com、其他保留首尾各最多 3 位），任何响应/日志不输出明文联系方式；④ 提交校验：content 必填 trim 1–1000 字；images 可选，字符串或 ≤9 条字符串数组、每条 1–500 字（接收已上传 URL，不内嵌上传/OCR）；非法参数 400 COMMON_PARAM_INVALID；反馈记录仅本人可见，他人详情 404 `ApiException.hiddenNotFound()`（固定 AUTH_FORBIDDEN +「资源不存在」）不泄露内容；不设额外每日限流（沿用既有登录态）；⑤ 关于我们返回 brandName=智善心理、logoUrl=/static/brand/zhishan-logo.png（前端品牌 Logo 资源占位路径，不改品牌资产）、version=心理咨询 V1.0、brandIntro、servicePhone=0537-2215666、workdays=工作日 9:00–17:00、workHours{days,time}、cancelAccountEntry{label=注销您的账号,action=OPEN_CANCEL_ACCOUNT,path=/pages/account/cancel,endpoint=POST /api/v1/app/users/me/cancel,confirmRequired=true}、helpEntries[HELP_CENTER 帮助中心 / CONTACT_SERVICE 联系客服 / FEEDBACK 意见反馈 / ABOUT_US 关于我们]、versionNumber=V1.0、generatedAt；⑥ 测试：`FeedbackServiceTest` 5 tests（提交校验与落库、投诉建议/默认姓名、记录列表与详情进度/脱敏/越权 404、关于我们字段、联系方式脱敏）；`FeedbackPersistenceIT` 1 test（真实 MySQL V1→V19/Redis/HTTP：反馈与投诉建议落 complaint_ticket + ticket_event、记录列表/详情/脱敏、他人 404、参数 400/未登录 403、关于我们字段、造数清理）；⑦ 同步 `scripts/verify-l3.sh`、`.github/workflows/m0-smoke.yml`、`scripts/verify-e2e.sh` 注释与 `docs/03-quality/E2E-REGRESSION-001.md`（L3 16→17 IT、20→21 tests，版本保持 1.1.0 追加 changelog）；⑧ 不新增 API-001 op/固定错误码/审计枚举；不改冻结文档；⑨ 单测/IT 通过后干净库跑 `./scripts/verify-all.sh` 并产出 EVD-173、任务卡、dev-log、handoff、state.json、提交推送与 PR #22 更新 |
| 状态 | **按建议实施**（2026-12-28，猛爷指示以 API-001 为唯一事实源按顺序推进、全部开发完再汇报；DCF-013~029 均按建议实施）；TK-056 实施记录，待猛爷复核 |
| 负责人 | 技术负责人 |
| 结论 | 意见反馈与关于我们落地：运行期接口 /feedback（提交/记录/详情）与 /about，复用 complaint_ticket/ticket_event 进入管理端工单队列，V19 补联系人字段并全程脱敏；TC-099 单测+真实库 IT 全绿；EVD-173；下一步 TK-057 |

## DCF-031 · M11-TK057/TK058 文档族基线与四端 Token 同步：统一校验入口、CI 单步与 Token 唯一来源（2026-12-28，按建议推进）

| 字段 | 内容 |
| --- | --- |
| dcf_id | DCF-031 |
| 日期 | 2026-12-28 |
| 类型 | tooling + token-consistency |
| 发现 | ① CI docs-check 分四步重复且未含 Token 校验；`scripts/verify.sh` 未检查 `scripts/verify-tokens.py` 语法与结果；② 四端 Token 文件缺 SwiftUI `ZSRadius.pill` + 8 个 `zsBento*`、Android `cardBg` + 4 档 Shape、HarmonyOS `CARD_BG` + 8 个 `BENTO_*`、MiniProgram `--zs-bg-card` + `--zs-space-xxl`；③ `design-tokens.json` bg 键实际为 `brandGradientStart`/`brandGradientMid`；④ 小程序 1pt=2rpx，`radius.pill` 按 PDD 2.3 允许 9999rpx |
| 证据 | PDD §2；`智善心理在线_设计系统与UI_Kit规范/tokens_and_code/design-tokens.json` 及四端 Token 文件；`.github/workflows/docs-check.yml`；`scripts/verify.sh`；EVD-174/EVD-175 |
| 影响 | 新增 `scripts/verify-doc-baseline.sh` 与 `scripts/verify-tokens.py`；CI docs-check 合并单步；四端 Token 补齐；不改 `design-tokens.json` 结构、不新增 typography、保持 spec_version 1.1.0 |
| 建议 | ① 新增 `scripts/verify-doc-baseline.sh`：5 个校验脚本 Python compile → verify_docs → verify_selfdev → check_matrix draft/frozen 1.1.0 → check_api_contract → verify-tokens，输出 `DOC_BASELINE_PASS`；② `.github/workflows/docs-check.yml` 单步执行该脚本；③ `scripts/verify.sh` syntax 纳入 verify-tokens.py 并在 `ALL_DOC_CHECKS_PASS` 前执行；④ `verify-tokens.py` 按 design-tokens.json 实际键名比对四端 + Web CSS（3 位 hex 归一化，小程序 1pt=2rpx、pill 9999rpx，支持 `--json`）；⑤ 四端补齐缺失 Token 常量，不改 design-tokens.json 结构；⑥ 运行 baseline、verify-all 与文档门禁，产出 EVD-174/EVD-175 |
| 状态 | **按建议实施**（2026-12-28，按顺序推进、全部开发完再汇报；DCF-013~030 均按建议实施）；TK-057/058 实施记录，待猛爷复核 |
| 负责人 | 技术负责人 |
| 结论 | 文档族 baseline 统一入口与 Token 一致性门禁落地；四端 + Web CSS Token diff=0；EVD-174/175；下一步 TK-059 |

## DCF-032 · M11-TK059 运营后台品牌主题与 ui-kit 适配：智善橙替换、品牌文案、zod/v3 兼容与预览页走查（2026-12-28，按建议推进）

| 字段 | 内容 |
| --- | --- |
| dcf_id | DCF-032 |
| 日期 | 2026-12-28 |
| 类型 | theme + ui-kit + dependency-compat |
| 发现 | ① `@base/theme` 仍为图灵紫（`--base-primary*`、阴影、登录页渐变、portal/body 背景），与智善橙 `#FF883D`/`#E6732B` 不一致；② 登录页/布局/标题/locale 仍出现“图灵软件工厂”；③ 缺少智善橙主题 + BaseStatusTag 6 语义 + 5 分类色 + base-modal-sm/md/lg + base-form-grid-1/2/3/4 的统一验收页；④ overrides zod 4.6.6 下 form-ui 6 处 `from 'zod'` 类型不兼容；oxfmt/stylelint/eslint 模板与样式规则需同时满足 |
| 证据 | PDD §9/§10；`@base/theme/src/index.css`、`src/tokens.ts`；`layouts/auth.vue` 等；EVD-176（4 张截图 + theme-walkthrough-report.json） |
| 影响 | 运营后台主题换智善橙、品牌文案替换、新增 AdminThemePreview 与 Playwright 走查；form-ui zod/v3 兼容；pnpm-workspace catalog 调整（新增 axe-core/playwright、删除未用 xlsx）；分类色 `--base-tone-purple` 保留（非品牌色） |
| 建议 | ① 主题色阶改橙阶 50~950（500 #ff883d、600 #f0742a、active #e6732b、hover #ff9a57），阴影/渐变同步暖橙；② 品牌文案统一为“智善心理在线/运营管理平台”，水印同步；登录页渐变用深橙阶；③ `brandColors.primary=primary[500]`，`overridesPreferences.theme.colorPrimary` 自动取品牌橙；④ 新增 AdminThemePreview 与 `/zhishan-admin-theme-preview` 路由：橙阶、11 个 BaseStatusTag、base-form-grid-4、三档弹窗（sm/md/lg + 1/2/3 列网格）；⑤ 新增 Playwright 走查脚本输出 4 张截图与报告，断言 primary500/active、11 tags、无紫色、弹窗宽度 640/1040/≥1280、无 page error；⑥ zod/v3 兼容与 form-field 类型桥接，lint 修复与 catalog 调整；⑦ 分类紫色仅作多值分类，不实现完整 CRUD 页（ADR-002 TUR-03） |
| 状态 | **按建议实施**（2026-12-28，按顺序推进、全部开发完再汇报）；TK-059 实施记录，待猛爷复核 |
| 负责人 | 技术负责人 |
| 结论 | 运营后台品牌主题与 ui-kit 适配完成：智善橙主题/品牌水印/预览页与走查 pass；EVD-176；下一步 TK-060 |

## DCF-033 · M11-TK060 PDD 页面走查与七状态补齐：四端 Web 验收视口截图与原生边界说明（2026-12-28，按建议推进）

| 字段 | 内容 |
| --- | --- |
| dcf_id | DCF-033 |
| 日期 | 2026-12-28 |
| 类型 | design-acceptance + scope-clarification |
| 发现 | ① PDD 6.2 要求核心页面覆盖 7 状态，现有 `DesignPreview.vue` 仅 4 屏静态结构、无统一状态展示；② PDD 页面覆盖用户端 PD-U-01~08、咨询师端 PD-C-01~09、运营后台 15 模块与小程序安全区；③ 本仓库无 iOS/Android/HarmonyOS 原生工程，仅有四端 Token 文件与小程序安全区工具，无法产出原生真机截图；④ 任务验收要求“逐页检查表 + 四端关键截图” |
| 证据 | PDD §4/§5/§6.2/§6.3/§10；`DesignPreview.vue`；EVD-177（4 张截图 + report）；`docs/03-quality/PDD-WALKTHROUGH-001.md` |
| 影响 | 新增 PddWalkthrough.vue（`/zhishan-pdd-walkthrough`）与 Playwright 走查脚本；新增逐页检查表；四端关键截图明确为 Web 验收页在 390px 手机视口与 1440px 后台视口的视觉验收截图，不冒充原生真机；完整业务 CRUD 页面待接入（ADR-002 §3） |
| 建议 | ① 新增 PddWalkthrough 验收页：四端切换（用户端/咨询师端/运营后台/小程序端），每端展示关键页面结构 + 7 个状态卡（loading/empty/error/forbidden/submitting/success/readonly）；用户端与小程序 390px 视口、后台 1440px 视口，移动端状态网格 2 列不溢出；② `zhishan-pdd-walkthrough.mjs` 输出 4 张截图与报告，断言四端采集、`end` 参数、每端 7 状态、无横向溢出、无 page error；③ `PDD-WALKTHROUGH-001.md` 逐页检查表，状态列标“已纳入”统一七状态口径，原生实机列标“待原生实现”，后台 CRUD 列标“验收页已覆盖；业务页面待接入”；④ 小程序胶囊/安全区以视口 + Token/安全区基线验收；⑤ 不改既有 DesignPreview 四屏，不伪造原生截图，不改冻结文档 |
| 状态 | **按建议实施**（2026-12-28，按顺序推进、全部开发完再汇报）；TK-060 实施记录，待猛爷复核 |
| 负责人 | 设计负责人 |
| 结论 | PDD 逐页检查表与四端关键截图归档，七状态补齐；EVD-177；下一步 TK-061 |

## DCF-034 · M11-TK061 图灵标准合规审计：verify:turing 静态门禁、ADR-002 豁免与管理端替代实现（2026-12-28，按建议推进）

| 字段 | 内容 |
| --- | --- |
| dcf_id | DCF-034 |
| 日期 | 2026-12-28 |
| 类型 | compliance-audit + adr-waiver |
| 发现 | ① TDD §12 要求 `@PreAuthorize`/`@Log`/`BaseEntity`，但运营后台账号独立存于 `admin_user`/`admin_role`，实际使用 `AdminAuthFilter` + `AdminService.requirePermission`（9 个运行时服务、24 权限点）与 `admin_audit_log`；② 图灵落库规范要求 DDL 写入 `sql/base`/`sql/full`，但业务表由 Flyway `V1..V19` 增量迁移；③ `flowable/task/detail.vue` 存在 `<Modal width="90%" wrap-class-name="base-modal-raw">` 违规；④ `pnpm verify:turing` 不存在；⑤ `sql/base` 部门种子含图灵演示组织；⑥ 运营后台完整 CRUD 页未接入，当前为验收预览页 |
| 证据 | TDD §12；PDD §9；`AdminAuthFilter.java`、`AdminService.java`、`AdminMapper.java`、`ADR-002-turing-standard-deviations.md`、`TURING-COMPLIANCE-AUDIT-001.md`、EVD-178、`verify-turing.mjs` |
| 影响 | 新增 `pnpm verify:turing` 并接入 CI m0-smoke frontend job；修复 flowable 弹窗分档；新增 ADR-002（鉴权/审计/BaseEntity 替代实现、Flyway 业务 DDL 路径、验收页范围）与审计报告 TUR-01~05；不改冻结文档/固定枚举/`sql/base`/`sql/full` |
| 建议 | ① `verify-turing.mjs` 静态检查：46 业务视图禁 `@vben/common-ui`/`@vben-core`、43 `<Modal>` 必须 `base-modal-sm|md|lg` 且无 `:width`、`BasePage` 无 title、19 表单网格/26 vxe-table、9 服务 `requirePermission`（24 权限点）+ `admin_audit_log`、`sql/base`/`sql/full` 含 `sys_menu`、Flyway V1..V19 连续、ADR-002 关键词、Token diff=0；② `detail.vue` Modal 改 `base-modal-lg` 去 width；③ ADR-002 记录偏离与等效性；④ 审计报告 TUR-01/02 豁免闭环、TUR-03 阶段性说明、TUR-04 上线运维前置项、TUR-05 清零；⑤ package.json 加 `verify:turing`，m0-smoke.yml frontend job 追加 `pnpm verify:turing`；⑥ 不改冻结文档与 MATRIX，产出 EVD-178 |
| 状态 | **按建议实施**（2026-12-28，按顺序推进、全部开发完再汇报）；TK-061 实施记录，待猛爷复核 |
| 负责人 | 技术负责人 |
| 结论 | 图灵标准审计 0 违规，两处偏离经 ADR-002 豁免并由 verify:turing 强制校验；flowable 弹窗违规清零；EVD-178；M11-TK057~061 全部收口 |


## DCF-035 · M11-TK062 运营后台 15 模块完整页面接入：TUR-03 清零、调阅审批手工输入、涉敏配置 202 与前后端字段/夹具口径（2026-12-29，按建议推进）

| 字段 | 内容 |
| --- | --- |
| dcf_id | DCF-035 |
| 日期 | 2026-12-29 |
| 类型 | ui-implementation + contract-alignment + fixture-policy |
| 发现 | ① ADR-002 TUR-03 登记运营后台完整 CRUD 页面未接入，仅有验收预览页；② 后端 `/admin/*` 已全量实现（EVD-158~167），前端缺少统一 API 客户端、独立路由与 15 个业务页面；③ `AdminTicketController` 无 GET 调阅申请列表接口，调阅审批无可选列表；④ `POST /admin/configs/{id}/publish` 涉敏提交返回 HTTP 202 + `CONFIG_APPROVAL_REQUIRED`（提示「已提交复核…」），若按普通错误提示会误导用户；⑤ 订单详情退款对象字段为 `refundOrderId`，前端原按 `refundId` 取值导致复核接口 ID 为 undefined；⑥ 小金额退款后端初审自动执行（`needSecondReview=false`），不触发第二人复核；商品审核状态由 `counselor_product.status` 派生而非 `review_task.status` 单独决定；本地 3 笔提现均非 PENDING，无提现审核按钮可点数据 |
| 证据 | ADR-002 §3；`AdminTicketController`、`AdminConfigService`、`AdminOrderService`、`AdminFinanceService`；`frontend/apps/base-web/src/api/zhishan-admin.ts`、`views/zhishan/admin/`、`router/routes/core.ts`；EVD-179（56 项断言、24 截图、report/CSV）；`TURING-COMPLIANCE-AUDIT-001.md`、`PDD-WALKTHROUGH-001.md`、`ADR-002` |
| 影响 | 新增 20 个管理端前端文件 + 路由 + API 客户端；TUR-03 清零；不改后端接口、不改冻结文档/30 错误码/20 审计动作/24 权限点；不改数据库迁移；本地测试库产生 QA 角色/管理员/工单/退款/配置版本等夹具数据 |
| 建议 | ① 运营后台采用独立路由 `/zhishan-admin/**`（不依赖 `sys_menu` 动态菜单，管理端独立账号/权限体系，与 ADR-002 §1 一致），15 模块全部接入真实 `/admin/*`；② 调阅审批：因后端无申请列表 GET，工单详情内发起调阅后展示申请编号/ID，审批页与查看页采用手工输入申请 ID/申请编号 + 调阅审批（默认 APPROVE、驳回必填原因）+ 查看调阅会话（请求 ID+会话 ID，只读水印）；记录为后续 CR 候选（非本期改后端）；③ 涉敏配置提交 202 按业务信息 `message.info` 提示并自动刷新待复核/复核按钮，线上值未生效前不变；④ `Orders.vue` 兼容 `refundOrderId ?? refundId`，列表 key 同步；⑤ E2E 夹具策略：重建 QA 角色/管理员与 QA-TK062-001 工单；重置商品 1 `counselor_product.status=PENDING_REVIEW` + `review_task id=7`；动态选取可部分退款订单并发起 50% 金额触发双人复核（同人拦截→qa_tk062 复核）；配置 `access.expire_hours` 24→25→24 回滚；不伪造 PENDING 提现单，提现模块仅验证列表/详情/对账/导出（审核后端由 EVD-165 覆盖）；⑥ E2E 脚本因 `oxfmt` 与 eslint 规则冲突补充文件级 `unicorn/no-await-expression-member` 禁用并 `oxfmt` 格式化，确保 `pnpm lint` 0/0；⑦ 更新 TURING 审计报告/PDD 走查/ADR-002 反映 TUR-03 清零与独立路由口径 |
| 状态 | **按建议实施**（2026-12-29，猛爷指示以 API-001 为唯一事实源按顺序推进、全部开发完再汇报；DCF-013~035 均按建议实施）；TK-062 实施记录，待猛爷复核 |
| 负责人 | 技术负责人 |
| 结论 | 运营后台 15 模块完整页面接入真实接口，E2E 56 项全 PASS、页面/未预期接口错误 0；TUR-03 清零；EVD-179；下一步 PR #22 提交推送与 CI 全绿 |


## DCF-036 · 品牌设计体系与多端原生 UI Kit v2.0：Token 兼容扩展、无障碍主色、五端原生参考实现与冻结索引边界（2026-12-29，按建议推进）

| 字段 | 内容 |
| --- | --- |
| dcf_id | DCF-036 |
| 日期 | 2026-12-29 |
| 类型 | design-system + accessibility + native-ui-kit |
| 发现 | ① 原设计系统 v1.0 Token 仅含 color/spacing/radius，缺状态色、typography、shadow、motion、size、icon 等；② 原 `ZhishanUIKit.swift` 有重复声明与错误色值；③ 白字 on `#FF883D` 对比度仅 2.38:1，不满足 WCAG AA；④ 运营管理端 CSS 存在大量硬编码色值且未引用 Token；⑤ 小程序端无原生组件，Android/HarmonyOS 仅有主题变量 |
| 建议 | ① Token 保留既有 `color`(32)/`spacing`/`radius` 名称与值以兼容 `verify-tokens.py`，新增 stateColor/typography/fontFamily/shadow/motion/opacity/zIndex/size/icon/breakpoint；② 新增无障碍主色 `#BD5514`（白字 4.69:1）置于 `stateColor.primaryAccessible`，主按钮增加 `accessible` 模式；③ 补齐 5 份规范文档（新增 04 后台 UI Kit、05 治理验收）、Logo 3 件、16 图标；④ 五端按原生基线补 Token 与参考组件，小程序使用原生 WXML/WXSS/JS 自定义组件（不用 uni-app/Taro）；⑤ Web 扩展 `zhishan-tokens.css` 为 v2 全量变量（pt→px），`admin-ui.css` 引入 Token 并清零硬编码 hex；⑥ 新增 `scripts/verify-design-system.py` 强制校验文档/资产/五端 Token/小程序组件/后台去硬编码；⑦ UI-001 已冻结不改，索引以设计系统目录与 EVD-180 为准，后续 CR 再升版；⑧ Android/HarmonyOS/小程序未建工程不做真实编译，仅提供可拷入参考实现并如实记录 |
| 影响 | 设计系统 v2.0.0；新增 2 文档、1 校验脚本、3 Logo、16 图标、小程序 6 组件 24 文件、Android/HarmonyOS 组件文件、SwiftUI 重写扩展；Web 2 个 CSS 文件调整；不改冻结文档、固定错误码/审计动作/权限点、后端接口与数据库 |
| 状态 | **按建议实施**（2026-12-29）；待猛爷复核 |
| 负责人 | 技术负责人 |
| 结论 | 五端 Token diff=0、design-system checks=255 PASS、Swift typecheck PASS、base-web typecheck PASS、DOC_BASELINE_PASS；EVD-180 |


## DCF-037 · 微信小程序端（原生）快速开发：本地 Mock 登录/支付回调、占位 CDN 降级与内容正文兜底（2026-12-29，按建议推进）

| 字段 | 内容 |
| --- | --- |
| dcf_id | DCF-037 |
| 日期 | 2026-12-29 |
| 类型 | miniprogram-implementation + local-integration + fallback |
| 发现 | ① 微信小程序端业务工程尚未开始（仅有设计系统参考 Token/组件）；② 本地后端短信登录为随机码且无日志回显，不便于开发者工具直接调试；③ 本地无真实微信支付，无法完成订单支付后的状态联调；④ 后端无内容详情接口、种子数据头像/封面多为 `cdn.example.com` 占位域；⑤ 暂无真实小程序 AppID 与可用媒体地址 |
| 建议 | ① 新建 `miniprogram/` 原生 WXML/WXSS/JS 工程（不用 uni-app/Taro），5 Tab + 18 页覆盖登录/首页/咨询预约/倾诉/测评/百科/消息/订单/我的/资料/关于反馈；② 调试期登录使用已有 `POST /api/v1/app/auth/login/miniapp-phone`，`phoneCode` 传手机号、任意非空 `code`，默认手机号 13800138000；③ `config.js` 置 `DEV_MOCK_PAY:true`，订单页先调 `/orders/{id}/pay`，再由 `utils/dev-pay.js` 按后端 `PaymentSigner` 口径生成 HMAC-SHA256 并调公开回调 `/api/v1/payments/callback/WECHAT` 模拟入账，页面明示“本地联调·模拟支付”，上线前必须改回 `false` 并移除 secret；④ `format.assetUrl()` 过滤占位域，页面降级为首字渐变头像/封面；内容详情用列表缓存/重新拉列表 + 本地导读段落兜底，媒体按钮提示暂未接入；⑤ `project.config.json` 暂用 `touristappid`、`urlCheck:false`，README 说明导入 `miniprogram` 目录、模拟器 `127.0.0.1:8080`、真机改 `config.js` 为局域网 IP；⑥ 不改后端接口/数据库/冻结文档 |
| 影响 | 新增 `miniprogram/`（18 页 + 工具层 + 官方组件/Token + 10 个 TabBar PNG + README）；新增 EVD-181、任务卡；本地测试库新增测试用户、测试订单（990052~990056）、测评单、反馈、会话数据 |
| 状态 | **按建议实施**（2026-12-29）；待猛爷在微信开发者工具调试并复核 |
| 负责人 | 技术负责人 |
| 结论 | 小程序原生工程可导入调试；18 页加载联调、下单→支付→测评→反馈→资料动作链路与 HMAC 对照通过；EVD-181；上线前待替换真实登录/支付与 AppID |


## DCF-038 · 官方 Logo 更新与品牌设计体系 v2.1.0：新花形拥抱标替换旧双翼图形与文字“善”占位（2026-12-29，按建议推进）

| 字段 | 内容 |
| --- | --- |
| dcf_id | DCF-038 |
| 日期 | 2026-12-29 |
| 类型 | brand-asset + design-system + multi-platform |
| 发现 | ① 猛爷上传官方新 Logo（796×652 白底，金色圆环 `#E3B64A` + 浅橙 `#EA9460` 花瓣双臂 + 深橙 `#E3782E` 水滴心形环），旧资产仍为双翼图形；② 管理端登录 / 侧栏 / 走查页与小程序登录 / 关于 / 聊天空态均用文字“善”占位，管理端 `public/home/logo.png` 为旧模板图；③ `/api/v1/app/about` 返回 `logoUrl=/static/brand/zhishan-logo.png` 但后端无该静态资源 / 路由；④ 设计系统 v2.0.0 的文档与 `verify-design-system.py` 硬编码 2.0.0 与旧 Logo 检查 |
| 建议 | ① 以官方源图描摹矢量化（不重绘造型），生成 mark / horizontal / white 三版 SVG + 1024 / 1400 PNG + App 图标 + 源图归档；颜色严格用 `#E3B64A` / `#EA9460` / `#E3782E`（与现有 Token 完全一致，不改色值）；② 设计系统按 semver 升 v2.1.0（minor，不破坏 Token），同步 01–05 文档、目录 README、`design-tokens.json` meta 与 HTML 总览（改名 v2.1）；③ `verify-design-system.py` 升级为 2.1.0 并新增新 Logo 色值 / 去旧双翼 / PNG 尺寸 / 管理端与小程序资产拷贝校验；④ 管理端 `public/brand/` 与 `public/home/`、小程序 `assets/logo/` 落地官方资产，替换全部“善”Logo 占位、模板 logo 与 PDD 走查样例；⑤ 后端补 `/static/brand/**` 资源映射与匿名 GET 放行，使 about.logoUrl 可用；⑥ 复发布 HTML 到原应用 `app_17mx1etqk2c`，不改冻结文档 / 接口字段 / 固定错误码 / 数据库 |
| 影响 | 设计系统 v2.1.0：5 份规范 + README + HTML + 8 个 Logo 资产文件；管理端 `public/brand/`、`public/home/logo*.png`、`preferences.ts`、`Login.vue`、`AdminShell.vue`、`DesignPreview.vue`、`PddWalkthrough.vue`、`admin-ui.css`；小程序 `assets/logo/`、`pages/login|about|chat|mine`、`README.md`；后端 `ResourcesConfig`、`SecurityConfig`、`static/brand/zhishan-logo.png`；新增 EVD-183、任务卡 `task-brand-logo-v2.1.md`；未改冻结文档 / Token 色值 / 接口 / 数据库 |
| 状态 | **按建议实施**（2026-12-29）；待猛爷复核 |
| 负责人 | 技术负责人 |
| 结论 | checks=278 PASS、Token diff=0、base-web typecheck PASS、SecurityConfigTest PASS、DOC_BASELINE_PASS、HTML / 管理端 Playwright 无报错、静态 Logo HTTP 200；EVD-183 |


## DCF-039 · 品牌设计系统 v2.2：以 255 张页面设计图为唯一视觉基准重构规范、Token 与展示页（2026-12-29，按建议推进）

| 字段 | 内容 |
| --- | --- |
| dcf_id | DCF-039 |
| 日期 | 2026-12-29 |
| 类型 | design-system + visual-baseline + token-calibration + showcase-html |
| 发现 | ① v2.1 展示页与 `智善心理/` 项目设计图差距大、样式不一致；② 设计图实测页头暖桃渐变为 `#FFE1CB/#FFEFE3`、金刚区四组渐变为 `#FF7DC2→#FF92D4` / `#9387FF→#B19BFF` / `#FFA647→#FFBC4C` / `#5395FF→#8DB9FF`，旧 Token 色值偏差；③ 设计图咨询师端有浅蓝 `#F1F6FF` / 浅橙 `#FFF8F4` 标题数据卡与 `#55CD79` 工作开关，Token 未覆盖；④ 标题字重实际为 700–800，旧规范写 600；⑤ 设计图页边距 22–24px→12pt、卡片间距 20px→10pt，旧规范写 16pt/20–24pt；⑥ 咨询师端按钮为 pill，旧规范写 8–12pt；⑦ 设计图共 255 张（App 91 / 小程序 71 / 咨询师端 93），此前未建立索引与展示。
| 建议 | ① 以 `智善心理/` 255 张设计图为唯一视觉基准，建立 `assets/mockup_manifest.json`（45 个托管 URL：11 关键页 + 8 裁剪 + 26 联系表）与 26 组全量图册；② Token 升 2.2.0 校准渐变与 bento，新增 `bg.counselorData` / `bg.counselorEarnings` / `semantic.workOnline`，标题字重 700，五端 Token 与校验映射同步；③ 01–05 + README 升 v2.2.0；④ 用 `scripts/build-design-system-html.py` 按设计图视觉重做展示页 v2.2（暖桃渐变 Hero、原稿拆解热点、取色、字体、12 组按图组件、26 组图册筛选灯箱），删除 v2.1；⑤ `verify-design-system.py` 升 2.2.0 并新增设计图 / manifest / HTML 校验；⑥ 复发布 `app_17mx1etqk2c`；⑦ 不改冻结文档 / 接口 / 数据库 / 业务代码 |
| 影响 | 设计系统 v2.2.0：01–05 + README、`design-tokens.json`、5 端 Token 文件、`zhishan-tokens.css`、`verify-tokens.py`、`verify-design-system.py`、`build-design-system-html.py`、`mockup_manifest.json`、v2.2 HTML（删 v2.1）、EVD-184、任务卡 `task-design-system-v2.2.md`；未改冻结文档 / 接口 / 数据库 / 业务代码 |
| 状态 | **按建议实施**（2026-12-29）；待猛爷复核 |
| 负责人 | 技术负责人 |
| 结论 | 设计图 255 张清零核对；checks=328 PASS；Token diff=0；全部文档门禁 PASS；HTML 桌面 / 移动端 0 报错 0 裂图；release `7724738267116358865` finished；EVD-184 |

## DCF-040 · 品牌设计系统 v2.3：全端锁定原生语言与原生 UI Kit，并补齐全量组件（2026-12-29，按猛爷指令推进）

| 字段 | 内容 |
| --- | --- |
| dcf_id | DCF-040 |
| 日期 | 2026-12-29 |
| 类型 | design-system + native-ui-kit + cross-platform |
| 发现 | ① v2.2 规范与参考实现仍写 iOS SwiftUI / Android Jetpack Compose；② iOS 参考实现是单文件 SwiftUI、Android 是单文件 Compose，不符合「各端用原生语言 + 原生 UI Kit」要求；③ 小程序仅有 6 个组件且设计系统副本与 `miniprogram/` 实际副本不同步（app 侧 Token 停在 v2.0.0、组件 `@import` 路径错误）；④ HarmonyOS 组件未覆盖全部基础 / 业务组件；⑤ 缺少 iOS UIKit 可编译包与 Android 原生 View Gradle 库。 |
| 建议 | ① 锁定原生技术栈：iOS Swift 5.9 + UIKit（纯 UIKit，不用 SwiftUI）；Android Kotlin + 原生 View/XML（不用 Compose）；HarmonyOS ArkTS + ArkUI；小程序原生 WXML/WXSS/JS（不用 uni-app/Taro）；Web 管理端保持 Vue 3 + AntD + vxe；② 新建 `iOSUIKit/` Swift Package（Token + 基础/业务组件 + Gallery VC）并 `xcodebuild` 编译通过；③ 新建 `AndroidUIKit/` Gradle 库（Token + 原生 View 组件 + attrs/strings + Gallery View）并 `assembleDebug` 通过；④ 重写 HarmonyOS `ZhishanComponents.ets` 为全量组件（无 SDK 仅静态校验，如实标注未编译）；⑤ 小程序端补齐 26 个原生组件（兼顾既有 6 组件 API 兼容）、同步 dss/app 两处目录、修复 Token 副本与 `@import` 路径，并新增 `pages/design-system-gallery/index` 总览页；⑥ Token 升 2.3.0（色值不变，`meta.platforms` 改原生栈），文档 01–05 + README 升 2.3.0 并新增 `06_原生UI_Kit组件开发规范`；旧 `SwiftUI/`、`Android/` 目录删除；⑦ 校验脚本改新路径 / 新版本 / 26 组件计数；不改冻结文档 / 接口 / 数据库 / 业务页面。 |
| 影响 | 设计系统 v2.3.0：01–06 + README、`design-tokens.json`、`tokens_and_code/{iOSUIKit,AndroidUIKit,HarmonyOS,MiniProgram}/`、`miniprogram/styles/zhishan-tokens.wxss`、`miniprogram/components/zs-*`（26 个）、`miniprogram/pages/design-system-gallery/`、`miniprogram/app.json`、`scripts/verify-tokens.py`、`scripts/verify-design-system.py`、EVD-185、任务卡 `task-design-system-v2.3-native-uikit.md`；未改冻结文档 / 接口 / 数据库 / 业务页面；未触碰微信开发者工具的 `project.config.json` / `project.private.config.json`。 |
| 状态 | **按猛爷指令实施**（2026-12-29）；待猛爷复核 |
| 负责人 | 技术负责人 |
| 结论 | `verify-tokens.py` diff=0（iOS-UIKit / Android-View / HarmonyOS-ArkUI / MiniProgram-Native / WebCSS）；`verify-design-system.py` checks=517 docs=6 mini_components=26 PASS；iOS `xcodebuild` BUILD SUCCEEDED；Android `assembleDebug` BUILD SUCCESSFUL；小程序 26 组件 JS 语法 / JSON / 引用校验通过；`DOC_BASELINE` 各项 PASS；HarmonyOS 无 SDK 未编译；EVD-185 |

## DCF-041 · 业务闭环补缺：倾听服务包 / 结算与定时任务 / 倾听师工作台 / 付款与通话页（2026-12-31，按猛爷指令实施）

| 字段 | 内容 |
| --- | --- |
| dcf_id | DCF-041 |
| 日期 | 2026-12-31 |
| 类型 | business-loop + miniprogram + admin + backend |
| 发现 | EVD-187 指出：咨询师/倾听师端 0 实现；服务包无管理 API/页面；完成订单不结算；缺倾诉付款、通话页；证书渲染 `[object Object]`；serviceCount 不更新；入驻资料不回写。 |
| 建议 | 以原生小程序双角色先打通闭环（用户端 + 倾听师工作台）；后端补服务包 API、评价完成结算与定时任务；管理端补倾听服务包监管；输出端/角色矩阵。 |
| 影响 | `backend` 12 个文件 + 3 个新文件；`frontend` 5 个文件；`miniprogram` 6 个新页面 + mine/listener/chat/app.json；`ROLE-FUNCTION-MATRIX-001.md`；`EVD-188`。 |
| 状态 | **按猛爷指令实施**（2026-12-31） |
| 结论 | 990059 全链路 PASS；结算 2400 分/余额 7200 分；service_count=1；管理端上下架 PASS；后端单测 PASS。 |

## DCF-042 · 小程序咨询师/倾听师入驻与设计还原（新增认证材料上传接口）（2027-01-02，按猛爷指令实施）

| 字段 | 内容 |
| --- | --- |
| dcf_id | DCF-042 |
| 日期 | 2027-01-02 |
| 类型 | miniprogram + backend + design-restore |
| 发现 | ① 咨询师/倾听师入驻只能在演示数据中用外链图片，小程序内无法真实上传身份证/证书照片；② 认证页缺六类认证统一入口与审核中/通过/驳回状态页；③ 工作台、派单记录、咨询商品等页面未按 `智善心理/咨询师端/` 设计稿还原，部分页面含裸色值与 emoji 图标。 |
| 建议 | ① 后端新增 `POST /api/v1/app/files`（Bearer，multipart `file`，JPG/PNG/WEBP ≤5MB）与 `/uploads/**` 静态访问（匿名 GET），落本地临时目录作为联调实现；② 小程序新增 `counselor-cert-form` 动态表单与 `upload()`，重写 `counselor-apply` 为六类认证列表；③ 按咨询师端设计稿重写工作台、派单记录、咨询商品、认证相关页，相关页 WXSS 全量 Token 化；④ `zs-data-card` 同步设计系统副本。 |
| 影响 | 后端：`AppFileController.java`（新）、`ZhishanUploadConfiguration.java`（新）、`SecurityConfig.java`；小程序：`app.json`、`utils/request.js`、`assets/icons/`（7 个新图标）、`zs-data-card`、`counselor-apply`、`counselor-cert-form`（新）、`counselor-workbench`、`counselor-dispatches`、`counselor-packages`、`listen-pay`、`listen-call`、`mine`、`orders.js`；设计系统副本 `tokens_and_code/MiniProgram/components/zs-data-card/*`；EVD-189。 |
| 状态 | **已实施**（2027-01-02）；待猛爷在微信开发者工具验收 |
| 负责人 | 技术负责人 |
| 结论 | 上传接口 + 认证提交 → 管理端审核 → 通过闭环实测 PASS；设计系统校验 517 项 PASS；token diff=0；文档门禁 PASS；静态 26 页 PASS；模拟器截图待走查。 |

## DCF-043 · 咨询师端按设计稿还原 + 钱包/提现闭环（2027-01-02，按猛爷指令实施）

| 字段 | 内容 |
| --- | --- |
| dcf_id | DCF-043 |
| 日期 | 2027-01-02 |
| 类型 | miniprogram + design-restore |
| 发现 | 猛爷验收 EVD-189 时指出「咨询师端没有按照设计图来」：工作台仍为渐变头/单容器宫格/7 工具挤一行且无底部 Tab；咨询商品仍用倾听服务包接口而非咨询商品接口；缺失「我的」「我的钱包」设计稿页面，工作台「我的」与「我的钱包」跳转无落地页。 |
| 建议 | 严格按 `智善心理/咨询师端/` 设计稿重做工作台、咨询商品、我的、我的钱包，补提现申请/提现记录/收支明细三个可达页面并登记 `app.json`；同步设计系统 zs-data-card 副本；认证/派单页色彩与状态页文案对齐设计稿。 |
| 影响 | `miniprogram`：工作台/咨询商品重写，新增 `counselor-mine`、`counselor-wallet`、`counselor-withdraw`、`counselor-withdrawals`、`counselor-wallet-txns`，`assets/counselor/` 35 个裁剪图标 + 默认头像共 36 个文件，`zs-data-card` 与设计系统副本同步，认证/派单页细节修正，`app.json` 31 页；`EVD-190`。 |
| 状态 | **已实施**（2027-01-02）；待猛爷在微信开发者工具验收 |
| 负责人 | 技术负责人 |
| 结论 | 全部改动 JS 语法 PASS；token diff=0；设计系统 517 项 PASS；文档门禁 PASS；31 页静态审计 0 缺失；钱包 GET 接口实测通过；模拟器截图待走查。 |


## DCF-044 · 咨询师端功能补全（第二批 19 页）与咨询商品排序（2027-01-02，按猛爷指令实施）

| 字段 | 内容 |
| --- | --- |
| dcf_id | DCF-044 |
| 日期 | 2027-01-02 |
| 类型 | miniprogram + backend + design-restore |
| 发现 | EVD-190 后咨询师端仅 31 页，工作台时间设置/服务评价/聊天设置/消息设置/特殊约定仍为「即将开放」；日程、消息、订单列表/详情、咨询记录、来访管理、专业信息、执业档案、相册、意见反馈等设计稿页面缺失；工作台/我的二级入口无可达页；咨询商品排序为占位提示。 |
| 建议 | 按 `智善心理/咨询师端/` 逐页 PNG 补建 19 个原生页面并接通真实 API；后端新增聊天设置 8 字段读写、售前/离线自动回复、订单详情 userProfile、日程预约提示、咨询商品 SORT；工作台/我的/聊天页完成全部入口接线；无对应后端能力的页面用已有接口/复用页覆盖并记录差异。 |
| 影响 | 后端 17 个文件（含 V20 迁移、ProductMapper/Service 排序、ImMessageService 自动回复、OrderQueryService、ScheduleService、测试 fake）；小程序 `app.json`（50 页）、19 个新页面目录、工作台/我的/聊天/咨询商品页、5 个新素材、`utils/counselor.js`、`utils/lunar.js`；`EVD-191`、本任务卡。 |
| 状态 | **已实施**（2027-01-02）；待猛爷在微信开发者工具逐页验收 |
| 负责人 | 技术负责人 |
| 结论 | JS 语法 PASS；token diff=0；设计系统 517 项 PASS；文档门禁 PASS；50 页静态审计 0 缺失、0 占位；后端定向测试 PASS；6 个核心查询接口 HTTP 200；未做模拟器截图、未跑 CONSULT 真数据闭环。 |

## DCF-045 · 咨询师端独立二级子页还原（专业信息 6 维 / 执业档案 5 子页 / 相册交互）（2027-01-02，按猛爷指令实施）

| 字段 | 内容 |
| --- | --- |
| dcf_id | DCF-045 |
| 日期 | 2027-01-02 |
| 类型 | miniprogram + backend + design-restore |
| 发现 | EVD-191 后专业信息 6 个擅长维度仍挤在单页行内不可编辑；执业档案 5 个子项无独立编辑页；相册缺少设计稿中的上传弹层、分享弹层，预览走 `previewImage` 而非个人主页预览；`counselor-archive` 更换头像只 PATCH `avatar` 会覆盖 `PRACTICE_INTRO` 同条目其他字段；后端 `PRACTICE_INTRO` 空值回退旧 `bio` 导致「清空个人介绍」无效。 |
| 建议 | ① 新建 `counselor-specialty-tags` 一页复用 6 维（specialties 双栏分类 + 其余搜索/已选/标签组/保存），读取并合并 `SPECIALTY` payload；② 新建 `counselor-archive-intro?type=intro\|message`、`counselor-archive-basic`、`counselor-archive-titles`、`counselor-archive-venue` 四个独立页，均先读旧 payload 合并再 PATCH；③ 新建 `counselor-homepage-preview`（个人主页预览 5 Tab + 分享/修改封面底部弹层 + 调 albums add/setCover）；④ `counselor-album` 补上传/分享弹层、预览改跳个人主页预览；⑤ `counselor-archive` 头像 PATCH 合并缓存 payload；⑥ 后端 `PRACTICE_INTRO` 在 payload 含 `intro` 时允许写空串清空 `counselor.bio`。 |
| 影响 | 小程序：`app.json`（56 页 / counselor 36 页）、6 个新页面目录、`counselor-profile-info`、`counselor-archive`、`counselor-album`；后端：`CounselorProfileService.java`；`EVD-192`、本任务卡。 |
| 状态 | **已实施**（2027-01-02）；待猛爷在微信开发者工具验收 |
| 负责人 | 技术负责人 |
| 结论 | 56 页静态审计 0 缺失、0 未定义 token、0 路由缺失；token diff=0；设计系统 517 项 PASS；文档门禁 PASS；定向单测 11/11 PASS；6 类 profile PATCH 接口实测 HTTP 200，测试数据已清理；未做模拟器截图与修改封面全链路实操。 |
