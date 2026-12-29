---
project_id: zhishanxinli-v2
doc_id: EVD-181
doc_type: EVIDENCE
spec_version: 1.1.0
status: 草稿
owner: 技术负责人
updated_at: 2026-12-29
---

# EVD-181 · 智善心理在线微信小程序端（原生）快速开发与本地联调

- 日期：2026-12-29
- 范围：`miniprogram/` 原生微信小程序（WXML/WXSS/JS），18 个页面 + 5 Tab，遵循设计系统 v2.0 Token 与 6 个官方 `zs-*` 组件，对接本地后端真实 API（API-001）。
- 触发：猛爷要求“把小程序端的这个快速开发出来，开发完了之后我调试一下”。
- 证据文件：`checks.txt`（JS 语法、JSON、页面文件完整性、18 页页面级加载联调、动作级链路联调、HMAC 对照）
- 结果摘要：
  - `node --check` 24 个业务 JS 文件 0 失败；27 个 JSON 全部可解析；`app.json` 18 页四件套齐全；`usingComponents` 引用全部存在。
  - 页面级联调（Node 模拟 `wx` + 真实本地后端 `127.0.0.1:8080`）：18 个页面 `onLoad/onShow` 全部 `OK`、0 报错。
  - 动作级联调（真实页面 JS 逻辑）：登录 → 动态选有可约时段的咨询师 → 预约下单（`990055/990056` 等测试单）→ 订单详情 → 本地模拟支付成功（`PENDING_PAY → PENDING_CONFIRM`）；测评 `intro → answering → report`（3 题逐题保存/提交、报告正常）；意见反馈提交成功；个人资料保存成功（昵称/性别落库）。
  - 另外通过接口级 Python 脚本验证：首页内容、咨询师详情/时段、倾听免费包下单（`PENDING_SERVE`）、测评断点与报告、售前会话发消息/已读、通知、订单列表、反馈与关于我们接口。
  - `utils/dev-pay.js` 纯 JS HMAC-SHA256 与 Python `hmac` 对照一致；页面支付的模拟回调实测入账成功。
  - 页面加载 harness 全量输出见 `checks.txt`；静态检查：WXML 标签闭合、事件处理函数存在、WXML 标识符与页面 data 对齐检查 0 报错。
- 未执行/边界：
  - 未在微信开发者工具内真实编译/真机运行（本机开发者工具 CLI 服务端口未开启，且暂无真实 AppID，`project.config.json` 使用 `touristappid`）。
  - 登录与支付为本地 Mock 联调模式（`DEV_MOCK_PAY=true`、Mock 一键登录），上线前必须替换真实微信登录与微信支付。
  - 内容详情正文/媒体播放、RTC 音视频通话尚未接入真实能力；种子数据占位 CDN 图片已降级为首字渐变头像/封面。
  - 测试过程在本地测试库创建了若干测试用户（139/138 开头）、测试订单（990052~990056）、测评单、反馈与会话数据；未改后端代码与数据库结构。