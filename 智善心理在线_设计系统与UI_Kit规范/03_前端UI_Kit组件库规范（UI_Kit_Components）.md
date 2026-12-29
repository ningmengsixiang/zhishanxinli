# 智善心理在线 — 前端 UI Kit 组件库规范

> **文档版本**：v2.3.0 ｜ **更新日期**：2026-12-29
>
> 本规范定义品牌设计体系在 **iOS Swift + UIKit / Android Kotlin + 原生 View（XML）/ HarmonyOS ArkTS + ArkUI / 微信小程序原生 WXML/WXSS/JS / 运营管理端 Web** 五类端的组件清单、变体、状态、尺寸与验收标准。
>
> **原生实现（v2.3.0）**：全端统一为原生语言 + 原生 UI Kit —— iOS 使用纯 UIKit 自定义 UIView/UIControl；Android 使用 Android View 体系（不使用 Compose）；HarmonyOS 使用 ArkUI 结构体；小程序使用原生自定义组件（不使用 uni-app/Taro）。详细实现与验收见 `06_原生UI_Kit组件开发规范（Native_UIKit_Implementation）.md`。
>
> **视觉基准**：`智善心理/` 255 张页面设计图；v2.2.0 按设计图新增首页金刚区 / 分类入口 / TabBar 规范，修正咨询师工作台、咨询师横卡与测评选项尺寸；可视化还原见 `智善心理在线_设计系统与UI_Kit规范_v2.2.html` 第 06 章。原则：**原生组件承担系统交互与无障碍，品牌 UI Kit 负责视觉与业务语义，不允许绕开原生控件自造系统级交互。**

---

## 1. 组件命名与代码落位

| 端 | 命名规范 | 参考实现位置 |
| --- | --- | --- |
| iOS Swift + UIKit | `ZS*`（如 `ZSButton` / `ZSTagView` / `ZSCounselorCardView`） | `tokens_and_code/iOSUIKit/`（Swift Package：`ZSTokens.swift` + 组件 Swift 文件） |
| Android 原生 View | `Zs*` 自定义 View（如 `ZsButton` / `ZsTagView` / `ZsCounselorCardView`） | `tokens_and_code/AndroidUIKit/`（`zhishan-uikit` 模块：`theme/ZsTokens.kt` + `widget/*.kt` + `res/values/attrs.xml`） |
| HarmonyOS ArkUI | `Zs*` struct / `@Component` | `tokens_and_code/HarmonyOS/ZhishanTokens.ets` + `ZhishanComponents.ets` |
| 小程序原生 | `<zs-*>` 自定义组件 + `zs-*` 样式类（共 26 个） | `miniprogram/components/zs-*` 与 `tokens_and_code/MiniProgram/components/zs-*` 同步；Token `zhishan-tokens.wxss` |
| Web 后台 | `Base*`（图灵）+ `admin-*` 业务类 | `frontend/packages/@base/ui-kit` + `views/zhishan/admin/admin-ui.css` |

**组件分层**：`foundation（Token）→ primitives（Button/Tag/Icon/Text）→ composites（Card/Form/Modal/Table）→ business（CounselorCard/OrderCard/Workbench）`。业务页面只使用 primitives/composites/business，不直接写色值。

---

## 2. 全端组件清单与优先级

| # | 组件 | 用户端 | 咨询师端 | 小程序 | 运营后台 | 优先级 | 参考实现 |
| --- | --- | --- | --- | --- | --- | --- | --- |
| 1 | Button 按钮（主/描边/深色/幽灵/胶囊/圆形/文字） | ✓ | ✓ | ✓ | ✓ | P0 | 五端 |
| 2 | Icon 图标 + IconButton | ✓ | ✓ | ✓ | ✓ | P0 | `assets/icons` |
| 3 | Text / 字体样式 | ✓ | ✓ | ✓ | ✓ | P0 | 五端 Token |
| 4 | NavBar 顶部导航栏 | ✓ | ✓ | ✓ | — | P0 | iOS/Android/Harmony/小程序 |
| 5 | TabBar 底部标签栏 | ✓ | ✓ | ✓（原生） | — | P0 | iOS/Android/Harmony/小程序 |
| 6 | Tag / Badge 标签与徽标 | ✓ | ✓ | ✓ | ✓ | P0 | 五端 |
| 7 | Card 卡片容器 | ✓ | ✓ | ✓ | ✓ | P0 | 五端 |
| 8 | PriceText 价格 | ✓ | ✓ | ✓ | ✓ | P0 | 五端 |
| 9 | SearchBar 搜索栏 | ✓ | ✓ | ✓ | ✓ | P0 | iOS/Android/Harmony/小程序/后台筛选 |
| 10 | Input / Textarea / FormItem | ✓ | ✓ | ✓ | ✓ | P0 | 原生 + AntD Form |
| 11 | Switch / Checkbox / Radio | ✓ | ✓（工作状态） | ✓ | ✓ | P0 | 原生控件 |
| 12 | Picker / DateTimePicker | ✓ | ✓ | ✓ | ✓ | P0 | 原生控件 |
| 13 | StatusView 七状态容器 | ✓ | ✓ | ✓ | ✓ | P0 | 五端 |
| 14 | Skeleton 骨架屏 | ✓ | ✓ | ✓ | ✓ | P0 | 五端 |
| 15 | Toast / Dialog / ActionSheet | ✓ | ✓ | ✓ | ✓ | P0 | 平台原生 + 封装 |
| 16 | Tabs / Segmented | ✓ | ✓ | ✓ | ✓ | P0 | 原生 + AntD |
| 17 | ListRow / Cell 列表项 | ✓ | ✓ | ✓ | — | P1 | 原生 |
| 18 | Avatar 头像 + 状态角标 | ✓ | ✓ | ✓ | ✓ | P1 | 五端 |
| 19 | ProgressBar 进度条 | ✓ | ✓ | ✓ | ✓ | P1 | 测评/任务/上传 |
| 20 | CounselorCard 咨询师横卡 | ✓ | — | ✓ | — | P0 | iOS/小程序规范 |
| 21 | ListenerCard 倾诉师横卡 | ✓ | — | ✓ | — | P0 | iOS/小程序规范 |
| 22 | GuaranteeBar 交易保障条 | ✓ | — | ✓ | — | P1 | 详情页 |
| 23 | TestOptionRow 测评选项 | ✓ | — | ✓ | — | P0 | iOS/Android/小程序 |
| 24 | OrderCard 订单卡片 | ✓ | ✓ | ✓ | ✓ | P0 | 前台移动 + 后台表格 |
| 25 | ScheduleItem / 周历条 | — | ✓ | — | — | P1 | 咨询师端 |
| 26 | WorkbenchStatusCard 工作状态卡 | — | ✓ | — | — | P1 | 咨询师端 |
| 27 | ChatBubble / MessageComposer | ✓ | ✓ | ✓ | — | P0 | IM 会话 |
| 28 | Uploader 上传（图片/凭证） | ✓ | ✓ | ✓ | ✓ | P1 | 原生 + AntD Upload |
| 29 | Table / Pagination / FilterBar | — | — | — | ✓ | P0 | vxe-table + AntD |
| 30 | FormModal / DetailModal | — | — | — | ✓ | P0 | `AdminFormModal/AdminDetailModal` |
| 31 | KpiCard / ChartCard | — | — | — | ✓ | P1 | 工作台/数据看板 |
| 32 | AuditTimeline / DiffView | — | — | — | ✓ | P1 | 审计/调阅 |
| 33 | PermissionGate 无权限态 | ✓ | ✓ | ✓ | ✓ | P0 | 五端 |

> 标记 P0 的组件必须在原生工程建项时首批实现；P1 可在对应业务模块开发前补齐。运营后台专项规范见 `04_运营管理端UI_Kit规范（Web_Admin_UI_Kit）.md`。

---

## 3. 基础组件规格

### 3.1 Button 按钮体系

| 变体 | 高度 | 圆角 | 背景 | 文字 | 使用场景 |
| --- | --- | --- | --- | --- | --- |
| Primary | 46pt / 92rpx | pill | `brand.primary`（默认）或 `primaryAccessible`（AA 模式） | 白色 16pt Semibold | 登录、提交、预约、支付 |
| Outline | 46pt / 92rpx | pill | 白底 + 1pt `brand.primary` 描边 | `brand.primary` 16pt Medium | 上一题、次行动 |
| Dark | 32–44pt | pill | `bg.darkAction` | 白色 13–15pt Medium | 先聊聊、去预约 |
| SplitActionBar | 44pt | pill | 左 42% `darkAction` + 右 58% `brand.primary` | 白色 | 咨询师 / 倾诉详情底部双拼（按设计图修正） |
| Ghost/Small | 30pt | pill | 白底 + 1pt `border.card` | `text.primary` 13pt | 钱包提现、小操作 |
| Circle Icon | 28–32pt（列表卡内 28pt） | 圆形 | 在线 `brand.primary` / 忙碌 `semantic.priceRed` | 白色图标 | 倾诉列表电话 / 声波 |
| Text/Link | ≥44pt 触控区 | — | 透明 | `semantic.info` 14pt | 协议、查看全部、跳过 |

**状态**：default / pressed（`brand.primaryPressed` 或 92% 透明度）/ disabled（`opacity.disabled 0.45` 或 `disabledBg + disabledText`）/ loading（内置 spinner，文案保留，禁止重复点击）/ focus（`shadow.focus`）。
**规则**：同一屏最多 1 个 Primary；按钮文字不换行（≤8 个汉字），超出改用短文案；加载中保持按钮宽度不变。

### 3.2 Tag / Badge 标签与徽标

- **资质年审**：`brand.tintBg` 底 + `brand.tintBorder` 0.5pt 描边 + `brand.primary` 11pt，圆角 4pt。
- **擅长领域**：白底 + `brand.tintBorder` 描边 + `brand.primary` 11pt，胶囊圆角，内边距 `8pt × 3pt`。
- **个人签名**：`stateColor.infoBg` 底 + `semantic.info` 描边/文字，胶囊圆角。
- **状态标签**：成功/警告/错误/信息分别用语义色 + 对应浅底；必须带文字，不只用颜色。
- **徽标**：红点 8×8pt；数字徽标高 16pt、最小宽 16pt、胶囊、`semantic.priceRed` 底白字 10pt（`99+` 截断）。

### 3.3 StatusView 七状态容器（所有端统一）

| 状态 | 视觉 | 文案 | 主操作 |
| --- | --- | --- | --- |
| loading | 骨架屏 3 行或轻量 spinner | 「正在加载内容…」 | 无 |
| empty | 品牌线性图标 + 说明 | 「暂无内容」 | 「刷新」或业务引导 |
| error | 警告图标 + 原因 | 「加载失败，请检查网络后重试」 | 「重新加载」 |
| forbidden | 锁图标 | 「暂无权限查看该内容」 | 「返回首页」 |
| submitting | 按钮 loading + 表单禁用 | 「提交中…」 | 防重复点击 |
| success | 成功图标 + 结果摘要 | 「操作成功」 | 「查看结果」/「完成」 |
| readonly | 去操作入口 + 只读说明 | 「当前为只读状态」 | 返回 |

- 所有列表页/详情页必须覆盖 loading、empty、error、forbidden（按角色）、readonly（如适用）；提交动作覆盖 submitting/success/error。
- 骨架屏使用 `stateColor.skeleton` / `skeletonHighlight`，禁止用整屏转圈阻塞 >300ms。

### 3.4 SearchBar 搜索栏

- 高 36pt / 72rpx；胶囊圆角 18pt；首页渐变区用白底，白底页面用 `bg.input #F7F7F7`。
- 左侧 16pt 放大镜图标 `text.tertiary`，占位文字 14pt `text.tertiary`；有输入时右侧清空按钮 16pt，点击区 ≥44pt。
- 后台筛选搜索使用 AntD Input.Search/vxe 表单，高 32px。

### 3.5 TestOptionRow 测评选项

- 高 46pt；胶囊圆角 pill；左右内边距 16pt；未选中白底 + `border.card` 1pt + 空心灰圈；选中 `brand.tintBg` + `brand.tintBorder` 1pt + 品牌橙实心圆点（按设计图修正）。
- 点击整行响应；选中/未选中必须同时有颜色 + 图标变化；支持读屏播报选中状态。

### 3.6 PriceText 价格

- `¥` 与数字：18pt Bold `semantic.priceRed`，等宽数字；后缀「起」11pt `semantic.priceRed`。
- 列表页/详情页/订单页统一使用；金额为 0 显示「免费」而非 `¥0`；负号与货币符号不分离换行。

### 3.7 Toast / Dialog / ActionSheet

- **Toast**：轻提示 2 秒自动消失，不承载需要用户决策的信息；成功/失败/普通三种语义色。
- **Dialog**：标题 + 说明 + 左取消/右主操作；危险操作（冻结、下架、删除）主按钮用 `semantic.priceRed` 或危险语义，文案明确后果。
- **ActionSheet**：底部弹层，顶部圆角 16pt，遮罩 `overlay 45%`，项高 52pt，取消按钮独立分组。

---

## 4. 业务组件规格

### 4.1 ZSCounselorCard 咨询师推荐横卡

- 容器：白底、圆角 12pt（实测近似 12–14pt）、阴影 `0 6 18 rgba(0,0,0,.07)`、卡片间距 10pt；左侧 106×126pt 肖像（无圆角，贴卡片左缘），底部「今天17点 | 可约」双色条（左品牌橙、右深色半透明）。
- 右侧 5 行：姓名 16pt/800 + 年审标签 → 资质摘要 12pt `text.secondary` → 数据指标 10.5pt `text.body`（`3219h` 经验 | `1183` 条口碑）→ 最多 3 个擅长标签（橙描边 pill）→ 定位城市 10pt `text.tertiary` + 价格 `¥200起` 16pt/800 `semantic.priceRed`。
- 点击整卡进入详情；卡片内按钮（如有）阻止冒泡。

### 4.2 ZSListenerCard 倾诉师推荐横卡

- 左头像 104×126pt，左上角「在线/忙碌中」角标（白底胶囊 + 在线橙字 / 忙碌红字或红色底），照片贴卡片左缘。
- 右侧：姓名 16pt/800 + 蓝色签名标签（`stateColor.infoBg` 底 + `semantic.info` 描边）→ 橙色数据行 `100%响应率 | 1183服务人次 | 4.9评分` → 简介两行省略 → 底部价格 `50元/25分钟`（15pt `semantic.priceRed`）+ 右侧 28pt 圆形行动钮（在线橙、忙碌红）。

### 4.3 GuaranteeBar 交易保障条

- `brand.tintBg` 底、顶部圆角 16pt（向上覆盖头图 16pt）、内边距 16pt；品牌小图标 +「交易保障」+ 4 项权益词（橙色 12pt）；只读不可点击。

### 4.4 咨询师详情核心信息卡

- 服务经验 4 列数据卡：白底圆角 12pt + 1pt `border.card`；左上深色斜切标签「服务经验」；4 列等宽数字 20pt Bold + 副标题 11pt `text.tertiary`；底部展示最快可约时间与地点。

### 4.5 咨询师工作台卡片组

- 工作状态总控卡：白底圆角 12pt，三行开关（咨询 / 倾诉 / 派单），右侧绿色开关 `semantic.workOnline #55CD79`（由 #34C759 校准为设计图实测色）；切换失败回滚并 Toast 提示。
- 3 列数据看板（2 张卡）：白底圆角 16pt；标题条分别为 `bg.counselorData #F1F6FF`（咨询数据，蓝图标）与 `bg.counselorEarnings #FFF8F4`（今日预计收益，橙图标）；3 列等宽指标，咨询数据数值 22pt/800 + 排名 11pt 橙字，收益大数字 26pt/800 + 11pt 副标题。
- 快捷入口网格（3×2）：6 张白卡圆角 14pt、间距 10pt；上方 36–40pt 浅色圆底（橙 / 蓝 / 红 / 绿 / 紫 / 黄）+ 彩色线性图标 + 12pt/700 文案：待付款 / 待咨询 / 待评价 / 全部订单 / 来访管理 / 派单记录。

### 4.6 OrderCard 订单卡片

- 头部：订单号（等宽） + 状态标签（`BaseStatusTag` 语义）；中部：服务封面/咨询师头像 + 标题 + 时间 + 金额；底部：操作按钮（主/次各一）。
- 状态映射：待支付/待咨询/进行中/已完成/已取消/退款中/已退款；不使用颜色单独表达。

### 4.7 ChatBubble 与 MessageComposer

- 气泡最大宽度 72%；己方 `brand.primary`（AA 模式用 `primaryAccessible`）白字，对方白底 `text.primary`；圆角 16pt，连续消息仅首条显示时间。
- 会话结束只读态：隐藏输入栏，显示「服务已结束，仅可查看记录」；内容安全拦截/危机卡片使用独立系统消息样式，不混入普通气泡。

---

### 4.8 BrandHeader 品牌头部（P0，v2.1.0 更新官方 Logo）

- **结构**：官方 Logo 图形标 + 品牌名“智善心理在线” + 可选 Slogan“用专业与温暖，守护每一份情绪”；横版组合用于登录 / 关于 / 物料场景。
- **资产**：浅底用 `assets/logo/zhishan-logo-mark.svg` / `.png` 或 `zhishan-logo-horizontal.svg`；深色 / 品牌橙底用 `zhishan-logo-white.svg`。
- **尺寸**：小程序登录页图形标 `120rpx × 120rpx`、关于页 `128rpx × 128rpx`；App 页面品牌栏 `24–36pt`；Web 后台侧边栏 `36px × 36px`、登录页品牌区 `44px × 44px`；Logo 容器保持 `1:1`，`aspectFit / ContentScale.Fit`。
- **禁止**：用文字“善”、纯色方块、旧版双翼图形或模板默认 Logo 替代；禁止拉伸、加投影、描边、叠加渐变。
- **参考实现**：小程序 `pages/login`、`pages/about`；Web 管理端 `Login.vue`、`AdminShell.vue`、`DesignPreview.vue`、`PddWalkthrough.vue`。

### 4.9 HomeBentoGrid 首页金刚区与分类入口

- **容器顺序**：渐变页头 → 白底 pill 搜索框 → 5 列白色分类卡 → 2×2 彩色金刚区 → 咨询指南描边条 → 列表内容。
- **搜索框**：高 36pt、pill、白底 + `shadow.card`；左 16pt 放大镜 `text.tertiary`，占位 14pt `text.tertiary`。
- **5 列分类入口**：白卡圆角 12pt、内边距 14pt × 6pt；5 项均分，线性图标 24–26pt、描边 1.6pt、`text.body`，下方 12pt/600 文案；示例：恋爱情感 / 婚姻家庭 / 情绪压力 / 人际关系 / 个人成长。
- **2×2 金刚区**：两列两行、间距 10pt、圆角 12pt；背景分别用 `bento.consult/test/hotline/wiki` 渐变；主标题 17pt/800 白字 + 副标题 11pt/600 92% 白字；右侧放 3D 暖调插画（透明底），插画不得压住文字。
- **咨询指南条**：白底 + 1px `brand.tintBorder`（实测 `#FFCFAE` 近似值，统一用 `#FAB484` 系列描边）+ 圆角 12pt + 高 42pt；3D 小图标 24pt + 橙色 13pt/800 标签「咨询指南」+ 深色 13.5pt 问题文案 + 右箭头。
- **TabBar**：用户端 5 项（首页 / 倾诉 / 咨询 / 消息 / 我的），咨询师端 4 项（工作台 / 消息 / 日程 / 我的）；高 50pt + 安全区，白底，选中项 24pt 橙色实心圆角图标 + 10pt 橙字，未选中 24pt 灰色线性图标 + `#8A8A8A` 文案。

## 5. 表单、筛选与弹窗规范

- **Input / Textarea**：高 44pt（后台 32px），圆角 8pt；默认 `bg.input`，聚焦 `brand.tintBorder` 描边 + `shadow.focus`；错误 `semantic.priceRed` 描边 + 下方 12pt 错误文案。
- **FormItem**：标签 14pt `text.body`；必填星号 `semantic.priceRed`；错误文案紧贴输入框下方；提交时滚动到首个错误字段。
- **Picker / DateTimePicker**：使用平台原生 picker（iOS Wheel/Calendar、Android Material DatePicker、HarmonyOS DatePicker、小程序 `<picker>`）；确认按钮固定底部安全区。
- **ActionSheet 筛选**：排序栏高 44pt；展开底部圆角容器 16pt + 45% 遮罩；流式胶囊标签选中 `brand.primary` 白字、未选中 `#F5F5F5` 黑字。
- **日程周历**：选中日 36×36pt 品牌橙圆形；按上午/下午/晚上分组；日程卡 `bg.input` 圆角 12pt，右侧白底小标签「视频/当面」。

---

## 6. 运营后台组件（摘要）

> 后台详细规范（布局、AntD/vxe token 映射、15 模块页面结构）见 `04_运营管理端UI_Kit规范（Web_Admin_UI_Kit）.md`。

- **BaseStatusTag**：统一状态语义色（positive/success、warning/attention、risk/error、info、neutral、special），必须带文字；业务页面不直接写死颜色。
- **BasePage / BaseListPage / BaseSearchTablePage / BaseCardPage**：图灵页面容器与模板，已封装在 `@base/ui-kit`。
- **AdminFormModal / AdminDetailModal**：统一 `sm/md/lg` 弹窗；表单 `base-form-grid-1/2/3/4`；详情只读展示，底部操作按权限显示。
- **Table / FilterBar / Pagination**：vxe-table 主表 + 查询区；表格空态/加载态/错误态复用七状态口径；操作列固定右侧。
- **KpiCard / ChartCard**：指标数字等宽；图表使用 `stateColor.chart1–chart6`，不只靠颜色区分系列（需有标签/图例）。
- **PermissionGate**：无权限统一展示无权限态（不显示操作按钮），对应后台 403/404 口径。

---

## 7. 多端组件映射表（核心 P0）

| 规范组件 | iOS Swift + UIKit | Android 原生 View | HarmonyOS ArkUI | 小程序原生 | Web 后台 |
| --- | --- | --- | --- | --- | --- |
| 按钮 | `ZSButton / ZSSplitActionBar` | `ZsButton / ZsSplitActionBar` | `ZsButton / ZsSplitActionBar` | `<zs-button type="primary|outline|dark|ghost|link">`、`<zs-split-action-bar>` | `BaseStatusTag` 同级 AntD `<Button>` + `admin-*` |
| 标签 | `ZSTagView / ZSBadgeView` | `ZsTagView / ZsBadgeView` | `ZsTag / ZsBadge` | `<zs-tag type="specialty|verified|signature|success|warning|danger|info">` | `BaseStatusTag` |
| 卡片 | `ZSCardView` | `ZsCardView` | `ZsCard` | `<zs-card>` | `BaseCardPage` / `.admin-card` |
| 价格 | `ZSPriceLabel` | `ZsPriceView` | `ZsPriceText` | `<zs-price>` | `.admin-money` + `tabular-nums` |
| 搜索 | `ZSSearchBar` | `ZsSearchBar` | `ZsSearchBar` | `<zs-search-bar surface="standard|onGradient">` | AntD Input.Search / vxe 查询区 |
| 状态容器 | `ZSStatusView / ZSSkeletonView / ZSProgressBar` | `ZsStatusView / ZsSkeletonView / ZsProgressView` | `ZsStatusView / ZsSkeletonBar / ZsProgressBar` | `<zs-state-view>`、`<zs-skeleton>`、`<zs-progress>` | 空态/异常页组件 |
| 导航栏 | `ZSNavBar` | `ZsNavBar` | `ZsNavBar` | `<zs-nav-bar>`（胶囊避让） | 后台顶栏/面包屑 |
| 标签栏 | `ZSTabBar` | `ZsTabBar` | `ZsTabBar` | `app.json` 原生 `tabBar` + `<zs-tab-bar>` 预览组件 | 侧边菜单 |
| 头像 | `ZSAvatarView` | `ZsAvatarView` | `ZsAvatar` | `<zs-avatar>` | 后台用户头像 |
| 表单 | `ZSInputField / ZSSwitchRow / ZSSegmentedTabs` | `ZsInputView / ZsSwitchRow / ZsSegmentedTabs` | `ZsInputField / ZsSwitchRow / ZsSegmentedTabs` | `<zs-input> / <zs-switch-row> / <zs-segmented-tabs>` | AntD Form / Segmented |
| 测评选项 | `ZSTestOptionView` | `ZsTestOptionView` | `ZsTestOptionRow` | `<zs-test-option>` | — |
| 咨询师卡 | `ZSCounselorCardView` | `ZsCounselorCardView` | `ZsCounselorCard` | `<zs-counselor-card>` | 后台表格行 |
| 倾诉师卡 | `ZSListenerCardView` | `ZsListenerCardView` | `ZsListenerCard` | `<zs-listener-card>` | — |
| 交易保障 | `ZSGuaranteeBar` | `ZsGuaranteeBar` | `ZsGuaranteeBar` | `<zs-guarantee-bar>` | — |
| 首页入口 | `ZSBentoGridView / ZSCategoryGridView / ZSGuideBarView` | `ZsBentoGridView / ZsCategoryGridView / ZsGuideBarView` | `ZsBentoGrid / ZsCategoryGrid / ZsGuideBar` | `<zs-bento-grid> / <zs-category-grid> / <zs-guide-bar>` | 工作台卡片 |
| 咨询师工作台 | `ZSCounselorDataCardView / ZSQuickGridView` | `ZsCounselorDataCardView / ZsQuickGridView` | `ZsCounselorDataCard / ZsQuickGrid` | `<zs-data-card> / <zs-quick-grid>` | KpiCard / ChartCard |
| 订单 | `ZSOrderCardView` | `ZsOrderCardView` | `ZsOrderCard` | `<zs-order-card>` | 后台表格 / 详情 |
| 会话 | `ZSChatBubbleView` | `ZsChatBubbleView` | `ZsChatBubble` | `<zs-chat-bubble>` | — |

> 小程序 26 个组件总览见 `miniprogram/pages/design-system-gallery/index`；Android 原生 View 组件总览见 `ZsUIKitGalleryView`；iOS 总览见 `ZSUIKitGalleryViewController`；ArkUI 以 `ZhishanComponents.ets` 导出组件为准。

---

## 8. 组件完成定义（DoD）

1. **Token 化**：颜色、字号、间距、圆角、阴影全部来自 Token，无魔法值。
2. **状态齐全**：default / pressed / disabled / loading / focus / error（表单类）全部实现；业务容器覆盖七状态。
3. **原生语义**：使用平台原生按钮/输入/导航/弹层语义，保留系统返回、键盘、读屏、权限行为。
4. **无障碍**：触控目标达标、对比度达标、读屏标签、键盘焦点、1.3 倍字体不截断。
5. **多端一致**：同一组件在 iOS/Android/HarmonyOS/小程序/后台的命名、尺寸、颜色和文案一致（平台差异仅在规范允许范围）。
6. **可验收**：有对应预览/测试证据（截图或组件预览页），并在组件清单登记状态。
---

## 9. 版本记录

- **v2.1.0（2026-12-29）**：新增 / 更新 BrandHeader 官方 Logo 规范（§4.8）。
- **v2.2.0（2026-12-29）**：以 255 张页面设计图为基准，新增 §4.9 首页金刚区 / 分类入口 / TabBar 规范；修正 SplitActionBar 比例（42% / 58%）、倾诉师行动钮 28pt、测评选项高 46pt、咨询师横卡肖像 106×126pt 与数据行 10.5pt、咨询师工作台浅蓝 / 浅橙标题条与 3×2 快捷入口及开关绿 `#55CD79`；配色与 Token 同步 v2.2.0。
- **v2.3.0（2026-12-29）**：全端切换原生语言与原生 UI Kit（iOS Swift+UIKit、Android View/XML、HarmonyOS ArkUI、小程序原生 26 组件），重写 §7 多端组件映射并新增 `06_原生UI_Kit组件开发规范`；组件 API 与视觉规格向后兼容。
