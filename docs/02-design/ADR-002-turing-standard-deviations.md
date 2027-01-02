---
project_id: zhishanxinli-v2
doc_id: ADR-002
doc_type: ADR
spec_version: 1.1.0
status: 已接受
owner: 技术负责人
updated_at: 2026-12-29
changelog:
  - 1.1.0 | 2026-12-29 | TK-062 运营后台 15 模块完整业务页面接入：独立路由 `/zhishan-admin/**` 接入真实 `/admin/*`，TUR-03 清零（EVD-179）
  - 1.1.0 | 2026-12-28 | TK-061 图灵标准合规审计：记录运营后台自研管理端鉴权/审计替代 RuoYi @PreAuthorize/@Log/BaseEntity，以及业务 DDL 由 Flyway 管理、sql/base 与 sql/full 保留框架基线的豁免
---

# ADR-002 图灵标准偏离与豁免（运营后台鉴权 / 审计 / 业务 DDL）

## 状态

已接受（2026-12-28，TK-061；2026-12-29 TK-062 更新 §3 运营后台页面接入与 TUR-03 清零；按 DCF-034/035 建议实施，待猛爷复核）。

## 背景

TDD §12 图灵标准要求：控制器使用 `@PreAuthorize("@ss.hasPermi(...)")` + `@Log`、domain 继承 `BaseEntity`；落库规范要求 DDL / 菜单 / 字典写入 `sql/base` 与 `sql/full` 主脚本。智善心理在线 v2.0 的运营后台沿用图灵 `turing-single-admin` 前端与 RuoYi 底座，但业务域鉴权、审计和数据库迁移路径与 RuoYi 内置 `sys_user` 体系不同，需明确豁免边界，避免“表面贴注解、实际不生效”的假合规。

## 决策

### 1. 运营后台鉴权与审计（豁免 `@PreAuthorize` / `@Log` / `BaseEntity`）

- 运营后台账号独立存放在 `admin_user` / `admin_role`（V13 迁移），不复用 RuoYi `sys_user`；`/admin/**` 统一经 `AdminAuthFilter` 校验管理端 Bearer 令牌（除 `/admin/auth/login` 外均拒绝匿名访问）。
- 每个管理端服务方法显式调用 `AdminService.requirePermission("<权限点>")` 校验 `admin_role.permissions` 权限点，当前共 24 个权限点（如 `USER_READ` / `ORDER_READ` / `REFUND_REVIEW` / `TICKET_WRITE` / `EXPORT` 等）。未授权统一返回 `AUTH_FORBIDDEN`，不依赖 URL 字符串拼装。
- 运营动作审计写入 `admin_audit_log`（`AdminService.audit` + `AdminMapper.insertAudit`，含 adminId / action / targetType / targetId / detail / traceId / createdAt），覆盖登录、账号、角色权限、审核、退款、工单、调阅、配置发布、提现复核、导出等动作。审计动作枚举沿用固定 20 个，不新增。
- 管理端读模型为 Java record / Row 类（JdbcTemplate + MyBatis Mapper），不继承 `BaseEntity`；`BaseEntity` 只适用于 RuoYi 自带 CRUD 模块（`system` / `monitor` 等 demo 控制器仍保留 `@PreAuthorize` 与 `@Log`）。
- 等效性说明：`AdminAuthFilter` + `requirePermission` 的作用域是 `/admin/**` 全部接口，权限点粒度到操作而非仅菜单；`admin_audit_log` 为业务化审计而非 `@Log` 注解切面。该方案已在 `AdminTicketService`、`AdminOrderService`、`AdminFinanceService` 等真实库 IT 中覆盖 403/404/越权/审计断言。

### 2. 业务 DDL 迁移路径（豁免 `sql/base` 与 `sql/full` 追加业务表）

- 框架底座（`sys_*`、Quartz、Flowable、菜单、字典、演示数据）保留在 `backend/sql/base/ry_20261117.sql` 与 `backend/sql/full/ry_20261117.sql`；`scripts/dev-deps.sh init-db` 仅在空库导入 `sql/base`，随后由应用启动时 Flyway 执行 `backend/ruoyi-admin/src/main/resources/db/migration/V1..V19` 创建 19 个业务迁移（含 `admin_*`、`complaint_ticket`、`content_safety_event` 等）。
- 新增业务 DDL 一律通过 Flyway `V<n>__*.sql` 增量迁移交付，不往 `sql/base` / `sql/full` 手工追加业务表，避免两套 DDL 漂移；CI 的 `s1-persistence-it` 每次用全新 MySQL 实例验证 `base → Flyway V1..V19` 全量路径。
- `sql/full` 为图灵基线兼容文件，保留不删；本地/测试/生产部署均以 `sql/base` + Flyway 为准（部署文档与 `dev-deps.sh` 已写明）。
- 后续如引入独立部署脚本，仍由 Flyway 迁移历史作为唯一事实源，不再维护第二份业务全量 SQL。

### 3. 前端运营后台页面接入范围（TK-062 更新）

- 运营后台采用独立路由 `/zhishan-admin/**`（`/zhishan-admin/login`、`/zhishan-admin` 及 15 个业务子路由），与独立管理端账号/权限体系一致，不依赖 `sys_menu` 动态菜单；`AdminShell.vue` 按登录管理员权限裁剪导航，登录态失效清理并回登录页。
- 15 个业务模块已接入真实 `/admin/*` 接口（统一 `frontend/apps/base-web/src/api/zhishan-admin.ts`）：数据看板、数据分析、账号与权限、用户管理、咨询师管理、认证与资料审核、商品审核、内容与运营位、订单管理（含退款双人复核）、派单监管、工单与调阅、钱包财务、营销配置、系统配置（草稿/复核/回滚）、审计日志；详见 EVD-179（56 项真实接口 E2E 断言、24 张截图、0 pageerror）。
- 原有验收页 `DesignPreview.vue`、`AdminThemePreview.vue`、`PddWalkthrough.vue` 保留；业务视图静态检查按 `frontend/apps/base-web/src/views` 排除 `_core` 全量扫描，仍遵守禁止 `@vben/common-ui` / `@vben-core`、弹窗 `base-modal-sm|md|lg` 且无固定 `:width`、`BasePage` 不传 title 等约束；`pnpm verify:turing` 持续作为门禁。
- TUR-03「运营后台完整 CRUD 页面尚未接入前端」已清零；后续新增管理端页面继续沿用本 ADR 与 `pnpm verify:turing` 门禁，不新增绕过 ui-kit 的组件。

## 影响

- `pnpm verify:turing` 将上述豁免作为显式校验项：检查 ADR-002 存在且覆盖 `Flyway` / `sql/base` / `sql/full` 与 `AdminAuthFilter` / `requirePermission` / `@Log` 关键词；若 ADR 被删除或关键词缺失则门禁失败，防止豁免被静默扩大。
- 不修改冻结文档（API-001 / SDD / DATA-001 / ERROR-CODES-001 / MATRIX），不新增 API op / 错误码 / 审计动作。
- 相关：`docs/03-quality/TURING-COMPLIANCE-AUDIT-001.md`、`docs/execution/decisions.md` DCF-034/DCF-035、`docs/99-assets/evidence/EVD-178/`、`docs/99-assets/evidence/EVD-179/`。
