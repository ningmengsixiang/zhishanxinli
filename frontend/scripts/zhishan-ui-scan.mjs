import fs from 'node:fs';
import path from 'node:path';

import { chromium } from 'playwright';
const outDir = process.env.EVD_DIR || 'docs/99-assets/evidence/EVD-123';
const tokenFile = process.env.TOKEN_FILE;
const tokens = JSON.parse(fs.readFileSync(tokenFile, 'utf8'));
const allowed = new Set();
for (const fam of Object.values(tokens.color))
  for (const v of Object.values(fam)) allowed.add(v.$value.toUpperCase());
const toHex = (s) => {
  const m = /rgba?\((\d+),\s*(\d+),\s*(\d+)/.exec(s || '');
  if (!m) return null;
  return `#${[m[1], m[2], m[3]]
    .map((x) => Number(x).toString(16).padStart(2, '0'))
    .join('')
    .toUpperCase()}`;
};
const b = await chromium.launch({
  headless: true,
  executablePath: process.env.CHROME_PATH,
});
const p = await b.newPage({ viewport: { width: 1280, height: 900 } });
const errors = [];
p.on('pageerror', (e) => errors.push(e.message));
await p.goto('http://127.0.0.1:5173/zhishan-design-preview', {
  waitUntil: 'networkidle',
  timeout: 60_000,
});
const screens = [
  ['用户端首页', 'user-home', '01-user-home'],
  ['咨询师详情', 'counselor-detail', '02-counselor-detail'],
  ['咨询师工作台', 'counselor-workbench', '03-counselor-workbench'],
  ['运营后台工作台', 'admin-workbench', '04-admin-workbench'],
];
const violations = [];
let checked = 0;
const perScreen = [];
for (const [tab, name, shot] of screens) {
  await p.getByRole('button', { name: tab, exact: true }).click();
  await p.waitForSelector(`[data-screen="${name}"]`);
  await p.waitForTimeout(300);
  await p.screenshot({
    path: path.join(outDir, `${shot}.png`),
    fullPage: true,
  });
  const colors = await p.evaluate(() => {
    const out = [];
    for (const el of document.querySelectorAll('main.zs-page *')) {
      const s = getComputedStyle(el);
      for (const prop of ['color', 'backgroundColor']) {
        const v = s[prop];
        if (v && v !== 'rgba(0, 0, 0, 0)' && v !== 'transparent') out.push(v);
      }
      for (const side of ['Top', 'Right', 'Bottom', 'Left']) {
        if (
          s[`border${side}Width`] !== '0px' &&
          s[`border${side}Style`] !== 'none'
        )
          out.push(s[`border${side}Color`]);
      }
      for (const prop of [
        'fontSize',
        'borderTopLeftRadius',
        'borderTopRightRadius',
        'borderBottomLeftRadius',
        'borderBottomRightRadius',
      ])
        out.push(`${prop}=${s[prop]}`);
    }
    return out;
  });
  checked += colors.length;
  for (const v of colors) {
    if (v.startsWith('#')) {
      const hx = toHex(v);
      if (hx && !allowed.has(hx)) violations.push({ screen: name, value: v });
    } else if (v.includes('rgb(') || v.includes('rgba(')) {
      const hx = toHex(v);
      if (hx && !allowed.has(hx)) violations.push({ screen: name, value: v });
    }
  }
  perScreen.push({ screen: name, shot });
}
const source = fs.readFileSync(
  'apps/base-web/src/views/zhishan/DesignPreview.vue',
  'utf8',
);
const css = source.slice(source.indexOf('<style>'));
const hardCodedFont = [...css.matchAll(/font-size:\s*([^;]+);/g)]
  .map((m) => m[1].trim())
  .filter((v) => !v.startsWith('var(--zs-font-'));
const hardCodedRadius = [...css.matchAll(/border-radius:\s*([^;]+);/g)]
  .map((m) => m[1].trim())
  .filter((v) => !v.startsWith('var(--zs-radius-'));
const report = {
  tool: 'playwright',
  chromium: process.env.CHROME_VERSION || 'cached chrome-for-testing',
  screens: perScreen,
  checkedComputedValues: checked,
  colorViolations: violations.slice(0, 20),
  colorViolationCount: violations.length,
  hardCodedFont,
  hardCodedRadius,
  pageErrors: errors,
  result:
    violations.length === 0 &&
    hardCodedFont.length === 0 &&
    hardCodedRadius.length === 0 &&
    errors.length === 0
      ? 'pass'
      : 'fail',
};
fs.writeFileSync(
  path.join(outDir, 'ui-scan-report.json'),
  JSON.stringify(report, null, 2),
);
console.log(JSON.stringify(report));
await b.close();
process.exit(report.result === 'pass' ? 0 : 1);
