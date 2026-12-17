---
project_id: zhishanxinli-v2
doc_id: TDD-001
doc_type: TDD
spec_version: 1.0.0
status: 已冻结
frozen_at: 2026-12-17
owner: 架构负责人
updated_at: 2026-12-17
legacy_version: V1.0
changelog:
  - 1.0.0 | 2026-12-17 | 用户确认“全部按建议”：冻结 1.0.0；CLAR-029–035 已确认
  - 0.2.0 | 2026-12-17 | 第二轮：仓库接入；G3 字段级契约 / 数据清单 / PII / 迁移；WBS 闭合；api_id 回填；CI
  - 0.1.0 | 2026-12-17 | 纳入统一文档体系：补 YAML 头（正文未改）；原版本标签保留在 legacy_version
---
# 智善心理在线 v2.0 技术设计文档（TDD）

> 文档编号：DOC-TDD ｜ 版本：V1.0 ｜ 日期：2026-12-17
> 上游：PRD V2.0、PDD V1.0、BDD V1.0、AI 开发自验证文档 V2.0
> 技术标准：图灵软件工厂 `turing-base-admin`（单租户 `turing-single-admin`）+ 品牌设计系统四端 Token
> 下游：SDD 系统详细设计、WBS 任务实现、AI 自驱动开发与自验证

## 1. 设计目标与边界

### 1.1 目标

- 以最小可行复杂度支撑用户端（iOS / Android / 微信小程序）、咨询师端（iOS / Android / HarmonyOS）与运营管理端（Web）三端协同，完成预约、支付、IM 履约、计时加时、倾听派单、测评、内容、审核、退款、工单调阅、钱包提现、配置、看板与审计闭环。
- 运营管理端直接派生自图灵 `turing-single-admin`，复用其登录、RBAC、菜单、审计、Vben Admin 模板与 `@base/ui-kit`，只替换品牌主题、菜单、业务页面与后端领域模块。
- 移动端以设计 Token 为约束，采用原生 + 小程序栈：iOS SwiftUI、Android Jetpack Compose、HarmonyOS ArkUI、微信小程序原生 WXML/WXSS；不强行跨端同构，优先保证体验与合规。
- 业务能力以领域模块 + 接口适配器组织，第三方支付、退款、打款、RTC、推送、短信、对象存储、内容安全均可替换并通过 Mock 完成端到端自验证。
- 所有关键状态迁移、资金流水、审核、调阅、配置发布均可追溯、可幂等、可自动化验证。

### 1.2 范围与不在范围

本期范围：PRD V2.0 全部功能；单租户部署；国内区域（微信支付、实名与隐私合规）；简体中文；运营管理端 Web 桌面端（≥1280px 优先，最小 1024px）。

不在本期：多租户 SaaS、国际版、iOS 小程序、独立客服呼叫中心、复杂营销自动化、实时音视频录制、跨机构转介、医保 / 商业保险结算。图灵多租户 `turing-tenant-admin` 仅作为未来机构 SaaS 化的演进参考，不作为本期代码基线。

### 1.3 架构原则

1. 单一业务真相：订单状态、资金余额、审核状态只由服务端领域服务迁移，运营后台与客户端不直改数据。
2. 快照优先：下单时固化价格、佣金、服务时长、咨询方式、预约时间与退改规则；后续商品或配置变更不追溯已支付订单。
3. 状态机驱动：订单、会话、加时、退款、提现、审核、工单、调阅、配置均以显式状态机实现，非法迁移返回统一冲突错误。
4. 幂等与可重放：支付回调、退款回调、提现打款回调、消息发送、重复提交、定时任务均可安全重试。
5. 最小权限与全审计：运营动作按 RBAC + 数据范围授权；敏感查看（会话调阅、完整手机号 / 银行卡）单独留痕；审计只追加。
6. 标准优先：运营管理端后端与前端严格遵循图灵 `AGENTS.md`、`wiki/通用/业务开发指南.md`、`wiki/通用/UI规范.md`；确需偏离时以 ADR 记录并同步更新规范。
7. 可验证优先：每个模块提供确定性测试入口、时钟与配置注入、Mock 适配器、可观测字段（traceId / requestId）。

## 2. 技术栈与标准引用

### 2.1 运营管理端与后端（派生自 `turing-single-admin`）

| 层 | 选型 | 说明 / 约束 |
| --- | --- | --- |
| 基线仓库 | `turing-single-admin`（RuoYi-Vue 单租户基线） | 从图灵软件工厂 monorepo 复制派生；不直接修改 `@vben`、`@core`、`@effects` |
| 后端框架 | Spring Boot（以仓库 `依赖版本基线.md` 与 `pom.xml` 为准，单租户线当前 Spring Boot 4.x） | Java 17；新增依赖按 Boot 4 世代选型，不引入旧世代依赖 |
| 安全 | Spring Security + JWT + 图形验证码 | 登录 5 次失败锁定 15 分钟；管理端空闲超时；强制改密策略按配置 |
| ORM / 分页 | MyBatis + PageHelper | `startPage()` / `getDataTable()`；domain 继承 `BaseEntity` |
| 数据库 | MySQL 8.x，库名 `ry-vue`（派生项目可重命名，以 `.env` 为准） | 统一字符集 utf8mb4；DDL 与字典 / 菜单初始化写入 `sql/base` 与 `sql/full` 主脚本 |
| 缓存 / 锁 | Redis | 验证码、登录限制、会话 token、幂等键、分布式锁、在线状态与限流 |
| 定时任务 | Quartz | 支付超时、确认超时、派单超时、服务计时、自动结束、结算、对账、调阅到期、数据归档 |
| 流程 | 本期双人复核用业务状态机 + 审核日志实现；Flowable 8.x 保留用于未来复杂审批 | 避免为线性双人复核引入 BPMN 复杂度；预留 `ApprovalHandler` 扩展点 |
| 接口文档 | springdoc / OpenAPI | 与 SDD、AI 文档接口契约保持一致，CI 校验契约差异 |
| 运营前端 | Vben Admin 5.7 + antd + vxe-table + `@base/ui-kit` | pnpm + turbo；端口本地 5777（以仓库脚本为准），后端 8080 |
| 运营前端约束 | 页面骨架用 `BaseSearchTablePage / BaseCardPage / BaseListPage / BasePage`；业务视图禁 `@vben/common-ui`、`@vben-core` | 内容区白底、无页面标题；操作条左上、统计 `#extra`；弹窗分档；表单网格；状态 `BaseStatusTag`；主表 vxe-table |
| 品牌主题 | `@base/theme` 与 `--base-*` 变量替换为智善橙阶 | 不使用图灵默认紫色；必要时只改 `@base/theme`、`@base/ui-kit`、`apps/base-web/src/adapter` |

### 2.2 移动端技术栈

| 端 | 技术栈 | 设计 Token 实现 | 构建 / 工程约束 |
| --- | --- | --- | --- |
| iOS 用户端 / 咨询师端 | SwiftUI + URLSession / WebSocket | `SwiftUI/ZhishanUIKit.swift` | 最低版本以项目实际为准；模块化 `DesignSystem`、`Networking`、`Feature-*`；禁止散落色值 |
| Android 用户端 / 咨询师端 | Kotlin + Jetpack Compose + Material 3 | `Android/ZhishanTheme.kt` | 使用 `ZhishanTheme` 覆盖默认 Material 紫色；CI 执行 ktlint / detekt |
| HarmonyOS 咨询师端（及用户端按排期） | ArkTS + ArkUI | `HarmonyOS/ZhishanTokens.ets` + `resources` | `setWindowLayoutFullScreen` + `avoidAreaChange`；`color.json` / `float.json` 由 Token 生成 |
| 微信小程序用户端 | 原生 WXML / WXSS / TypeScript | `MiniProgram/zhishan-tokens.wxss` | 主包控制；图片走 CDN；自定义导航避让胶囊；订阅消息 |
| 支付宝小程序（预留） | 支付宝小程序原生 | 由 Token 生成 ACSS | 与微信共用业务接口与页面逻辑；支付仅微信首期落地 |

### 2.3 第三方能力适配

| 能力 | 领域接口 | 本期实现建议 | Mock / 测试策略 |
| --- | --- | --- | --- |
| 支付 / 退款 | `PaymentGateway` | 微信支付（App / 小程序）、支付宝 App（按商务确认接入） | `MockPaymentGateway` 支持成功 / 失败 / 超时 / 重复回调 |
| 提现打款 | `PayoutGateway` | 微信收付通 / 人工网银打款适配器 | 测试环境模拟受理、成功、失败、退票 |
| IM / 实时消息 | 自建 `MessageService` + WebSocket 网关 | 文本 / 图片 / 语音消息持久化；RTC 由 `RtcGateway` 提供 | 本地 WebSocket + 内存 / Redis 通道；消息乱序与重连模拟 |
| 语音 / 视频通话 | `RtcGateway` | 第三方 RTC SDK（厂商通过商务与合规评审后选定） | `MockRtcGateway` 提供接通、拒绝、超时、断线状态 |
| 对象存储 | `ObjectStorage` | 云 OSS / S3 兼容存储，私有读 + 签名 URL | 本地 MinIO |
| 推送 / 短信 / 订阅消息 | `NotificationGateway` | APNs / 厂商推送 + 短信 + 微信订阅消息 | 日志型 Mock，断言消息模板与接收人 |
| 内容安全 | `ContentModerationGateway` | 敏感词库 + 文本 / 图片 / 语音转写审核 | 词库可在测试中注入固定词；返回通过 / 拦截 / 人工复核 |
| OCR / 实名 | `IdentityGateway` | 第三方实名与 OCR，失败可人工复核 | Mock 证件号与姓名规则 |

## 3. 系统架构

### 3.1 上下文与容器

```mermaid
flowchart LR
  subgraph Client["客户端"]
    UA["用户端 App / 小程序"]
    CA["咨询师端 App"]
    AW["运营管理端 Web\nVben Admin 5.7"]
  end
  subgraph Edge["接入层"]
    NG["Nginx / TLS / WAF\n静态资源 + 反向代理"]
  end
  subgraph App["业务应用层"]
    API["Spring Boot 4 单体应用\n/auth /api/v1/app /api/v1/admin"]
    WS["WebSocket 网关\nIM 长连接"]
    JOB["Quartz 定时任务"]
  end
  subgraph Domain["领域模块"]
    D1["用户 / 认证"]
    D2["咨询师 / 认证 / 商品 / 排期"]
    D3["订单 / 支付 / 退款 / 结算"]
    D4["倾听 / 派单"]
    D5["IM / 通话 / 计时 / 加时"]
    D6["内容 / 测评 / 评价"]
    D7["工单 / 调阅 / 审核 / 配置 / 审计"]
  end
  subgraph Data["数据与外部"]
    DB[("MySQL 8")]
    RD[("Redis")]
    OSS[("对象存储")]
    EXT["支付 / 退款 / 打款 / RTC / 推送 / 内容安全"]
  end
  UA --> NG
  CA --> NG
  AW --> NG
  NG --> API
  NG --> WS
  API --> Domain
  WS --> Domain
  JOB --> Domain
  Domain --> DB
  Domain --> RD
  Domain --> OSS
  Domain --> EXT
```

### 3.2 后端分层与包结构

遵循图灵单租户结构：Web 层控制器放在 `ruoyi-admin`，领域 / 服务 / Mapper 放在 `ruoyi-system`（新增业务包 `com.ruoyi.psych`），公共与框架代码留在 `ruoyi-common` / `ruoyi-framework`。不新建独立微服务。

```text
ruoyi-admin/src/main/java/com/ruoyi/
  web/controller/psych/
    app/        # 用户端、咨询师端控制器 /api/v1/app/**
    admin/      # 运营管理端控制器 /api/v1/admin/**
    callback/   # 支付、退款、打款、RTC 回调 /api/v1/callback/**
ruoyi-system/src/main/java/com/ruoyi/psych/
  auth/         # 手机号登录、账号注销、风控锁定
  user/         # 用户资料、冻结、登录记录
  counselor/    # 认证、资料、排期、特殊约定、商品
  order/        # 咨询 / 倾听 / 测评订单、状态机、快照
  payment/      # 收银台、支付回调、退款、渠道适配
  listen/       # 派单匹配、接单、超时
  im/           # 会话、消息、WebSocket 事件、撤回、已读
  call/         # 通话记录、RTC 网关
  timer/        # 服务计时、加时、自动结束
  evaluation/   # 评价与回复
  content/      # 百科、课程、冥想、首页运营位
  assessment/   # 测评定义、题目、答卷、报告
  wallet/       # 账户、流水、结算、提现、对账
  ticket/       # 工单、投诉举报
  access/       # 会话调阅申请、审批、访问日志
  review/       # 统一审核任务（认证 / 资料 / 商品 / 内容）
  config/       # 配置草稿、发布、回滚、快照
  audit/        # 管理端审计日志
  dashboard/    # 指标聚合与看板查询
  common/       # 枚举、ID 生成、时钟 Clock、幂等、事件
```

### 3.3 运营管理端前端结构

- 保留 Vben Admin 5.7 布局与路由框架；业务页面放 `apps/base-web/src/views/psych/...`，对应菜单在 `sys_menu.component` 中写 `psych/.../index`，禁止菜单 component 与 views 路径不一致。
- API 封装放 `apps/base-web/src/api/psych/*.ts`；页面只引用 `@base/ui-kit`、antd、vxe-table 与 adapter 导出控件。
- 主题：在 `packages/@base/theme/src/index.css` 将 `--base-primary*` 替换为智善橙阶（`#FF883D` 主色、`#E6732B` 按压、`#FFF7F1` 浅底、`#FAB484` 描边），并验证对比度；危险 / 成功 / 警告语义色使用设计系统语义色。
- 页面骨架：
  - 列表页：`BaseSearchTablePage`，筛选字段 ≤6 用筛选条，>6 用折叠面板；主表 `VxeTableGridOptions`；统计放 `#extra`。
  - 详情页：字段 ≥28 或需 URL 分享 / 大数据量用独立详情页，表单网格 `base-form-grid-1/2/3/4`。
  - 编辑 / 审核弹窗：字段 ≤6 用 `base-modal-sm`，7–14 用 `base-modal-md`，15–27 用 `base-modal-lg`；快捷审批操作使用 Drawer；不使用自定义 width。
  - 状态列：`BaseStatusTag(text, semantic)`；列表详情入口为主名称超链接。
- 路由守卫与权限：登录后获取用户信息与菜单；按钮级权限 `v-access:code` 对应 `模块:实体:动作`；无权限不显示入口，接口仍强制校验。
- 品牌页面：登录页、工作台、审核、退款、调阅、提现、配置、看板、审计页面按 PDD 第 4.3 与 5.9 节实现。

## 4. 领域模块设计

| 模块 | 职责 | 核心表 | 主要事件 / 任务 | 对应用例 |
| --- | --- | --- | --- | --- |
| auth / user | 手机号验证码、微信登录、自动注册、协议、注销、冻结 | `user`, `user_login_log`, `user_session` | 验证码发送 / 校验、注销生效 | F-AUTH-01/02 |
| counselor | 实名 / 职业认证、专业信息、执业档案、排期、特殊约定、咨询商品 | `counselor`, `counselor_cert`, `counselor_profile_item`, `schedule_slot`, `counselor_special_rule`, `counselor_product` | 认证提交 / 审核、排期占用与释放、商品上下架 | F-CSL-01/02/03 |
| order | 三类订单创建、快照、状态机、订单查询、取消 | `service_order`, `order_snapshot`, `order_appointment`, `state_transition_log` | 超时关闭、确认超时、确认 / 拒单、取消、完成 | F-ORD-01/02/04 |
| listen | 在线倾听派单与接单 | `dispatch_record`, `listen_match_rule` | 派单、接单、超时失败、重新派单 | F-LIS-01/02 |
| im | 会话、消息、撤回、已读、在线状态、系统消息 | `conversation`, `message`, `message_read`, `conversation_event` | 会话创建 / 只读、消息推送、离线补偿 | F-IM-01 |
| call / timer | 通话记录、服务计时、加时申请、自动结束 | `call_record`, `service_timer`, `extra_time_request` | RTC 回调、剩余 5 分钟提醒、到时结束 | F-ORD-03、F-IM-02 |
| evaluation / content / assessment | 评价回复、百科 / 课程 / 冥想、首页位、测评题库与答卷 | `evaluation`, `evaluation` 内联回复字段, `content_item`, `home_slot`, `assessment_def`, `assessment_order` | 评价完成结算、内容上下架、答卷保存 | F-ORD-05、F-ASM-01 |
| payment / wallet | 支付、回调、退款、钱包账户、流水、结算、提现、对账 | `payment_record`, `refund_order`, `wallet_account`, `wallet_transaction`, `withdrawal`, `reconciliation_batch` | 支付回调、退款执行、T+1 结算、对账、打款回调 | F-ORD-01、F-CSL-04、F-ADM-03/05 |
| review / ticket / access | 统一审核队列、投诉工单、会话调阅 | `review_task`, `review_log`, `complaint_ticket`, `ticket_event`, `conversation_access_request`, `conversation_access_log` | 审核通过 / 驳回、工单流转、调阅审批与到期 | F-CSL-01/03、F-ADM-02/04 |
| config / audit / dashboard | 配置版本与发布、审计日志、指标看板 | `config_item`, `config_version`, `admin_audit_log`, `dashboard_metric_snapshot` | 配置发布 / 回滚、审计写入、指标聚合 | F-ADM-01/06/07 |

### 4.1 统一审核任务

认证、专业信息、执业档案、商品、内容审核共用 `review_task`：`biz_type` + `biz_id` + `status` + `current_assignee` + `submitted_snapshot`。审核动作必须校验：当前状态为待审核、操作人有对应权限、不是重复审核；驳回写原因码与说明；通过后调用业务回写接口并标记 `review_task`。所有审核写 `review_log` 与 `admin_audit_log`。

### 4.2 双人复核抽象

大额退款、大额提现、调阅、涉资金配置发布统一使用 `approval_no` / 申请单 + 初审 / 复核记录（或各业务表字段 + 共享 `approval_record`）。校验规则：

- 阈值从配置读取，提交时固化在申请单 `snapshot` 中，后续阈值变化不影响在途申请。
- 初审人与复核人不能为同一管理员；超级管理员不可绕过角色互斥（可配置超级管理员是否允许代复核，默认不允许）。
- 复核通过后由业务服务在同一事务内更新状态并发布领域事件；异步渠道动作走 Outbox / 任务表，失败可重试。
- 本期不接 Flowable；`ApprovalHandler` 接口预留，未来复杂审批流可切换。

### 4.3 消息与实时通信

- 文本消息：客户端通过 WebSocket 或 REST `POST /api/v1/app/sessions/{id}/messages` 发送，服务端生成单调递增 `seq`（会话维度），落库成功后再推送；客户端按 `seq` 排序与去重。
- 每个在线订单对应一个 `conversation`，创建时机：咨询订单支付成功且咨询师确认；倾诉订单接单成功。售前私聊单独 `conversation_type=PRESALE`，不计时。
- 消息类型：TEXT / IMAGE / VOICE / CALL_RECORD / ORDER_CARD / SYSTEM。消息状态：SENDING / SENT / DELIVERED / READ / FAILED；撤回限 2 分钟内且类型为 TEXT / IMAGE / VOICE。
- WebSocket 事件：`message.new`、`message.read`、`message.recalled`、`order.status`、`timer.tick`、`call.invite`、`call.accept`、`call.reject`、`call.hangup`、`extra_time.request`。每帧带 `eventId`，客户端幂等处理。
- 离线补偿：客户端重连携带 `sessionId + lastSeq`，服务端返回缺失消息；在线状态存 Redis（TTL 90 秒，心跳续期）。
- RTC 信令与媒体走第三方 SDK；服务端负责鉴权、会话状态与通话记录，防止服务时段外发起通话。

### 4.4 计时与加时

- `service_timer` 记录 `order_id`、`start_at`、`planned_end_at`、`paused_ms`（不暂停则 0）、`extra_ms`、`status`。实际剩余 = `planned_end_at + extra_ms - now`。
- 预约订单到预约开始时间由定时扫描 + 懒触发（查询订单时自愈）进入服务中；咨询师提前点击开始则立即开始。当面订单不进入在线计时。
- 加时申请 `extra_time_request`：发起方、时长、费用、状态（待响应 / 已同意 / 已拒绝 / 已超时）；同意后更新 `service_timer.extra_ms` 并生成加时费用单；服务时长归零时事务内将订单转为待评价、会话只读；定时任务每 15 秒扫描到期计时器作为兜底，接口访问时同时懒校验，避免延迟。
- 自动到期、手动结束与退款取消并发时，以订单行版本号 / 状态机 CAS 保证只有一个迁移成功。

## 5. 数据架构

### 5.1 存储与一致性

- MySQL 为主存储；金额统一使用整数分（`INT` / `BIGINT`，如 `amount_cent`、`price_cent`），佣金比例使用基点整数（`commission_rate_bp`，1% = 100bp），时长使用秒 / 分钟整数，时间统一 `DATETIME(3)`，时区 `Asia/Shanghai`。
- Redis 用于：验证码、登录失败计数、token 黑名单、幂等键（`idem:{scene}:{key}`，TTL 10 分钟）、热点配置缓存、在线状态、WebSocket 路由、限流计数。Redis 不作为资金与订单状态唯一来源。
- 对象存储：资质证书、头像、相册、咨询记录附件、聊天图片 / 语音、工单附件。私有桶 + 签名 URL（默认 5 分钟），文件记录表保存 `object_key`、`mime`、`size`、`sha256`、`uploader`、`biz_type`。
- 事务与事件：业务写库与领域事件采用本地事务 + `outbox_event` 表（或任务表）异步投递，保障支付回调、退款、提现、结算、消息推送的可重试；消费端按 `event_id` 幂等。
- 会话与通话留存：消息、通话记录、审核日志、调阅访问日志只追加不物理删除；用户注销按法务策略匿名化非必要个人信息，交易与 IM 记录保留不少于 6 个月，审计日志保留不少于 12 个月（以配置为准）。

### 5.2 核心数据表

```mermaid
erDiagram
  APP_USER ||--o{ SERVICE_ORDER : places
  COUNSELOR ||--o{ SERVICE_PRODUCT : offers
  SERVICE_PRODUCT ||--o{ SERVICE_ORDER : snapshot_from
  SERVICE_ORDER ||--o| CONVERSATION : has
  CONVERSATION ||--o{ MESSAGE : contains
  SERVICE_ORDER ||--o{ PAYMENT_RECORD : paid_by
  SERVICE_ORDER ||--o{ REFUND_ORDER : refunded_by
  COUNSELOR ||--|| WALLET_ACCOUNT : owns
  WALLET_ACCOUNT ||--o{ WALLET_TRANSACTION : logs
  COUNSELOR ||--o{ WITHDRAWAL_ORDER : requests
  SERVICE_ORDER ||--o{ EVALUATION : evaluated_by
  COMPLAINT_TICKET ||--o{ CONVERSATION_ACCESS_REQUEST : triggers
  CONVERSATION_ACCESS_REQUEST ||--o{ CONVERSATION_ACCESS_LOG : logs
```

核心表字段与索引详见 SDD 第 3 节。TDD 约束：

- 主键统一 `BIGINT`（雪花或号段），订单号 / 工单号 / 提现单号等业务编号全局唯一并独立索引。
- 所有业务表含 `create_by`、`create_time`、`update_by`、`update_time`、`del_flag`（逻辑删除按需），domain 继承 `BaseEntity`（图灵单租户规范）。
- 订单不可变快照存 `order_snapshot`（JSON 或结构化列），至少包含商品名称、单价、次数、时长、方式、佣金比例、退改规则、预约时间、约定摘要。
- 金额流水 `wallet_transaction` 必须有 `biz_type`、`biz_id`、`direction`、`amount`、`balance_after`、`idempotency_key`；同一业务单据的同类流水唯一索引防重复。
- 审计表 `admin_audit_log` 只追加；应用账号不授予 UPDATE / DELETE 权限。

## 6. 接口与集成设计

### 6.1 REST 约定

- 移动端基础路径 `/api/v1/app`；运营管理端 `/api/v1/admin`；回调 `/api/v1/callback`；认证接口 `/auth`（运营端沿用图灵登录路径，移动端手机号登录单独定义）。
- 统一响应：`{ code, msg, data, traceId }`，HTTP 状态码与业务 code 并存；分页 `{ list, total, pageNum, pageSize }`，列表默认 20 条。
- 鉴权：移动端 `Authorization: Bearer <token>`；运营端沿用图灵 JWT；所有运营接口使用 `@PreAuthorize("@ss.hasPermi('psych:order:query')")` 样式权限串，权限串按 `模块:实体:动作` 三段式。
- 幂等：写接口支持 `Idempotency-Key` 头或业务去重键（下单、支付、退款、提现、审核、配置发布）。重复提交返回首次结果或明确冲突码。
- 错误：统一错误码见 AI 文档附录 B 与 SDD 第 11 节；不向移动端暴露堆栈；运营端返回 traceId 便于排障。
- 时间：请求 / 响应 ISO-8601 带时区或 `yyyy-MM-dd HH:mm:ss`（以项目全局配置为准）；金额字符串保留两位小数，避免浮点。
- 文档：接口契约以 OpenAPI 与 AI 文档第 4 章为准，SDD 给出关键接口 schema 与示例；CI 执行契约兼容性检查。

### 6.2 关键接口分组

| 分组 | 路径前缀 | 代表接口 | 权限 / 说明 |
| --- | --- | --- | --- |
| 认证 | `/api/v1/app/auth` | 发送验证码、验证码登录、微信登录、刷新、注销 | 匿名 / 登录 |
| 首页与内容 | `/api/v1/app/home`、`/content`、`/assessment` | 首页聚合、内容列表与详情、测评、答卷提交 | 匿名可读，购买 / 提交需登录 |
| 咨询师与预约 | `/api/v1/app/counselors`、`/orders` | 列表、详情、可约时间、创建订单、支付、取消 | 下单需登录 |
| 倾听 | `/api/v1/app/listen` | 倾听师列表、发起倾诉、派单状态、接单 | 咨询师 / 倾听师接单 |
| IM / 通话 / 计时 | `/api/v1/app/sessions` | 会话、消息、撤回、加时、通话记录 | 仅会话参与方 |
| 钱包 | `/api/v1/app/wallet` | 余额、流水、提现申请、银行卡 | 咨询师 |
| 管理端 | `/api/v1/admin/...` | 用户、咨询师、审核、订单、退款、工单、调阅、提现、配置、看板、审计 | `@PreAuthorize` 权限串 + 数据范围 |
| 回调 | `/api/v1/callback/...` | 支付、退款、打款 | 验签 + 幂等 |

### 6.3 第三方适配与测试

- 所有外部适配器实现统一接口，配置通过 `third.*` 配置项注入；测试环境默认启用 Mock 适配器，生产启用真实适配器并校验证书 / 密钥。
- 回调验签失败返回 401 并记安全日志；成功处理必须幂等；渠道重试超过阈值进入人工核查队列。
- 不把第三方 SDK 类型泄露到领域层；适配器 DTO 与领域模型转换，便于切换厂商。

## 7. 安全、隐私与合规设计

- 认证：手机号验证码 6 位、5 分钟有效、60 秒发送间隔、单日上限；运营端图形验证码；连续 5 次密码错误锁定 15 分钟；管理员空闲 30 分钟自动退出（可配置）。
- 授权：移动端接口校验资源归属（用户只能访问自己的订单 / 会话 / 报告；咨询师只能访问已接订单的来访者必要信息）；运营端 RBAC + 菜单 + 按钮权限 + 数据范围（本人 / 部门 / 全部，按角色配置）。
- 敏感信息：手机号、身份证、银行卡、资质证件加密存储（应用层 AES-GCM 或数据库加密，密钥由 KMS / 环境变量管理）；列表与详情默认脱敏；查看完整值写审计。
- 会话调阅：申请 → 审批 → 限时（默认 30 分钟，可配置）→ 只读 → 水印 → 留痕；禁止下载、复制、编辑；审批人与查看人可为同一人时仍需记录，且不能跳过审批。
- 内容安全：文本消息经敏感词过滤；图片 OCR 与语音转写审核为可配置开关；高风险自伤 / 自杀内容触发危机干预卡片并写安全事件；站外导流（手机号 / 微信号 / 二维码 / 链接）按策略提示或拦截并留痕。
- 数据隐私：登录前展示隐私政策并取得同意；隐私政策版本与同意记录保存；用户可查询 / 更正个人资料、申请注销；注销后按法规匿名化与留存；第三方数据处理签署 DPA 并在配置中登记。
- 合规提示：测评与科普内容标注不替代专业医疗诊断；未成年人预约需监护人同意（按法务确认落地）；内容与广告符合《广告法》《精神卫生法》等相关要求，禁用绝对化疗效承诺。
- 审计：所有审核、退款、冻结、下架、提现、调阅、配置发布、导出、权限变更写 `admin_audit_log`，包含操作人、角色、对象、动作、原因、前后状态、IP、User-Agent、traceId、时间；审计表只追加不删除，保留不少于 12 个月。
- 文件安全：上传白名单校验 MIME 与魔数、大小限制（图片 ≤10MB、语音 ≤20MB、证件 ≤10MB）、病毒扫描（异步）；下载走签名 URL，禁止公开桶。

## 8. 非功能设计与容量假设

以下为设计假设，需随业务增长通过压测校准：

- 规模：首期 10 万注册用户、1 万 DAU、0.2 万日订单、0.2 万日咨询师活跃、峰值 200 QPS 读 / 50 QPS 写、同时在线 WebSocket 1 万连接。单体应用可水平扩展，WebSocket 通过 Redis Pub/Sub 跨实例广播。
- 性能目标：移动端普通列表 P95 < 800ms，详情 P95 < 1s，下单 / 支付创建 P95 < 1.5s，IM 消息端到端 P95 < 300ms（同城），运营后台列表 P95 < 1.5s，看板查询 P95 < 3s，导出异步生成。
- 可用性：核心交易与 IM 月可用性 ≥99.9%；计划内维护提前公告；非核心看板 / 内容可短时降级。
- 容量与清理：消息表按月归档或分区（保留 ≥6 个月在线可查）；审计日志按年归档；对象存储生命周期按配置；`outbox_event` 已消费记录 7 天后清理。
- 限流：验证码按手机号和 IP 限流；下单、发消息、撤回、加时、举报、提现申请按用户与接口维度限流；管理端登录与导出限流。
- 兼容：移动端最低系统版本按项目实际设置，运营后台支持 Chrome / Edge 近两个大版本，分辨率 ≥1280×800 优先。

## 9. 可观测性与运维

- 日志：JSON 结构化日志，字段含 `traceId`、`requestId`、`userId`、`adminId`、`module`、`action`、`bizId`、`result`；敏感字段脱敏；业务异常带错误码。
- 指标：接口 QPS / P95 / 错误率、支付成功率、订单各状态停留时长、派单成功率、IM 消息延迟、WebSocket 连接数、定时任务执行耗时与失败数、退款 / 提现失败数、队列积压。
- 告警：支付回调失败率 >1%、支付成功未确认超时、退款失败、提现打款失败、定时任务连续失败、订单 / 会话状态不一致、高风险内容未处理、调阅访问异常、审计写入失败（立即告警）。
- 健康检查：`/actuator/health`（应用、DB、Redis、磁盘）；WebSocket 网关单独健康端点；部署后冒烟验证登录、首页、下单支付（Mock）、发消息、审核、配置读取。
- 部署：开发环境最小依赖 MySQL + Redis + 后端 8080 + 前端 5777；测试 / 生产采用容器化（Docker / K8s 按团队现状），Nginx 终止 TLS 并代理 `/api`、`/ws`、静态资源；数据库与对象存储使用云托管或高可用部署；备份每日全量 + binlog 增量，恢复演练每季度一次。

## 10. 测试策略与 AI 自验证接入

| 层级 | 范围 | 工具 / 方式 | 门禁 |
| --- | --- | --- | --- |
| L0 文档与契约 | PRD / PDD / BDD / TDD / SDD / AI 文档一致性、接口 schema、权限串、Token | Python 校验脚本 + OpenAPI diff + 图灵标准检查 | 100% 通过 |
| L1 单元 | 状态机、金额计算、佣金、退款、提现、加时、配置快照、权限判定 | JUnit 5 / XCTest / Jest | 核心模块行覆盖 ≥80%，状态机分支 100% |
| L2 接口与集成 | 订单 / 支付 / 退款 / 结算 / 派单 / IM / 调阅 / 配置；MySQL + Redis 容器 | Spring Boot Test + Testcontainers + Mock 适配器 | 所有 BDD Feature 至少 1 条集成路径通过 |
| L3 UI E2E | 移动端关键流程与运营后台全流程 | Playwright（后台）、Maestro / XCTest（移动端） | Critical 场景 100% |
| L4 性能与安全 | 压测、越权、注入、敏感数据、并发幂等 | JMeter / k6、OWASP ZAP、权限矩阵测试 | 达到第 8 节目标，无高危漏洞 |
| L5 视觉与品牌 | Token 一致性、页面截图对比、多端安全区 | Token 脚本 + 截图对比 + 人工走查 | PDD 第 10 节全勾选 |

AI 自验证接入：每个 WBS 任务卡必须给出 `任务 ID / 关联 PRD / PDD / BDD / TC / INV / 修改文件 / 验证命令 / 预期证据`；AI 执行后生成测试报告与证据文件，未通过不得标记完成。具体运行协议、任务卡模板、上下文包、失败回退与文档自验证见《AI 自驱动与自验证开发手册 V3.0》。

## 11. 技术风险与决策记录

| 风险 / 决策 | 说明 | 缓解 / 结论 |
| --- | --- | --- |
| 单体架构扩展性 | 初期流量有限，单体降低交付与运维复杂度 | 模块边界清晰 + 水平扩展；未来按 IM / 支付 / 回调拆分 |
| 自建 IM | 第三方 IM 成本与数据合规不可控 | 自建消息持久化与 WebSocket；RTC 先用第三方并按适配器隔离 |
| 双人复核用状态机而非 Flowable | 本期流程线性，BPMN 增加学习与维护成本 | 统一 `ApprovalHandler` 扩展点，后续复杂审批可迁 Flowable |
| 微信小程序支付回落 | 小程序售后 / 退款能力受渠道限制 | 统一收银台与退款单模型；渠道能力差异在适配器处理 |
| 大额阈值与法务留存期限待确认 | PRD 第 12 章有 28 项待确认 | 全部做成配置项并设安全默认值；上线前由业务 / 法务确认 |
| 图灵主题默认紫色 | 直接照搬会破坏品牌 | 仅在 `@base/theme`、`@base/ui-kit`、adapter 替换为智善橙 Token，CI 扫描裸色值 |
| 图灵标准偏离 | 业务页面可能需要特殊交互 | 需在 `docs/adr/` 写 ADR，经评审后实现并补测试，不允许绕过 ui-kit 私自造组件 |

## 12. 图灵标准对照清单

| 图灵规范来源 | 本项目落地 | 验证 |
| --- | --- | --- |
| `AGENTS.md` / `wiki/通用/业务开发指南.md` 单租户范式 | 控制器 `@PreAuthorize("@ss.hasPermi(...)")` + `@Log` + `startPage()` / `getDataTable()`；domain 继承 `BaseEntity`；禁止代码生成器 | 代码评审 + 静态检查 |
| `wiki/通用/UI规范.md` | 内容区白底无标题；操作条左上；弹窗分档；表单网格；antd + vxe-table；禁 `@vben/common-ui` / `@vben-core` | `pnpm lint` + 页面走查 |
| `wiki/通用/依赖版本基线.md` | 新增依赖按 Spring Boot 4.x 与前端基线选型；不引入旧世代冲突依赖 | Maven / pnpm 依赖检查 |
| `wiki/通用/架构总览.md` | 保持单租户分层与模块边界；不破坏框架核心 | 架构评审 |
| `wiki/标准项目/单租户项目.md` | 从 `turing-single-admin` 派生；菜单由 `sys_menu` 下发；`component` 与 views 匹配；`iconMap` 登记 | 启动与菜单验收 |
| 落库规范 | DDL、菜单、字典初始化写入 `sql/base` 与 `sql/full` 主脚本，不新增散落 SQL 文件 | 构建与部署检查 |
| 品牌设计系统 | 移动端四端 Token + UI Kit 组件；运营后台 `--base-*` 智善橙主题 | Token 一致性脚本 + 截图走查 |