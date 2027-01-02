const { solarToLunarDay } = require('./lunar');

const WEEK_CN = ['周日', '周一', '周二', '周三', '周四', '周五', '周六'];

function pad2(n) { return n < 10 ? `0${n}` : `${n}`; }

function statusBarHeight() {
  try {
    const info = wx.getWindowInfo ? wx.getWindowInfo() : wx.getSystemInfoSync();
    if (info && info.statusBarHeight) return info.statusBarHeight;
  } catch (e) { /* 保持默认 */ }
  return 20;
}

function usableAvatar(url) {
  if (!url || typeof url !== 'string') return '/assets/counselor/default-avatar.png';
  if (!/^https?:\/\//i.test(url)) return url;
  if (/example\.com/i.test(url)) return '/assets/counselor/default-avatar.png';
  return url;
}

function yuan(cent) {
  return (Number(cent || 0) / 100).toFixed(2);
}

function yuanPlain(cent) {
  const n = Number(cent || 0) / 100;
  return Number.isInteger(n) ? String(n) : n.toFixed(2);
}

function parseDateLocal(dateStr) {
  if (!dateStr) return null;
  const m = String(dateStr).match(/^(\d{4})-(\d{2})-(\d{2})/);
  if (!m) return null;
  return new Date(Number(m[1]), Number(m[2]) - 1, Number(m[3]));
}

function dateStrOf(d) {
  return `${d.getFullYear()}-${pad2(d.getMonth() + 1)}-${pad2(d.getDate())}`;
}

function todayStr() { return dateStrOf(new Date()); }

function parseTime(value) {
  if (!value) return null;
  if (value instanceof Date) return value;
  const s = String(value);
  if (/^\d{4}-\d{2}-\d{2}T/.test(s) || /^\d{4}-\d{2}-\d{2} \d{2}:\d{2}/.test(s)) {
    const d = new Date(s.replace(' ', 'T'));
    if (!isNaN(d.getTime())) return d;
  }
  if (/^\d{4}-\d{2}-\d{2}$/.test(s)) return parseDateLocal(s);
  return null;
}

function fmtDateTime(value) {
  const d = parseTime(value);
  if (!d) return '';
  return `${d.getFullYear()}.${pad2(d.getMonth() + 1)}.${pad2(d.getDate())} ${pad2(d.getHours())}:${pad2(d.getMinutes())}`;
}

function fmtDate(value) {
  const d = parseTime(value);
  if (!d) return '';
  return `${d.getFullYear()}-${pad2(d.getMonth() + 1)}-${pad2(d.getDate())}`;
}

function fmtShortDate(value) {
  const d = parseTime(value);
  if (!d) return '';
  return `${pad2(d.getMonth() + 1)}月${pad2(d.getDate())}日`;
}

function fmtMonthDay(value) {
  const d = parseTime(value);
  if (!d) return '';
  return `${pad2(d.getMonth() + 1)}月${pad2(d.getDate())}日 ${WEEK_CN[d.getDay()]}`;
}

function fmtMonthDayHm(value) {
  const d = parseTime(value);
  if (!d) return '';
  return `${pad2(d.getMonth() + 1)}月${pad2(d.getDate())}日 ${WEEK_CN[d.getDay()]} ${pad2(d.getHours())}:${pad2(d.getMinutes())}`;
}

function fmtMdHm(value) {
  const d = parseTime(value);
  if (!d) return '';
  return `${pad2(d.getMonth() + 1)}-${pad2(d.getDate())} ${pad2(d.getHours())}:${pad2(d.getMinutes())}`;
}

function fmtTime(value) {
  const d = parseTime(value);
  if (!d) return '';
  return `${pad2(d.getHours())}:${pad2(d.getMinutes())}`;
}

function dateCn(value) {
  const d = parseDateLocal(value) || parseTime(value);
  if (!d) return '';
  return `${pad2(d.getMonth() + 1)}月${pad2(d.getDate())}号 ${WEEK_CN[d.getDay()]}`;
}

function weekdayCN(value) {
  const d = parseTime(value);
  return d ? WEEK_CN[d.getDay()] : '';
}

function hmMinutes(hm) {
  const [h, m] = String(hm || '0:0').split(':').map(Number);
  return (h || 0) * 60 + (m || 0);
}

function durationText(start, end) {
  const mins = hmMinutes(end) - hmMinutes(start);
  if (mins <= 0) return '';
  const h = mins / 60;
  return Number.isInteger(h) ? `${h}小时` : `${h.toFixed(1)}小时`;
}

function monthKey(year, month) { return `${year}-${pad2(month)}`; }

function buildCalendar(year, month) {
  const first = new Date(year, month - 1, 1);
  const startOffset = (first.getDay() + 6) % 7; // 周一为第一列
  const totals = new Date(year, month, 0).getDate();
  const today = todayStr();
  const cells = [];
  for (let i = 0; i < 42; i++) {
    const day = i - startOffset + 1;
    if (day < 1 || day > totals) {
      cells.push({ key: `e${i}`, empty: true });
      continue;
    }
    const ds = `${year}-${pad2(month)}-${pad2(day)}`;
    cells.push({
      key: ds,
      empty: false,
      day,
      date: ds,
      lunar: solarToLunarDay(year, month, day),
      isToday: ds === today
    });
  }
  return cells;
}

function goBack(fallback) {
  const pages = getCurrentPages();
  if (pages.length > 1) {
    wx.navigateBack();
    return;
  }
  wx.redirectTo({ url: fallback || '/pages/counselor-workbench/counselor-workbench' });
}

function switchCounselorTab(tab, current) {
  if (tab === current) return;
  const urls = {
    work: '/pages/counselor-workbench/counselor-workbench',
    message: '/pages/counselor-messages/counselor-messages',
    schedule: '/pages/counselor-schedule/counselor-schedule',
    mine: '/pages/counselor-mine/counselor-mine'
  };
  const url = urls[tab];
  if (url) wx.redirectTo({ url });
}

function scrollToBottom(selector) {
  wx.pageScrollTo({ scrollTop: 100000, duration: 0 });
}

module.exports = {
  pad2, statusBarHeight, usableAvatar, yuan, yuanPlain, parseDateLocal, dateStrOf, todayStr,
  parseTime, fmtDateTime, fmtDate, fmtShortDate, fmtMonthDay, fmtMonthDayHm, fmtMdHm, fmtTime,
  dateCn, weekdayCN, durationText, monthKey, buildCalendar, goBack, switchCounselorTab
};
