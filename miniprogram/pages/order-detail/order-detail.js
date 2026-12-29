const config = require('../../config');
const { get, post, showError } = require('../../utils/request');
const fmt = require('../../utils/format');
const { simulatePay } = require('../../utils/dev-pay');

const STATUS_HINTS = {
  PENDING_PAY: '订单已创建，请尽快完成支付',
  PENDING_CONFIRM: '已支付，等待咨询师确认接单',
  PENDING_CONSULT: '预约成功，请按约定时间进入咨询',
  PENDING_SERVE: '正在为你匹配倾听师，请稍后刷新查看',
  SERVING: '倾听服务进行中，可进入会话继续沟通',
  PENDING_EVALUATE: '您已完成咨询，您可以对本次咨询做出评价',
  COMPLETED: '咨询已完成，感谢您的信任',
  CANCELED: '订单已取消',
  REFUNDED: '退款已按原路退回'
};

function formatAppointment(appointment) {
  if (!appointment || !appointment.startAt) return '';
  const start = fmt.formatDateTime(appointment.startAt);
  if (!appointment.endAt) return start;
  return `${start} - ${fmt.formatTime(appointment.endAt)}`;
}

Page({
  data: {
    id: null,
    loading: true,
    error: '',
    order: { permissions: {}, steps: [] },
    rows: [],
    paying: false,
    devMockPay: config.DEV_MOCK_PAY,
    showEval: false,
    starList: [1, 2, 3, 4, 5],
    evalRating: 5,
    evalTagOptions: ['专业耐心', '很有帮助', '很受启发', '倾听认真', '环境安心', '按时服务'],
    evalTagsMap: {},
    evalContent: '',
    evalAnonymous: true
  },

  onLoad(query) {
    this.setData({ id: Number(query.id) });
    this.loadDetail();
  },

  async loadDetail() {
    this.setData({ loading: true, error: '' });
    try {
      const d = await get(`/api/v1/app/orders/${this.data.id}`, {});
      const appointment = d.appointment || null;
      const appointmentText = formatAppointment(appointment);
      const isListening = d.type === 'LISTENING';
      const permissions = d.permissions || {};
      const statusHint = STATUS_HINTS[d.status] || (isListening ? '倾听服务订单' : '心理咨询订单');
      const rows = [];
      rows.push({ label: isListening ? '服务项目' : '咨询项目', value: d.productTitle || (isListening ? '倾听服务' : '心理咨询服务') });
      if (d.serviceModeLabel) rows.push({ label: '服务方式', value: d.serviceModeLabel });
      if (appointmentText) rows.push({ label: '咨询时间', value: appointmentText });
      if (d.unitPriceCent !== undefined && d.unitPriceCent !== null) rows.push({ label: '服务单价', value: `¥${fmt.price(d.unitPriceCent)}/次` });
      const durationMin = d.snapshot && d.snapshot.durationMin;
      if (durationMin) rows.push({ label: '咨询时长', value: `${durationMin}分钟/次` });
      if (d.quantity) rows.push({ label: '购买次数', value: `${d.quantity}次` });
      rows.push({ label: '合计费用', value: `¥${fmt.price(d.totalAmountCent)}` });
      if (Number(d.discountCent || 0) > 0) rows.push({ label: '优惠金额', value: `-¥${fmt.price(d.discountCent)}` });
      rows.push({ label: d.status === 'PENDING_PAY' ? '应付金额' : '实付金额', value: `¥${fmt.price(d.paidAmountCent || d.totalAmountCent)}` });

      const order = {
        orderId: d.orderId,
        orderNo: d.orderNo,
        type: d.type,
        status: d.status,
        statusLabel: d.statusLabel || fmt.statusLabel(d.status),
        statusHint,
        statusTone: ['PENDING_PAY', 'PENDING_CONFIRM', 'PENDING_CONSULT', 'PENDING_SERVE', 'SERVING', 'PENDING_EVALUATE'].indexOf(d.status) >= 0 ? 'active' : 'muted',
        productTitle: d.productTitle || (isListening ? '倾听服务' : '心理咨询服务'),
        contactName: d.contactName || '本人',
        questionDesc: d.questionDesc || '',
        counselorName: d.counselorName || '',
        appointmentText,
        appointmentHint: appointment ? '请提前 10 分钟调试设备，保持网络畅通' : '',
        totalText: fmt.price(d.totalAmountCent),
        discountText: fmt.price(d.discountCent),
        paidText: fmt.price(d.paidAmountCent),
        payExpireAt: d.payExpireAt,
        payExpireText: fmt.formatDateTime(d.payExpireAt),
        cancelReason: d.cancelReason || '',
        createdText: fmt.formatDateTime(d.createdAt),
        paidTextTime: d.paidAt ? fmt.formatDateTime(d.paidAt) : '',
        conversation: d.conversation || null,
        permissions,
        steps: (d.progress && d.progress.steps) || []
      };
      this.setData({ loading: false, order, rows });
    } catch (e) {
      this.setData({ loading: false, error: e.message || '加载失败' });
    }
  },

  async payOrder() {
    if (this.data.paying) return;
    this.setData({ paying: true });
    try {
      const payInfo = await post(`/api/v1/app/orders/${this.data.id}/pay`, { channel: config.CHANNEL });
      if (!config.DEV_MOCK_PAY) {
        this.setData({ paying: false });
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
        this.setData({ paying: false });
        return;
      }
      await simulatePay(payInfo);
      wx.showToast({ title: '支付成功', icon: 'success' });
      setTimeout(() => {
        this.setData({ paying: false });
        this.loadDetail();
      }, 500);
    } catch (e) {
      this.setData({ paying: false });
      showError(e, '支付失败');
    }
  },

  cancelOrder() {
    wx.showModal({
      title: '取消订单',
      content: '确认取消当前订单吗？取消后预约时段会被释放。',
      confirmText: '确认取消',
      confirmColor: '#FF3444',
      success: async (res) => {
        if (!res.confirm) return;
        try {
          await post(`/api/v1/app/orders/${this.data.id}/cancel`, { reason: '用户主动取消' });
          wx.showToast({ title: '订单已取消', icon: 'none' });
          this.loadDetail();
        } catch (e) {
          showError(e);
        }
      }
    });
  },

  enterSession() {
    const conv = this.data.order.conversation || {};
    const sessionId = conv.conversationId;
    if (!sessionId) {
      wx.showToast({ title: '会话尚未创建', icon: 'none' });
      return;
    }
    wx.navigateTo({
      url: `/pages/chat/chat?sessionId=${sessionId}&title=${encodeURIComponent(this.data.order.counselorName || '会话')}`
    });
  },

  openEval() {
    this.setData({ showEval: true });
  },

  closeEval() {
    this.setData({ showEval: false });
  },

  noop() {},

  onEvalRating(e) {
    this.setData({ evalRating: Number(e.currentTarget.dataset.rating) });
  },

  toggleEvalTag(e) {
    const tag = e.currentTarget.dataset.tag;
    const map = Object.assign({}, this.data.evalTagsMap);
    map[tag] = !map[tag];
    this.setData({ evalTagsMap: map });
  },

  onEvalContent(e) {
    this.setData({ evalContent: e.detail.value });
  },

  toggleAnonymous() {
    this.setData({ evalAnonymous: !this.data.evalAnonymous });
  },

  async submitEval() {
    const tags = this.data.evalTagOptions.filter((t) => this.data.evalTagsMap[t]);
    try {
      await post(`/api/v1/app/orders/${this.data.id}/evaluation`, {
        rating: this.data.evalRating,
        tags,
        content: this.data.evalContent,
        anonymous: this.data.evalAnonymous
      });
      this.setData({ showEval: false });
      wx.showToast({ title: '评价已提交', icon: 'success' });
      this.loadDetail();
    } catch (e) {
      showError(e);
    }
  }
});