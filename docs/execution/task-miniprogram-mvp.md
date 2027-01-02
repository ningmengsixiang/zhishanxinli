---
project_id: zhishanxinli-v2
doc_id: TASK-MINIPROGRAM-MVP
doc_type: TASK-CARD
spec_version: 1.1.0
status: 草稿
owner: 技术负责人
updated_at: 2026-12-29
changelog:
  - 1.1.0 | 2026-12-29 | 建立微信小程序端（原生）快速开发任务卡
---

# 任务卡 · 智善心理在线微信小程序端（原生）

- 关联：API-001（唯一事实源，冻结不改）；设计系统 v2.0（`智善心理在线_设计系统与UI_Kit规范/`）；EVD-181；DCF-037；spec_version 1.1.0
- 目标：用微信小程序原生 WXML/WXSS/JS 快速开发用户端小程序，覆盖登录、首页、咨询预约、倾诉、测评、心理百科、消息、订单、我的等核心闭环，供猛爷在微信开发者工具调试。

## 范围

- 工程：`miniprogram/`（`app.json` 18 页 + 5 Tab；`project.config.json`；`sitemap.json`；`README.md` 调试说明）。
- 设计系统：官方 `zhishan-tokens.wxss`、`safe-area.wxss`、6 个官方 `zs-*` 组件、10 个 TabBar PNG 图标、全局公共样式。
- 工具层：`utils/request.js`（Bearer/业务码/401 清理/幂等键）、`utils/auth.js`、`utils/format.js`、`utils/dev-pay.js`（本地联调模拟支付签名回调）。
- 业务页面：`home`、`consult`、`counselor`、`booking`、`listen`、`listener`、`assessments`、`assessment-detail`、`content`、`content-detail`、`messages`、`chat`、`orders`、`order-detail`、`mine`、`login`、`profile`、`about`。
- 本地验证：JS/JSON/页面文件/组件引用校验；Node 模拟 `wx` 的 18 页加载联调与动作级链路联调；HMAC 对照；证据 `EVD-181`。

## 非目标 / 边界

- 不改冻结文档、后端接口、数据库迁移、固定错误码/审计动作/权限点。
- 不接入真实微信 AppID/登录/支付（保留本地 Mock 入口与上线前关闭说明）。
- 不做原生 iOS/Android/HarmonyOS 工程；不覆盖 RTC 音视频通话实时能力。

## 验收与证据

- `docs/99-assets/evidence/EVD-181/checks.txt`：24 JS 语法通过、27 JSON 合法、18 页齐全、18 页加载 OK、下单→支付→测评→反馈→资料动作链路通过、HMAC 一致。
- `miniprogram/README.md`：导入路径、AppID、本地域名校验、登录方式、真机 BASE_URL、模拟支付上线前关闭说明。