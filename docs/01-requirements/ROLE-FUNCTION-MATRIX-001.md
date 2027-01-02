---
project_id: zhishanxinli-v2
doc_id: ROLE-FUNCTION-MATRIX-001
doc_type: PRODUCT-MATRIX
spec_version: 1.1.0
status: 草稿
owner: 产品负责人
updated_at: 2026-12-31
changelog:
  - 1.0.0 | 2026-12-31 | 建立端/角色功能矩阵与业务闭环清单（对齐 EVD-187 缺口修复）
---

# 端 / 角色功能矩阵（ROLE-FUNCTION-MATRIX-001）

> 目标：明确“智善心理在线”每个端、每类用户要做什么，并以 **倾听师入驻 → 服务包配置 → 用户购买时长 → 支付/派单 → 接单履约 → 会话/通话 → 结束 → 评价 → 结算/提现 → 管理监管** 为主闭环。当前运行形态：后端 `backend`（8080）+ 管理端 `frontend`（5778）+ 用户端/倾听师端均在原生微信小程序 `miniprogram`（25 页）。

## 1. 核心业务闭环（倾听师）

| 步骤 | 角色 | 能力 | 客户端入口 | 后端接口 |
| --- | --- | --- | --- | --- |
| 1 入驻 | 来访用户 | 实名认证提交（姓名/身份证/正反面） | 我的 → 我是倾听师 → 申请入驻 | `POST /api/v1/app/counselor/certifications`（`type=REAL_NAME`） |
| 2 入驻 | 来访用户 | 倾听师认证提交（擅长/年限/简介/资质图） | 同一页面 | 同上（`type=LISTENER`，`certImages` 必填） |
| 3 审核 | 平台管理员 | 认证审核通过/驳回 | 管理端 → 审核管理 | `POST /admin/reviews/{id}/decision` |
| 4 经营配置 | 倾听师 | 工作台查看收入/订单/待办，上线/下线 | 我的 → 进入工作台 | `GET /api/v1/app/counselor/workbench`、`PATCH /api/v1/app/counselor/work-status` |
| 5 经营配置 | 倾听师 | 服务包管理：新建、修改名称/时长/价格/上下架、公益免费 | 工作台 → 服务包管理 | `GET/POST /api/v1/app/counselor/listening-packages`、`PATCH /api/v1/app/counselor/listening-packages/{id}` |
| 6 平台监管 | 管理员 | 查看全部服务包、关键词/状态筛选、强制上下架 | 管理端 → 交易与服务 → 倾听服务包 | `GET /admin/listening-packages`、`POST /admin/listening-packages/{id}/status` |
| 7 选人 | 来访用户 | 浏览在线倾听师（筛选/排序/分页）、查看详情/评价/资质/擅长/服务包 | 倾诉 Tab → 倾听师详情 | `GET /api/v1/app/listening/counselors`、`GET /api/v1/app/listening/counselors/{id}` |
| 8 下单付款 | 来访用户 | 选择倾诉方式（图文/语音/视频）+ 时长服务包 → 确认付款 → 模拟支付 | 详情页 CTA → 倾诉付款页 | `POST /api/v1/app/listening-orders`、`POST /api/v1/app/orders/{id}/pay`、支付回调 |
| 9 派单接单 | 倾听师 | 查看待接单/已接单/全部派单，立即接单 | 工作台 → 派单记录 | `GET /api/v1/app/counselor/dispatch-records`、`POST /api/v1/app/dispatch/{id}/accept` |
| 10 服务履约 | 双方 | 订单会话文字沟通；语音/视频订单发起通话、接听/挂断、加时入口 | 订单详情 → 进入会话；会话页通话条 → 通话页 | `GET/POST /api/v1/app/sessions/{id}/messages`、`POST /api/v1/app/sessions/{id}/calls`、`POST /api/v1/app/hangup`、`POST /api/v1/app/sessions/{id}/extra-time` |
| 11 结束服务 | 双方（倾听订单） | 结束服务 → 订单转待评价 | 会话页/订单详情 | `POST /api/v1/app/sessions/{id}/end` |
| 12 评价 | 来访用户 | 星级 + 标签 + 内容评价 → 订单完成 | 订单详情 → 评价 | `POST /api/v1/app/orders/{id}/evaluation` |
| 13 结算 | 系统 | 订单完成即结算（20% 平台佣金，80% 入倾听师微信钱包，幂等）；后台定时补结算；服务人次 +1；超时评价自动完成并结算 | 自动 | `WalletService.settleOrder`（评价提交/超时任务/`ZhishanBackgroundJobs.scanSettlement`） |
| 14 提现 | 倾听师/管理员 | 钱包余额、提现申请与审核（后端/管理端能力已有，客户端独立提现页待补） | 管理端财务 | `/api/v1/app/wallet/*`、`/admin/wallets/*` |
| 15 监管 | 管理员 | 订单、派单、评价、投诉工单、财务、审计日志 | 管理端对应菜单 | `/admin/orders`、`/admin/dispatch-records` 等 |

## 2. 各端功能清单

### 2.1 用户端（原生微信小程序 `miniprogram`）
- 账号：登录、资料、注销（既有）。
- 浏览：首页、倾诉列表、咨询师列表、内容/测评（既有）。
- 倾听：倾听师详情（证书对象已修复为可读文本）、**倾诉付款页（新增）**、订单详情/支付/取消、订单列表、会话文字、**语音/视频通话页（新增）**、评价、我的。
- 咨询：咨询师详情、预约、订单（既有）。
- 入驻入口：我的 → “我是倾听师”卡片（进入工作台 / 申请入驻）。

### 2.2 倾听师 / 咨询师端（当前原生小程序内角色工作台）
- 入驻：实名认证 + 倾听师认证提交、审核状态/驳回原因展示、通过后入口跳转（新增 `counselor-apply`）。
- 工作台：在线/离线下线、今日收入、订单待办、指标、认证状态（新增 `counselor-workbench`）。
- 派单：待接单/已接单/全部列表、一键接单并进入会话（新增 `counselor-dispatches`）。
- 服务包：列表、新建（名称/时长/价格/公益）、上下架（新增 `counselor-packages`）。
- 履约：与用户共用会话/通话/订单/评价页；结束服务接口已可用。
- 待补：独立“提现”客户端页、咨询师端 93 张设计稿逐页像素还原（当前为功能闭环版，非逐页复刻）。

### 2.3 管理端（`frontend`，base-web）
- 既有：登录、工作台、用户、咨询师、审核、商品、订单、派单、工单、财务、营销、配置、审计（56 项 E2E 基线）。
- 新增：**倾听服务包**（`/zhishan-admin/listening-packages`），支持名称/倾听师搜索、销售状态筛选、上下架并写审计日志。

### 2.4 后端（`backend`）
- 新增：`ListeningPackageService` + `ListeningController` 三个倾听师服务包接口；`AdminListeningPackageService/Controller` 管理端接口。
- 修复：`OrderEvaluationService` 评价提交/超时完成时结算并累加 `service_count`；`WalletService` 流水备注区分倾听/咨询；`PRACTICE_BASIC` 审核回写性别/年龄段/学历/城市/从业年限；新增 `ZhishanBackgroundJobs` 生产定时任务（派单超时、服务计时、支付/确认超时、评价超时、钱包补结算）。

## 3. 当前边界与后续
- 本仓库客户端工程仅原生微信小程序 + Web 管理端；此前提出的 iOS（Swift+UIKit）/Android/鸿蒙原生 App 工程尚未在本仓库建立，本闭环先以“原生小程序双角色”跑通并便于微信开发者工具调试。
- 独立提现页、咨询师端设计稿逐页复刻、证书真实图片上传（当前为链接输入，本地演示可填任意链接）列为后续迭代。
