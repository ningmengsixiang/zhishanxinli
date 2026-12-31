const { get, post, showError } = require('../../utils/request');
const fmt = require('../../utils/format');

const TABS = [
  { value: 'WAITING', label: '待接单' },
  { value: 'ACCEPTED', label: '已接单' },
  { value: 'ALL', label: '全部' }
];

Page({
  data: {
    loading: true,
    error: '',
    active: 'ALL',
    tabs: TABS,
    items: [],
    acceptingId: null
  },

  onShow() { this.loadData(); },

  switchTab(e) {
    const value = e.currentTarget.dataset.value;
    if (value === this.data.active) return;
    this.setData({ active: value });
    this.loadData();
  },

  async loadData() {
    this.setData({ loading: true, error: '' });
    try {
      const res = await get('/api/v1/app/counselor/dispatch-records', { status: this.data.active });
      const items = (res.items || []).map((d) => ({
        dispatchId: d.dispatchId,
        orderId: d.orderId,
        orderNo: d.orderNo,
        status: d.status,
        statusLabel: d.statusLabel || d.status,
        userNickname: d.userNickname || '来访用户',
        serviceModeLabel: d.serviceModeLabel || d.serviceMode || '图文',
        packageName: d.packageName || '倾听服务',
        priceText: fmt.price(d.priceCent || 0),
        durationMin: d.durationMin || 0,
        orderStatusLabel: d.orderStatusLabel || '',
        canAccept: Boolean(d.canAccept),
        timeoutText: d.timeoutAt ? fmt.formatDateTime(d.timeoutAt) : '',
        createdAt: d.createdAt ? fmt.formatDateTime(d.createdAt) : ''
      }));
      this.setData({ loading: false, items });
    } catch (e) {
      this.setData({ loading: false, error: e.message || '加载失败' });
    }
  },

  async accept(e) {
    const id = Number(e.currentTarget.dataset.id);
    if (this.data.acceptingId) return;
    this.setData({ acceptingId: id });
    try {
      const res = await post(`/api/v1/app/dispatch/${id}/accept`, {});
      wx.showToast({ title: '接单成功', icon: 'success' });
      this.setData({ acceptingId: null });
      if (res && res.conversationId) {
        setTimeout(() => {
          wx.navigateTo({
            url: `/pages/chat/chat?sessionId=${res.conversationId}&title=${encodeURIComponent(res.userNickname || '来访用户')}`
          });
        }, 400);
      } else {
        this.loadData();
      }
    } catch (err) {
      this.setData({ acceptingId: null });
      showError(err, '接单失败');
    }
  },

  goWorkbench() { wx.redirectTo({ url: '/pages/counselor-workbench/counselor-workbench' }); }
});
