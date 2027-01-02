---
project_id: zhishanxinli-v2
doc_id: TASK-BRAND-LOGO-V2.1
doc_type: TASK-CARD
spec_version: 1.1.0
status: 草稿
owner: 技术负责人
updated_at: 2026-12-29
changelog:
  - 1.1.0 | 2026-12-29 | 建立官方 Logo 更新与品牌设计体系 v2.1 任务卡
---

# 任务卡 · 智善心理在线官方 Logo 更新与品牌设计体系 v2.1

- 关联：猛爷 2026-12-29 上传「智善心理在线」官方 Logo 源图（金色圆环 + 浅橙 / 深橙花瓣拥抱造型）；`智善心理在线_设计系统与UI_Kit规范/`；EVD-183；DCF-038；spec_version 1.1.0（冻结文档未改）。
- 目标：用官方新 Logo 替换旧版双翼 Logo 与文字“善”占位，升级品牌设计体系至 v2.1.0，并同步全部相关文档、标准、设计资产与各端实际落地。

## 范围

- **官方资产**：`assets/logo/` 更新 `zhishan-logo-mark.svg` / `horizontal.svg` / `white.svg`；新增 `zhishan-logo-mark.png`（1024）、`zhishan-logo-horizontal.png`（1400×440）、`zhishan-logo-white.png`（1024）、`zhishan-app-icon.png`（1024）、`zhishan-logo-source.png`（源图归档）与 `README.md`；图形严格使用 `#E3B64A` / `#EA9460` / `#E3782E`。
- **规范文档**：01–05 升 v2.1.0；01 重写 Logo 与品牌资产章节；02 新增 §6.6 品牌 Logo 多端资产适配；03 新增 §4.8 BrandHeader；04 新增 §3.1 后台 Logo 落位；05 更新资产包门禁、证据与版本记录；新增目录 `README.md`；`design-tokens.json` meta 升 2.1.0（色值不变）。
- **HTML 总览**：改名 `智善心理在线_设计系统与UI_Kit规范_v2.1.html`，内嵌 5 处 Logo 全部替换为新官方 Logo，版本 / 概念卡 / 使用规则 / 管理端示意 / 证据同步；已复发布到 `app_17mx1etqk2c`。
- **管理端**：`public/brand/` 新增全套官方资产；`public/home/logo.png`、`logo-text.png` 替换为官方 Mark / 横版；`preferences.ts` logo 指向 `/brand/zhishan-logo-mark.svg`；`Login.vue` 用反白版、`AdminShell.vue` / `DesignPreview.vue` / `PddWalkthrough.vue` 用彩色版；`admin-ui.css` 改为无底色、`object-fit: contain`。
- **小程序**：`miniprogram/assets/logo/` 新增 Mark / 横版 / 反白 PNG；`pages/login`、`pages/about`、`pages/chat` 空态改用官方图形标；`pages/mine` 菜单字符图标改为“关”（不再出现文字“善”替代 Logo）；`README.md` 更新设计系统版本与 Logo 说明。
- **后端**：`ResourcesConfig` 新增 `/static/brand/**` → `classpath:/static/brand/` 资源映射（7 天缓存）；`SecurityConfig` 允许匿名 GET `/static/brand/**`；`resources/static/brand/zhishan-logo.png` 放官方 1024 Mark；重建 jar 并重启 8080。
- **校验**：`verify-design-system.py` 升级到 v2.1.0，新增新 Logo 色值 / 非旧双翼指纹、PNG 尺寸、管理端 / 小程序资产拷贝校验（checks=278）；`verify-tokens.py` diff=0；`DOC_BASELINE_PASS`；`base-web typecheck`；`SecurityConfigTest`；Playwright 验证 HTML 与后台实际渲染（无 console error、Logo 图片加载成功）；curl 验证 `/static/brand/zhishan-logo.png` = 200。
- **证据**：`docs/99-assets/evidence/EVD-183/`（截图 `html-hero.png`、`html-brand.png`、`admin-login.png`、`admin-dashboard.png`、`admin-design.png`、`admin-pdd.png`、`logo-asset-pack.png` 与 checks 日志）。

## 非目标 / 边界

- 不改冻结文档（PRD / API-001 / UI-001 / DATA-001 / MATRIX 等）、不改固定错误码 / 审计动作 / 权限点、不改 Token 色值与接口字段。
- 不创建 iOS / Android / HarmonyOS 原生工程；这三端仅更新规范与资产落位说明。
- 不覆盖微信开发者工具产生的 `miniprogram/project.config.json` 与 `miniprogram/project.private.config.json` 用户改动；不宣称已在微信开发者工具真实编译 / 真机通过。

## 验收与证据

- `EVD-183/checks.txt`：`DESIGN_SYSTEM_VERIFY_PASS: checks=278 docs=5 logos=3 icons=16 mini_components=6`、`TOKEN_CONSISTENCY_PASS: diff=0`、`DOC_BASELINE_PASS`、`TYPECHECK_RC=0`、`TEST_RC=0`。
- `EVD-183/playwright.txt`：HTML 标题 `v2.1`、3 个 Logo 卡片 SVG 渲染正常、console error 0；管理端登录页 / 工作台 / 设计验收页 / PDD 走查 Logo 图片 `complete=true`、`naturalWidth=150`、console error 0。
- `EVD-183/http.txt`：`GET /static/brand/zhishan-logo.png` → HTTP 200，49057 bytes；管理端 5778 `/brand/zhishan-logo-mark.svg` → 200。
