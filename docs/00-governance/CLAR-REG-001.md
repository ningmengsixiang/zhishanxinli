---
project_id: zhishanxinli-v2
doc_id: CLAR-REG-001
doc_type: CLAR-REGISTER
spec_version: 0.2.0
status: 草稿
owner: 产品
updated_at: 2026-12-17
changelog:
  - 0.2.0 | 2026-12-17 | 第二轮：仓库接入；G3 字段级契约 / 数据清单 / PII / 迁移；WBS 闭合；api_id 回填；CI
  - 0.1.0 | 2026-12-17 | 转录 PRD §12 的 28 项待确认并登记本批复核新发现的 6 项 CLAR-029–CLAR-034
---

# CLAR-REG-001 澄清登记册

> 约定：状态 = 假设（待确认） / 已确认 / 未决；写回状态 = 未写回 / 部分 / 已写回。没有口头结论。已确认前不得当作冻结结论。

## 1. PRD §12 的 28 项待确认（沿用 AI 主文档 §9.1 的默认实现作为假设）

| CLAR | 待确认事项 | 级别 | 默认假设（未确认） | 配置键 / 开关 | 状态 | 写回状态 | 责任人 | 影响 |
| --- | --- | --- | --- | --- | --- | --- | --- | --- |
| CLAR-001 | 运营管理端上线范围 | A | 本期上线全部核心运营模块（审核、订单退款仲裁、工单、调阅、提现对账、配置、看板、审计）；客服外呼、自动打款、二次验证、批量审核默认关闭并留开关；对接既有客服 / 财务系统采用适配层占位 | admin.console.enabled = true；admin.batch_review = false；admin.mfa.enabled = false；admin.outbound_call.enabled = false；admin.payout.channel = mock | 假设（待确认） | 部分（已写入 AI 主文档 §9.1 / §7.3） | 产品负责人 | PRD §12-1；AI 主文档 §9.1 |
| CLAR-002 | 在线倾听发起路径（下单暂不做） | A | 详情页选服务包与方式后直接发起；0 元公益包免支付进入派单 | listening.order_page = false | 假设（待确认） | 部分（已写入 AI 主文档 §9.1 / §7.3） | 产品负责人 | PRD §12-2；AI 主文档 §9.1 |
| CLAR-003 | 支付渠道与退款到账 | B | App 先接微信支付，支付宝预留适配；退款原路，文案按渠道 3–7 个工作日 | pay.channels.app = ["wechat"]；refund.sla_text | 假设（待确认） | 部分（已写入 AI 主文档 §9.1 / §7.3） | 产品负责人 | PRD §12-3；AI 主文档 §9.1 |
| CLAR-004 | 取消与退款规则 | B | 待确认 24 小时超时自动退款；拒单原因 5 项枚举；距开始 24 小时内禁止自助取消，转协商 / 客服 | consult.confirm_timeout_hours = 24；order.cancel_free_hours = 24；order.within_24h_self_cancel = false | 假设（待确认） | 部分（已写入 AI 主文档 §9.1 / §7.3） | 产品负责人 | PRD §12-4；AI 主文档 §9.1 |
| CLAR-005 | 咨询方式范围与同价 | A | 以商品配置为准（4 方式多选）；默认同价；同订单允许图文与通话切换 | product.mode_same_price = true；session.mode_switch = true | 假设（待确认） | 部分（已写入 AI 主文档 §9.1 / §7.3） | 产品负责人 | PRD §12-5；AI 主文档 §9.1 |
| CLAR-006 | 优惠券 / 红包规则 | C | 保留字段与折扣计算钩子，默认 0 元；不叠加；退款返还暂不实现 | coupon.enabled = false | 假设（待确认） | 部分（已写入 AI 主文档 §9.1 / §7.3） | 产品负责人 | PRD §12-6；AI 主文档 §9.1 |
| CLAR-007 | 测评「输入密码」用途 | C | 不做独立输入密码页，统一走收银台 | assessment.password_required = false | 假设（待确认） | 部分（已写入 AI 主文档 §9.1 / §7.3） | 产品负责人 | PRD §12-7；AI 主文档 §9.1 |
| CLAR-008 | 佣金、结算周期与提现 | B | 佣金比例快照到订单；订单 COMPLETED 后 T+1 入账；提现最低 1 元、人工审核 24 小时内；按支付渠道分双账户。PRD 8.3 写「订单完成（提交咨询记录）后结算」、7.6 写「评价后订单完成并结算」，存在表述差异，默认按 7.6 与 INV-07 取 COMPLETED，上线前人工确认 | settlement.trigger = ORDER_COMPLETED；settlement.delay_hours = 24；withdrawal.min_cent = 100；withdrawal.review_hours = 24 | 假设（待确认） | 部分（已写入 AI 主文档 §9.1 / §7.3） | 产品负责人 | PRD §12-8；AI 主文档 §9.1 |
| CLAR-009 | 评价规则 | A | 一单一评不可修改；评价期 7 天，到期自动完成且不生成好评文字；咨询师可回复 1 次、不超过 500 字 | evaluation.period_days = 7；evaluation.editable = false | 假设（待确认） | 部分（已写入 AI 主文档 §9.1 / §7.3） | 产品负责人 | PRD §12-9；AI 主文档 §9.1 |
| CLAR-010 | 派单规则 | A | 只派给用户所选且 ONLINE、switch_listen 开启的倾听师；60 秒未接单失败并退款，不自动换人 | listen.accept_timeout_seconds = 60；listen.redispatch = false | 假设（待确认） | 部分（已写入 AI 主文档 §9.1 / §7.3） | 产品负责人 | PRD §12-10；AI 主文档 §9.1 |
| CLAR-011 | 消息推送范围 | A | 站内通知全量；短信仅咨询师确认接单；App 推送与小程序订阅消息覆盖支付成功、确认、新消息、来电、服务结束 | notify.sms.events = ["CONSULT_CONFIRMED"]；notify.push.enabled = true | 假设（待确认） | 部分（已写入 AI 主文档 §9.1 / §7.3） | 产品负责人 | PRD §12-11；AI 主文档 §9.1 |
| CLAR-012 | 统计口径 | A | 服务时长、受训、督导、体验按审核通过且已完成的记录累计；好评率 = 4 星及以上 / 评价总数；展示超限以「+」结尾 | 常量定义（stats.*） | 假设（待确认） | 部分（已写入 AI 主文档 §9.1 / §7.3） | 产品负责人 | PRD §12-12；AI 主文档 §9.1 |
| CLAR-013 | 页面文案与示例数据 | A | 开发时按 PRD 12-13 修正 4 处错误文案 | 无 | 假设（待确认） | 部分（已写入 AI 主文档 §9.1 / §7.3） | 产品负责人 | PRD §12-13；AI 主文档 §9.1 |
| CLAR-014 | 图文计时与计费口径 | A | 到预约时间自动开始，不限消息条数，离线等待计入；时长用尽只读 | session.timer.mode = session_window；message.max_count = 0 | 假设（待确认） | 部分（已写入 AI 主文档 §9.1 / §7.3） | 产品负责人 | PRD §12-14；AI 主文档 §9.1 |
| CLAR-015 | 预约时间前会话是否开放 | A | 只读展示预约信息，不开放提前留言与提前开始 | session.early_message = false | 假设（待确认） | 部分（已写入 AI 主文档 §9.1 / §7.3） | 产品负责人 | PRD §12-15；AI 主文档 §9.1 |
| CLAR-016 | 方式切换与通话次数 | A | 同订单内可在图文消息与语音 / 视频通话间切换；通话次数不限；未接听不计费 | session.mode_switch = true；call.max_per_order = 0；call.unanswered_bill = false | 假设（待确认） | 部分（已写入 AI 主文档 §9.1 / §7.3） | 产品负责人 | PRD §12-16；AI 主文档 §9.1 |
| CLAR-017 | 加时的产品化细节 | B | 15 / 30 分钟两档；单价按订单分钟单价线性计算；发起方承担；对方同意即生效并记应收；3 分钟未响应过期；不要求二次支付 | extra_time.options = [15, 30]；extra_time.response_timeout_seconds = 180；extra_time.pay_required = false；extra_time.payer = INITIATOR | 假设（待确认） | 部分（已写入 AI 主文档 §9.1 / §7.3） | 产品负责人 | PRD §12-17；AI 主文档 §9.1 |
| CLAR-018 | 售前私聊限制 | A | 默认开启，咨询师可关；每会话每日 20 条；不计时不计费；不支持通话 | presale.enabled = true；presale.daily_limit = 20 | 假设（待确认） | 部分（已写入 AI 主文档 §9.1 / §7.3） | 产品负责人 | PRD §12-18；AI 主文档 §9.1 |
| CLAR-019 | 消息能力边界 | A | 文本 / 图片 / 语音消息 / 通话记录 / 卡片 / 系统提示；无文件、红包、转账；撤回 2 分钟；已读回执关闭 | message.max_text_length = 1000；message.recall_seconds = 120；message.read_receipt = false | 假设（待确认） | 部分（已写入 AI 主文档 §9.1 / §7.3） | 产品负责人 | PRD §12-19；AI 主文档 §9.1 |
| CLAR-020 | 通话能力 | A | 仅 1V1 语音 / 视频；不支持通话中切换；不录音录屏；60 秒无人接听；断线 30 秒内重连不重复计时 | call.timeout_seconds = 60；call.record = false；call.reconnect_seconds = 30 | 假设（待确认） | 部分（已写入 AI 主文档 §9.1 / §7.3） | 产品负责人 | PRD §12-20；AI 主文档 §9.1 |
| CLAR-021 | 消息留存与调取 | A | 留存 6 个月起；用户端只读查看；不做导出；平台调取仅 ADMIN 接口并写审计日志 | retention.months = 6 | 假设（待确认） | 部分（已写入 AI 主文档 §9.1 / §7.3） | 产品负责人 | PRD §12-21；AI 主文档 §9.1 |
| CLAR-022 | 服务超时与异常 | B | 宽限 5 秒自动结束；倾听用户可主动结束；咨询师 24 小时未提交记录自动转待评价；迟到、未接听等争议转客服人工处理 | session.grace_seconds = 5；consult.record_deadline_hours = 24；consult.late_threshold_minutes = 10 | 假设（待确认） | 部分（已写入 AI 主文档 §9.1 / §7.3） | 产品负责人 | PRD §12-22；AI 主文档 §9.1 |
| CLAR-023 | 在线咨询是否支持即时发起 | C | 不做即时发起；「现在有空 / 今日可约」只作筛选标签 | consult.instant_enabled = false | 假设（待确认） | 部分（已写入 AI 主文档 §9.1 / §7.3） | 产品负责人 | PRD §12-23；AI 主文档 §9.1 |
| CLAR-024 | 消息内容审核 | A | 文本敏感词走 stub；图片 OCR 与语音转写审核关闭；站外联系方式提示开启；自伤自杀关键词触发危机提示 | moderation.text = stub；moderation.image_ocr = false；moderation.voice_asr = false；moderation.contact_intercept = true | 假设（待确认） | 部分（已写入 AI 主文档 §9.1 / §7.3） | 产品负责人 | PRD §12-24；AI 主文档 §9.1 |
| CLAR-025 | 运营端双人复核规则 | A | 退款 ≥ 500 元或 ≥ 实付 50% 需第二审核人；提现 ≥ 5000 元需第二审核人；会话调阅全部审批；涉及资金 / 计时 / 留存 / 审核的配置发布需复核；发起人 / 第一审核人不可复核 | admin.refund.dual_review_cent = 50000；admin.refund.dual_review_ratio = 0.5；withdrawal.dual_review_cent = 500000；admin.config.dual_review = true | 假设（待确认） | 部分（已写入 AI 主文档 §9.1 / §7.3） | 产品负责人 | PRD §12-25；AI 主文档 §9.1 |
| CLAR-026 | 运营审核与工单 SLA | A | 认证 48 小时；资料 / 商品 / 内容 24 小时；工单首响 24 小时、办结 72 小时、已解决后 7 天自动关闭；超时标红提醒，不自动通过或驳回 | admin.review.sla_cert_hours = 48；admin.review.sla_item_hours = 24；admin.ticket.first_response_hours = 24；admin.ticket.resolve_hours = 72；admin.ticket.auto_close_days = 7 | 假设（待确认） | 部分（已写入 AI 主文档 §9.1 / §7.3） | 产品负责人 | PRD §12-26；AI 主文档 §9.1 |
| CLAR-027 | 客服工单与调阅边界 | B | 用户端可查看工单进度；默认不电话外呼；调阅仅文本 / 图片 / 语音消息元数据与通话记录，不含录音；危机事件可加急审批但仍留痕；完整手机号默认脱敏 | admin.user_phone.full_visible = false；admin.outbound_call.enabled = false；admin.conversation_access.include_call_record = false；admin.crisis_access.fast_track = true | 假设（待确认） | 部分（已写入 AI 主文档 §9.1 / §7.3） | 产品负责人 | PRD §12-27；AI 主文档 §9.1 |
| CLAR-028 | 运营财务口径 | B | 按日对账；差异清单人工处理并留痕；报表导出带水印；审计日志留存 12 个月；打款通道先接 Mock | admin.reconcile.period = daily；admin.export.watermark = true；admin.audit.retention_months = 12；admin.payout.channel = mock | 假设（待确认） | 部分（已写入 AI 主文档 §9.1 / §7.3） | 产品负责人 | PRD §12-28；AI 主文档 §9.1 |

说明：以上 28 项默认值在 AI 主文档 §9.1 与 §7.3 配置表已有「默认实现」；因用户尚未逐项确认，本登记册一律按 **假设（待确认）** 管理。冻结前需确认或转为未决；实现中不得硬编码，走配置键与安全默认。

## 2. 本批复核新发现的待确认（CLAR-029–CLAR-034）

| CLAR | 问题 | 选项 / 建议 | 影响 ID / 文档 | 状态 | 写回状态 | 责任人 | 来源 |
| --- | --- | --- | --- | --- | --- | --- | --- |
| CLAR-029 | T-90-01~03 一号两义：§5.2 的 E2E 任务与 §13.7 的文档/设计专项任务使用了相同 ID，如何处理？ | 建议：§13.7 五个专项改为 T-91-01–T-91-05（待确认，不生效） | T-90-01–T-90-05；TK-001；TK-001-task-register.md | 未决 | 未写回 | 技术负责人 | 本次复核；AI 主文档 §5.2 vs §13.7 |
| CLAR-030 | 是否把本版 spec_version 0.2.0 确认为冻结候选，并批准冻结为 1.0.0？ | 确认冻结 / 继续草稿；冻结须用户明确确认，AI 不自动冻结 | 全部基线文档、MATRIX-001、SELFCHECK-001 | 未决 | 未写回 | 用户 / 产品负责人 | full-chain-dev-docs 冻结规则 |
| CLAR-031 | TDD §8 的性能（P95 等）与容量假设是否作为本轮 NFR 验收阈值？ | 建议：按原文阈值；压测后按变更流程修订 | NFR-016–NFR-022（TDD §8）；NFR-017–020 | 未决 | 未写回 | 架构负责人 / 测试负责人 | TDD §8 原文“设计假设，需压测校准” |
| CLAR-032 | 无障碍验收是否采用 WCAG 2.2 AA 作为目标？验收范围与工具？ | 建议：AA；范围=用户端/咨询师端核心页 + 运营后台关键表单 | NFR-026；PDD §8；STANDARDS-001 | 未决 | 未写回 | 产品 / 设计负责人 | PDD §8 未引用 WCAG；STANDARDS 表补建议 |
| CLAR-033 | 是否接受本批为补齐验证缺口新增的 15 个 SC（SC-086–SC-100）进入 BDD 基线？ | 接受：新增 14 REQ 的场景；不接受则 14 条 REQ 无场景、G4 不通过 | SC-086–SC-100；REQ-003,007,013,015,017,018,019,020,022,023,025,028,033,035；bdd/*.feature | 未决 | 已写回为新 .feature 草稿（待确认） | 产品 / 测试负责人 | 本次复核 GAP-010 |
| CLAR-034 | 是否接受在 BDD 中补记 `@req` 语义映射替换原 `@PRD` 标签（原 @PRD-4.9 不存在）？ | 接受：旧 BDD 保留为源稿，新 .feature 为验收真源 | SC-001–SC-100；BDD-001；03_BDD 源稿 | 未决 | 已写回为新 .feature 草稿（待确认） | 测试负责人 | GAP-009; BDD @PRD-4.9 不存在 |
| CLAR-035 | 是否确认接受 API-001 仅为“接口索引级”契约，schema 细节在 G3 前补齐？ | 建议：需补请求/响应 schema 与错误码后才可 G3 通过 | API-001；G3；GAP-013 | 未决 | 未写回 | 架构负责人 / 技术负责人 | GAP-013；API-001 x-completeness |

## 3. 汇总

- 假设（待确认）：28 条（CLAR-001–028）。
- 未决：6 条（CLAR-029–034）+ CLAR-035（合计 7 条）。
- 已确认：0 条。
- 本轮新增的待确认不阻塞继续完善文档，但阻塞「冻结 / 开工 / 验收通过」。
