const { get, patch, showError } = require('../../utils/request');
const fmt = require('../../utils/format');

const ENTRY_META = {
  PENDING_PAY: { glyph: '付', tone: 'orange' },
  PENDING_CONSULT: { glyph: '询', tone: 'blue' },
  PENDING_EVALUATE: { glyph: '评', tone: 'gold' },
  ALL_ORDERS: { glyph: '单', tone: 'green' },
  VISITORS: { glyph: '访', tone: 'purple' },
  DISPATCH_RECORDS: { glyph: '派', tone: 'pink' },
  LISTENING_ORDERS: { glyph: '听', tone: 'orange' }
};

const DEFAULT_ENTRIES = [
  { key: 'PENDING_PAY', label: '待付款', count: null },
  { key: 'PENDING_CONSULT', label: '待咨询', count: null },
  { key: 'PENDING_EVALUATE', label: '待评价', count: null },
  { key: 'ALL_ORDERS', label: '全部订单', count: null },
  { key: 'VISITORS', label: '来访管理', count: null },
  { key: 'DISPATCH_RECORDS', label: '派单记录', count: null },
  { key: 'LISTENING_ORDERS', label: '倾听订单', count: null }
];

const TOOL_GLYPH = {
  TIME_SETTINGS: '时',
  PRODUCTS: '品',
  EVALUATIONS: '评',
  CHAT_SETTINGS: '聊',
  MESSAGE_SETTINGS: '信',
  WALLET: '钱',
  SPECIAL_RULES: '约'
};

Page({
  data: {
    loading: true,
    error: '',
    saving: false,
    panelOpen: true,
    counselor: { name: '', avatar: '' },
    greeting: 'Hi，咨询师',
    online: false,
    workStatus: 'OFFLINE',
    switches: { switchConsult: true, switchListen: true, switchDispatch: true },
    accepting: {},
    cert: {},
    today: { incomeText: '0.00', consultCount: 0, profileVisitors: 0 },
    todos: {},
    consultMetrics: [],
    earningsMetrics: [],
    entries: [],
    functions: []
  },

  onShow() { this.loadData(); },

  async loadData(silent) {
    if (!silent) this.setData({ loading: true, error: '' });
    try {
      const d = await get('/api/v1/app/counselor/workbench', {});
      const online = d.workStatus === 'ONLINE' || d.workStatus === 'BUSY';
      const today = d.today || {};
      const cert = d.certification || {};
      const switches = Object.assign({ switchConsult: false, switchListen: false, switchDispatch: false }, d.switches || {});
      const consultMetrics = (d.metrics || []).map((m) => ({
        title: m.label,
        value: m.value === null || m.value === undefined ? '—' : (m.rank ? `${m.value} · ${m.rank}` : String(m.value))
      }));
      const incomeText = today.todayIncomeYuan !== undefined && today.todayIncomeYuan !== null
        ? String(today.todayIncomeYuan) : fmt.price(today.todayIncomeCent || 0);
      const rawEntries = (d.entries && d.entries.length) ? d.entries : DEFAULT_ENTRIES;
      const entries = rawEntries.map((e) => {
        const meta = ENTRY_META[e.key] || { glyph: (e.label || '·').slice(0, 1), tone: 'orange' };
        return { key: e.key, label: e.label, count: e.count || 0, glyph: meta.glyph, tone: meta.tone };
      });
      const functions = (d.commonFunctions || []).map((f) => ({
        key: f.key, label: f.label, glyph: TOOL_GLYPH[f.key] || (f.label || '·').slice(0, 1)
      }));
      this.setData({
        loading: false,
        panelOpen: silent ? this.data.panelOpen : true,
        counselor: d.counselor || {},
        greeting: d.greeting || 'Hi，咨询师',
        workStatus: d.workStatus || 'OFFLINE',
        online,
        switches,
        accepting: d.accepting || {},
        cert,
        today: { incomeText, consultCount: today.consultCount || 0, profileVisitors: today.profileVisitors || 0 },
        todos: d.todos || {},
        consultMetrics,
        earningsMetrics: [
          { title: '预计收入', value: `¥${incomeText}` },
          { title: '咨询数量', value: today.consultCount || 0 },
          { title: '主页访客', value: today.profileVisitors || 0 }
        ],
        entries,
        functions
      });
    } catch (e) {
      if (!silent) this.setData({ loading: false, error: e.message || '加载失败' });
    }
  },

  togglePanel() { this.setData({ panelOpen: !this.data.panelOpen }); },

  async toggleOnline() {
    if (this.data.saving) return;
    this.setData({ saving: true });
    try {
      const nextOnline = !this.data.online;
      await patch('/api/v1/app/counselor/work-status', { workStatus: nextOnline ? 'ONLINE' : 'OFFLINE' });
      wx.showToast({ title: nextOnline ? '已上线接单' : '已离线', icon: 'none' });
      this.setData({ saving: false });
      this.loadData(true);
    } catch (e) {
      this.setData({ saving: false });
      showError(e);
    }
  },

  async onSwitch(e) {
    const key = e.currentTarget.dataset.key;
    if (!key || this.data.saving) return;
    const next = Object.assign({}, this.data.switches, { [key]: e.detail.value });
    this.setData({ saving: true, switches: next });
    try {
      await patch('/api/v1/app/counselor/work-status', {
        switchConsult: Boolean(next.switchConsult),
        switchListen: Boolean(next.switchListen),
        switchDispatch: Boolean(next.switchDispatch)
      });
      this.setData({ saving: false });
      this.loadData(true);
    } catch (err) {
      this.setData({ saving: false });
      showError(err);
      this.loadData(true);
    }
  },

  onEntryTap(e) {
    const key = e.currentTarget.dataset.key;
    if (key === 'DISPATCH_RECORDS') { this.goDispatches(); return; }
    if (key === 'LISTENING_ORDERS') { this.goOrders('LISTENING', 'ALL'); return; }
    if (key === 'VISITORS') { wx.showToast({ title: '来访管理即将开放', icon: 'none' }); return; }
    const status = key === 'ALL_ORDERS' ? 'ALL' : key;
    this.goOrders('CONSULT', status);
  },

  onToolTap(e) {
    const key = e.currentTarget.dataset.key;
    const label = e.currentTarget.dataset.label || '';
    if (key === 'PRODUCTS') { this.goPackages(); return; }
    wx.showToast({ title: `${label}即将开放`, icon: 'none' });
  },

  goDispatches() { wx.navigateTo({ url: '/pages/counselor-dispatches/counselor-dispatches' }); },
  goPackages() { wx.navigateTo({ url: '/pages/counselor-packages/counselor-packages' }); },
  goApply() { wx.navigateTo({ url: '/pages/counselor-apply/counselor-apply' }); },
  goOrders(type, status) { wx.navigateTo({ url: `/pages/orders/orders?type=${type}&status=${status}` }); },
  goListen() { wx.navigateTo({ url: '/pages/listen/listen' }); }
});
