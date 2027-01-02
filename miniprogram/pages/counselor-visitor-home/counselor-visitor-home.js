const { get, showError } = require('../../utils/request');
const C = require('../../utils/counselor');

function genderText(g) {
  if (g === 'MALE' || g === '男') return '男';
  if (g === 'FEMALE' || g === '女') return '女';
  return '';
}

function stars(rating) {
  const n = Math.max(0, Math.min(5, Number(rating || 0)));
  let out = '';
  for (let i = 0; i < 5; i++) out += i < n ? '★' : '☆';
  return out;
}

Page({
  data: {
    statusBarHeight: 20,
    loading: true,
    error: '',
    visitorId: '',
    vm: null,
    busyChat: false
  },

  onLoad(options) {
    this.setData({ statusBarHeight: C.statusBarHeight(), visitorId: options.visitorId || '' });
  },

  onShow() { if (this.data.visitorId) this.load(); },

  async load() {
    this.setData({ loading: true, error: '' });
    try {
      const d = await get('/api/v1/app/counselor/visitors', { visitorId: this.data.visitorId });
      const p = d.profile || {};
      const s = d.stats || {};
      const metaParts = [];
      const g = genderText(p.gender);
      if (g) metaParts.push(g);
      if (p.ageRange) metaParts.push(p.ageRange);
      if (p.city) metaParts.push(p.city);
      const orders = (d.orders || []).map((o) => ({
        orderId: o.orderId,
        typeLabel: o.typeLabel || '',
        isListen: o.type === 'LISTENING',
        statusLabel: o.statusLabel || '',
        status: o.status || '',
        modeLabel: o.serviceModeLabel || '',
        amountText: C.yuanPlain(o.paidAmountCent),
        timeText: C.fmtDateTime(o.createdAt),
        rating: o.evaluationRating || 0
      }));
      const records = (d.records || []).map((r) => ({
        recordId: r.recordId,
        orderId: r.orderId,
        timeText: C.fmtDateTime(r.submittedAt)
      }));
      const evaluations = (d.evaluations || []).map((e) => ({
        evaluationId: e.evaluationId,
        orderId: e.orderId,
        rating: e.rating || 0,
        stars: stars(e.rating),
        tags: e.tags || [],
        content: e.content || '',
        anonymous: !!e.anonymous,
        timeText: C.fmtDateTime(e.createdAt)
      }));
      const vm = {
        visitorId: d.visitorId,
        nickname: p.nickname || '来访者',
        avatar: C.usableAvatar(p.avatar),
        genderText: g,
        metaText: metaParts.join(' · ') || '资料待完善',
        progressLabel: d.progressLabel || '',
        lastServiceLabel: d.lastServiceLabel || '',
        quickTags: (d.quickTags || []).map((t) => t.label || t),
        stats: {
          totalOrders: s.totalOrders || 0,
          consultOrders: s.consultOrders || 0,
          listeningOrders: s.listeningOrders || 0,
          completedOrders: s.completedOrders || 0,
          totalPaidText: C.yuanPlain(s.totalPaidCent)
        },
        bizLabels: s.bizTypeLabels || [],
        orders,
        records,
        evaluations,
        latestOrderId: orders.length ? orders[0].orderId : null
      };
      this.setData({ loading: false, vm });
    } catch (e) {
      this.setData({ loading: false, error: e.message || '加载失败' });
    }
  },

  onBack() { C.goBack('/pages/counselor-visitors/counselor-visitors'); },

  onOrderTap(e) {
    const id = e.currentTarget.dataset.id;
    wx.navigateTo({ url: `/pages/counselor-order-detail/counselor-order-detail?id=${id}` });
  },

  onRecordTap(e) {
    const id = e.currentTarget.dataset.id;
    wx.navigateTo({ url: `/pages/counselor-order-detail/counselor-order-detail?id=${id}` });
  },

  async onChat() {
    const vm = this.data.vm;
    if (!vm || this.data.busyChat) return;
    const candidates = vm.orders.map((o) => o.orderId);
    if (!candidates.length) { wx.showToast({ title: '暂无可发起私聊的订单', icon: 'none' }); return; }
    this.setData({ busyChat: true });
    let sessionId = null;
    for (let i = 0; i < Math.min(candidates.length, 3); i++) {
      try {
        const d = await get(`/api/v1/app/orders/${candidates[i]}`);
        const conv = d.conversation || {};
        if (conv.conversationId) { sessionId = conv.conversationId; break; }
      } catch (e) { /* 尝试下一个订单 */ }
    }
    this.setData({ busyChat: false });
    if (!sessionId) { wx.showToast({ title: '该来访者暂未开启会话', icon: 'none' }); return; }
    wx.navigateTo({ url: `/pages/chat/chat?sessionId=${sessionId}` });
  },

  onViewOrders() {
    const vm = this.data.vm;
    if (vm && vm.latestOrderId) {
      wx.navigateTo({ url: `/pages/counselor-order-detail/counselor-order-detail?id=${vm.latestOrderId}` });
    } else {
      wx.navigateTo({ url: '/pages/counselor-orders/counselor-orders' });
    }
  }
});
