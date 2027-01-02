const config = require('../../config');
const { get, post, showError, idempotencyKey } = require('../../utils/request');
const fmt = require('../../utils/format');
const design = require('../../utils/design');
const { simulatePay } = require('../../utils/dev-pay');

const MODES = [
  { value: 'TEXT', label: '图文倾诉', glyph: '文' },
  { value: 'VOICE', label: '语音倾诉', glyph: '声' },
  { value: 'VIDEO', label: '视频倾诉', glyph: '视' }
];

Page({
  data: {
    counselorId: null,
    packageId: null,
    loading: true,
    error: '',
    submitting: false,
    counselor: {},
    pkg: {},
    modes: MODES,
    selectedMode: 'TEXT',
    payText: '0.00'
  },

  onLoad(query) {
    const cid = Number(query.counselorId);
    const pid = Number(query.packageId);
    const mode = (query.mode || 'TEXT').toUpperCase();
    this.setData({ counselorId: cid, packageId: pid, selectedMode: MODES.some((m) => m.value === mode) ? mode : 'TEXT' });
    this.loadData();
  },

  async loadData() {
    this.setData({ loading: true, error: '' });
    try {
      const detail = await get(`/api/v1/app/listening/counselors/${this.data.counselorId}`, {});
      const packages = (detail.packages || []).filter((p) => p.status === 'ON_SALE');
      const pkg = packages.find((p) => p.packageId === this.data.packageId) || packages[0] || null;
      if (!pkg) {
        this.setData({ loading: false, error: '该倾听师暂无可售服务包' });
        return;
      }
      this.setData({
        loading: false,
        packageId: pkg.packageId,
        counselor: {
          counselorId: detail.counselorId,
          name: detail.name,
          avatarUrl: design.listenerAvatar(detail.avatar, detail.counselorId),
          bio: detail.bio || '用心倾听，温柔陪伴'
        },
        pkg: {
          packageId: pkg.packageId,
          name: pkg.name,
          durationMin: pkg.durationMin,
          priceCent: Number(pkg.priceCent || 0),
          priceText: fmt.price(pkg.priceCent || 0),
          isFree: Number(pkg.priceCent || 0) === 0,
          isWelfare: Boolean(pkg.isWelfare)
        },
        payText: fmt.price(pkg.priceCent || 0)
      });
    } catch (e) {
      this.setData({ loading: false, error: e.message || '加载失败' });
    }
  },

  onSelectMode(e) {
    this.setData({ selectedMode: e.currentTarget.dataset.mode });
  },

  async onPay() {
    if (this.data.submitting || !this.data.pkg.packageId) return;
    this.setData({ submitting: true });
    try {
      const order = await post('/api/v1/app/listening-orders', {
        packageId: this.data.pkg.packageId,
        serviceMode: this.data.selectedMode
      }, { header: { 'Idempotency-Key': idempotencyKey('listen') } });
      const orderId = order.orderId;
      if (Number(order.priceCent || this.data.pkg.priceCent) === 0) {
        wx.showToast({ title: '下单成功', icon: 'success' });
        setTimeout(() => wx.redirectTo({ url: `/pages/order-detail/order-detail?id=${orderId}&type=LISTENING` }), 400);
        return;
      }
      const payInfo = await post(`/api/v1/app/orders/${orderId}/pay`, { channel: config.CHANNEL });
      if (!config.DEV_MOCK_PAY) {
        wx.showModal({
          title: '请完成支付',
          content: `支付单号：${payInfo.paymentNo}\n订单金额：¥${fmt.price(payInfo.amountCent)}`,
          showCancel: false,
          success: () => wx.redirectTo({ url: `/pages/order-detail/order-detail?id=${orderId}&type=LISTENING` })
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
        wx.showToast({ title: '订单已创建，可在订单详情继续支付', icon: 'none' });
        setTimeout(() => wx.redirectTo({ url: `/pages/order-detail/order-detail?id=${orderId}&type=LISTENING` }), 600);
        return;
      }
      await simulatePay(payInfo);
      wx.showToast({ title: '支付成功', icon: 'success' });
      setTimeout(() => wx.redirectTo({ url: `/pages/order-detail/order-detail?id=${orderId}&type=LISTENING` }), 500);
    } catch (e) {
      showError(e, '支付失败');
    } finally {
      this.setData({ submitting: false });
    }
  },

  goBack() {
    wx.navigateBack({ delta: 1, fail: () => wx.redirectTo({ url: '/pages/listen/listen' }) });
  }
});
