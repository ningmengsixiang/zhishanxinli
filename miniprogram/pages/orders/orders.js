const config = require('../../config');
const { get, post, showError } = require('../../utils/request');
const fmt = require('../../utils/format');
const design = require('../../utils/design');
const { simulatePay } = require('../../utils/dev-pay');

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

const ASSESSMENT_TABS = [
  { key: 'ALL', label: '全部' },
  { key: 'PENDING_PAY', label: '待付款' },
  { key: 'COMPLETED', label: '已完成' },
  { key: 'REFUNDED', label: '已退款' }
];

const TYPE_META = {
  CONSULT: { title: '咨询订单', tabs: CONSULT_TABS, empty: '还没有咨询订单' },
  LISTENING: { title: '倾诉订单', tabs: LISTENING_TABS, empty: '还没有倾诉订单' },
  ASSESSMENT: { title: '测评订单', tabs: ASSESSMENT_TABS, empty: '测评订单暂无记录' }
};

function appointmentLine(appointment) {
  if (!appointment || !appointment.startAt) return '';
  const start = new Date(String(appointment.startAt).replace(/-/g, '/').replace('T', ' '));
  if (Number.isNaN(start.getTime())) return '';
  const mm = `${start.getMonth() + 1}`.padStart(2, '0');
  const dd = `${start.getDate()}`.padStart(2, '0');
  const sh = `${start.getHours()}`.padStart(2, '0');
  const sm = `${start.getMinutes()}`.padStart(2, '0');
  let endText = '';
  if (appointment.endAt) {
    const end = new Date(String(appointment.endAt).replace(/-/g, '/').replace('T', ' '));
    if (!Number.isNaN(end.getTime())) {
      endText = `-${`${end.getHours()}`.padStart(2, '0')}:${`${end.getMinutes()}`.padStart(2, '0')}`;
    }
  }
  const now = new Date();
  const sameDay = now.getFullYear() === start.getFullYear() && now.getMonth() === start.getMonth() && now.getDate() === start.getDate();
  return `${sameDay ? '今天' : ''}(${mm}.${dd}) ${sh}:${sm}${endText}`;
}

Page({
  data: {
    orderType: 'CONSULT',
    tabs: CONSULT_TABS,
    tab: 'ALL',
    counts: {},
    items: [],
    loading: true,
    error: '',
    payingId: null
  },

  onLoad(query) {
    const rawType = query && query.type ? String(query.type).toUpperCase() : 'CONSULT';
    const orderType = TYPE_META[rawType] ? rawType : 'CONSULT';
    const meta = TYPE_META[orderType];
    wx.setNavigationBarTitle({ title: meta.title });
    const rawStatus = query && query.status ? String(query.status).toUpperCase() : 'ALL';
    const tab = meta.tabs.some((t) => t.key === rawStatus) ? rawStatus : 'ALL';
    this.setData({ orderType, tabs: meta.tabs, tab });
  },

  onShow() {
    this.reload();
  },

  onType(e) {
    const type = e.currentTarget.dataset.type;
    if (type === this.data.orderType || !TYPE_META[type]) return;
    const meta = TYPE_META[type];
    wx.setNavigationBarTitle({ title: meta.title });
    this.setData({
      orderType: type,
      tabs: meta.tabs,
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
      const items = (data.items || []).map((o) => {
        const isListening = o.type === 'LISTENING';
        const typeLabel = isListening ? '倾诉' : '咨询';
        return {
          orderId: o.orderId,
          orderNo: o.orderNo,
          status: o.status,
          statusLabel: o.statusLabel || fmt.statusLabel(o.status),
          title: o.productTitle || (isListening ? '倾听倾诉服务' : '心理咨询服务'),
          counselorName: o.counselorName || '专业咨询师',
          avatarUrl: isListening ? design.listenerAvatar(null, o.counselorId) : design.counselorAvatar(null, o.counselorId),
          appointmentText: appointmentLine(o.appointment),
          typeLabel,
          metaText: `${o.serviceModeLabel || ''}${o.quantity && isListening ? ' · ' + o.quantity + ' 次' : ''}${o.durationMin ? ' · ' + o.durationMin + ' 分钟' : ''}`,
          paidAmountCent: o.paidAmountCent,
          paidText: fmt.price(o.paidAmountCent),
          canPay: Boolean(o.canPay),
          isPendingPay: o.status === 'PENDING_PAY',
          isPendingEvaluate: o.status === 'PENDING_EVALUATE',
          timeText: fmt.formatDateTime(o.createdAt)
        };
      });
      this.setData({ loading: false, items, counts: data.counts || {} });
    } catch (e) {
      this.setData({ loading: false, error: e.message || '加载失败' });
      showError(e);
    }
  },

  openDetail(e) {
    const id = e.currentTarget.dataset.id;
    const raw = e.currentTarget.dataset.type || this.data.orderType;
    wx.navigateTo({ url: `/pages/order-detail/order-detail?id=${id}&type=${raw}` });
  },

  async payOrder(e) {
    const id = Number(e.currentTarget.dataset.id);
    if (this.data.payingId) return;
    this.setData({ payingId: id });
    try {
      const payInfo = await post(`/api/v1/app/orders/${id}/pay`, { channel: config.CHANNEL });
      if (!config.DEV_MOCK_PAY) {
        this.setData({ payingId: null });
        wx.showModal({
          title: '请完成支付',
          content: `支付单号：${payInfo.paymentNo}\n订单金额：¥${fmt.price(payInfo.amountCent)}`,
          showCancel: false
        });
        return;
      }
      const confirmed = await new Promise((resolve) => {
        wx.showModal({
          title: '本地联调 · 模拟支付',
          content: `是否模拟支付 ¥${fmt.price(payInfo.amountCent)} 成功？\n（仅用于本地调试，不会产生真实扣款）`,
          confirmText: '模拟支付成功',
          confirmColor: '#FF883D',
          success: (res) => resolve(res.confirm),
          fail: () => resolve(false)
        });
      });
      if (!confirmed) {
        this.setData({ payingId: null });
        return;
      }
      await simulatePay(payInfo);
      wx.showToast({ title: '支付成功', icon: 'success' });
      this.setData({ payingId: null });
      this.reload();
    } catch (err) {
      this.setData({ payingId: null });
      showError(err, '支付失败');
    }
  },

  cancelOrder(e) {
    const id = Number(e.currentTarget.dataset.id);
    wx.showModal({
      title: '取消订单',
      content: '确认取消当前订单吗？取消后预约时段会被释放。',
      confirmText: '确认取消',
      confirmColor: '#FF3444',
      success: async (res) => {
        if (!res.confirm) return;
        try {
          await post(`/api/v1/app/orders/${id}/cancel`, { reason: '用户主动取消' });
          wx.showToast({ title: '订单已取消', icon: 'none' });
          this.reload();
        } catch (err) {
          showError(err);
        }
      }
    });
  },

  goConsult() {
    wx.switchTab({ url: '/pages/consult/consult' });
  },

  goAssessments() {
    wx.navigateTo({ url: '/pages/assessments/assessments' });
  }
});