# 智善心理在线 · 微信小程序端（原生）

本目录是「智善心理在线」用户端微信小程序，使用**微信小程序原生语言**（WXML / WXSS / JS / JSON）开发，未使用 uni-app、Taro 等跨端框架。视觉与组件遵循仓库根目录 `智善心理在线_设计系统与UI_Kit规范/`（设计系统 v2.1.0，官方新 Logo，主色 `#FF883D`，750rpx 基准，6 个官方 `zs-*` 组件），业务接口对接本地后端真实 API（API-001 为唯一事实源）。

## 一、怎么跑起来（微信开发者工具）

1. 确认本地后端已启动，默认地址 `http://127.0.0.1:8080`（本机已运行；如需重启见仓库 `scripts/dev-deps.sh` 与后端启动方式）。
2. 打开「微信开发者工具」→ **导入项目**。
3. **项目目录选择本目录**：`/Users/wanzichanpinjingli/Desktop/zhishanxinli_v2.0/miniprogram`（不是仓库根目录）。
4. AppID：当前 `project.config.json` 使用占位 `touristappid`（游客模式）；可在导入时改为你自己的小程序 AppID 或选“测试号”。
5. 详情 → 本地设置：确认勾选 **不校验合法域名、web-view（业务域名）、TLS 版本以及 HTTPS 证书**（`project.config.json` 已设 `urlCheck: false`，部分版本仍需手动确认）。
6. 编译后进入首页会自动跳到登录页，默认手机号 `13800138000`，直接点「手机号一键登录」即可（本地后端为 Mock 短信/一键登录，`phoneCode` 直接当手机号使用；输入任意合法手机号都能注册/登录）。
7. 真机预览：把 `config.js` 的 `BASE_URL` 改成同一 Wi-Fi 下 Mac 的局域网 IP（例如 `http://192.168.x.x:8080`），并确认后端监听 `0.0.0.0:8080`；模拟器继续用 `127.0.0.1:8080` 即可。

> 想换一个干净账号调试，可在登录页输入任意未用过的手机号（每次会创建新用户）。

## 二、本地联调支付说明（重要）

- `config.js` 中 `DEV_MOCK_PAY: true`、`DEV_PAY_SECRET: 'zhishan-local-pay-secret'`、`CHANNEL: 'WECHAT'`。
- 订单详情页点击「去支付」后，先调用 `POST /api/v1/app/orders/{id}/pay` 拿到支付单，然后弹窗「本地联调 · 模拟支付」，确认后由 `utils/dev-pay.js` 用与后端 `PaymentSigner` 相同口径生成 HMAC-SHA256 签名，调用公开回调 `POST /api/v1/payments/callback/WECHAT` 模拟支付成功并刷新订单状态。
- **上线前必须**把 `DEV_MOCK_PAY` 改为 `false`、移除 `DEV_PAY_SECRET`，改为对接真实微信支付与登录（`wx.login` + 服务端 code2Session）。

## 三、已实现页面（18 个，5 个 Tab）

| Tab / 模块 | 页面 | 能力 |
| --- | --- | --- |
| 首页 | `pages/home` | 问候、搜索（跳咨询并带入关键词）、Banner、四色服务入口、引导卡、心理百科横向卡、推荐咨询师 |
| 咨询 | `pages/consult` | 咨询师列表、关键词搜索、分类、排序、分页、下拉刷新、空/错状态 |
| 咨询师 | `pages/counselor` | 资料卡、擅长标签、可约时段、服务列表、评价摘要、关注/取消关注、私聊（售前会话）、去预约 |
| 预约 | `pages/booking` | 选服务、选咨询方式、选时段、咨询人称呼、问题描述、次数、总价、提交订单（Idempotency-Key） |
| 倾诉 | `pages/listen` | 倾听师列表、综合/价格/评分排序、性别筛选、分页、下拉刷新 |
| 倾听师 | `pages/listener` | 资料、服务包（含公益免费包）、文字/语音/视频倾诉方式、评价、发起倾诉订单 |
| 测评 | `pages/assessments` | 测评列表（价格、题量、预计时长、免责声明） |
| 测评答题/报告 | `pages/assessment-detail` | 介绍 → 答题 → 报告三态；断点恢复；上一题/下一题；逐题保存；报告解读/建议/热线/免责声明；重新测评；找咨询师 |
| 心理百科 | `pages/content` / `pages/content-detail` | 类型 tab、分页列表、渐变封面兜底、导读与本地默认正文、媒体占位、预约咨询师入口 |
| 消息 | `pages/messages` | 会话列表（未读角标、最近消息、时间）、通知列表、全部已读、跳转会话/订单 |
| 聊天 | `pages/chat` | 会话详情、消息加载、4 秒轮询增量 `seq`、发送文字消息、已读上报、只读提示、空态、系统消息、危机提示弹窗、订单入口 |
| 订单 | `pages/orders` | 咨询/倾听双类型、状态 tabs、下拉刷新、空/错状态 |
| 订单详情 | `pages/order-detail` | 状态头 + 进度步骤、服务/预约/咨询人/费用信息、支付（本地模拟）、取消、进入会话、评价弹层（星级/标签/内容/匿名）、刷新 |
| 我的 | `pages/mine` | 用户头部、快捷入口（我的订单/测评/反馈）、编辑资料、关于/协议/隐私、退出登录 |
| 登录 | `pages/login` | 手机号校验、协议勾选、一键登录（Mock）、协议/隐私跳转 |
| 个人资料 | `pages/profile` | 读取/修改昵称、性别、年龄段、城市；申请注销账号（二次确认） |
| 关于我们 | `pages/about` | 关于页（后端 `/about` 数据、客服电话、服务时间、版本、协议/隐私/反馈入口）、用户服务协议、隐私政策、意见反馈提交 |

公共实现：

- `utils/request.js`：统一请求封装（自动带 `Authorization: Bearer`、解析 `{code,msg,data,traceId}`、401 清理会话、错误 toast、幂等键生成）。
- `utils/auth.js`：登录态存取；`utils/format.js`：价格/时间/状态/首字头像/占位 CDN 过滤工具。
- `utils/dev-pay.js`：本地模拟支付签名与回调（纯 JS SHA-256/HMAC，已与 Python `hmac` 对照一致）。
- `components/zs-*`：来自设计系统的 6 个官方组件（button/card/price/search-bar/state-view/tag）。
- `assets/logo/`：官方新 Logo 资产（`zhishan-logo-mark.png` / `zhishan-logo-horizontal.png` / `zhishan-logo-white.png`），登录页、关于页、聊天空态统一使用官方图形标，不再使用文字“善”占位。
- `styles/zhishan-tokens.wxss`：官方 Token；`styles/safe-area.wxss`：安全区适配；`app.wxss`：公共样式工具类。
- `assets/tabbar/*.png`：10 个 81×81 TabBar 图标（普通 `#8A8A8A` / 选中 `#FF883D`）。

## 四、本地已验证记录（2026-12-29）

- 静态检查：18 个页面 JS 全部通过 `node --check`；全部 JSON 合法；WXML 标签闭合、事件处理函数存在、`usingComponents` 路径与 `app.json` 页面注册均通过检查。
- 页面级联调（Node 模拟 `wx` 对象 + 真实本地后端 8080）：18 个页面 `onLoad/onShow` 全部加载成功、无报错。
- 动作级联调：登录 → 咨询师主页 → 预约下单 → 订单详情 → 本地模拟支付成功（`PENDING_PAY → PENDING_CONFIRM`）；测评从开始到答题 3 题提交并生成报告；反馈提交成功；个人资料保存成功。
- 接口级联调：登录、首页内容、咨询师详情/时段、下单/支付回调、倾听免费订单（`PENDING_SERVE`）、测评断点与完成报告、售前会话发消息/已读、通知、订单列表查询均返回正常。
- 尚未在微信开发者工具真机/模拟器编译运行（本机开发者工具 CLI 服务端口未开启，且无真实 AppID）——需猛爷导入后实际点一遍，若工具报 WXML/WXSS 编译细节问题我这边直接按报错修。

## 五、当前已知限制 / 待接真实能力

1. **登录**：目前走本地 Mock 一键登录接口（`POST /api/v1/app/auth/login/miniapp-phone`），未接入真实微信 `wx.login` / 手机号授权；上线前替换。
2. **支付**：本地模拟回调，未接入微信支付；上线前替换。
3. **媒体播放 / 正文**：后端暂无内容详情接口和可用媒体地址，内容详情页用列表缓存/重新拉列表 + 本地导读段落兜底；音频/视频按钮目前只提示“本地调试环境暂未接入媒体播放”。
4. **图片**：种子数据里头像/封面多为 `cdn.example.com` 占位域，工具已自动过滤并降级为首字渐变头像/渐变封面；接入真实 CDN 后自动显示真图。
5. **RTC 音视频通话**：小程序端暂未接 `live-pusher/live-player` 与后端 RTC 能力，订单详情目前以文字会话入口为主。
6. **AppID**：`project.config.json` 仍为 `touristappid`，导入时请替换为真实 AppID 或测试号。
