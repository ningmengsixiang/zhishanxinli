---
project_id: zhishanxinli-v2
doc_id: TASK-DESIGN-SYSTEM-V2.2
doc_type: TASK-CARD
spec_version: 1.1.0
status: 草稿
owner: 技术负责人
updated_at: 2026-12-29
changelog:
  - 1.1.0 | 2026-12-29 | 建立以 255 张页面设计图为基准的设计系统 v2.2 任务卡
---

# 任务卡 · 以 255 张页面设计图为基准重做品牌设计系统 v2.2

- 关联：猛爷反馈 v2.1 展示页与项目设计图差距太大，要求严格以 `智善心理/` 每页设计图为基准（3 端 255 张）比对重做，并从设计图提炼品牌设计规范；`智善心理在线_设计系统与UI_Kit规范/`；EVD-184；DCF-039；spec_version 1.1.0（冻结文档未改）。

## 范围

- **设计图基准**：清点 `智善心理/` 255 张 PNG（用户端 App 91 / 用户端小程序 71 / 咨询师端 93），分类归组为 26 组图册；像素取色与尺寸量取（页边距 22–24px→12pt、卡片间距 20px→10pt、卡片圆角 24px→12pt、主按钮 342×46pt、金刚区 2×2、咨询师 3×2 入口等）。
- **资产与清单**：生成 11 张关键页、8 张裁剪素材、26 张联系表并通过 `lark-cli drive +html-image-upload` 托管，写入 `assets/mockup_manifest.json`（45 个唯一 URL，255 张索引）。
- **Token v2.2.0**：校准 `bg.brandGradientStart/Mid`、`bento.*` 四组渐变；新增 `bg.counselorData #F1F6FF`、`bg.counselorEarnings #FFF8F4`、`semantic.workOnline #55CD79`；`typography.h1/h2/h3` 字重 700；同步五端 Token 与 `scripts/verify-tokens.py`。
- **规范文档**：01–05 + README 升 v2.2.0，新增设计图基准、原稿拆解、实测规格、首页金刚区 / TabBar、治理权威顺序与版本记录。
- **展示页**：`scripts/build-design-system-html.py` 生成 `智善心理在线_设计系统与UI_Kit规范_v2.2.html`（按设计图气质重做，含 6 关键原稿、3 页热点拆解、取色、字体、圆角、12 组组件还原、26 组图册筛选 + 灯箱、多端与管理端截图）；删除 v2.1 HTML；复发布 `app_17mx1etqk2c`（release `7724738267116358865` finished）。
- **校验与证据**：`verify-design-system.py` 升级 2.2.0 并新增设计图计数 / manifest / HTML 校验（checks=328）；`verify-tokens.py` diff=0；`DOC_BASELINE_PASS`；`docs/verify_docs.py` / `verify_selfdev.py` / `check_matrix.py` PASS；Playwright 桌面与 390 移动端 0 裂图 / 0 报错 / 无横向溢出；证据 `docs/99-assets/evidence/EVD-184/`。

## 非目标 / 边界

- 不改冻结文档、接口字段、固定错误码、数据库、业务代码与页面。
- 不重绘设计图，不把旧双翼 Logo 当官方资产；设计图内旧标志仅作布局原稿，落地统一替换为 2026-12-29 官方 Logo。
- iOS / Android / HarmonyOS 仍未建原生工程，本轮仅设计规范、Token 与展示页。

## 验收与证据

- `EVD-184/checks.txt`：`DESIGN_SYSTEM_VERIFY_PASS checks=328`、`TOKEN_CONSISTENCY_PASS diff=0`、`DOC_BASELINE_PASS`、`API_CONTRACT_PASS`、`check_matrix 332 行 0 警告`、设计图 255 张。
- `EVD-184/playwright.txt`：桌面 47 图 0 裂图 / 0 console error / 26 组图册 / 16 热点；筛选 10 组；灯箱打开；移动端 390 无横向溢出。
- 截图：`EVD-184/html-hero.png`、`html-breakdown.png`、`html-color.png`、`html-type.png`、`html-kit.png`、`html-gallery.png`、`html-multi.png`、`html-docs.png`、`html-mobile-hero.png`。