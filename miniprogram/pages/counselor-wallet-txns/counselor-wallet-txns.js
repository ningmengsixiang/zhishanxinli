const { get, showError } = require('../../utils/request');

function yuan(cent) { return (Number(cent || 0) / 100).toFixed(2); }
function fmtTime(s) { return s ? String(s).replace('T', ' ').slice(0, 16) : ''; }

function decorate(it) {
  const amt = Number(it.amountCent || 0);
  return {
    id: it.transactionId,
    typeLabel: it.typeLabel || '',
    balanceTypeLabel: it.balanceTypeLabel || '',
    amountText: (amt >= 0 ? '+' : '-') + yuan(Math.abs(amt)),
    direction: amt >= 0 ? 'IN' : 'OUT',
    statusLabel: it.statusLabel || '',
    remark: it.remark || '',
    createdText: fmtTime(it.createdAt),
    balanceAfterText: yuan(it.balanceAfterCent)
  };
}

Page({
  data: { items: [], loading: true, loadingMore: false, nextCursor: null, error: '', filter: '' },
  onLoad() { this.load(true); },
  onPullDownRefresh() { this.load(true).then(() => wx.stopPullDownRefresh()); },
  onReachBottom() { this.load(false); },
  onFilter(e) {
    const f = e.currentTarget.dataset.filter || '';
    if (f === this.data.filter) return;
    this.setData({ filter: f });
    this.load(true);
  },
  async load(reset) {
    if (!reset && (!this.data.nextCursor || this.data.loadingMore)) return;
    if (reset) this.setData({ loading: true, error: '' });
    else this.setData({ loadingMore: true });
    try {
      const params = {};
      if (this.data.filter) params.balanceType = this.data.filter;
      if (!reset && this.data.nextCursor) params.cursor = this.data.nextCursor;
      const res = await get('/api/v1/app/wallet/transactions', params);
      const list = (res.items || []).map(decorate);
      this.setData({
        items: reset ? list : this.data.items.concat(list),
        nextCursor: res.nextCursor || null,
        loading: false, loadingMore: false
      });
    } catch (e) {
      this.setData({ loading: false, loadingMore: false, error: e.message || '加载失败' });
      if (!reset) showError(e, '加载失败');
    }
  }
});
