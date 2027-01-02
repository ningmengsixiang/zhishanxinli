# 智善心理在线 — 品牌与视觉设计系统（Brand & Visual Design System）

> **文档版本**：v2.3.0 ｜ **更新日期**：2026-12-29 ｜ **适用端**：iOS（Swift + UIKit）、Android（Kotlin + 原生 View/XML）、HarmonyOS（ArkTS + ArkUI）、微信/支付宝小程序（原生 WXML/WXSS/JS）、运营管理端 Web（Vue 3 + Ant Design Vue + vxe-table）
>
> **视觉基准**：项目根目录 `智善心理/` 的 255 张页面设计图（用户端 App 91 / 用户端小程序 71 / 咨询师端 93），逐页清单见 `assets/mockup_manifest.json`，可视化对照见 `智善心理在线_设计系统与UI_Kit规范_v2.2.html`。
>
> **原生技术栈（v2.3.0 锁定）**：各端均使用自身原生语言与系统 UI Kit，不用跨端框架替代 —— iOS 使用 Swift 5.9 + UIKit；Android 使用 Kotlin + Android View 体系（XML / 自定义 View，不使用 Compose）；HarmonyOS 使用 ArkTS + ArkUI；小程序使用原生 WXML/WXSS/JS；运营管理端继续使用 Vue 3 + Ant Design Vue + vxe-table。
>
> 本文档是「智善心理在线」品牌视觉与设计 Token 的最高权威；所有端实现必须以 `tokens_and_code/design-tokens.json` 为唯一 Token 源，不得在业务代码中硬编码规范外色值、字号、圆角和阴影。

---

## 1. 品牌内核

| 项目 | 定义 |
| --- | --- |
| 品牌名称 | 智善心理在线（登录页子品牌：智善倾听） |
| 核心理念 | 线上专业心理服务，用心守护每一天 |
| 品牌人格 | 专业、温暖、私密、可信赖 |
| 品牌承诺 | 让每一份情绪被看见，让每一次求助都有回应 |
| 视觉基调 | 用户端：暖桃渐变页头（`#FFE1CB → #FFEFE3 → #FFFFFF`）+ 亮橙 `#FF883D` 胶囊主按钮 + 粗黑标题 + 大圆角白卡 + 2×2 彩色渐变金刚区 + 3D 暖调软萌插画；咨询师端：白底 / 浅灰底 + 浅蓝 / 浅橙标题数据卡 + 3×2 快捷入口，强调专业效率；运营端：白底高信息密度，智善橙仅作主行动与品牌识别 |

### 1.1 品牌语气（Content Voice）

- **对人**：先共情、再给信息；不评判、不贴标签、不使用“你应该”“你必须”。
- **专业边界**：不使用“治愈”“包好”“保证有效”等承诺；危机内容必须优先展示求助热线与安全提示。
- **行动文案**：按钮使用动宾短语（`立即预约`、`去倾诉`、`提交反馈`），不使用模糊的“确定/提交”作为主 CTA。
- **数字规范**：金额统一 `¥200`、时长统一 `50分钟`、日期统一 `YYYY-MM-DD HH:mm`；价格、余额、倒计时、订单号、评分必须启用等宽数字（`tabular-nums` / `monospacedDigit()`）。

### 1.2 设计图基准（v2.2.0 新增）

- **唯一视觉基准**：`智善心理/` 目录全部 255 张页面设计图，其中 `用户端（app）/` 91 张、`用户端（小程序）/` 71 张、`咨询师端/` 93 张；画布主要为 **750×1624 px（375×812 pt @2x）**。
- **覆盖模块**：登录 / 启动 / 首页 / 咨询 / 倾诉 / 在线测评 / 消息 / 我的 / 预约 / 订单 / 钱包 / 咨询师认证与工作台等全链路页面。
- **规范提炼方法**：先按页归类，再像素取色、量取边距 / 圆角 / 间距 / 字号，最后把结论回写到 `design-tokens.json` 与 5 份规范文档；新增或调整视觉方案前必须能在设计图中找到依据，或登记 DCF。
- **展示与核验**：`智善心理在线_设计系统与UI_Kit规范_v2.2.html` 包含 6 张关键基准页、首页 / 登录 / 咨询师工作台三页原稿拆解、实测色板、按图还原的 12 组核心 UI Kit 组件与 26 组全量图册（覆盖 255 张）。
- **原稿与官方资产差异口径**：设计图中的登录页 / 启动页仍为旧双翼标志；落地时**保留原稿的容器尺寸与位置，内容统一替换为 2026-12-29 官方新 Logo**，不按旧标志实现。


---

## 2. Logo 与品牌资产

> **官方 Logo 版本**：2026-12-29 正式启用（源图归档 `assets/logo/zhishan-logo-source.png`）。

- **图形符号**：上方金色圆环（`brand.gold #E3B64A`）象征守护与希望；左右对称的浅橙花瓣 / 拥抱双臂（`brand.primarySoft #EA9460`）象征倾听与接纳；中央深橙水滴 / 心形环（`brand.primaryDeep #E3782E`）形成视觉焦点，象征被看见的情绪与内在成长。整体构成“光环 + 拥抱 + 心形”的温暖意象。
- **官方色值**：图形仅使用 `#E3B64A`（金）、`#EA9460`（浅橙）、`#E3782E`（深橙）三色，与 `design-tokens.json` 中品牌 Token 完全一致；不得为 Logo 另造色值、渐变叠加、描边或滤镜。
- **标准资产**（`assets/logo/`）：

| 文件 | 形态 | 规格 | 使用场景 |
| --- | --- | --- | --- |
| `zhishan-logo-mark.svg` | 图形标 · 彩色 | 586×586 viewBox，透明底矢量 | 浅色背景、页面品牌位、图标源 |
| `zhishan-logo-mark.png` | 图形标 · 彩色 | 1024×1024 PNG，透明底 | 小程序 `<image>`、原生端 @2x/@3x、favicon 源 |
| `zhishan-logo-horizontal.svg` | 横版组合 | 700×220 viewBox（图形 + 品牌名 + Slogan） | 官网、登录页、关于页、宣传物料 |
| `zhishan-logo-horizontal.png` | 横版组合 | 1400×440 PNG，透明底 | 小程序关于页、后台登录页、邮件 / 文档题图 |
| `zhishan-logo-white.svg` | 反白版图形标 | 586×586 viewBox，透明底 | 深色或品牌橙背景 |
| `zhishan-logo-white.png` | 反白版图形标 | 1024×1024 PNG，透明底 | 深色背景位图兜底 |
| `zhishan-app-icon.png` | App 图标 | 1024×1024，`#FFF7F1` 暖底 | iOS / Android / HarmonyOS / 小程序图标 |
| `zhishan-logo-source.png` | 官方源图归档 | 796×652 白底 | 归档留痕与重新导出依据 |

- **安全空间**：Logo 四周留白不小于图形高度的 `1/2`（例：图形高 48px，四周至少留白 24px）；最小使用尺寸：App 图标 24pt，页面品牌栏 24pt / 36px，Web 侧边栏 36px。
- **使用规则**：
  - 必须使用本节官方资产，不重绘、不拉伸、不旋转、不裁切、不改变图形与文字相对比例。
  - 浅色背景使用彩色图形标或横版组合；深色 / 品牌橙背景使用反白版 `zhishan-logo-white.svg`（横版可用反白图形标 + 白色品牌名组合）。
  - 禁止给 Logo 加投影、描边、渐变叠加、贴纸底或与第三方 Logo 混排；禁止用文字“善”或旧版双翼图形替代 Logo。
  - 各端实际落地位置见 `02_多端差异化适配规范` §6.6 与 `04_运营管理端UI_Kit规范` §3。
- **插画资产**：3D 暖调软萌质感，统一 `@2x/@3x` PNG 或 WebP 透明底；空态、骨架屏、错误态使用统一组件规范（见 `03_前端UI_Kit组件库规范`）。

---

## 3. 色彩系统

### 3.1 品牌与基础色（对应 `design-tokens.json > color`）

| Token | 色值 | 用途 |
| --- | --- | --- |
| `brand.primary` | `#FF883D` | 品牌主色、核心 CTA、选中态、进度条 |
| `brand.primaryPressed` | `#E6732B` | 按压态、深色强调 |
| `brand.primaryDeep` | `#E3782E` | Logo 中央水滴 / 心形环深橙、图标深橙 |
| `brand.primarySoft` | `#EA9460` | Logo 左右花瓣 / 拥抱浅橙、柔和强调 |
| `brand.gold` | `#E3B64A` | Logo 上方光环金、尊享/评分点缀 |
| `brand.tintBg` | `#FFF7F1` | 浅橙底、保障条、选中背景 |
| `brand.tintBorder` | `#FAB484` | 浅橙描边、选中边框 |
| `bg.brandGradientStart/Mid` | `#FFE1CB` / `#FFEFE3` | 顶部暖桃渐变起点 / 中段（v2.2.0 按设计图校准） |
| `bg.page` / `bg.pageMuted` | `#FFFFFF` / `#FAFAFA` | 页面底色 / 工具页浅灰底 |
| `bg.card` / `bg.input` | `#FFFFFF` / `#F7F7F7` | 卡片 / 输入框 |
| `bg.darkAction` | `#2B2B2B` | 深色次级行动按钮（「先聊聊」/「去预约」） |
| `bg.counselorData` | `#F1F6FF` | 咨询师端「咨询数据」卡标题条浅蓝底 |
| `bg.counselorEarnings` | `#FFF8F4` | 咨询师端「今日预计收益」卡标题条浅橙底 |
| `text.primary/body/secondary/tertiary` | `#1E1F23` / `#333333` / `#666666` / `#999999` | 文字层级 |
| `border.divider` / `border.card` | `#F0F0F0` / `#EEEEEE` | 分割线 / 卡片描边 |
| `semantic.priceRed` | `#FF3444` | 价格、未读徽标、忙碌状态 |
| `semantic.success` | `#34C759` | 在线/开启/成功 |
| `semantic.info` | `#4A90E2` | 链接、签名、信息 |
| `semantic.warning` | `#FF9F43` | 评分、响应率、警告 |
| `semantic.workOnline` | `#55CD79` | 咨询师端工作状态开关绿 |

### 3.2 交互与状态色（对应 `design-tokens.json > stateColor`）

| Token | 色值 | 用途 |
| --- | --- | --- |
| `stateColor.focusRing` | `#FF883D` | 键盘/焦点环（配合 35% 透明度） |
| `stateColor.primaryAccessible` | `#BD5514` | 无障碍高对比主行动底色（白字对比度 4.69:1，满足 AA 正文） |
| `stateColor.hoverBg` / `pressedBg` / `selectedBg` | `#FFF7F1` / `#FFEFE4` / `#FFF7F1` | 悬停 / 按压 / 选中背景 |
| `stateColor.disabledBg` / `disabledText` | `#F0F0F0` / `#B3B3B3` | 禁用态 |
| `stateColor.skeleton` / `skeletonHighlight` | `#F0F0F0` / `#F7F7F7` | 骨架屏 |
| `stateColor.infoBg / successBg / warningBg / errorBg` | `#EBF4FF` / `#EAF9EE` / `#FFF5E8` / `#FFECEE` | 状态浅底 |
| `stateColor.overlay` | `#000000` | 遮罩底层色（配合 45% 透明度） |
| `stateColor.chart1`–`chart6` | `#FF883D` / `#4A90E2` / `#34C759` / `#E3B64A` / `#7C6DFF` / `#FF6EB4` | 数据可视化序列 |

### 3.3 金刚区渐变（仅用户端首页，v2.2.0 按设计图重新取色）

| 模块 | 起始色 | 结束色 |
| --- | --- | --- |
| 心理咨询 | `#FF7DC2` | `#FF92D4` |
| 情绪自测 | `#9387FF` | `#B19BFF` |
| 倾诉热线 / 公益热线 | `#FFA647` | `#FFBC4C` |
| 心理百科 | `#5395FF` | `#8DB9FF` |

- **登录页渐变（设计图实测）**：`#FFE8D5 → #FFFDFC`，约在页面 78% 处过渡为纯白，用于登录 / 启动等极简页，与首页暖桃渐变区分。

### 3.4 配色比例与无障碍约束

- 页面配色遵循 **60% 中性底色 / 30% 品牌浅色与卡片 / 10% 品牌主色强调**；主色只用于主行动、选中态、关键数字与品牌图形。
- **对比度实测（WCAG 2.1/2.2）**：
  - `text.primary #1E1F23` on 白底：15.9:1（AAA）。
  - `#FF883D` 搭配白字：2.38:1（不满足 AA 正文，也不满足 3:1 大文本/非文本图形）。
  - `#E6732B` 搭配白字：3.06:1（仅满足大文本 AA）。
  - `#BD5514`（`primaryAccessible`）搭配白字：4.69:1（满足 AA 正文）。
- **执行口径**：品牌宣传、插画、大面积装饰使用 `brand.primary #FF883D`；普通正文不得使用 `#999999` 作为主要信息（白底 2.85:1）；**承载小字的主按钮、链接与关键操作必须使用 `primaryAccessible #BD5514` 或深色文字 `#1E1F23` 置于浅底上**。`brand.primary` 主按钮如用于品牌展示，须保证文案 ≥16pt Semibold 并在验收记录中标注例外。

---

## 4. 字体与排版系统

### 4.1 各端字体栈

| 平台 | 中文 | 数字与英文 |
| --- | --- | --- |
| iOS Swift + UIKit | `PingFang SC` / `UIFont.systemFont` | `SF Pro Display`（`monospacedDigitSystemFont`） |
| Android 原生 View | `Noto Sans SC` / `sans-serif` | `Roboto`（`fontFeatureSettings = "tnum"`） |
| HarmonyOS ArkUI | `HarmonyOS Sans SC` | 系统等宽数字特性 |
| 小程序 | `-apple-system, BlinkMacSystemFont, "PingFang SC", "Helvetica Neue", sans-serif` | `font-variant-numeric: tabular-nums` |
| Web 后台 | `-apple-system, BlinkMacSystemFont, "PingFang SC", "Microsoft YaHei", sans-serif` | `font-variant-numeric: tabular-nums` |

### 4.2 字号层级（`design-tokens.json > typography`）

| Token | 字号 | 行高 | 字重 | 用途 |
| --- | --- | --- | --- | --- |
| `display` | 26pt / 52rpx | 34pt | 700 | 钱包余额、核心大数字 |
| `h1` | 20pt / 40rpx | 28pt | **700** | 首页 Banner、个人主页姓名、工作台问候 |
| `h2` | 18pt / 36rpx | 25pt | **700** | 导航标题、模块大标题 |
| `h3` | 16pt / 32rpx | 22pt | **700** | 卡片标题、咨询师姓名、按钮文字 |
| `body` | 14pt / 28rpx | 20pt | 400 | 正文、列表、表单 |
| `sub` | 12pt / 24rpx | 17pt | 400 | 辅助说明、时间、标签 |
| `caption` | 11pt / 22rpx | 14pt | 500 | Tab 文字、角标、极小徽章 |
| `price` | 18pt / 36rpx | 24pt | 700 | 价格（等宽数字） |

- 支持系统字体放大到 **1.3 倍**不截断按钮和金额；超出时使用单行省略或自动换行，不得缩小到 10pt 以下。
- 等宽数字强制用于：`price`、余额、倒计时、订单号、评分、百分比。

---

## 5. 间距、栅格与布局

- **基准**：4pt 栅格（小程序 `1pt = 2rpx`）；间距 Token：`xs 4pt / sm 8pt / md 12pt / lg 16pt / xl 20pt / xxl 24pt`。
- **移动端（按 750 设计图实测）**：页面左右安全边距 `12pt`（设计图 22–24px）；标准卡片圆角 `12pt`、卡片间距 `10pt`；卡片内边距 `12–16pt`；模块间距 `16–24pt`；底部吸底操作栏预留安全区。
- **咨询师端**：工具页底色 `bg.pageMuted #FAFAFA`、卡片纯白，顶部身份区 + 绿色工作状态开关 `#55CD79`；「咨询数据」卡用 `#F1F6FF` 标题条、「今日预计收益」卡用 `#FFF8F4` 标题条；3×2 快捷入口网格间距 `10pt`。
- **运营后台**：页面内边距 `24px`，卡片圆角 `12px`，侧边栏 `224px`，顶栏 `56px`，内容最大宽度 `1440px`（1280px 以下侧边栏可收起）；表格行高 `44px`（紧凑 `36px`）。
- **响应式断点（Web）**：`sm 640 / md 768 / lg 1024 / xl 1280`。

---

## 6. 圆角、阴影与层级

| Token | 值 | 用途 |
| --- | --- | --- |
| `radius.xs` | 4pt | 小徽章、年审标签 |
| `radius.sm` | 8pt | 输入框、内部容器、标签 |
| `radius.md` | 12pt | 标准内容卡片、金刚区卡片、搜索/分类卡、后台卡片/弹窗 |
| `radius.lg` | 16pt | 咨询师端数据卡、底部弹窗顶部、后台大容器 |
| `radius.pill` | 9999pt | 主按钮、搜索框、胶囊标签、头像 |

| 阴影 Token | 参数 | 用途 |
| --- | --- | --- |
| `shadow.card` | 0 2 12 0 rgba(0,0,0,.04) | 白卡微浮起 |
| `shadow.floating` | 0 -2 10 0 rgba(0,0,0,.05) | 底部操作栏 / TabBar |
| `shadow.modal` | 0 8 24 0 rgba(0,0,0,.12) | 弹窗 / 底部弹层 |
| `shadow.focus` | 0 0 0 3 rgba(255,136,61,.35) | 键盘焦点环 |

**层级 `zIndex`**：base 0 / sticky 10 / header 20 / tabbar 30 / overlay 100 / modal 200 / toast 300。

---

## 7. 动效规范

| Token | 值 | 用途 |
| --- | --- | --- |
| `motion.durationFast` | 120ms | 按压反馈、开关、hover |
| `motion.durationBase` | 200ms | 页面/弹层过渡、标签切换 |
| `motion.durationSlow` | 300ms | 底部弹窗、页面推入 |
| `motion.easingStandard` | `cubic-bezier(0.2, 0, 0, 1)` | 标准进入/状态变化 |
| `motion.easingExit` | `cubic-bezier(0.4, 0, 1, 1)` | 退出/收起 |

- 遵守各端“减弱动态效果”设置（iOS Reduce Motion / Android Remove animations / HarmonyOS 减弱动效 / Web `prefers-reduced-motion`），关闭位移动画。
- 加载态优先使用骨架屏或轻量 loading，不使用全屏阻塞式转圈超过 300ms。
- 按压反馈使用透明度/缩放（0.97–1.0），不得抖动或弹跳过强。

---

## 8. 图标与视觉资产

- **线性图标**：24×24 网格，圆头描边 `1.5pt`（小程序 `3rpx`），默认色 `text.body #333333` / `text.secondary #666666`；激活态可使用 `brand.primary`。
- **填充/双色图标**：TabBar 选中态使用品牌橙实心 + 白色细节。
- **尺寸 Token**：`icon.sizeSm 16pt / sizeMd 20pt / sizeLg 24pt / sizeXl 32pt`。
- **资产目录**：`assets/icons/` 存放 24px SVG 源文件；小程序 TabBar 导出 @2x PNG（≤40KB）；3D 插画统一透明底 WebP/PNG，上传 CDN，禁止打进小程序主包。
- **禁止**：用 Emoji 替代功能图标、使用不同线宽混搭、对图标做非等比缩放。

---

## 9. 无障碍基线（WCAG 2.2 AA）

1. **触控目标**：移动端 ≥44×44pt（Android 48dp、小程序 88×88rpx、HarmonyOS 48vp）；后台按钮 ≥32px 高，行操作不重叠。
2. **对比度**：正文 ≥4.5:1，大文本 ≥3:1；不满足时使用 `primaryAccessible` 或深色文字。
3. **不依赖颜色**：状态必须同时有文字/图标（如「已通过」「未通过」），色盲用户可辨识。
4. **焦点与键盘**：Web 后台所有可交互元素可见 `focusRing`，支持 Tab 顺序、Enter/Space、Esc 关闭弹窗；移动端读屏提供 `accessibilityLabel` / `contentDescription` / `aria-label`。
5. **动态字体**：系统字号放大 1.3 倍不截断；支持系统“减弱动态效果”。
6. **表单**：错误提示同时提供文本 + 图标，必填项有 `*` 与读屏说明；错误定位到具体字段。

---

## 10. Token 使用与变更规则

- 唯一源：`tokens_and_code/design-tokens.json`；各端 Token 文件必须逐项一致（`python3 scripts/verify-tokens.py` + `python3 scripts/verify-design-system.py`）。
- 禁止业务代码硬编码色值、字号、圆角、阴影；透明叠加必须基于 `stateColor.overlay` 等 Token 派生。
- Token 变更顺序：修改 JSON → 更新本规范与多端差异规范 → 更新各端 Token/组件代码 → 运行校验与视觉回归 → 记录变更与证据。
- 版本号遵循语义化版本：新增不破坏 Token 为 minor，重命名/删除为 major，修正说明为 patch。

---

## 11. 版本记录

- **v2.0.0（2026-12-29）**：建立品牌与视觉设计系统，补齐色彩无障碍对比度、字体、间距、圆角、阴影、动效、图标与 Token 规则。
- **v2.1.0（2026-12-29）**：启用 2026-12-29 官方 Logo（金色圆环 + 浅橙 / 深橙花瓣拥抱造型），替换旧版双翼图形；新增 PNG 导出、App 图标、源图归档、各端落地规范与校验；品牌色值不变。
- **v2.2.0（2026-12-29）**：以 `智善心理/` 255 张页面设计图为唯一视觉基准，新增 §1.2 设计图基准；按设计图像素重新校准页头渐变（`#FFE1CB/#FFEFE3`）、金刚区四组渐变、登录页渐变与主色 `#FF883D`；新增咨询师端 `bg.counselorData #F1F6FF`、`bg.counselorEarnings #FFF8F4`、`semantic.workOnline #55CD79` Token；标题字重 600 → 700；页边距按实测收口为 12pt；重做展示页 v2.2。
- **v2.3.0（2026-12-29）**：锁定各端原生技术栈（Swift + UIKit / Kotlin + Android View / ArkTS + ArkUI / 原生小程序），Token 色值不变；新增 `06_原生UI_Kit组件开发规范` 与全量原生 UI Kit 实现。
