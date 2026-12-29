# 智善心理在线 — 运营管理端 UI Kit 规范（Web Admin）

> **文档版本**：v2.3.0 ｜ **更新日期**：2026-12-29 ｜ **技术栈**：Vue 3 + TypeScript + Ant Design Vue + vxe-table + 图灵软件工厂后台规范
>
> 本规范把「智善心理在线」品牌 Token 接入运营管理端，确保后台既符合图灵后台交互标准，也保持与用户端/咨询师端/小程序一致的品牌视觉。v2.2.0 同步自 255 张页面设计图校准后的暖桃 / 金刚区 / 咨询师端 Token，主色与后台骨架不变。现有实现：`frontend/apps/base-web/src/views/zhishan/admin/`（15 个真实业务模块）+ `frontend/packages/@base/ui-kit`（图灵基础封装）。

---

## 1. 与图灵规范的关系（不可冲突）

- **布局与密度**：遵循图灵后台标准——白底内容区、无页面标题、操作条左对齐、统计卡 `#extra`、弹窗 `base-modal-sm/md/lg`、表单 `base-form-grid-1/2/3/4`、主表 `vxe-table`、`BaseStatusTag`。
- **品牌覆盖**：主色由品牌 `brand.primary #FF883D` 替换图灵紫；语义色采用品牌语义（success `#34C759`、warning `#FF9F43`、error/price `#FF3444`、info `#4A90E2`、workOnline `#55CD79`）；中性文字/背景沿用品牌 `text.*` / `bg.*`（含 v2.2.0 新增 `bg.counselorData #F1F6FF`、`bg.counselorEarnings #FFF8F4`）。
- **不修改通用库**：`@base/theme`、`@base/ui-kit` 是图灵通用基线，不在通用库内写智善专属色值；智善主题在 `frontend/apps/base-web/src/styles/zhishan-tokens.css` 与 `admin-ui.css` 层覆写。

---

## 2. Token 变量层

`zhishan-tokens.css` 由 `design-tokens.json` 派生，命名规则：

- 颜色：`--zs-color-<family>-<key>`（如 `--zs-color-brand-primary`）
- 状态色：`--zs-state-<name>`（如 `--zs-state-focus-ring`）
- 字体：`--zs-font-family`、`--zs-font-size-<name>`、`--zs-line-height-<name>`、`--zs-font-weight-<name>`
- 间距/圆角：`--zs-space-<name>`、`--zs-radius-<name>`（Web 使用 px 值）
- 阴影：`--zs-shadow-<name>`
- 动效：`--zs-motion-duration-*`、`--zs-motion-easing-*`
- 层级：`--zs-z-<name>`
- 尺寸：`--zs-size-<name>`、`--zs-breakpoint-<name>`
- 图标：`--zs-icon-<name>`

### 2.1 Ant Design Vue 主题映射

| AntD Token | 值 | 来源 |
| --- | --- | --- |
| `colorPrimary` | `#FF883D` | `brand.primary` |
| `colorPrimaryHover` | `#FF9A57` | 品牌派生 |
| `colorPrimaryActive` | `#E6732B` | `brand.primaryPressed` |
| `colorSuccess` | `#34C759` | `semantic.success` |
| `colorWarning` | `#FF9F43` | `semantic.warning` |
| `colorError` | `#FF3444` | `semantic.priceRed` |
| `colorInfo` | `#4A90E2` | `semantic.info` |
| `colorText` | `#1E1F23` | `text.primary` |
| `colorTextSecondary` | `#666666` | `text.secondary` |
| `colorBgLayout` | `#FAFAFA` | `bg.pageMuted` |
| `colorBorderSecondary` | `#F0F0F0` | `border.divider` |
| `borderRadius` | `8` | `radius.sm` |
| `controlHeight` | `32` | `size.controlSm` |
| `fontFamily` | 品牌 Web 字体栈 | `fontFamily.web` |

> 无障碍模式：正文按钮/链接如需满足 WCAG AA，可使用 `--zs-state-primary-accessible #BD5514` 白字，或在浅底上使用 `--zs-color-text-primary`。

---

## 3. 后台布局与页面结构

| 区域 | 规格 |
| --- | --- |
| 侧边栏 | 宽 `224px`，白底，右侧 1px `border.divider`；品牌区 36px 官方 Logo（`/brand/zhishan-logo-mark.svg`）+ 平台名，折叠态仅显示 Logo；分组菜单按权限裁剪 |
| 顶栏 | 高 `56px`，白底，下边框 `border.divider`；左侧面包屑/页面名（仅作为导航，不作为大标题），右侧管理员信息/退出 |
| 内容区 | 背景 `bg.pageMuted #FAFAFA`，内边距 `24px`；卡片白底、圆角 `12px`、无重阴影 |
| 页面结构 | 操作条（左对齐）→ 筛选区（可选）→ 数据区（表格/看板）→ 分页；不出现重复大标题 |
| 响应式 | ≥1280px 完整布局；1024–1279px 表格横向滚动；<1024px 侧边栏折叠；`contentMaxWidth 1440px` |

---

### 3.1 品牌 Logo 落位（v2.1.0）

- **侧边栏品牌区**：`36px × 36px` 官方图形标 `public/brand/zhishan-logo-mark.svg` + 标题“智善心理在线” + 副标题“运营管理平台”；折叠态仅保留图形标，居中显示。
- **登录页品牌区**：品牌橙渐变背景上使用 `public/brand/zhishan-logo-white.svg`（`44px × 44px`）+ 白色品牌名；可在登录卡片顶部补充横版组合 `zhishan-logo-horizontal.png`。
- **设计走查 / PDD 页面**：`DesignPreview.vue` 与 `PddWalkthrough.vue` 中的品牌位统一使用官方图形标，禁止文字“善”。
- **旧模板文件**：`public/home/logo.png` 已替换为官方图形标，`public/home/logo-text.png` 已替换为官方横版组合；`preferences.ts` 的 logo 指向 `/brand/zhishan-logo-mark.svg`。
- **资产目录**：`public/brand/` 同步存放 mark / horizontal / white 的 SVG 与 PNG 及 `zhishan-app-icon.png`。

## 4. 后台组件规范

### 4.1 按钮与操作条
- 主按钮：`#FF883D` 底白字，高 32px、圆角 8px；危险操作（强制下架、禁用）使用 `#FF3444` 或 Danger 确认弹窗。
- 表格行操作使用文字按钮/链接，颜色 `#FF883D` 或品牌蓝 `#4A90E2`；同一行最多展示 3 个直接操作，其余收入「更多」。
- 批量操作仅在有选中行时可用，并显示已选数量。

### 4.2 表格（vxe-table）
- 主表使用 `vxe-table`；表头背景 `#FAFAFA`，字号 13px，表体 13px，行高 44px（紧凑 36px）。
- 金额/数量右对齐、等宽数字 `font-variant-numeric: tabular-nums`；金额使用「¥」+ 两位小数。
- 状态列统一 `BaseStatusTag`（语义：positive → success、warning → warning、risk → error、info → info、neutral → 中性、special → 品牌浅橙）。
- 表格必须覆盖：loading、空数据、请求错误（可重试）；分页固定右下，显示总数/每页条数/跳页。

### 4.3 表单与弹窗
- 查询区使用 `base-form-grid-1/2/3/4` 网格，字段标签左对齐或顶部对齐统一；重置/查询按钮置于右侧或操作条。
- 弹窗分档：`base-modal-sm`（确认/原因选择，≤420px）、`base-modal-md`（常规表单，≤640px）、`base-modal-lg`（详情/审核/多区块表单，≤880px）。
- 弹窗底部按钮：左取消、右主操作；提交中 loading 禁用重复提交；关闭前若表单有改动，二次确认。
- 表单校验：字段下方显示红色错误文本；提交失败定位到首个错误字段；涉敏配置提交返回 202 时按业务提示处理（`CONFIG_APPROVAL_REQUIRED`）。

### 4.4 详情与审核
- 详情使用只读键值对/描述列表，金额和 ID 等宽；签名图片/视频使用水印容器，禁止直接外链。
- 审核操作区显示：当前状态、审核人、审核时间、驳回原因码 + 说明；驳回原因必填。
- 双人复核场景明确提示「发起人不可自行复核」；同人复核按钮置灰或提交后展示后端 403 业务提示。

### 4.5 数据看板与图表
- KPI 卡：标题 13px `text.secondary`、数值 28px Bold 等宽、辅助说明 12px；对比趋势用 `success/priceRed` 且带箭头 + 文本。
- 图表使用 `stateColor.chart1–chart6` 六色序列；图例始终显示，不能用单一颜色表达分类。
- 空数据展示空状态插画/说明，不显示空白图表框。

### 4.6 状态与反馈
- 加载：表格/卡片区域骨架屏或 loading，不冻结整个页面。
- 成功/失败：使用全局 `message`/`notification`；成功轻提示自动关闭，失败保留可读错误信息。
- 无权限：根据权限裁剪导航与按钮；直接访问无权限路由展示统一 403/无权限页。
- 审计日志只读：无编辑/删除按钮，展示操作人、动作、目标、时间、before/after diff。

---

## 5. 现有实现与迁移清单

| 项 | 现状 | 目标 |
| --- | --- | --- |
| 15 个模块页面 | 已全部接入真实 `/admin/*` 接口（EVD-179） | 保持功能，不回退 |
| 品牌 token CSS | `zhishan-tokens.css` 已存在并同步 v2.2.0 全部颜色 / 状态 / 字体 / 阴影 / 动效 / 尺寸 / 断点；新增 3 个设计图实测色 | 保持与 `design-tokens.json` v2.2.0 一致，无常量漂移 |
| `admin-ui.css` | 存在大量硬编码色值（如 `#1f2329`、`#f5f6f8`、`#ff883d`） | 逐项替换为 `var(--zs-*)`，至少覆盖品牌色、背景、文字、边框、圆角、阴影 |
| `@base/ui-kit` | 通用图灵封装（`BasePage`、`BaseStatusTag`、3 个页面模板） | 不修改通用库；由应用层主题/令牌覆写 |
| 七状态 | PDD 验收页已覆盖四端；后台 15 模块通过真实错误/空态验收 | 新增页面按同一口径实现 |

---

## 6. 后台验收清单

- [ ] 所有模块使用 `zhishan-tokens.css` 变量，无品牌色硬编码（透明叠加除外）。
- [ ] 主按钮/链接在 AA 模式下使用 `primaryAccessible` 或深色文字。
- [ ] 15 模块仍有真实接口 E2E 通过、0 page error、关键动作落库。
- [ ] 表格/弹窗/表单/审核区符合第 4 节尺寸与状态规范。
- [ ] 键盘可操作：Tab 顺序、Enter 提交、Esc 关闭弹窗、焦点可见。
- [ ] 无权限菜单裁剪 + 403 页面正常。
- [ ] `pnpm lint`、typecheck、verify:turing、verify-tokens、verify-design-system 全部通过。
- [ ] 新增 Token（`bg.counselorData`、`bg.counselorEarnings`、`semantic.workOnline`）可在 `zhishan-tokens.css` 中以 `--zs-color-*` 取到。
---

## 7. 版本记录

- **v2.1.0（2026-12-29）**：补充品牌 Logo 在后台的落位规范（§3.1）。
- **v2.2.0（2026-12-29）**：以 255 张设计图校准后的品牌 Token 同步后台 CSS 变量层；补充 `bg.counselorData` / `bg.counselorEarnings` / `semantic.workOnline` 三个实测色及验收项；后台布局与图灵骨架不变。
- **v2.3.0（2026-12-29）**：设计系统升级至原生全端版本（iOS UIKit / Android View / ArkUI / 原生小程序 / Web 后台），后台技术栈与品牌 Token 保持不变，同步版本号与跨端组件映射。
