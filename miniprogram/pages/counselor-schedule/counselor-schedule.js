const { get } = require('../../utils/request');
const C = require('../../utils/counselor');

const PERIODS = [
  { key: 'MORNING', label: '上午' },
  { key: 'AFTERNOON', label: '下午' },
  { key: 'EVENING', label: '晚上' }
];

function modeText(mode) {
  if (mode === 'VIDEO') return '视频';
  if (mode === 'IN_PERSON') return '当面';
  if (mode === 'VOICE') return '语音';
  if (mode === 'TEXT') return '图文';
  return '';
}

function minutesOf(s) {
  return Math.max(0, C.hmMinutes(s.endTime) - C.hmMinutes(s.startTime));
}

function hoursText(totalMins) {
  if (!totalMins) return '0小时';
  const h = totalMins / 60;
  return Number.isInteger(h) ? `${h}小时` : `${h.toFixed(1)}小时`;
}

function mapCard(s, index) {
  const status = s.status || 'AVAILABLE';
  const available = status === 'AVAILABLE';
  return {
    id: s.id || `${s.startTime}-${index}`,
    range: `${s.startTime || ''}–${s.endTime || ''}`,
    topic: s.topic || (available ? '可预约时段' : (status === 'BOOKED' ? '已预约咨询' : '时段锁定中')),
    visitor: s.visitorNickname || s.contactName || '',
    modeLabel: modeText(s.serviceMode) || (available ? '可约' : '咨询'),
    address: s.serviceMode === 'IN_PERSON' ? (s.address || '线下咨询场地') : '',
    orderId: s.orderId || null,
    status
  };
}

Page({
  data: {
    statusBarHeight: 20,
    loading: true,
    error: '',
    year: 2027,
    month: 1,
    monthTitle: '',
    summary: { serving: '0小时', confirm: '0小时', pending: '0小时' },
    days: [],
    scrollLeft: 0,
    selectedDate: '',
    dateTitle: '',
    groups: [],
    hasCards: false
  },

  onLoad() {
    const now = new Date();
    this.setData({ statusBarHeight: C.statusBarHeight(), year: now.getFullYear(), month: now.getMonth() + 1 });
  },

  onShow() { this.loadMonth(); },

  async loadMonth(preselect) {
    const pre = typeof preselect === 'string' ? preselect : '';
    const { year, month } = this.data;
    this.setData({ loading: true, error: '' });
    try {
      const key = C.monthKey(year, month);
      const d = await get('/api/v1/app/counselor/schedule', { month: key });
      this.dayMap = {};
      let serving = 0, confirm = 0, pending = 0;
      (d.days || []).forEach((day) => {
        const all = [].concat((day.groups && day.groups.MORNING) || [], (day.groups && day.groups.AFTERNOON) || [], (day.groups && day.groups.EVENING) || []);
        all.forEach((s) => {
          const m = minutesOf(s);
          if (s.status === 'BOOKED') serving += m;
          else if (s.status === 'LOCKED') confirm += m;
          else pending += m;
        });
        this.dayMap[day.date] = day.groups || {};
      });
      const today = C.todayStr();
      const sameMonth = key === today.slice(0, 7);
      let selected = pre && pre.slice(0, 7) === key
        ? pre
        : (this.data.selectedDate && this.data.selectedDate.slice(0, 7) === key ? this.data.selectedDate : (sameMonth ? today : `${key}-01`));
      const days = C.buildCalendar(year, month).filter((c) => !c.empty).map((c) => Object.assign({}, c, { selected: c.date === selected }));
      const selIdx = days.findIndex((c) => c.date === selected);
      const weekStart = selIdx >= 0 ? (Math.floor(selIdx / 7) * 7) : 0;
      this.setData({
        loading: false,
        monthTitle: `${year}年${C.pad2(month)}月`,
        summary: { serving: hoursText(serving), confirm: hoursText(confirm), pending: hoursText(pending) },
        days,
        scrollLeft: weekStart * 100,
        selectedDate: selected
      });
      this.applySelected(selected);
    } catch (e) {
      this.setData({ loading: false, error: e.message || '加载失败' });
    }
  },

  applySelected(date) {
    const groupsRaw = this.dayMap && this.dayMap[date] ? this.dayMap[date] : {};
    let count = 0;
    const groups = PERIODS.map((p) => {
      const cards = (groupsRaw[p.key] || []).map(mapCard);
      count += cards.length;
      return { key: p.key, label: p.label, cards };
    });
    this.setData({ dateTitle: C.dateCn(date), groups, hasCards: count > 0 });
  },

  onPickDay(e) {
    const date = e.currentTarget.dataset.date;
    if (!date) return;
    const days = this.data.days.map((c) => Object.assign({}, c, { selected: c.date === date }));
    this.setData({ days, selectedDate: date });
    this.applySelected(date);
  },

  onTouchStart(e) {
    const t = e.touches && e.touches[0];
    this.touchX = t ? t.clientX : 0;
  },

  onTouchEnd(e) {
    const t = e.changedTouches && e.changedTouches[0];
    if (!t) return;
    const dx = t.clientX - (this.touchX || 0);
    if (Math.abs(dx) < 50) return;
    const base = C.parseDateLocal(this.data.selectedDate);
    if (!base) return;
    base.setDate(base.getDate() + (dx < 0 ? 7 : -7));
    const target = C.dateStrOf(base);
    const key = target.slice(0, 7);
    const curKey = C.monthKey(this.data.year, this.data.month);
    if (key !== curKey) {
      const [y, m] = key.split('-').map(Number);
      this.setData({ year: y, month: m, selectedDate: target }, () => this.loadMonth(target));
    } else {
      const days = this.data.days.map((c) => Object.assign({}, c, { selected: c.date === target }));
      const idx = days.findIndex((c) => c.date === target);
      const weekStart = idx >= 0 ? Math.floor(idx / 7) * 7 : 0;
      this.setData({ days, selectedDate: target, scrollLeft: weekStart * 100 });
      this.applySelected(target);
    }
  },

  onCardTap(e) {
    const orderId = e.currentTarget.dataset.orderid;
    if (orderId) wx.navigateTo({ url: `/pages/counselor-order-detail/counselor-order-detail?id=${orderId}` });
  },

  goTimeSettings() { wx.navigateTo({ url: '/pages/counselor-time-settings/counselor-time-settings' }); },

  onTabTap(e) {
    const tab = e.currentTarget.dataset.tab;
    C.switchCounselorTab(tab, 'schedule');
  }
});
