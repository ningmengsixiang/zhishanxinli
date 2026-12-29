const config = require('../../config');
const { get, post, showError } = require('../../utils/request');
const fmt = require('../../utils/format');
const { simulatePay } = require('../../utils/dev-pay');

Page({
  data: {
    id: null,
    loading: true,
    error: '',
    order: { permissions: {}, steps: [] },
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
      let appointmentText = '';
      let appointmentHint = '';
      if (appointment) {
        const start = appointment.startAt || d.appointmentAt || '';
        const end = appointment.endAt || '';
        appointmentText = `${fmt.formatDateTime(start)}${end ? ' - ' + fmt.formatTime(end) : ''}`;
        appointmentHint = '请提前 10 分钟调试设备，保持网络畅通';
      }
      const order = {
        orderId: d.orderId,
        orderNo: d.orderNo,
        type: d.type,
        status: d.status,
        statusLabel: d.statusLabel || fmt.statusLabel(d.status),
        subStatusLabel: d.subStatusLabel || '',
        statusHint: d.type === 'LISTENING' ? '倾听服务订单' : '心理咨询订单',
        productTitle: d.productTitle || (d.type === 'LISTENING' ? '倾听服务' : '心理咨询服务'),
        serviceMode: d.serviceMode,
        serviceModeLabel: d.serviceModeLabel,
        quantity: d.quantity,
        usedCount: d.usedCount,
        durationMin: d.snapshot && d.snapshot.durationMin,
        counselorId: d.counselorId,
        counselorName: d.counselorName,
        contactName: d.contactName,
        questionDesc: d.questionDesc,
        appointment,
        appointmentText,
        appointmentHint,
        totalAmountCent: d.totalAmountCent,
        totalText: fmt.price(d.totalAmountCent),
        discountCent: d.discountCent,
        discountText: fmt.price(d.discountCent),
        paidAmountCent: d.paidAmountCent,
        paidText: fmt.price(d.paidAmountCent),
        payExpireAt: d.payExpireAt,
        payExpireText: fmt.formatDateTime(d.payExpireAt),
        cancelReason: d.cancelReason,
        createdText: fmt.formatDateTime(d.createdAt),
        conversation: d.conversation || null,
        permissions: d.permissions || {},
        steps: (d.progress && d.progress.steps) || []
      };
      this.setData({ loading: false, order });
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