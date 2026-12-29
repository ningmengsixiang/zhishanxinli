const { get, showError } = require('../../utils/request');
const fmt = require('../../utils/format');

const CONSULT_TABS = [
  { key: 'ALL', label: '全部' },
  { key: 'PENDING_PAY', label: '待付款' },
  { key: 'PENDING_CONFIRM', label: '待确认' },
  { key: 'PENDING_CONSULT', label: '待咨询' },
  { key: 'PENDING_EVALUATE', label: '待评价' },
  { key: 'COMPLETED', label: '已完成' }
];

const LISTENING_TABS = [
  { key: 'ALL', label: '全部' },
  { key: 'PENDING_PAY', label: '待付款' },
  { key: 'PENDING_SERVE', label: '待服务' },
  { key: 'SERVING', label: '服务中' },
  { key: 'PENDING_EVALUATE', label: '待评价' },
  { key: 'COMPLETED', label: '已完成' }
];

Page({
  data: {
    orderType: 'CONSULT',
    tabs: CONSULT_TABS,
    tab: 'ALL',
    counts: {},
    items: [],
    loading: true,
    error: ''
  },

  onShow() {
    this.reload();
  },

  onType(e) {
    const type = e.currentTarget.dataset.type;
    if (type === this.data.orderType) return;
    this.setData({
      orderType: type,
      tabs: type === 'CONSULT' ? CONSULT_TABS : LISTENING_TABS,
      tab: 'ALL',
      items: []
    }, () => this.reload());
  },

  onTab(e) {
    const key = e.currentTarget.dataset.key;
    if (key === this.data.tab) return;
    this.setData({ tab: key }, () => this.reload());
  },

  async reload() {
    this.setData({ loading: true, error: '' });
    try {
      const params = { type: this.data.orderType, role: 'USER', cursor: '' };
      if (this.data.tab !== 'ALL') params.tab = this.data.tab;
      const data = await get('/api/v1/app/orders', params);
      const items = (data.items || []).map((o) => ({
        orderId: o.orderId,
        orderNo: o.orderNo,
        status: o.status,
        statusLabel: o.statusLabel || fmt.statusLabel(o.status),
        title: o.productTitle || (o.type === 'LISTENING' ? '倾听倾诉服务' : '心理咨询服务'),
        metaText: `${o.serviceModeLabel || ''}${o.quantity ? ' · ' + o.quantity + ' 次' : ''}${o.durationMin ? ' · ' + o.durationMin + ' 分钟' : ''}`,
        counselorName: o.counselorName || '专业咨询师',
        paidAmountCent: o.paidAmountCent,
        paidText: fmt.price(o.paidAmountCent),
        canPay: Boolean(o.canPay),
        timeText: fmt.formatDateTime(o.createdAt)
      }));
      this.setData({ loading: false, items, counts: data.counts || {} });
    } catch (e) {
      this.setData({ loading: false, error: e.message || '加载失败' });
      showError(e);
    }
  },

  openDetail(e) {
    wx.navigateTo({ url: `/pages/order-detail/order-detail?id=${e.currentTarget.dataset.id}&type=${this.data.orderType}` });
  },

  goConsult() {
    wx.switchTab({ url: '/pages/consult/consult' });
  }
});