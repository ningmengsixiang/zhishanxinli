const { get, post, showError } = require('../../utils/request');
const C = require('../../utils/counselor');

const CONSULT_TABS = [
  { key: 'ALL', label: '全部' },
  { key: 'PENDING_PAY', label: '待付款' },
  { key: 'PENDING_CONSULT', label: '待咨询' },
  { key: 'PENDING_EVALUATE', label: '待评价' },
  { key: 'COMPLETED', label: '已完成' }
];
const LISTENING_TABS = [
  { key: 'ALL', label: '全部' },
  { key: 'PENDING_PAY', label: '待付款' },
  { key: 'PENDING_SERVE', label: '待服务' },
  { key: 'PENDING_EVALUATE', label: '待评价' },
  { key: 'COMPLETED', label: '已完成' }
];
const SUB_TABS = [
  { key: 'PENDING_APPOINTMENT', label: '待预约' },
  { key: 'PENDING_CONFIRM', label: '待确认' },
  { key: 'PENDING_SERVE', label: '待服务' }
];

function hoursOf(mins) {
  const m = Number(mins || 0);
  if (!m) return '';
  if (m < 60) return `${m}分钟`;
  const h = m / 60;
  return Number.isInteger(h) ? `${h}小时` : `${h.toFixed(1)}小时`;
}

function buildProductLine(it) {
  const qty = Number(it.quantity || 1);
  const unitMin = Number(it.durationMin || 0);
  if (it.type === 'LISTENING') {
    const totalMin = unitMin * qty;
    return `${it.productTitle || '倾诉服务'}${qty > 1 ? ` ×${qty}` : ''}${totalMin ? `（${hoursOf(totalMin)}）` : ''}`;
  }
  const totalMin = unitMin * qty;
  const perUnit = unitMin && qty > 1 && totalMin === unitMin ? unitMin : unitMin;
  return `${it.productTitle || '心理咨询'} 共${qty}节${totalMin ? `(${hoursOf(totalMin)})` : ''}`;
}

function statusClass(status) {
  if (['PENDING_PAY', 'PENDING_CONFIRM', 'PENDING_CONSULT', 'PENDING_SERVE', 'SERVING', 'PENDING_EVALUATE'].indexOf(status) >= 0) return 'is-active';
  if (status === 'COMPLETED') return 'is-done';
  return 'is-muted';
}

function mapItem(it) {
  const appointment = it.appointment || null;
  const status = it.status || '';
  const serving = status === 'PENDING_CONSULT' || status === 'PENDING_SERVE' || status === 'SERVING' || (it.subStatus === 'PENDING_SERVE');
  const qtyLabel = it.type === 'LISTENING' ? '次' : '节';
  return {
    orderId: it.orderId,
    orderNo: it.orderNo,
    status,
    statusLabel: it.statusLabel || '',
    subStatus: it.subStatus || '',
    statusClass: statusClass(status),
    userNickname: it.userNickname || '来访者',
    avatar: C.usableAvatar(it.userAvatar),
    serviceModeLabel: it.serviceModeLabel ? (it.serviceModeLabel.indexOf('咨询') >= 0 || it.serviceModeLabel.indexOf('倾诉') >= 0 ? it.serviceModeLabel : `${it.serviceModeLabel}`) : '',
    productLine: buildProductLine(it),
    unitPriceText: `单价¥${C.yuanPlain(it.unitPriceCent)}/${qtyLabel}`,
    counselorName: it.counselorName || '平台咨询顾问',
    createdAtText: C.fmtDateTime(it.createdAt),
    paidText: C.yuanPlain(it.paidAmountCent),
    appointmentText: appointment && (it.appointmentAt || appointment.startAt)
      ? `预约时间 ${C.fmtMonthDayHm(it.appointmentAt || appointment.startAt)}${appointment.seq ? ` 第${appointment.seq}节` : ''}`
      : '',
    showServingActions: serving && (it.type === 'CONSULT' || it.type === 'LISTENING'),
    isListening: it.type === 'LISTENING',
    canConfirm: !!it.canConfirm
  };
}

Page({
  data: {
    statusBarHeight: 20,
    type: 'CONSULT',
    tab: 'ALL',
    subTab: '',
    tabs: [],
    subTabs: [],
    loading: true,
    error: '',
    items: [],
    nextCursor: null,
    loadingMore: false,
    acting: false
  },

  onLoad(options) {
    const type = (options.type || 'CONSULT').toUpperCase() === 'LISTENING' ? 'LISTENING' : 'CONSULT';
    let tab = (options.tab || options.status || 'ALL').toUpperCase();
    const allowed = (type === 'LISTENING' ? LISTENING_TABS : CONSULT_TABS).map((t) => t.key);
    if (allowed.indexOf(tab) < 0) tab = 'ALL';
    this.setData({ statusBarHeight: C.statusBarHeight(), type, tab });
  },

  onShow() { this.loadOrders(true); },

  tabDefs() { return this.data.type === 'LISTENING' ? LISTENING_TABS : CONSULT_TABS; },

  async loadOrders(reset) {
    if (reset) this.setData({ loading: true, error: '', nextCursor: null, loadingMore: false });
    try {
      const params = { role: 'COUNSELOR', type: this.data.type, tab: this.data.tab };
      if (this.data.type === 'CONSULT' && this.data.tab === 'PENDING_CONSULT') {
        params.subTab = this.data.subTab || 'PENDING_CONFIRM';
      }
      if (!reset && this.data.nextCursor) params.cursor = this.data.nextCursor;
      const d = await get('/api/v1/app/orders', params);
      const counts = d.counts || {};
      const items = (d.items || []).map(mapItem);
      const tabs = this.tabDefs().map((t) => Object.assign({}, t, { count: counts[t.key] == null ? '' : counts[t.key] }));
      const subCounts = d.subCounts || {};
      const showSub = this.data.type === 'CONSULT' && this.data.tab === 'PENDING_CONSULT';
      const activeSub = this.data.subTab || 'PENDING_CONFIRM';
      const subTabs = showSub ? SUB_TABS.map((s) => Object.assign({}, s, { count: subCounts[s.key] || 0 })) : [];
      this.setData({
        loading: false,
        items: reset ? items : this.data.items.concat(items),
        nextCursor: d.nextCursor || null,
        tabs,
        subTabs
      });
    } catch (e) {
      if (reset) this.setData({ loading: false, error: e.message || '加载失败' });
      else showError(e);
    }
  },

  async onReachBottom() {
    if (this.data.loadingMore || !this.data.nextCursor) return;
    this.setData({ loadingMore: true });
    await this.loadOrders(false);
    this.setData({ loadingMore: false });
  },

  onTabTap(e) {
    const key = e.currentTarget.dataset.key;
    if (key === this.data.tab) return;
    const sub = key === 'PENDING_CONSULT' && this.data.type === 'CONSULT' ? 'PENDING_CONFIRM' : '';
    this.setData({ tab: key, subTab: sub, items: [] }, () => this.loadOrders(true));
  },

  onSubTabTap(e) {
    const key = e.currentTarget.dataset.key;
    if (key === (this.data.subTab || 'PENDING_CONFIRM')) return;
    this.setData({ subTab: key, items: [] }, () => this.loadOrders(true));
  },

  onCardTap(e) {
    const id = e.currentTarget.dataset.id;
    wx.navigateTo({ url: `/pages/counselor-order-detail/counselor-order-detail?id=${id}` });
  },

  async fetchDetail(orderId) {
    this.detailCache = this.detailCache || {};
    if (!this.detailCache[orderId]) this.detailCache[orderId] = await get(`/api/v1/app/orders/${orderId}`);
    return this.detailCache[orderId];
  },

  async onChat(e) {
    const id = e.currentTarget.dataset.id;
    try {
      const d = await this.fetchDetail(id);
      const conv = d.conversation || {};
      const sessionId = conv.conversationId || conv.sessionId;
      if (!sessionId) { wx.showToast({ title: '当前订单暂未开启会话', icon: 'none' }); return; }
      wx.navigateTo({ url: `/pages/chat/chat?sessionId=${sessionId}` });
    } catch (err) { showError(err); }
  },

  onRecord(e) {
    const id = e.currentTarget.dataset.id;
    wx.navigateTo({ url: `/pages/counselor-record-form/counselor-record-form?orderId=${id}` });
  },

  async onStart(e) {
    const id = e.currentTarget.dataset.id;
    const item = this.data.items.find((it) => String(it.orderId) === String(id));
    try {
      const d = await this.fetchDetail(id);
      const conv = d.conversation || {};
      const sessionId = conv.conversationId || conv.sessionId;
      if (!sessionId) { wx.showToast({ title: '会话尚未建立，请稍后再试', icon: 'none' }); return; }
      const mode = d.serviceMode || '';
      const callType = mode === 'VIDEO' ? 'VIDEO' : 'VOICE';
      const title = encodeURIComponent(d.userNickname || '来访者');
      const avatar = encodeURIComponent(C.usableAvatar(d.userProfile && d.userProfile.avatar));
      wx.navigateTo({ url: `/pages/listen-call/listen-call?sessionId=${sessionId}&callType=${callType}&title=${title}&avatar=${avatar}` });
    } catch (err) { showError(err); }
  },

  onEnd(e) {
    const id = e.currentTarget.dataset.id;
    wx.showModal({
      title: '结束咨询',
      content: '结束后将停止服务计时并进入待评价，确认结束本次服务吗？建议先提交咨询小记。',
      confirmText: '结束咨询',
      confirmColor: '#FF883D',
      success: async (res) => {
        if (!res.confirm) return;
        try {
          const d = await this.fetchDetail(id);
          const conv = d.conversation || {};
          const sessionId = conv.conversationId || conv.sessionId;
          if (!sessionId) { wx.showToast({ title: '会话尚未建立', icon: 'none' }); return; }
          await post(`/api/v1/app/sessions/${sessionId}/end`, {});
          wx.showToast({ title: '服务已结束', icon: 'success' });
          this.detailCache = {};
          this.loadOrders(true);
        } catch (err) { showError(err); }
      }
    });
  },

  onBack() { C.goBack('/pages/counselor-workbench/counselor-workbench'); }
});
