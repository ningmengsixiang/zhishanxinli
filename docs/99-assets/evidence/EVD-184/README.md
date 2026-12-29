---
project_id: zhishanxinli-v2
doc_id: EVD-184
doc_type: EVIDENCE
spec_version: 1.1.0
status: 草稿
owner: 技术负责人
updated_at: 2026-12-29
---

# EVD-184 · 以 255 张页面设计图为基准重做品牌设计系统 v2.2.0（DCF-039）

- 日期：2026-12-29
- 触发：猛爷反馈 v2.1 HTML 与项目设计图差距太大、样式完全不一样，要求以项目文件夹 `智善心理/` 中每个页面的设计图为基准（3 端共 255 张），比对设计图重做，并从设计图提炼品牌设计规范。
- 基准：`智善心理/` 255 张 PNG —— 用户端 App 91、用户端小程序 71、咨询师端 93；画布主要为 750×1624（375×812pt @2x）。
- 产出：
  - **设计图资产**：255 张设计图逐张索引并生成 26 组联系表（每册 10 页，末组 5 页，缩略图带中文标签）；11 张关键页压缩图 + 8 张裁剪素材（4 张金刚区插图、指南图标、咨询师 / 倾诉师头像等）通过 `lark-cli drive +html-image-upload` 托管，45 个 URL 写入 `智善心理在线_设计系统与UI_Kit规范/assets/mockup_manifest.json`。
  - **Token 校准（v2.2.0）**：首页暖桃渐变 `#FFE1CB/#FFEFE3`；登录页渐变 `#FFE8D5→#FFFDFC`；金刚区四组渐变 `#FF7DC2→#FF92D4` / `#9387FF→#B19BFF` / `#FFA647→#FFBC4C` / `#5395FF→#8DB9FF`；主色 `#FF883D` 像素取色复核；新增咨询师端 `bg.counselorData #F1F6FF`、`bg.counselorEarnings #FFF8F4`、`semantic.workOnline #55CD79`；标题字重 `h1/h2/h3` 升 700；同步 SwiftUI / Android / HarmonyOS / 小程序 / Web CSS 五端 Token 与 `verify-tokens.py` 映射。
  - **规范文档（01–05 + README 升 v2.2.0）**：01 新增 §1.2 设计图基准与取色结果、更新色彩 / 字重 / 12pt 页边距 / 圆角；02 新增 §5.1 设计图实测规格（12pt 页边距、10pt 间距、pill 按钮、咨询师端 4 项 TabBar / 浅蓝浅橙数据卡 / 3×2 快捷入口、小程序 rpx 换算）；03 新增 §4.9 首页金刚区 / 分类入口 / TabBar，修正 SplitActionBar 42/58、倾诉师按钮 28pt、测评选项 46pt、咨询师横卡 106×126pt 与工作台样式；04 同步后台 Token 层与验收项；05 将设计图确立为唯一视觉基准并新增设计图校验门禁。
  - **展示页 v2.2**：新建 `智善心理在线_设计系统与UI_Kit规范_v2.2.html`（由 `scripts/build-design-system-html.py` 从 manifest 生成，118–120KB，无 base64 图片），按设计图视觉重做：暖桃渐变 Hero + 三部手机原稿叠放；255 张统计条；01 设计图基准（6 张关键原稿）；02 三页原稿拆解（首页 / 登录 / 咨询师工作台，16 个可点击热点与原稿编号联动）；03 像素取色板；04 真实文案字体样张；05 圆角 / 阴影 / 间距；06 按图还原的 12 组核心 UI Kit（搜索 / 5 列分类 / 2×2 金刚区 / 指南条 / 咨询师横卡 / 倾诉师横卡 / 标签徽标 / 按钮 / TabBar / 数据卡 + 收益卡 + 3×2 快捷入口 / 测评选项 / 消息行）；07 26 组全量图册（筛选 App 91 / 小程序 71 / 咨询师端 93 + 点击灯箱放大）；08 多端原生 & 管理后台（含管理端真实截图）；09 文档与校验；旧 v2.1 HTML 已删除。
  - **复发布**：`app_17mx1etqk2c`，最终 release `7724738267116358865` 状态 `finished`。
- 验证结果（见 `checks.txt` / `playwright.txt`）：
  - `DESIGN_SYSTEM_VERIFY_PASS: checks=328 docs=5 logos=3 icons=16 mini_components=6`（rc=0）
  - `TOKEN_CONSISTENCY_PASS: diff=0 platforms=SwiftUI,Android,HarmonyOS,MiniProgram,WebCSS`（rc=0）
  - `DOC_BASELINE_PASS`、`API_CONTRACT_PASS`、`docs/verify_docs.py` PASS 153、`docs/verify_selfdev.py` PASS、`check_matrix.py` 332 行 0 警告（rc=0）
  - 设计图清点：App 91 / 小程序 71 / 咨询师端 93 = 255；manifest 45 个唯一托管 URL；HTML 47 张图片 0 裂图；26 组图册；16 个热点
  - Playwright 桌面 1440：console errors 0 / page errors 0；筛选 App 显示 10 组；灯箱可打开；热点点击联动 spec；移动端 390：`scrollWidth=390=clientWidth` 无横向溢出，0 裂图
- 截图：`html-hero.png`、`html-breakdown.png`、`html-color.png`、`html-type.png`、`html-kit.png`、`html-gallery.png`、`html-multi.png`、`html-docs.png`、`html-mobile-hero.png`。
- 边界：未改冻结文档（PRD / API-001 / UI-001 / DATA-001 / MATRIX 等）、接口字段、固定错误码、数据库与业务代码； iOS / Android / HarmonyOS 仍未建原生工程，本轮为设计规范与展示页；设计图内旧双翼 Logo 统一按 2026-12-29 官方 Logo 替换口径记录。
- 关联：DCF-039、`docs/execution/task-design-system-v2.2.md`、`docs/execution/dev-log-2026-12-29.md`、`docs/execution/handoff.md`。