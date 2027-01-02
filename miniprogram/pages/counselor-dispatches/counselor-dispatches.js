const { get, post, showError } = require('../../utils/request');
const fmt = require('../../utils/format');

const TABS = [
  { value: 'ALL', label: '全部' },
  { value: 'WAITING', label: '等待接单' },
  { value: 'ACCEPTED', label: '接单成功' },
  { value: 'FAILED_TIMEOUT', label: '接单失败' }
];

const STATUS_TEXT = {
  WAITING: '等待接单',
  ACCEPTED: '接单成功',
  FAILED_TIMEOUT: '接单失败',
  CANCELED: '已取消'
};

const STATUS_TONE = {
  WAITING: 'waiting',
  ACCEPTED: 'accepted',
  FAILED_TIMEOUT: 'failed',
  CANCELED: 'canceled'
};

function parseDate(raw) {
  if (!raw) return null;
  const d = new Date(String(raw).replace(/-/g, '/').replace('T', ' '));
  return Number.isNaN(d.getTime()) ? null : d;
}

function pad(n) { return `${n}`.padStart(2, '0'); }

function shortTime(raw) {
  const d = parseDate(raw);
  if (!d) return '';
  return `${pad(d.getMonth() + 1)}月${pad(d.getDate())}日 ${pad(d.getHours())}:${pad(d.getMinutes())}`;
}

function durationText(startRaw, endRaw) {
  const start = parseDate(startRaw);
  if (!start) return '—';
  const end = parseDate(endRaw) || new Date();
  let ms = end.getTime() - start.getTime();
  if (ms < 0) ms = 0;
  const min = Math.floor(ms / 60000);
  const sec = Math.floor((ms % 60000) / 1000);
  if (min <= 0) return `${sec}秒`;
  return `${min}分钟${sec}秒`;
}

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
      const items = (res.items || []).map((d) => {
        const status = d.status || 'WAITING';
        const failed = status === 'FAILED_TIMEOUT';
        const endRaw = status === 'ACCEPTED' ? (d.acceptedAt || d.createdAt) : (failed ? d.timeoutAt : null);
        const priceText = d.priceCent === 0 ? '0.00' : fmt.price(d.priceCent || 0);
        const parts = [d.userNickname || '来访用户', d.serviceModeLabel || '图文', `${d.durationMin || 0}分钟`];
        return {
          dispatchId: d.dispatchId,
          orderId: d.orderId,
          orderNo: d.orderNo,
          status,
          statusText: STATUS_TEXT[status] || status,
          statusTone: STATUS_TONE[status] || 'waiting',
          packageName: d.packageName || '倾诉服务',
          metaLine: parts.join(' ｜ '),
          priceText,
          failReason: failed ? (d.failReason || '超时接单') : '',
          handledText: durationText(d.createdAt, endRaw),
          createdText: shortTime(d.createdAt),
          canAccept: Boolean(d.canAccept),
          orderNoText: d.orderNo || ''
        };
      });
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
  }
});
