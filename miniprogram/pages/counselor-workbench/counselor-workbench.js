const { get, patch, showError } = require('../../utils/request');
const fmt = require('../../utils/format');
const C = require('../../utils/counselor');

const QUICK_ITEMS = [
  { key: 'PENDING_PAY', label: '待付款', icon: '/assets/counselor/quick-pay.png' },
  { key: 'PENDING_CONSULT', label: '待咨询', icon: '/assets/counselor/quick-consult.png' },
  { key: 'PENDING_EVALUATE', label: '待评价', icon: '/assets/counselor/quick-evaluate.png' },
  { key: 'ALL_ORDERS', label: '全部订单', icon: '/assets/counselor/quick-orders.png' },
  { key: 'VISITORS', label: '来访管理', icon: '/assets/counselor/quick-visitors.png' },
  { key: 'DISPATCH_RECORDS', label: '派单记录', icon: '/assets/counselor/quick-dispatch.png' },
  { key: 'LISTENING_ORDERS', label: '倾诉订单', icon: '/assets/counselor/quick-listen.png' }
];

const TOOL_ICONS = {
  TIME_SETTINGS: '/assets/counselor/tool-time.png',
  PRODUCTS: '/assets/counselor/tool-products.png',
  EVALUATIONS: '/assets/counselor/tool-evaluations.png',
  CHAT_SETTINGS: '/assets/counselor/tool-chat.png',
  MESSAGE_SETTINGS: '/assets/counselor/tool-message.png',
  WALLET: '/assets/counselor/tool-wallet.png',
  SPECIAL_RULES: '/assets/counselor/tool-rules.png'
};

const TOOL_ORDER = ['TIME_SETTINGS', 'PRODUCTS', 'EVALUATIONS', 'CHAT_SETTINGS', 'MESSAGE_SETTINGS', 'WALLET', 'SPECIAL_RULES'];

function usableAvatar(url) {
  if (!url || typeof url !== 'string') return '/assets/counselor/default-avatar.png';
  if (!/^https?:\/\//i.test(url)) return url;
  if (/example\.com/i.test(url)) return '/assets/counselor/default-avatar.png';
  return url;
}

Page({
  data: {
    statusBarHeight: 20,
    loading: true,
    error: '',
    saving: false,
    panelOpen: true,
    counselor: { name: '', avatar: '' },
    avatarSrc: '/assets/counselor/default-avatar.png',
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
    quickItems: QUICK_ITEMS,
    functions: [],
    tab: 'work'
  },

  onLoad() {
    let statusBarHeight = 20;
    try {
      const info = wx.getWindowInfo ? wx.getWindowInfo() : wx.getSystemInfoSync();
      if (info && info.statusBarHeight) statusBarHeight = info.statusBarHeight;
    } catch (e) { /* 保持默认状态栏高度 */ }
    this.setData({ statusBarHeight });
  },

  onShow() { this.loadData(); },

  async loadData(silent) {
    if (!silent) this.setData({ loading: true, error: '' });
    try {
      const d = await get('/api/v1/app/counselor/workbench', {});
      const online = d.workStatus === 'ONLINE' || d.workStatus === 'BUSY';
      const today = d.today || {};
      const switches = Object.assign({ switchConsult: false, switchListen: false, switchDispatch: false }, d.switches || {});
      const consultMetrics = (d.metrics || []).slice(0, 3).map((m) => ({
        title: m.label || '—',
        value: (m.value === null || m.value === undefined) ? '—' : String(m.value),
        rankText: m.rank ? `NO.${m.rank}` : '无排名',
        rankHighlight: Boolean(m.rank)
      }));
      while (consultMetrics.length < 3) {
        consultMetrics.push({ title: '—', value: '—', rankText: '无排名', rankHighlight: false });
      }
      const incomeText = today.todayIncomeYuan !== undefined && today.todayIncomeYuan !== null
        ? String(today.todayIncomeYuan) : fmt.price(today.todayIncomeCent || 0);
      const map = {};
      (d.commonFunctions || []).forEach((f) => { map[f.key] = f; });
      const functions = TOOL_ORDER.filter((k) => map[k]).map((k) => ({
        key: k,
        label: map[k].label,
        icon: TOOL_ICONS[k] || ''
      }));
      (d.commonFunctions || []).forEach((f) => {
        if (!TOOL_ICONS[f.key] && !TOOL_ORDER.includes(f.key)) functions.push({ key: f.key, label: f.label, icon: '' });
      });
      this.setData({
        loading: false,
        panelOpen: silent ? this.data.panelOpen : true,
        counselor: d.counselor || {},
        avatarSrc: usableAvatar((d.counselor || {}).avatar),
        greeting: d.greeting || 'Hi，咨询师',
        workStatus: d.workStatus || 'OFFLINE',
        online,
        switches,
        accepting: d.accepting || {},
        cert: d.certification || {},
        today: { incomeText, consultCount: today.consultCount || 0, profileVisitors: today.profileVisitors || 0 },
        todos: d.todos || {},
        consultMetrics,
        earningsMetrics: [
          { title: '预计收入(元)', value: incomeText },
          { title: '咨询数量(单)', value: String(today.consultCount || 0) },
          { title: '主页访客(人)', value: String(today.profileVisitors || 0) }
        ],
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

  async toggleSwitch(e) {
    const key = e.currentTarget.dataset.key;
    if (!key || this.data.saving) return;
    const next = Object.assign({}, this.data.switches, { [key]: !this.data.switches[key] });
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
    if (key === 'VISITORS') { wx.navigateTo({ url: '/pages/counselor-visitors/counselor-visitors' }); return; }
    if (key === 'LISTENING_ORDERS') { this.goOrders('LISTENING', 'ALL'); return; }
    const status = key === 'ALL_ORDERS' ? 'ALL' : key;
    this.goOrders('CONSULT', status);
  },

  onToolTap(e) {
    const key = e.currentTarget.dataset.key;
    if (key === 'PRODUCTS') { this.goPackages(); return; }
    if (key === 'WALLET') { wx.navigateTo({ url: '/pages/counselor-wallet/counselor-wallet' }); return; }
    const routes = {
      TIME_SETTINGS: '/pages/counselor-time-settings/counselor-time-settings',
      EVALUATIONS: '/pages/counselor-evaluations/counselor-evaluations',
      CHAT_SETTINGS: '/pages/counselor-chat-settings/counselor-chat-settings',
      MESSAGE_SETTINGS: '/pages/counselor-message-settings/counselor-message-settings',
      SPECIAL_RULES: '/pages/counselor-special-rules/counselor-special-rules'
    };
    if (routes[key]) { wx.navigateTo({ url: routes[key] }); return; }
    wx.showToast({ title: '功能暂未开放', icon: 'none' });
  },

  onTabTap(e) {
    const tab = e.currentTarget.dataset.tab;
    if (tab === 'work') return;
    if (tab === 'message') { C.switchCounselorTab('/pages/counselor-messages/counselor-messages'); return; }
    if (tab === 'schedule') { C.switchCounselorTab('/pages/counselor-schedule/counselor-schedule'); return; }
    if (tab === 'mine') { C.switchCounselorTab('/pages/counselor-mine/counselor-mine'); return; }
  },

  goDispatches() { wx.navigateTo({ url: '/pages/counselor-dispatches/counselor-dispatches' }); },
  goPackages() { wx.navigateTo({ url: '/pages/counselor-packages/counselor-packages' }); },
  goApply() { wx.navigateTo({ url: '/pages/counselor-apply/counselor-apply' }); },
  goOrders(type, status) { wx.navigateTo({ url: `/pages/counselor-orders/counselor-orders?type=${type}&tab=${status}` }); }
});
