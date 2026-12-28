import fs from 'node:fs';
import path from 'node:path';

import { chromium } from 'playwright';
const outDir = process.env.EVD_DIR || '../docs/99-assets/evidence/EVD-136';
const exes = [
  ['Chrome', process.env.CHROME_PATH],
  ['Chromium', process.env.CHROMIUM_PATH],
];
const viewports = [
  [1280, 800],
  [1366, 768],
  [390, 844],
];
const screens = [
  ['用户端首页', 'user-home'],
  ['咨询师详情', 'counselor-detail'],
  ['咨询师工作台', 'counselor-workbench'],
  ['运营后台工作台', 'admin-workbench'],
];
const rows = [];
const failures = [];
for (const [browserName, exe] of exes) {
  if (!exe) continue;
  const b = await chromium.launch({ headless: true, executablePath: exe });
  for (const [w, h] of viewports) {
    const c = await b.newContext({ viewport: { width: w, height: h } });
    const p = await c.newPage();
    await p.goto('http://127.0.0.1:5173/zhishan-design-preview', {
      waitUntil: 'networkidle',
      timeout: 60_000,
    });
    for (const [tab, name] of screens) {
      await p.getByRole('button', { name: tab, exact: true }).click();
      await p.waitForSelector(`[data-screen="${name}"]`);
      const overflow = await p.evaluate(
        () => document.documentElement.scrollWidth > window.innerWidth + 1,
      );
      if (overflow)
        failures.push(`${browserName} ${w}x${h} ${name} horizontal overflow`);
    }
    rows.push({
      browser: browserName,
      version: b.version(),
      viewport: `${w}x${h}`,
      screens: 4,
      passed: !failures.some((f) => f.includes(`${browserName} ${w}x${h}`)),
    });
    await c.close();
  }
  await b.close();
}
const report = {
  tool: 'Playwright compatibility/viewport scan',
  rows,
  failures,
  result: failures.length > 0 ? 'fail' : 'pass',
};
fs.mkdirSync(outDir, { recursive: true });
fs.writeFileSync(
  path.join(outDir, 'compat-report.json'),
  JSON.stringify(report, null, 2),
);
console.log(JSON.stringify(report));
process.exit(report.result === 'pass' ? 0 : 1);
