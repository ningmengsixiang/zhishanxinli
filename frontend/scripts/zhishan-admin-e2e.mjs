/* eslint-disable unicorn/no-await-expression-member */
import { execFileSync } from 'node:child_process';
import fs from 'node:fs';
import path from 'node:path';

import { chromium } from 'playwright';

const outDir =
  process.env.EVD_DIR ||
  path.resolve(import.meta.dirname, '../../docs/99-assets/evidence/EVD-179');
const base = process.env.BASE_URL || 'http://127.0.0.1:5778';
const executablePath =
  process.env.CHROME_PATH ||
  `${process.env.HOME}/Library/Caches/ms-playwright/chromium-1234/chrome-mac-arm64/Google Chrome for Testing.app/Contents/MacOS/Google Chrome for Testing`;
fs.mkdirSync(outDir, { recursive: true });

const checks = [];
const pageErrors = [];
const serverErrors = [];
const shot = async (page, name) => {
  await page.screenshot({ path: path.join(outDir, name), fullPage: false });
};
const check = (name, ok, detail = '') => {
  checks.push({ detail, name, ok: Boolean(ok) });
  if (!ok) throw new Error(`CHECK FAILED: ${name} ${detail}`);
  console.log(`PASS ${name}${detail ? ` — ${detail}` : ''}`);
};

const mysqlBin =
  process.env.MYSQL_BIN ||
  [
    '/opt/homebrew/Cellar/mysql@8.0/8.0.46_2/bin/mysql',
    '/opt/homebrew/bin/mysql',
    '/usr/local/mysql/bin/mysql',
  ].find((p) => fs.existsSync(p));

function sql(query) {
  if (!mysqlBin) return '';
  return execFileSync(
    mysqlBin,
    ['-h127.0.0.1', '-P3307', '-uroot', '-N', 'zhishanxinli', '-e', query],
    { encoding: 'utf8' },
  ).trim();
}

// 清理并重置 QA 夹具（仅本地测试库）
sql(`
DELETE FROM conversation_access_log WHERE request_id IN (SELECT id FROM conversation_access_request WHERE ticket_id IN (SELECT id FROM complaint_ticket WHERE ticket_no LIKE 'QA-TK062-%'));
DELETE FROM conversation_access_request WHERE ticket_id IN (SELECT id FROM complaint_ticket WHERE ticket_no LIKE 'QA-TK062-%');
DELETE FROM ticket_event WHERE ticket_id IN (SELECT id FROM complaint_ticket WHERE ticket_no LIKE 'QA-TK062-%');
DELETE FROM complaint_ticket WHERE ticket_no LIKE 'QA-TK062-%';
DELETE FROM admin_user WHERE login_name = 'qa_tk062';
DELETE FROM admin_role WHERE code = 'QA_TK062';
UPDATE review_task SET status = 'PENDING', assignee_admin_id = NULL, reviewed_at = NULL WHERE id = 7;
UPDATE counselor_product SET status = 'PENDING_REVIEW' WHERE id = 1;
INSERT INTO complaint_ticket (ticket_no,user_id,source_type,order_id,session_id,type,title,content,status,sla_first_response_at,sla_resolve_at,created_at,updated_at)
VALUES ('QA-TK062-001',8,'USER_COMPLAINT',9,2,'SERVICE_ATTITUDE','QA演示工单：咨询师服务态度投诉','用户反馈咨询过程中沟通体验问题，申请平台协助核实并跟进处理。','OPEN',DATE_ADD(NOW(3),INTERVAL 2 HOUR),DATE_ADD(NOW(3),INTERVAL 24 HOUR),NOW(3),NOW(3));
INSERT INTO ticket_event (ticket_id,action,operator_type,operator_id,content,attachments,created_at)
SELECT id,'CREATE','USER',8,'用户提交投诉工单','[]',NOW(3) FROM complaint_ticket WHERE ticket_no='QA-TK062-001';
`);

const browser = await chromium.launch({ headless: true, executablePath });
const context = await browser.newContext({
  acceptDownloads: true,
  viewport: { height: 1000, width: 1440 },
});
const page = await context.newPage();
page.on('pageerror', (e) => pageErrors.push(e.message));
page.on('response', (res) => {
  if (res.status() >= 400 && res.url().includes('/api/admin')) {
    serverErrors.push(`${res.status()} ${res.url()}`);
  }
});

const visibleModal = () => page.locator('.ant-modal-content:visible').last();
const closeModal = async () => {
  const m = visibleModal();
  if (await m.count()) {
    await m.locator('.ant-modal-close').click();
    await page.waitForTimeout(300);
  }
};
const selectIn = async (scope, index, optionText) => {
  await scope.locator('.ant-select').nth(index).click();
  await page.waitForTimeout(200);
  const opt = page
    .locator('.ant-select-dropdown:visible .ant-select-item-option')
    .filter({ hasText: optionText })
    .first();
  if ((await opt.count()) === 0) {
    const holder = page
      .locator('.ant-select-dropdown:visible .rc-virtual-list-holder')
      .first();
    if ((await holder.count()) > 0) {
      await holder.evaluate((el) => {
        el.scrollTop = el.scrollHeight;
      });
      await page.waitForTimeout(300);
    }
  }
  await opt.click();
  await page.waitForTimeout(150);
};
const waitToast = async (text) => {
  await page
    .locator('.ant-message')
    .getByText(text, { exact: false })
    .first()
    .waitFor({ timeout: 6000 });
  await page.waitForTimeout(400);
};

async function login(loginName, password) {
  await page.goto(`${base}/zhishan-admin/login`, { waitUntil: 'networkidle' });
  await page.locator('#admin-login-name').fill(loginName);
  await page.locator('#admin-password').fill(password);
  await page.locator('#admin-captcha').fill('8888');
  await page.locator('button[type=submit]').click();
  await page.waitForURL('**/zhishan-admin/dashboard', { timeout: 8000 });
  await page.waitForLoadState('networkidle');
  await page.waitForTimeout(500);
}

async function logout() {
  await page.getByRole('button', { name: '退出登录' }).click();
  await page.waitForURL('**/zhishan-admin/login', { timeout: 8000 });
  await page.waitForTimeout(400);
}
async function closeAllModals() {
  for (let i = 0; i < 4; i += 1) {
    const modal = visibleModal();
    if ((await modal.count()) === 0) break;
    const closeBtn = modal.locator('.ant-modal-close');
    await closeBtn
      .count()
      .then((n) => (n > 0 ? closeBtn.click() : page.keyboard.press('Escape')));
    await page.waitForTimeout(250);
  }
}

// ============ 1. 登录（错误提示 + 正确登录） ============
await page.goto(`${base}/zhishan-admin/login`, { waitUntil: 'networkidle' });
await shot(page, '01-login.png');
await page.locator('#admin-login-name').fill('admin');
await page.locator('#admin-password').fill('wrong-password');
await page.locator('#admin-captcha').fill('8888');
await page.locator('button[type=submit]').click();
await page.locator('.admin-error').waitFor({ timeout: 5000 });
check(
  '登录失败错误提示',
  (await page.locator('.admin-error').innerText()).length > 0,
  await page.locator('.admin-error').innerText(),
);
await login('admin', 'Admin@123456');
check(
  '管理员登录成功进入工作台',
  page.url().endsWith('/zhishan-admin/dashboard') &&
    (await page.locator('body').innerText()).includes('待办总览'),
);
await shot(page, '02-dashboard.png');

// ============ 2. 数据看板 ============
await page.goto(`${base}/zhishan-admin/analytics`, {
  waitUntil: 'networkidle',
});
await page.waitForTimeout(800);
let txt = await page.locator('body').innerText();
check(
  '数据看板渲染指标与看板',
  txt.includes('经营指标总览') && txt.includes('GMV'),
);
check('数据看板无后端错误提示', !(await page.locator('.admin-error').count()));
await shot(page, '03-analytics.png');

// ============ 3. 账号与权限：创建角色 -> 编辑权限 -> 创建管理员 -> 禁用/启用 ============
await page.goto(`${base}/zhishan-admin/accounts`, { waitUntil: 'networkidle' });
await page.waitForTimeout(500);
await page.getByRole('button', { name: '新建管理员' }).click();
await page.waitForTimeout(400);
check(
  '新建管理员弹窗自动加载角色选项',
  (await visibleModal().locator('.ant-select').count()) > 0,
);
await selectIn(visibleModal(), 0, 'OPERATOR');
await closeModal();

await page.getByRole('button', { name: '角色与权限' }).click();
await page.waitForTimeout(700);
await page.getByRole('button', { name: /新建角色/ }).click();
let m = visibleModal();
await m.getByPlaceholder('如 AUDITOR').fill('QA_TK062');
await m.getByPlaceholder('如 审计专员').fill('QA验收角色');
for (const perm of [
  'DASHBOARD_READ',
  'ORDER_READ',
  'TICKET_READ',
  'TICKET_WRITE',
  'CONFIG_READ',
]) {
  await m
    .locator(`xpath=.//label[normalize-space(.)='${perm}']//input`)
    .check();
}
await m.getByRole('button', { name: '确 认' }).click();
await waitToast('角色已创建');

// 编辑权限追加 REFUND_REVIEW / ACCESS_REVIEW / CONFIG_REVIEW
const roleRow = page.locator('tr', { hasText: 'QA_TK062' }).first();
await roleRow.getByText('编辑权限').click();
m = visibleModal();
for (const perm of ['REFUND_REVIEW', 'ACCESS_REVIEW', 'CONFIG_REVIEW']) {
  await m
    .locator(`xpath=.//label[normalize-space(.)='${perm}']//input`)
    .check();
}
await m.getByRole('button', { name: '确 认' }).click();
await waitToast('角色权限已更新');
check(
  '角色创建与权限编辑成功',
  (await page.locator('tr', { hasText: 'QA_TK062' }).count()) > 0,
);

await page.getByRole('button', { name: '管理员账号' }).click();
await page.waitForTimeout(600);
await page.getByRole('button', { name: '新建管理员' }).click();
m = visibleModal();
await m.getByPlaceholder('如 operator02').fill('qa_tk062');
await m.getByPlaceholder('显示名称').fill('QA验收员');
await m.getByPlaceholder('至少 8 位').fill('Qa@123456');
await selectIn(m, 0, 'QA验收角色 (QA_TK062)');
await m.getByRole('button', { name: '确 认' }).click();
await waitToast('管理员已创建');
let adminRow = page.locator('tr', { hasText: 'qa_tk062' }).first();
check('新建管理员成功', (await adminRow.count()) > 0);
await adminRow.getByText('禁用账号').click();
m = visibleModal();
await m.getByPlaceholder('请输入操作原因').fill('TK-062 验收临时禁用');
await m.getByRole('button', { name: '确 认' }).click();
await waitToast('状态已更新');
await page.waitForTimeout(500);
adminRow = page.locator('tr', { hasText: 'qa_tk062' }).first();
check('禁用管理员成功', (await adminRow.innerText()).includes('启用账号'));
await adminRow.getByText('启用账号').click();
m = visibleModal();
await m.getByPlaceholder('请输入操作原因').fill('TK-062 验收恢复启用');
await m.getByRole('button', { name: '确 认' }).click();
await waitToast('状态已更新');
await page.waitForTimeout(500);
adminRow = page.locator('tr', { hasText: 'qa_tk062' }).first();
check('启用管理员成功', (await adminRow.innerText()).includes('禁用账号'));
await shot(page, '04-accounts.png');

// ============ 4. 用户管理：列表、详情、冻结/解冻 ============
await page.goto(`${base}/zhishan-admin/users`, { waitUntil: 'networkidle' });
await page.waitForTimeout(600);
txt = await page.locator('body').innerText();
check('用户列表加载', /用户列表（共 \d+ 人）/.test(txt));
const activeUserRow = page
  .locator('tbody tr')
  .filter({ has: page.locator('button', { hasText: /^冻结$/ }) })
  .first();
const userRowText = await activeUserRow.innerText();
const userIdMatch = userRowText.match(/ID\s+(\d+)/);
const targetUserId = userIdMatch ? userIdMatch[1] : '';
await activeUserRow.getByText('查看详情').click();
await page.waitForTimeout(600);
check(
  '用户详情弹窗加载',
  (await visibleModal().innerText()).includes('用户详情') &&
    (await visibleModal().innerText()).includes('订单'),
);
await closeModal();
let row = page.locator('tr', { hasText: `ID ${targetUserId}` }).first();
await row.getByText('冻结').click();
m = visibleModal();
await m.getByPlaceholder('请输入原因码').fill('QA_TEST');
await m.getByPlaceholder('请填写具体原因说明').fill('TK-062 验收临时冻结');
await m.getByRole('button', { name: '确 认' }).click();
await waitToast('用户已冻结');
await page.waitForTimeout(500);
row = page.locator('tr', { hasText: `ID ${targetUserId}` }).first();
check('用户冻结成功', (await row.innerText()).includes('解冻'));
await row.getByText('解冻').click();
m = visibleModal();
await m.getByPlaceholder('请输入原因码').fill('QA_TEST');
await m.getByPlaceholder('请填写具体原因说明').fill('TK-062 验收恢复解冻');
await m.getByRole('button', { name: '确 认' }).click();
await waitToast('用户已解冻');
await page.waitForTimeout(500);
row = page.locator('tr', { hasText: `ID ${targetUserId}` }).first();
check('用户解冻成功', (await row.innerText()).includes('冻结'));
await shot(page, '05-users.png');

// ============ 5. 咨询师管理：详情 7 tabs、账号管控限制/解除 ============
await page.goto(`${base}/zhishan-admin/counselors`, {
  waitUntil: 'networkidle',
});
await page.waitForTimeout(600);
const counselorRow = page
  .locator('tbody tr')
  .filter({ hasText: '查看详情' })
  .first();
const counselorIdMatch = (await counselorRow.innerText()).match(/ID\s+(\d+)/);
const targetCounselorId = counselorIdMatch ? counselorIdMatch[1] : '';
await counselorRow.getByText('查看详情').click();
await page.waitForTimeout(600);
const modalText = await visibleModal().innerText();
check(
  '咨询师详情加载',
  modalText.includes('咨询师详情') && modalText.includes('基础信息'),
);
for (const tabLabel of [
  '证件资质',
  '资料条目',
  '商品服务',
  '订单记录',
  '评价记录',
  '钱包流水',
]) {
  const tabBtn = visibleModal()
    .locator('.admin-tab')
    .filter({ hasText: tabLabel })
    .first();
  if (await tabBtn.count()) {
    await tabBtn.click();
    await page.waitForTimeout(150);
  }
}
check(
  '咨询师详情 tabs 可切换',
  (await visibleModal().locator('.admin-tab').count()) >= 6,
);
await closeModal();
row = page.locator('tr', { hasText: `ID ${targetCounselorId}` }).first();
await row.getByText('账号管控').click();
m = visibleModal();
await selectIn(m, 0, '限制接单');
await m.getByPlaceholder('如 VIOLATION / RISK').fill('QA_TEST');
await m.getByPlaceholder('请填写具体原因说明').fill('TK-062 验收临时限制');
await m.getByRole('button', { name: '确 认' }).click();
await waitToast('账号状态已更新');
await page.waitForTimeout(500);
row = page.locator('tr', { hasText: `ID ${targetCounselorId}` }).first();
check('咨询师限制接单成功', (await row.innerText()).includes('限制'));
await row.getByText('账号管控').click();
m = visibleModal();
await selectIn(m, 0, '解除限制');
await m.getByPlaceholder('如 VIOLATION / RISK').fill('QA_TEST');
await m.getByPlaceholder('请填写具体原因说明').fill('TK-062 验收解除限制');
await m.getByRole('button', { name: '确 认' }).click();
await waitToast('账号状态已更新');
await page.waitForTimeout(500);
row = page.locator('tr', { hasText: `ID ${targetCounselorId}` }).first();
check('咨询师解除限制成功', !(await row.innerText()).includes('限制中'));
await shot(page, '06-counselors.png');

// ============ 6. 认证资料审核 / 商品审核 ============
await page.goto(`${base}/zhishan-admin/reviews`, { waitUntil: 'networkidle' });
await page.waitForTimeout(500);
check(
  '认证审核队列加载无错误',
  (await page.locator('body').innerText()).includes('认证与资料审核队列') &&
    !(await page.locator('.admin-error').count()),
);

await page.goto(`${base}/zhishan-admin/product-review`, {
  waitUntil: 'networkidle',
});
await page.waitForTimeout(600);
const productRow = page
  .locator('tbody tr')
  .filter({ hasText: 'PENDING' })
  .first();
if (await productRow.count()) {
  const productTitle = (
    await productRow.locator('td').first().innerText()
  ).split('\n')[0];
  await productRow.getByText('查看并审核').click();
  await page.waitForTimeout(700);
  m = visibleModal();
  check('商品审核详情加载', (await m.innerText()).includes('审核操作'));
  await m.getByRole('button', { name: /^通 过$|^通过$/ }).click();
  await m.getByRole('button', { name: /确认通过/ }).click();
  await waitToast('已通过审核');
  await page.waitForTimeout(500);
  check(
    '商品审核通过成功',
    (await m.innerText()).includes('APPROVED') ||
      (await m.innerText()).includes('已通过'),
  );
  await closeModal();
  const refreshedRow = page
    .locator('tbody tr', { hasText: productTitle })
    .first();
  if (await refreshedRow.count()) {
    await refreshedRow.getByText('查看 / 下架').click();
    await page.waitForTimeout(600);
    m = visibleModal();
    await m.getByRole('button', { name: '强制下架该商品' }).click();
    check(
      '商品强制下架二次确认面板可展开',
      (await m.innerText()).includes('二次确认下架'),
    );
    await m.getByRole('button', { name: /取\s*消/ }).click();
    await closeModal();
  } else {
    await page.waitForTimeout(300);
  }
} else {
  check('商品审核队列存在待审核商品', false);
}
await shot(page, '07-product-review.png');

// ============ 7. 内容与运营位 ============
await page.goto(`${base}/zhishan-admin/catalog`, { waitUntil: 'networkidle' });
await page.waitForTimeout(600);
check(
  '运营位列表加载',
  (await page.locator('body').innerText()).includes('首页运营位配置'),
);
await page
  .locator('tbody tr')
  .filter({ hasText: '编辑' })
  .first()
  .getByText('编辑')
  .click();
await page.waitForTimeout(500);
m = visibleModal();
check(
  '运营位编辑弹窗加载',
  (await m.innerText()).includes('编辑运营位') &&
    (await m.locator('input').count()) > 0,
);
await m.getByRole('button', { name: '确 认' }).click();
await waitToast('运营位已更新');
await shot(page, '08-catalog-slots.png');

await page.getByRole('button', { name: '百科内容' }).click();
await page.waitForTimeout(800);
const publishedRow = page
  .locator('tbody tr')
  .filter({ hasText: '已发布' })
  .first();
check('百科内容列表加载', (await publishedRow.count()) > 0);
const contentTitle = (
  await publishedRow.locator('td').first().innerText()
).split('\n')[0];
await publishedRow.getByText('下架').click();
m = visibleModal();
await m.getByPlaceholder('请填写操作原因').fill('TK-062 验收下架后恢复');
await m.getByRole('button', { name: '确 认' }).click();
await waitToast('操作成功');
await page.waitForTimeout(700);
let contentRow = page.locator('tbody tr', { hasText: contentTitle }).first();
check(
  '内容下架成功',
  (await contentRow.innerText()).includes('OFFLINE') ||
    (await contentRow.innerText()).includes('已下架'),
);
await contentRow.getByText('发布').click();
m = visibleModal();
await m.getByRole('button', { name: '确 认' }).click();
await waitToast('操作成功');
await page.waitForTimeout(700);
contentRow = page.locator('tbody tr', { hasText: contentTitle }).first();
check(
  '内容重新发布成功',
  (await contentRow.innerText()).includes('PUBLISHED') ||
    (await contentRow.innerText()).includes('已发布'),
);
await page.getByRole('button', { name: '测评管理' }).click();
await page.waitForTimeout(700);
check(
  '测评管理列表加载',
  (await page.locator('tbody tr').count()) > 0 &&
    !(await page.locator('.admin-error').count()),
);
await shot(page, '09-catalog-assessments.png');

// ============ 8. 订单与退款（同人复核拦截 + 第二管理员复核） ============
const refundPick = sql(`
SELECT CONCAT(o.id, ':', FLOOR(o.paid_amount_cent / 2)) FROM service_order o
WHERE o.paid_at IS NOT NULL AND o.paid_amount_cent >= 2000
  AND o.status NOT IN ('REFUNDED','PENDING_PAY','CANCELED')
  AND o.paid_amount_cent - COALESCE((SELECT SUM(r.amount_cent) FROM refund_order r WHERE r.order_id=o.id AND r.status='REFUNDED'),0) >= FLOOR(o.paid_amount_cent / 2)
  AND NOT EXISTS (SELECT 1 FROM refund_order r WHERE r.order_id=o.id AND r.status IN ('PENDING_REVIEW','APPROVED'))
ORDER BY o.id LIMIT 1
`);
const [refundOrderId, refundAmountCent] = refundPick.split(':');
const refundAmountYuan = (Number(refundAmountCent || 0) / 100).toFixed(2);
check(
  '存在可退款订单夹具',
  Boolean(refundOrderId && refundAmountCent),
  `订单 ${refundOrderId} 部分退款 ${refundAmountYuan} 元（触发双人复核）`,
);
await page.goto(`${base}/zhishan-admin/orders?id=${refundOrderId}`, {
  waitUntil: 'networkidle',
});
await page.waitForTimeout(800);
m = visibleModal();
check(
  '订单详情弹窗加载',
  (await m.innerText()).includes('订单详情') &&
    (await m.innerText()).includes('退款记录'),
);
await m.getByRole('button', { name: '发起退款 / 仲裁' }).click();
await page.waitForTimeout(400);
m = visibleModal();
await selectIn(m, 1, '部分退款 (PARTIAL)');
await m.getByPlaceholder('如 100.00').fill(refundAmountYuan);
await m.getByPlaceholder('请填写退款原因').fill('TK-062 验收部分退款');
await m.getByRole('button', { name: '确 认' }).click();
await waitToast('退款申请已发起，待复核');
await page.waitForTimeout(700);
m = visibleModal();
const pendingRefundButtons = await m
  .getByRole('button', { name: /复\s*核/ })
  .count();
check(
  '退款申请列表出现待复核',
  pendingRefundButtons > 0 && (await m.innerText()).includes('双人复核'),
  `复核按钮 ${pendingRefundButtons}`,
);
await shot(page, '10-orders-refund-apply.png');
await m
  .getByRole('button', { name: /复\s*核/ })
  .first()
  .click();
await page.waitForTimeout(400);
m = visibleModal();
await m.getByRole('button', { name: '确 认' }).click();
await waitToast('发起人不可自行复核该退款');
const refundStatusAfterSelf = sql(
  `SELECT status FROM refund_order WHERE order_id = ${refundOrderId} ORDER BY id DESC LIMIT 1`,
);
check(
  '同人复核被拦截且退款仍待复核',
  refundStatusAfterSelf === 'PENDING_REVIEW',
  refundStatusAfterSelf,
);
await closeAllModals();
await logout();
await login('qa_tk062', 'Qa@123456');
await page.goto(`${base}/zhishan-admin/orders?id=${refundOrderId}`, {
  waitUntil: 'networkidle',
});
await page.waitForTimeout(800);
m = visibleModal();
await m
  .getByRole('button', { name: /复\s*核/ })
  .first()
  .click();
await page.waitForTimeout(400);
m = visibleModal();
await m.getByRole('button', { name: '确 认' }).click();
await waitToast('退款复核已提交');
await page.waitForTimeout(800);
const refundStatusAfterReview = sql(
  `SELECT status FROM refund_order WHERE order_id = ${refundOrderId} ORDER BY id DESC LIMIT 1`,
);
check(
  '退款复核通过并已退回',
  refundStatusAfterReview === 'REFUNDED',
  refundStatusAfterReview,
);
await shot(page, '11-orders-refund-approved.png');
await closeAllModals();
await logout();
await login('admin', 'Admin@123456');

// ============ 9. 派单监管 ============
await page.goto(`${base}/zhishan-admin/dispatch`, {
  waitUntil: 'networkidle',
});
await page.waitForTimeout(700);
txt = await page.locator('body').innerText();
check(
  '派单监管列表加载',
  txt.includes('派单记录与异常监管') &&
    /共 \d+ 条/.test(txt) &&
    !(await page.locator('.admin-error').count()),
);
await shot(page, '12-dispatch.png');

// ============ 10. 工单与调阅（接单/回复/办结/调阅申请 -> 第二管理员审批 -> 调阅会话 -> 关闭） ============
await page.goto(`${base}/zhishan-admin/tickets`, {
  waitUntil: 'networkidle',
});
await page.waitForTimeout(700);
let ticketRow = page
  .locator('tbody tr')
  .filter({ hasText: 'QA-TK062-001' })
  .first();
check('验收工单列表加载', (await ticketRow.count()) > 0);
await ticketRow.getByText('查看 / 处理').click();
await page.waitForTimeout(600);
m = visibleModal();
check(
  '工单详情加载',
  (await m.innerText()).includes('工单详情') &&
    (await m.innerText()).includes('会话调阅申请'),
);
await m.getByRole('button', { name: /接\s*单/ }).click();
await waitToast('工单处理成功');
await page.waitForTimeout(700);
m = visibleModal();
await m
  .getByPlaceholder('输入给用户的回复')
  .fill('已收到您的反馈，我们将联系您核实处理。');
await m.getByRole('button', { name: '发送回复' }).click();
await waitToast('工单处理成功');
await page.waitForTimeout(600);
m = visibleModal();
await m
  .getByPlaceholder('办结/驳回必填结论；关闭必填原因')
  .fill('已核实用户反馈并完成沟通');
await m
  .getByPlaceholder('记录本次处理经过')
  .fill('已联系用户说明处理进展并达成一致');
await m.getByRole('button', { name: '办结（解决）' }).click();
await waitToast('工单处理成功');
await page.waitForTimeout(700);
m = visibleModal();
check(
  '工单接单、回复并办结',
  (await m.innerText()).includes('已解决') ||
    (await m.innerText()).includes('RESOLVED'),
);
await m
  .getByPlaceholder('请说明调阅必要性')
  .fill('核实用户反馈的服务过程，需查看关联订单会话记录');
await m.getByRole('button', { name: '提交调阅申请' }).click();
await waitToast('调阅申请已提交：');
await page.waitForTimeout(600);
m = visibleModal();
const accessChip = await m
  .locator('.admin-chip', { hasText: '已提交：' })
  .first()
  .innerText();
const reqIdMatch = accessChip.match(/ID\s*(\d+)/);
const reqNoMatch = accessChip.match(/AR\w+/);
check(
  '会话调阅申请已提交',
  Boolean(reqIdMatch && reqNoMatch),
  accessChip.replaceAll(/\s+/g, ' '),
);
const accessRequestId = reqIdMatch[1];
const accessRequestNo = reqNoMatch[0];
const ticketSessionId = sql(
  "SELECT session_id FROM complaint_ticket WHERE ticket_no='QA-TK062-001'",
);
await shot(page, '13-tickets-access-apply.png');
await closeAllModals();

await logout();
await login('qa_tk062', 'Qa@123456');
await page.goto(`${base}/zhishan-admin/tickets`, {
  waitUntil: 'networkidle',
});
await page.waitForTimeout(700);
await page.getByRole('button', { name: '调阅审批' }).click();
await page.waitForTimeout(400);
m = visibleModal();
await m.getByPlaceholder('输入申请 ID / 申请编号').fill(accessRequestId);
await m.getByPlaceholder('驳回须填写原因').fill('同意调阅，用于核实工单处理');
await m.getByRole('button', { name: '确 认' }).click();
await waitToast('调阅申请已批准');
await shot(page, '14-tickets-access-approved.png');
await closeAllModals();
await logout();
await login('admin', 'Admin@123456');

await page.goto(`${base}/zhishan-admin/tickets`, {
  waitUntil: 'networkidle',
});
await page.waitForTimeout(700);
await page.getByRole('button', { name: '查看调阅会话' }).click();
await page.waitForTimeout(400);
m = visibleModal();
await m.getByPlaceholder('申请 ID / 编号').fill(accessRequestId);
await m.getByPlaceholder('会话 ID').fill(ticketSessionId);
await m.getByRole('button', { name: '加载消息' }).click();
await m
  .locator('.admin-muted', { hasText: '只读水印' })
  .first()
  .waitFor({ timeout: 8000 });
await page.waitForTimeout(500);
const accessViewText = await m.innerText();
const msgCount = await m.locator('.admin-list-item').count();
check(
  '只读调阅会话加载含水印消息',
  accessViewText.includes('只读水印') && msgCount > 0,
  `${accessRequestNo} 消息块 ${msgCount}`,
);
await shot(page, '15-tickets-access-view.png');
await closeAllModals();

ticketRow = page
  .locator('tbody tr')
  .filter({ hasText: 'QA-TK062-001' })
  .first();
await ticketRow.getByText('查看 / 处理').click();
await page.waitForTimeout(600);
m = visibleModal();
await m
  .getByPlaceholder('办结/驳回必填结论；关闭必填原因')
  .fill('调阅核实完成，关闭工单');
await m.getByPlaceholder('记录本次处理经过').fill('已核实会话记录并完成回复');
await m.getByRole('button', { name: '关闭工单' }).click();
await waitToast('工单处理成功');
await page.waitForTimeout(700);
m = visibleModal();
check(
  '工单关闭成功',
  (await m.innerText()).includes('工单已关闭，不可继续操作。'),
);
const ticketStatus = sql(
  "SELECT status FROM complaint_ticket WHERE ticket_no='QA-TK062-001'",
);
check('工单状态落库 CLOSED', ticketStatus === 'CLOSED', ticketStatus);
await shot(page, '16-tickets-closed.png');
await closeAllModals();

// ============ 11. 财务：提现列表/详情、对账、受控导出 + 下载 ============
await page.goto(`${base}/zhishan-admin/finance`, {
  waitUntil: 'networkidle',
});
await page.waitForTimeout(800);
txt = await page.locator('body').innerText();
check('提现审核列表加载', /提现审核（共 \d+ 笔）/.test(txt));
await page
  .locator('tbody tr')
  .filter({ hasText: '详情' })
  .first()
  .getByText('详情')
  .click();
await page.waitForTimeout(600);
m = visibleModal();
check('提现详情弹窗加载', (await m.innerText()).includes('提现详情'));
await closeAllModals();
await shot(page, '17-finance-withdrawals.png');

await page.locator('.admin-tab', { hasText: '财务对账' }).click();
await page.waitForTimeout(900);
txt = await page.locator('body').innerText();
check('财务对账查询渲染', txt.includes('对账汇总') && txt.includes('对账批次'));
await shot(page, '18-finance-reconciliation.png');

await page.locator('.admin-tab', { hasText: '受控导出' }).click();
await page.waitForTimeout(400);
await page
  .getByPlaceholder('请填写导出用途与必要性')
  .fill('TK-062 验收运营数据导出');
await page.getByRole('button', { name: '生成受控导出' }).click();
await waitToast('受控导出已生成并记录审计');
await page.waitForTimeout(500);
txt = await page.locator('body').innerText();
check(
  '受控导出生成并显示任务信息',
  txt.includes('任务号') && txt.includes('文件名') && txt.includes('水印'),
);
const [download] = await Promise.all([
  page.waitForEvent('download', { timeout: 8000 }),
  page.getByRole('button', { name: '下载 CSV 文件' }).click(),
]);
const csvPath = path.join(outDir, 'TK062-export.csv');
await download.saveAs(csvPath);
check(
  '受控导出 CSV 下载成功',
  fs.existsSync(csvPath) && fs.statSync(csvPath).size > 0,
  `bytes=${fs.existsSync(csvPath) ? fs.statSync(csvPath).size : 0}`,
);
await shot(page, '19-finance-export.png');

// ============ 12. 营销（优惠券占位） ============
await page.goto(`${base}/zhishan-admin/marketing`, {
  waitUntil: 'networkidle',
});
await page.waitForTimeout(700);
txt = await page.locator('body').innerText();
check(
  '营销占位页加载',
  txt.includes('优惠券 / 红包（占位，本期不启用）') &&
    txt.includes('券名称') &&
    txt.includes('每人限领'),
);
await shot(page, '20-marketing.png');

// ============ 13. 系统配置：草稿 -> 提交复核 -> 第二管理员复核 -> 回滚 ============
await page.goto(`${base}/zhishan-admin/config`, {
  waitUntil: 'networkidle',
});
await page.waitForTimeout(800);
await page.getByPlaceholder('搜索配置键 / 名称').fill('access.expire_hours');
await page.waitForTimeout(300);
let cfgRow = page
  .locator('tbody tr')
  .filter({ hasText: 'access.expire_hours' })
  .first();
check(
  '系统配置列表加载并定位涉敏配置',
  (await cfgRow.count()) > 0 && (await cfgRow.innerText()).includes('需复核'),
);
await cfgRow.getByText('改草稿').click();
await page.waitForTimeout(400);
m = visibleModal();
await m.getByPlaceholder('请输入新值').fill('25');
await m.getByPlaceholder('请填写修改原因').fill('TK-062 验收调整访问有效期');
await m.getByRole('button', { name: '确 认' }).click();
await waitToast('草稿已保存，尚未影响线上值');
await page.waitForTimeout(700);
cfgRow = page
  .locator('tbody tr')
  .filter({ hasText: 'access.expire_hours' })
  .first();
await cfgRow.getByText('提交发布').click();
await page.waitForTimeout(400);
m = visibleModal();
await m.getByPlaceholder('请填写提交/复核原因').fill('TK-062 验收提交配置复核');
await m.getByRole('button', { name: '确 认' }).click();
await waitToast('已提交复核');
await page.waitForTimeout(800);
cfgRow = page
  .locator('tbody tr')
  .filter({ hasText: 'access.expire_hours' })
  .first();
check(
  '涉敏配置提交进入待复核且线上值未变',
  (await cfgRow.locator('button', { hasText: /^复核$/ }).count()) > 0 &&
    sql(
      "SELECT value FROM config_item WHERE config_key='access.expire_hours'",
    ) === '24',
);
await shot(page, '21-config-pending-review.png');

await logout();
await login('qa_tk062', 'Qa@123456');
await page.goto(`${base}/zhishan-admin/config`, {
  waitUntil: 'networkidle',
});
await page.waitForTimeout(800);
await page.getByPlaceholder('搜索配置键 / 名称').fill('access.expire_hours');
await page.waitForTimeout(300);
cfgRow = page
  .locator('tbody tr')
  .filter({ hasText: 'access.expire_hours' })
  .first();
await cfgRow.locator('button', { hasText: /^复核$/ }).click();
await page.waitForTimeout(400);
m = visibleModal();
await m.getByPlaceholder('请填写提交/复核原因').fill('TK-062 验收复核通过');
await m.getByRole('button', { name: '确 认' }).click();
await waitToast('配置操作成功');
await page.waitForTimeout(800);
const cfgValueAfterApprove = sql(
  "SELECT value FROM config_item WHERE config_key='access.expire_hours'",
);
check(
  '复核通过后配置生效为 25',
  cfgValueAfterApprove === '25',
  cfgValueAfterApprove,
);
await shot(page, '22-config-approved.png');

await logout();
await login('admin', 'Admin@123456');
await page.goto(`${base}/zhishan-admin/config`, {
  waitUntil: 'networkidle',
});
await page.waitForTimeout(800);
await page.getByPlaceholder('搜索配置键 / 名称').fill('access.expire_hours');
await page.waitForTimeout(300);
cfgRow = page
  .locator('tbody tr')
  .filter({ hasText: 'access.expire_hours' })
  .first();
await cfgRow.getByText('版本').click();
await page.waitForTimeout(600);
m = visibleModal();
await m.getByRole('button', { name: '回滚到此版本' }).first().click();
await page.waitForTimeout(400);
m = visibleModal();
await m.getByPlaceholder('请填写回滚原因').fill('TK-062 验收回滚至 V1');
await m.getByRole('button', { name: '确 认' }).click();
await waitToast('配置已回滚为新版本');
await page.waitForTimeout(900);
const cfgValueAfterRollback = sql(
  "SELECT value FROM config_item WHERE config_key='access.expire_hours'",
);
check(
  '配置回滚恢复为 24',
  cfgValueAfterRollback === '24',
  cfgValueAfterRollback,
);
await closeAllModals();
await shot(page, '23-config-rollback.png');

// ============ 14. 审计日志：筛选/详情 + 关键动作落库 ============
await page.goto(`${base}/zhishan-admin/audit`, {
  waitUntil: 'networkidle',
});
await page.waitForTimeout(800);
txt = await page.locator('body').innerText();
check('审计日志列表加载', txt.includes('审计日志') && /共 \d+ 条/.test(txt));
await selectIn(page.locator('.admin-toolbar').first(), 0, 'CONFIG_ROLLBACK');
await page.waitForTimeout(900);
txt = await page.locator('body').innerText();
check('审计日志按 CONFIG_ROLLBACK 筛选命中', txt.includes('CONFIG_ROLLBACK'));
const auditRow = page
  .locator('tbody tr')
  .filter({ hasText: 'CONFIG_ROLLBACK' })
  .first();
await auditRow.getByText('查看').click();
await page.waitForTimeout(500);
m = visibleModal();
check(
  '审计详情展示变更明细',
  (await m.innerText()).includes('审计详情') &&
    (await m.innerText()).includes('变更明细'),
);
await closeAllModals();
await shot(page, '24-audit.png');

const actionRows = sql(`
SELECT CONCAT(action, ':', COUNT(*)) FROM admin_audit_log
WHERE created_at >= DATE_SUB(NOW(), INTERVAL 2 HOUR)
GROUP BY action ORDER BY action
`);
const auditSummary = Object.fromEntries(
  actionRows
    .split('\n')
    .filter(Boolean)
    .map((line) => {
      const [action, count] = line.split(':');
      return [action, Number(count)];
    }),
);
const expectedActions = [
  'CONTENT_STATUS',
  'COUNSELOR_RESTRICT',
  'EXPORT',
  'ACCESS_APPLY',
  'ACCESS_REVIEW',
  'ACCESS_VIEW',
  'CONFIG_PUBLISH',
  'CONFIG_ROLLBACK',
  'REFUND_APPLY',
  'REFUND_REVIEW',
  'REVIEW_APPROVE',
  'TICKET_ACTION',
  'USER_FREEZE',
  'USER_UNFREEZE',
];
const missingActions = expectedActions.filter((a) => !auditSummary[a]);
check(
  '关键审计动作全部落库',
  missingActions.length === 0,
  missingActions.length > 0
    ? `缺失 ${missingActions.join(',')}`
    : JSON.stringify(auditSummary),
);

const unexpectedServerErrors = serverErrors.filter(
  (e) =>
    !(
      e.startsWith('403 ') &&
      (e.includes('/api/admin/auth/login') || e.includes('/api/admin/refunds/'))
    ),
);
const report = {
  accessRequestId,
  accessRequestNo,
  auditSummary,
  checks,
  csvPath,
  finishedAt: new Date().toISOString(),
  pageErrors,
  refundOrderId,
  serverErrors,
  unexpectedServerErrors,
};
fs.writeFileSync(
  path.join(outDir, 'TK062-report.json'),
  JSON.stringify(report, null, 2),
);
check(
  '全程无未预期页面错误',
  pageErrors.length === 0,
  JSON.stringify(pageErrors),
);
check(
  '全程无未预期接口错误',
  unexpectedServerErrors.length === 0,
  JSON.stringify(unexpectedServerErrors),
);
console.log(
  'ALL DONE',
  checks.length,
  'pageErrors',
  pageErrors.length,
  'serverErrors',
  serverErrors,
  'unexpected',
  unexpectedServerErrors,
);
await browser.close();
