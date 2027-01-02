import fs from 'node:fs';
import path from 'node:path';

import { chromium } from 'playwright';

const outDir = process.env.EVD_DIR || 'docs/99-assets/evidence/EVD-176';
const base = process.env.BASE_URL || 'http://127.0.0.1:5778';
const executablePath =
  process.env.CHROME_PATH ||
  `${process.env.HOME}/Library/Caches/ms-playwright/chromium-1234/chrome-mac-arm64/Google Chrome for Testing.app/Contents/MacOS/Google Chrome for Testing`;
fs.mkdirSync(outDir, { recursive: true });
const browser = await chromium.launch({ headless: true, executablePath });
const page = await browser.newPage({ viewport: { width: 1440, height: 1000 } });
const errors = [];
page.on('pageerror', (e) => errors.push(e.message));
await page.goto(`${base}/zhishan-admin-theme-preview`, {
  waitUntil: 'networkidle',
  timeout: 60_000,
});
await page.waitForSelector('[data-page="admin-theme-preview"]');
await page.screenshot({
  path: path.join(outDir, '01-admin-theme-overview.png'),
  fullPage: true,
});

const tokens = await page.evaluate(() => {
  const cs = getComputedStyle(document.documentElement);
  const get = (n) => cs.getPropertyValue(n).trim().toLowerCase();
  const pageEl = document.querySelector('[data-page="admin-theme-preview"]');
  const status = [...document.querySelectorAll('.base-status-tag')].map(
    (el) => {
      const s = getComputedStyle(el);
      return {
        text: el.textContent?.trim(),
        color: s.color,
        background: s.backgroundColor,
        border: s.borderColor,
      };
    },
  );
  return {
    primary500: get('--base-primary-500'),
    primary: get('--base-primary'),
    primaryActive: get('--base-primary-active'),
    tagCount: status.length,
    status,
    pageBackground: getComputedStyle(pageEl).backgroundColor,
    bodyBackgroundImage: getComputedStyle(document.body).backgroundImage,
  };
});

const modalResults = [];
for (const [name, shot] of [
  ['sm', '02-modal-sm.png'],
  ['md', '03-modal-md.png'],
  ['lg', '04-modal-lg.png'],
]) {
  await page.click(`[data-open="${name}"]`);
  const wrapSel = `.base-modal-${name}`;
  await page.waitForSelector(`${wrapSel} .ant-modal`, { timeout: 10_000 });
  await page.waitForTimeout(300);
  const box = await page.locator(`${wrapSel} .ant-modal`).boundingBox();
  await page.screenshot({ path: path.join(outDir, shot), fullPage: false });
  modalResults.push({
    tier: name,
    wrapClass: `base-modal-${name}`,
    width: Math.round(box?.width ?? 0),
  });
  await page.keyboard.press('Escape');
  await page.waitForTimeout(250);
}

const checks = {
  primary500: tokens.primary500 === '#ff883d',
  primary: tokens.primary === '#ff883d',
  primaryActive: tokens.primaryActive === '#e6732b',
  tagsRendered: tokens.tagCount === 11,
  noPurpleInStatus: tokens.status.every(
    (t) => !/139,\s*92,\s*246|124,\s*58,\s*237/.test(t.background + t.color),
  ),
  modalSm: modalResults[0]?.width === 640,
  modalMd: modalResults[1]?.width === 1040,
  modalLg: (modalResults[2]?.width ?? 0) >= 1280,
  noPageErrors: errors.length === 0,
};
const report = {
  tool: 'playwright',
  url: `${base}/zhishan-admin-theme-preview`,
  screenshots: [
    '01-admin-theme-overview.png',
    '02-modal-sm.png',
    '03-modal-md.png',
    '04-modal-lg.png',
  ],
  tokens,
  modalResults,
  checks,
  pageErrors: errors,
  result: Object.values(checks).every(Boolean) ? 'pass' : 'fail',
};
fs.writeFileSync(
  path.join(outDir, 'theme-walkthrough-report.json'),
  JSON.stringify(report, null, 2),
);
console.log(
  JSON.stringify({
    result: report.result,
    checks,
    modalResults,
    primary500: tokens.primary500,
  }),
);
await browser.close();
process.exit(report.result === 'pass' ? 0 : 1);
