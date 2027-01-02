const { get, showError } = require('../../utils/request');

function yuan(cent) { return (Number(cent || 0) / 100).toFixed(2); }
function fmtTime(s) { return s ? String(s).replace('T', ' ').slice(0, 16) : ''; }

function decorate(it) {
  const bank = it.bankInfo || {};
  return {
    id: it.withdrawalId,
    withdrawNo: it.withdrawNo || '',
    amountText: yuan(it.amountCent),
    statusLabel: it.statusLabel || '',
    status: it.status || '',
    balanceTypeLabel: it.balanceTypeLabel || '',
    bankText: [bank.bankName, bank.cardNoMasked || (bank.cardNoTail ? `**** **** **** ${bank.cardNoTail}` : '')].filter(Boolean).join(' '),
    createdText: fmtTime(it.createdAt),
    rejectReason: it.rejectReason || ''
  };
}

Page({
  data: { items: [], loading: true, loadingMore: false, nextCursor: null, error: '' },
  onLoad() { this.load(true); },
  onPullDownRefresh() { this.load(true).then(() => wx.stopPullDownRefresh()); },
  onReachBottom() { this.load(false); },
  async load(reset) {
    if (!reset && (!this.data.nextCursor || this.data.loadingMore)) return;
    if (reset) this.setData({ loading: true, error: '' });
    else this.setData({ loadingMore: true });
    try {
      const params = {};
      if (!reset && this.data.nextCursor) params.cursor = this.data.nextCursor;
      const res = await get('/api/v1/app/wallet/withdrawals', params);
      const list = (res.items || []).map(decorate);
      this.setData({
        items: reset ? list : this.data.items.concat(list),
        nextCursor: res.nextCursor || null,
        total: res.total || 0,
        loading: false, loadingMore: false
      });
    } catch (e) {
      this.setData({ loading: false, loadingMore: false, error: e.message || '加载失败' });
      if (!reset) showError(e, '加载失败');
    }
  }
});
