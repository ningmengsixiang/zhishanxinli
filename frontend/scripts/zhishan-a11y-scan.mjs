import fs from 'node:fs';
import path from 'node:path';

import AxeBuilder from '@axe-core/playwright';
import { chromium } from 'playwright';
const outDir = process.env.EVD_DIR || '../docs/99-assets/evidence/EVD-125';
const b = await chromium.launch({
  headless: true,
  executablePath: process.env.CHROME_PATH,
});
const ctx = await b.newContext({ viewport: { width: 1280, height: 900 } });
const p = await ctx.newPage();
await p.goto('http://127.0.0.1:5173/zhishan-design-preview', {
  waitUntil: 'networkidle',
  timeout: 60_000,
});
const screens = [
  ['用户端首页', 'user-home'],
  ['咨询师详情', 'counselor-detail'],
  ['咨询师工作台', 'counselor-workbench'],
  ['运营后台工作台', 'admin-workbench'],
];
let axeViolations = 0;
let touchViolations = 0;
let scalingViolations = 0;
const detail = [];
for (const [tab, name] of screens) {
  await p.getByRole('button', { name: tab, exact: true }).click();
  await p.waitForSelector(`[data-screen="${name}"]`);
  await p.waitForTimeout(200);
  const ar = await new AxeBuilder({ page: p })
    .withTags(['wcag2a', 'wcag2aa', 'wcag21aa', 'wcag22aa'])
    .analyze();
  axeViolations += ar.violations.length;
  const touch = await p.evaluate(() =>
    [...document.querySelectorAll('main.zs-page button')]
      .map((b) => {
        const r = b.getBoundingClientRect();
        return {
          text: (b.textContent || '').trim().slice(0, 20),
          w: r.width,
          h: r.height,
        };
      })
      .filter((x) => x.w < 44 || x.h < 44),
  );
  touchViolations += touch.length;
  await p.evaluate(() => {
    document.documentElement.style.fontSize = '130%';
  });
  await p.waitForTimeout(100);
  const scale = await p.evaluate(() => ({
    overflow: document.documentElement.scrollWidth > window.innerWidth,
    clipped: [...document.querySelectorAll('main.zs-page button, .zs-price')]
      .filter(
        (e) =>
          e.scrollWidth > e.clientWidth + 1 ||
          e.scrollHeight > e.clientHeight + 1,
      )
      .map((e) => (e.textContent || '').trim().slice(0, 30)),
  }));
  scalingViolations += (scale.overflow ? 1 : 0) + scale.clipped.length;
  await p.evaluate(() => {
    document.documentElement.style.fontSize = '';
  });
  detail.push({
    screen: name,
    axeViolations: ar.violations.map((v) => ({
      id: v.id,
      impact: v.impact,
      nodes: v.nodes.length,
      targets: v.nodes.slice(0, 3).map((n) => n.target),
    })),
    touchViolations: touch,
    scale,
  });
}
// keyboard: use native buttons, tab through, focus visible
await p.getByRole('button', { name: '用户端首页', exact: true }).click();
const focus = [];
for (let i = 0; i < 6; i++) {
  await p.keyboard.press('Tab');
  focus.push(
    await p.evaluate(() => {
      const e = document.activeElement;
      return e
        ? {
            tag: e.tagName,
            text: (e.textContent || '').trim().slice(0, 20),
            outline: getComputedStyle(e).outlineStyle,
          }
        : null;
    }),
  );
}
// state is not only colour: SLA has text '加急' and active tab has aria-current
await p.getByRole('button', { name: '运营后台工作台', exact: true }).click();
await p.waitForSelector('[data-screen="admin-workbench"]');
const nonColour = await p.evaluate(() => ({
  hasSlaText: [...document.querySelectorAll('.zs-todo.sla')].some((e) =>
    (e.textContent || '').includes('加急'),
  ),
  activeHasAria:
    document.querySelector('.zs-tab.active')?.getAttribute('aria-current') ===
    'page',
}));
const report = {
  tool: 'axe-core via @axe-core/playwright + custom Playwright checks',
  screens: screens.map((s) => s[1]),
  axeViolations,
  touchViolations,
  scalingViolations,
  keyboardFocus: focus,
  nonColour,
  result:
    axeViolations === 0 &&
    touchViolations === 0 &&
    scalingViolations === 0 &&
    nonColour.hasSlaText &&
    nonColour.activeHasAria
      ? 'pass'
      : 'fail',
  detail,
};
fs.mkdirSync(outDir, { recursive: true });
fs.writeFileSync(
  path.join(outDir, 'a11y-report.json'),
  JSON.stringify(report, null, 2),
);
console.log(JSON.stringify(report));
await b.close();
process.exit(report.result === 'pass' ? 0 : 1);
