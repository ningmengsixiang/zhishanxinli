---
project_id: zhishanxinli-v2
doc_id: EVD-183
doc_type: EVIDENCE
spec_version: 1.1.0
status: 草稿
owner: 技术负责人
updated_at: 2026-12-29
---

# EVD-183 · 官方 Logo 更新与品牌设计体系 v2.1.0（DCF-038）

- 日期：2026-12-29
- 触发：猛爷上传「智善心理在线」官方 Logo 源图（796×652 白底，金色圆环 + 浅橙 / 深橙花瓣拥抱造型），要求更新品牌设计体系、全部相关文档与标准及各端落地。
- 产出：
  - 资产：`智善心理在线_设计系统与UI_Kit规范/assets/logo/` 下 3 版 SVG（mark / horizontal / white）、5 个 PNG（1024 Mark、1400×440 横版、1024 反白、1024 App 图标暖底 `#FFF7F1`、源图归档）与 `README.md`；官方色 `#E3B64A` / `#EA9460` / `#E3782E` 与既有 Token 一致。
  - 规范：01–05 文档升 **v2.1.0**；目录新增 `README.md`；`design-tokens.json` meta 2.1.0；`scripts/verify-design-system.py` 升级为 2.1.0 并校验新 Logo 色值 / 无旧双翼指纹 / PNG 尺寸 / 多端拷贝（checks=278）。
  - HTML：`智善心理在线_设计系统与UI_Kit规范_v2.1.html`（旧 v2.0 文件删除），5 处 Logo 全部替换，复发布到 `app_17mx1etqk2c`（release `7724732721129884601` finished）。
  - 管理端：`public/brand/` 全套资产；`public/home/logo.png`、`logo-text.png` 替换；`preferences.ts`、`Login.vue`、`AdminShell.vue`、`DesignPreview.vue`、`PddWalkthrough.vue`、`admin-ui.css` 全部改用官方 Logo。
  - 小程序：`miniprogram/assets/logo/` 3 个 PNG；`pages/login|about|chat|mine` 模板/样式与 `README.md` 更新；未触碰微信开发者工具写出的 `project.config.json` 与 `project.private.config.json`。
  - 后端：`ResourcesConfig` 新增 `/static/brand/**` 映射；`SecurityConfig` GET 放行；`static/brand/zhishan-logo.png` 放置并重建 jar 重启 8080。
- 验证结果（见 `checks.txt` / `http.txt` / `playwright.txt`）：
  - `DESIGN_SYSTEM_VERIFY_PASS: checks=278 docs=5 logos=3 icons=16 mini_components=6`（rc=0）
  - `TOKEN_CONSISTENCY_PASS: diff=0 platforms=SwiftUI,Android,HarmonyOS,MiniProgram,WebCSS`（rc=0）
  - `DOC_BASELINE_PASS`（rc=0）；`docs/verify_docs.py` rc=0；`docs/verify_selfdev.py` rc=0；`check_matrix.py` 332 行 0 警告 rc=0
  - `pnpm -F base-web typecheck` rc=0；`SecurityConfigTest` PASS（前序运行）
  - HTTP：`GET /static/brand/zhishan-logo.png` → 200 / 49057 bytes；管理端 `/brand/zhishan-logo-mark.svg` 200；`/home/logo.png` 200 / 49057 bytes
  - Playwright：HTML v2.1 标题 / badge 正确、3 个 Logo 卡片各 1 个 SVG 且无 console error；管理端登录页 `.admin-brand-mark` 反白版 150×150 加载成功；登录后工作台侧栏彩色版 150×150、设计验收页 / PDD 走查页各 1 张官方 Mark 加载成功、console/page errors 0
- 截图：`html-hero.png`、`html-brand.png`、`admin-login.png`、`admin-dashboard.png`、`admin-design.png`、`admin-pdd.png`、`logo-asset-pack.png`。
- 边界：未改冻结文档 / Token 色值 / 接口字段 / 固定错误码 / 数据库；小程序仅静态校验 + 代码审阅，尚未在微信开发者工具内真实编译；iOS / Android / HarmonyOS 无原生工程，仅更新规范与资产落位说明。
- 关联：DCF-038、`docs/execution/task-brand-logo-v2.1.md`、`docs/execution/dev-log-2026-12-29.md`、`docs/execution/handoff.md`。
