import fs from 'node:fs';
import path from 'node:path';
const root = 'apps/base-web/src/views';
const files = [];
function walk(d) {
  for (const e of fs.readdirSync(d, { withFileTypes: true })) {
    const p = path.join(d, e.name);
    if (e.isDirectory()) walk(p);
    else if (p.endsWith('.vue') && !p.includes('/_core/')) files.push(p);
  }
}
walk(root);
const common = [];
let vxe = 0;
let modal = 0;
let grid = 0;
for (const f of files) {
  const t = fs.readFileSync(f, 'utf8');
  if (t.includes('@vben/common-ui') || t.includes('@vben-core')) common.push(f);
  if (t.includes('vxe-table')) vxe++;
  if (t.includes('base-modal-')) modal++;
  if (t.includes('base-form-grid-')) grid++;
}
const report = {
  scope: 'base-web/src/views 排除 _core（业务视图）',
  businessViewCount: files.length,
  forbiddenVbenImports: common,
  vxeTableViews: vxe,
  baseModalViews: modal,
  baseFormGridView: grid,
  result:
    common.length === 0 && vxe > 0 && modal > 0 && grid > 0 ? 'pass' : 'fail',
};
fs.mkdirSync(process.env.EVD_DIR, { recursive: true });
fs.writeFileSync(
  path.join(process.env.EVD_DIR, 'ui-standard-report.json'),
  JSON.stringify(report, null, 2),
);
console.log(JSON.stringify(report));
process.exit(report.result === 'pass' ? 0 : 1);
