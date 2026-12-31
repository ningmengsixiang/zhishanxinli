const { get, patch, showError } = require('../../utils/request');
const fmt = require('../../utils/format');

Page({
  data: {
    loading: true,
    error: '',
    saving: false,
    greeting: 'Hi，倾听师',
    workStatus: 'OFFLINE',
    online: false,
    accepting: {},
    cert: {},
    today: {},
    todos: {},
    metrics: []
  },

  onShow() {
    this.loadData();
  },

  async loadData() {
    this.setData({ loading: true, error: '' });
    try {
      const d = await get('/api/v1/app/counselor/workbench', {});
      const online = d.workStatus === 'ONLINE' || d.workStatus === 'BUSY';
      const today = d.today || {};
      this.setData({
        loading: false,
        greeting: d.greeting || 'Hi，倾听师',
        workStatus: d.workStatus || 'OFFLINE',
        online,
        accepting: d.accepting || {},
        cert: d.certification || {},
        today: {
          incomeText: today.todayIncomeYuan || fmt.price(today.todayIncomeCent || 0),
          consultCount: today.consultCount || 0,
          profileVisitors: today.profileVisitors || 0
        },
        todos: d.todos || {},
        metrics: (d.metrics || []).map((m) => ({
          key: m.key,
          label: m.label,
          value: m.value === null || m.value === undefined ? '—' : (m.rank ? `${m.value} · ${m.rank}` : String(m.value))
        }))
      });
    } catch (e) {
      this.setData({ loading: false, error: e.message || '加载失败' });
    }
  },

  async toggleOnline() {
    if (this.data.saving) return;
    this.setData({ saving: true });
    try {
      const next = !this.data.online;
      const d = await patch('/api/v1/app/counselor/work-status', {
        workStatus: next ? 'ONLINE' : 'OFFLINE',
        switchListen: true
      });
      wx.showToast({ title: next ? '已上线接单' : '已下线', icon: 'none' });
      const online = d.workStatus === 'ONLINE' || d.workStatus === 'BUSY';
      this.setData({ online, workStatus: d.workStatus });
    } catch (e) { showError(e); } finally { this.setData({ saving: false }); }
  },

  goDispatches() { wx.navigateTo({ url: '/pages/counselor-dispatches/counselor-dispatches' }); },
  goPackages() { wx.navigateTo({ url: '/pages/counselor-packages/counselor-packages' }); },
  goApply() { wx.navigateTo({ url: '/pages/counselor-apply/counselor-apply' }); },
  goOrders() { wx.navigateTo({ url: '/pages/orders/orders?type=LISTENING' }); },
  goListen() { wx.navigateTo({ url: '/pages/listen/listen' }); }
});
