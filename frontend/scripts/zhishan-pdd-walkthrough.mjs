import fs from 'node:fs';
import path from 'node:path';

import { chromium } from 'playwright';

const outDir =
  process.env.EVD_DIR ||
  path.resolve(import.meta.dirname, '../../docs/99-assets/evidence/EVD-177');
const base = process.env.BASE_URL || 'http://127.0.0.1:5778';
const executablePath =
  process.env.CHROME_PATH ||
  `${process.env.HOME}/Library/Caches/ms-playwright/chromium-1234/chrome-mac-arm64/Google Chrome for Testing.app/Contents/MacOS/Google Chrome for Testing`;
fs.mkdirSync(outDir, { recursive: true });

const ends = [
  { key: 'user', shot: '01-pdd-user.png', width: 430, height: 1200 },
  {
    key: 'counselor',
    shot: '02-pdd-counselor.png',
    width: 430,
    height: 1200,
  },
  { key: 'admin', shot: '03-pdd-admin.png', width: 1440, height: 1000 },
  {
    key: 'miniprogram',
    shot: '04-pdd-miniprogram.png',
    width: 430,
    height: 1200,
  },
];
const requiredStates = [
  'loading',
  'empty',
  'error',
  'forbidden',
  'submitting',
  'success',
  'readonly',
];
const browser = await chromium.launch({ headless: true, executablePath });
const errors = [];
const endResults = [];

for (const item of ends) {
  const page = await browser.newPage({
    viewport: { width: item.width, height: item.height },
  });
  page.on('pageerror', (e) => errors.push(`${item.key}: ${e.message}`));
  await page.goto(`${base}/zhishan-pdd-walkthrough?end=${item.key}`, {
    waitUntil: 'networkidle',
    timeout: 60_000,
  });
  await page.waitForSelector('[data-page="pdd-walkthrough"]');
  await page.waitForTimeout(300);
  await page.screenshot({
    path: path.join(outDir, item.shot),
    fullPage: true,
  });
  const result = await page.evaluate(() => {
    const root = document.querySelector('[data-page="pdd-walkthrough"]');
    const activeTab = document.querySelector('.pdd-tab.active');
    const states = [...document.querySelectorAll('.pdd-state-card')].map(
      (el) => el.dataset.state,
    );
    return {
      end: root?.dataset.end,
      activeTab: activeTab?.textContent?.trim(),
      states,
      scrollWidth: document.documentElement.scrollWidth,
      innerWidth: window.innerWidth,
    };
  });
  endResults.push({
    ...item,
    ...result,
    statesComplete: requiredStates.every((s) => result.states.includes(s)),
    noHorizontalOverflow: result.scrollWidth <= result.innerWidth + 1,
  });
  await page.close();
}

const checks = {
  fourEndsCaptured: endResults.length === 4,
  endQueryHonored: endResults.every((r) => r.end === r.key),
  sevenStatesRendered: endResults.every(
    (r) => r.states.length === 7 && r.statesComplete,
  ),
  adminFullWidth: endResults.find((r) => r.key === 'admin')
    ?.noHorizontalOverflow,
  mobileNoOverflow: endResults
    .filter((r) => r.key !== 'admin')
    .every((r) => r.noHorizontalOverflow),
  noPageErrors: errors.length === 0,
};
const report = {
  tool: 'playwright',
  url: `${base}/zhishan-pdd-walkthrough`,
  screenshots: ends.map((e) => e.shot),
  requiredStates,
  endResults,
  checks,
  pageErrors: errors,
  result: Object.values(checks).every(Boolean) ? 'pass' : 'fail',
};
fs.writeFileSync(
  path.join(outDir, 'pdd-walkthrough-report.json'),
  JSON.stringify(report, null, 2),
);
console.log(
  JSON.stringify({
    result: report.result,
    checks,
    ends: endResults.map((r) => `${r.key}:${r.states.length}`),
  }),
);
await browser.close();
process.exit(report.result === 'pass' ? 0 : 1);
