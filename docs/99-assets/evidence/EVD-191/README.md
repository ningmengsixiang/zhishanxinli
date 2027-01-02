# EVD-191 · 小程序咨询师端功能补全与设计稿还原（第二批 19 页）（2027-01-02）

## 任务
猛爷要求「将咨询师端功能打造完整」「咨询师端没有按照设计图来」。本轮在 EVD-190（31 页）基础上，按 `智善心理/咨询师端/` 逐页 PNG 设计稿补齐咨询师端全部核心业务页面，接通真实后端，消除工作台/我的/二级入口的「即将开放」占位。

## 后端改造（已重建 jar 并重启 8080，PID 16832）
1. `V20__zhishan_counselor_chat_reply.sql`：`counselor` 表新增 `first_reply`、`offline_reply`、`notify_show_detail`、`notify_visitor_remind`、`notify_sound`、`notify_vibrate`。
2. 聊天设置：`GET/PATCH /api/v1/app/counselor/chat-settings` 支持 8 字段读写与校验。
3. 自动回复：`ImMessageService` 售前会话首条/离线时按咨询师配置的 `firstReply/offlineReply` 自动写入咨询师消息。
4. 订单/日程增强：`OrderQueryService.detail` 增加 `userProfile`；`ScheduleService.scheduleCard` 增加 `orderId/topic/visitorNickname/serviceMode/contactName` 与预约提示联表数据。
5. 咨询商品排序：`PATCH /api/v1/app/counselor/products` 新增 `action=SORT` + `ids`（校验恰好覆盖本咨询师全部在售商品，逐个写 `sort_order`），`ProductMapper.updateSort`；小程序咨询商品页「排序」弹层接通，不再是占位提示。
6. 测试 fake 同步：`ImFakes`、`S3Fakes`、`S4Fakes`；`CounselorWorkbenchServiceTest` 旧错误文案断言更新。

## 小程序新增 19 个原生页面（均接入真实 API，`navigationStyle:custom`，Token 化）
| 页面 | 功能 / 接口 |
| --- | --- |
| `counselor-time-settings` | 月历+农历、时段列表、删除空闲时段、批量添加/日期区间（`GET /counselor/schedule`、`POST/DELETE /counselor/slots`） |
| `counselor-schedule` | 底部 Tab 日程：月统计、横滑 7 天日历、上下午晚分组日程卡、跳订单详情（`GET /counselor/schedule`） |
| `counselor-evaluations` | 综合分/评价列表/4 筛选/回复评价（`GET /counselors/{id}/evaluations`、`POST /evaluations/{id}/reply`） |
| `counselor-chat-settings` | 首次私聊回复/离线自动回复编辑保存（`GET/PATCH /counselor/chat-settings`） |
| `counselor-message-settings` | 4 项消息通知开关逐项保存、失败回滚（`PATCH /counselor/chat-settings`） |
| `counselor-special-rules` | 平台约定展示 + 自拟约定开关 + 入口（`GET/PUT /counselor/agreements`） |
| `counselor-rule-edit` | 新增/编辑/删除自拟约定（`PUT /counselor/agreements`） |
| `counselor-messages` | 底部 Tab 消息：私聊/通知切换、全部/我的来访/意向来访/咨询顾问筛选、进会话（`GET /sessions`） |
| `counselor-notifications` | 咨询师服务通知列表（`GET /notifications?userType=COUNSELOR`） |
| `counselor-orders` | 咨询/倾诉双业务 × 状态 Tab 订单列表、开始/结束服务、私聊、咨询小记（`GET /orders?role=COUNSELOR`） |
| `counselor-order-detail` | 用户头卡、进度、立即拨打、预约与用户信息、7 项助理菜单、接单/拒单（`POST /consult-orders/{id}/confirm|reject`） |
| `counselor-record-form` | 咨询记录表单 9 项必填、预填客户信息、提交（`POST /consult-orders/{id}/records`） |
| `counselor-visitors` | 来访管理：搜索/4 筛选/快捷标签/字母索引/来访卡片/分页（`GET /counselor/visitors`） |
| `counselor-visitor-home` | 来访主页：资料卡、三统计、标签、咨询记录、订单、评价、私聊入口 |
| `counselor-profile-info` | 专业信息：完善度、擅长领域 6 维、9 类资质经历卡片、条目状态、展开/收起（`GET /counselor/profile`） |
| `counselor-profile-edit` | 通用动态编辑表单，覆盖 13 类 category 的字段/枚举/图片上传/必填校验（`PATCH /counselor/profile`） |
| `counselor-archive` | 执业档案：头像上传、个人介绍、专业信息完成度、基本信息、头衔、寄语、场地 |
| `counselor-album` | 我的相册：2 列网格、上传/标题/封面/删除/全选/排序/预览（`GET/POST/DELETE /counselor/albums`） |
| `counselor-feedback` | 意见反馈/投诉建议、9 图上传、姓名联系方式、提交（`POST /feedback`） |

## 接线与修复
- `app.json` 注册上述 19 页：总页数 50，其中 `pages/counselor-*` 29 页。
- 工作台：快捷卡/数据卡/常用功能全部改为真实跳转（来访管理、各状态订单、时间设置、服务评价、聊天/消息设置、特殊约定、商品、钱包）；底部 Tab 接工作台/消息/日程/我的。
- 我的：个人头衔→专业信息、擅长方向→专业信息、专业信息/执业档案/相册/联系客服/意见反馈均接真实页面，联系客服读取 `/api/v1/app/about`（回退 0537-2215666、工作日 9-17 点）。
- 聊天页：咨询师视角点订单改跳 `counselor-order-detail`；通话按钮以会话 `status=SERVING` 判定可用。
- 订单列表/详情：真实读取 `conversation.conversationId` 与 `permissions.canConfirm/canReject`；仅 `SERVING` 允许拨打/结束。
- 收尾修复：咨询记录年龄预填 `AGE_26_35` 等枚举转中文；相册排序态点顶栏取消恢复备份顺序；咨询商品排序落库；清理「即将开放」残留（全站 0 处）。

## 验证（2027-01-02，执行人：AI 工程代理，环境 macOS + 本地服务）
- 全部 `pages/`+`utils/` JS `node --check` 通过：`JS_SYNTAX_FAIL=0`。
- `verify-tokens.py`：`TOKEN_CONSISTENCY_PASS: diff=0 platforms=iOS-UIKit,Android-View,HarmonyOS-ArkUI,MiniProgram-Native,WebCSS`。
- `verify-design-system.py`：`DESIGN_SYSTEM_VERIFY_PASS: checks=517 docs=6 logos=3 icons=16 mini_components=26`。
- `docs/verify_docs.py`：PASS（153 checks，exit 0）；`docs/verify_selfdev.py`：PASS（exit 0）；`check_matrix.py`：通过 332 行 0 警告。
- 静态审计：50 页四件套齐全，WXML 事件绑定 0 缺失、静态图片 0 缺失、WXSS 未定义 token 0 处，全仓小程序路由 0 个不在 `app.json`，占位「即将开放」0 处。
- 后端回归：定向 12 个测试类 89 项（1 项旧错误文案断言已同步后通过）；`CounselorProductServiceTest`、`S4HttpControllersTest`、`CounselorCatalogServiceTest` PASS；新增 SORT 参数校验实测返回 `COMMON_PARAM_INVALID`。
- 接口冒烟（用户 154 / counselor 21，Bearer）：profile、visitors、albums、chat-settings、schedule、orders(LISTENING) 均 HTTP 200；此前已实测相册新增→删除、评价 3 条、专业信息 PATCH。
- 留档：`verify-output.txt`。

## 未验证 / 遗留
- 微信开发者工具 CLI 未登录，本轮未在模拟器/真机逐页截图走查（需猛爷在开发者工具重新编译验收）。
- 未跑后端全量测试类（本轮仅定向测试）；真实 CONSULT 订单的「接单→记录→结束→评价」未用 counselor 21 数据实跑（无 CONSULT 订单，仅接口形状核对 + LISTENING 订单实测）。
- 设计稿中拆分出的独立二级子页（专业信息各维度独立上传页、执业档案 4 个独立子页、相册独立预览/修改封面/上传/分享页、提现-2、财务小二、收支明细、来访主页咨询/倾诉分版、个人主页、视频）当前以通用动态页 + 页内交互 + 复用已有页覆盖，未逐张单独建页。
- `counselor-profile-edit` 中 `PRACTICE_INTRO` 无法清空头像（后端空值会回退为原头像）；`counselor-visitors` 中文昵称暂归 `#` 组（未接拼音库）；「我的」粉丝数/浏览数取接口现有字段。
