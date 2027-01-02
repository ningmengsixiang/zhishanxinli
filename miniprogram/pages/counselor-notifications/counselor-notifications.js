const { get, showError } = require('../../utils/request');
const C = require('../../utils/counselor');

Page({
  data: {
    statusBarHeight: 20,
    loading: true,
    error: '',
    items: [],
    nextCursor: null,
    loadingMore: false
  },

  onLoad() {
    this.setData({ statusBarHeight: C.statusBarHeight() });
    this.load(true);
  },

  async load(reset) {
    if (reset) this.setData({ loading: true, error: '', nextCursor: null });
    try {
      const params = { userType: 'COUNSELOR', markRead: 'true' };
      if (!reset && this.data.nextCursor) params.cursor = this.data.nextCursor;
      const d = await get('/api/v1/app/notifications', params);
      const incoming = (d.items || []).map((it) => ({
        notificationId: it.notificationId,
        title: it.title || '服务通知',
        body: it.body || '',
        dateText: C.fmtMdHm(it.createdAt),
        read: !!it.read
      }));
      this.setData({
        loading: false,
        items: reset ? incoming : this.data.items.concat(incoming),
        nextCursor: d.nextCursor || null
      });
    } catch (e) {
      if (reset) this.setData({ loading: false, error: e.message || '加载失败' });
      else showError(e);
    }
  },

  async onReachBottom() {
    if (this.data.loadingMore || !this.data.nextCursor) return;
    this.setData({ loadingMore: true });
    await this.load(false);
    this.setData({ loadingMore: false });
  },

  onBack() { C.goBack('/pages/counselor-messages/counselor-messages'); }
});
