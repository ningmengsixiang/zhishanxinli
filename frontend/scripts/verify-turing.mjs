import { spawnSync } from 'node:child_process';
import fs from 'node:fs';
import path from 'node:path';

const frontendDir = path.resolve(import.meta.dirname, '..');
const repoRoot = path.resolve(frontendDir, '..');
const viewsDir = path.join(frontendDir, 'apps/base-web/src/views');
const adminDir = path.join(
  repoRoot,
  'backend/ruoyi-admin/src/main/java/com/ruoyi/zhishan/admin',
);
const migrationDir = path.join(
  repoRoot,
  'backend/ruoyi-admin/src/main/resources/db/migration',
);
const sqlBase = path.join(repoRoot, 'backend/sql/base/ry_20261117.sql');
const sqlFull = path.join(repoRoot, 'backend/sql/full/ry_20261117.sql');
const adrFile = path.join(
  repoRoot,
  'docs/02-design/ADR-002-turing-standard-deviations.md',
);

function walk(dir, suffix, skip = []) {
  const out = [];
  for (const entry of fs.readdirSync(dir, { withFileTypes: true })) {
    const full = path.join(dir, entry.name);
    if (skip.some((part) => full.includes(part))) continue;
    if (entry.isDirectory()) out.push(...walk(full, suffix, skip));
    else if (full.endsWith(suffix)) out.push(full);
  }
  return out;
}

const businessViews = walk(viewsDir, '.vue', ['/_core/']);
const violations = [];

let modalCount = 0;
let modalTierViolations = 0;
let basePageTitleViolations = 0;
let formGridViews = 0;
let vxeTableViews = 0;
let forbiddenVbenImports = 0;

for (const file of businessViews) {
  const content = fs.readFileSync(file, 'utf8');
  const rel = path.relative(frontendDir, file);
  if (content.includes('@vben/common-ui') || content.includes('@vben-core')) {
    forbiddenVbenImports += 1;
    violations.push(`forbidden vben import: ${rel}`);
  }
  if (content.includes('base-form-grid-')) formGridViews += 1;
  if (
    content.includes('vxe-table') ||
    content.includes('VxeTableGridOptions')
  ) {
    vxeTableViews += 1;
  }
  if (/<BasePage\b[^>]*\btitle=/.test(content)) {
    basePageTitleViolations += 1;
    violations.push(`BasePage title found: ${rel}`);
  }
  const modalTags = content.match(/<Modal\b[\s\S]*?>/g) || [];
  for (const tag of modalTags) {
    modalCount += 1;
    const hasTier = /wrap-class-name="base-modal-(sm|md|lg)"/.test(tag);
    const hasFixedWidth = /(?:^|\s):?width=/.test(tag);
    if (!hasTier || hasFixedWidth) {
      modalTierViolations += 1;
      violations.push(`modal tier/width violation: ${rel}`);
    }
  }
}

// Backend 图灵标准：admin 权限点显式校验 + 审计日志落库
const adminServices = fs
  .readdirSync(adminDir)
  .filter(
    (name) =>
      name.startsWith('Admin') &&
      name.endsWith('Service.java') &&
      ![
        'AdminOperationsService.java',
        'AdminOps2Service.java',
        'AdminTokenService.java',
      ].includes(name),
  );
const permissionServices = [];
const permissionCodes = new Set();
let auditInsertFound = false;
const missingPermissionService = [];

for (const name of adminServices) {
  const content = fs.readFileSync(path.join(adminDir, name), 'utf8');
  const matches = [...content.matchAll(/requirePermission\(([^)]+)\)/g)];
  const codes = [
    ...new Set(
      matches.map((m) => m[1].match(/"([A-Z0-9_]+)"/)?.[1]).filter(Boolean),
    ),
  ];
  if (matches.length === 0) missingPermissionService.push(name);
  else permissionServices.push({ service: name, codes: codes.length });
  codes.forEach((code) => permissionCodes.add(code));
  if (content.includes('admin_audit_log') || content.includes('insertAudit(')) {
    auditInsertFound = true;
  }
}
const adminMapper = fs.readFileSync(
  path.join(adminDir, 'mapper/AdminMapper.java'),
  'utf8',
);
if (
  !adminMapper.includes('admin_audit_log') ||
  !adminMapper.includes('insertAudit')
) {
  auditInsertFound = false;
}
if (missingPermissionService.length > 0) {
  violations.push(
    `missing requirePermission: ${missingPermissionService.join(',')}`,
  );
}

// 数据库脚本：base/full 存在且包含框架菜单/字典，业务增量由 Flyway 管理（ADR-002 豁免）
const baseSql = fs.readFileSync(sqlBase, 'utf8');
const fullSql = fs.readFileSync(sqlFull, 'utf8');
const migrationFiles = fs
  .readdirSync(migrationDir)
  .filter((name) => /^V\d+__.*\.sql$/.test(name));
const migrationNumbers = migrationFiles
  .map((name) => Number(name.match(/^V(\d+)__/)[1]))
  .toSorted((a, b) => a - b);
const contiguous = migrationNumbers.every((n, i) => n === i + 1);
const baseHasMenu =
  baseSql.includes('sys_menu') && /insert into sys_menu/i.test(baseSql);
const fullHasMenu = /sys_menu/i.test(fullSql);
const adrText = fs.existsSync(adrFile) ? fs.readFileSync(adrFile, 'utf8') : '';
const adrCoversFlyway =
  adrText.includes('Flyway') &&
  adrText.includes('sql/base') &&
  adrText.includes('sql/full');
const adrCoversAdminAuth =
  adrText.includes('AdminAuthFilter') &&
  adrText.includes('requirePermission') &&
  adrText.includes('@Log');
if (!baseHasMenu) violations.push('sql/base missing sys_menu seed');
if (!fullHasMenu) violations.push('sql/full missing sys_menu');
if (!contiguous) violations.push('Flyway migration numbering not contiguous');
if (!adrCoversFlyway) violations.push('ADR-002 missing Flyway/sql waiver');
if (!adrCoversAdminAuth) violations.push('ADR-002 missing admin auth waiver');

// Token 一致性复用 TK-058 校验脚本
const tokenRun = spawnSync('python3', ['scripts/verify-tokens.py', '--json'], {
  cwd: repoRoot,
  encoding: 'utf8',
});
let tokenResult = { result: 'fail', diff: -1 };
try {
  tokenResult = JSON.parse(tokenRun.stdout);
} catch {
  violations.push('verify-tokens.py JSON parse failed');
}
if (
  tokenRun.status !== 0 ||
  tokenResult.result !== 'pass' ||
  tokenResult.diff !== 0
) {
  violations.push('design token diff != 0');
}

const checks = {
  businessViewsScanned: businessViews.length,
  forbiddenVbenImports: forbiddenVbenImports === 0,
  modalCount,
  modalTierViolations: modalTierViolations === 0,
  basePageTitleViolations: basePageTitleViolations === 0,
  formGridViewCount: formGridViews,
  vxeTableViewCount: vxeTableViews,
  adminServicesChecked: adminServices.length,
  missingPermissionService: missingPermissionService.length === 0,
  permissionCodeCount: permissionCodes.size,
  auditLogInsert: auditInsertFound,
  sqlBaseExists: fs.existsSync(sqlBase) && baseHasMenu,
  sqlFullExists: fs.existsSync(sqlFull) && fullHasMenu,
  flywayMigrations: migrationFiles.length,
  flywayContiguous: contiguous,
  adrFlywayWaiver: adrCoversFlyway,
  adrAdminWaiver: adrCoversAdminAuth,
  tokenConsistency: tokenResult.result === 'pass' && tokenResult.diff === 0,
};
const failed = [];
for (const [key, value] of Object.entries(checks)) {
  if (typeof value === 'boolean' && !value) failed.push(key);
}
const report = {
  tool: 'verify-turing',
  standard: 'TDD §12 + PDD §9 + NFR-028',
  adr: 'docs/02-design/ADR-002-turing-standard-deviations.md',
  checks,
  violations,
  failed,
  permissionCodes: [...permissionCodes].toSorted(),
  result: violations.length === 0 && failed.length === 0 ? 'pass' : 'fail',
};

if (process.env.EVD_DIR) {
  fs.mkdirSync(process.env.EVD_DIR, { recursive: true });
  fs.writeFileSync(
    path.join(process.env.EVD_DIR, 'turing-standard-report.json'),
    JSON.stringify(report, null, 2),
  );
}
if (process.argv.includes('--json')) {
  console.log(JSON.stringify(report, null, 2));
} else {
  console.log(
    `TURING_STANDARD_${report.result === 'pass' ? 'PASS' : 'FAIL'}: views=${businessViews.length} modals=${modalCount} vxe=${vxeTableViews} grid=${formGridViews} permissionCodes=${permissionCodes.size} migrations=${migrationFiles.length} tokenDiff=${tokenResult.diff}`,
  );
  for (const item of violations) console.log(`  VIOLATION: ${item}`);
  for (const item of failed) console.log(`  FAILED: ${item}`);
}
process.exit(report.result === 'pass' ? 0 : 1);
