const { get, showError } = require('../../utils/request');
const fmt = require('../../utils/format');

Page({
  data: {
    tabs: [{ type: 'ALL', typeLabel: '全部' }],
    type: 'ALL',
    items: [],
    nextCursor: null,
    hasMore: false,
    loading: true,
    error: ''
  },

  onLoad() {
    this.reload();
  },

  onReachBottom() {
    if (this.data.hasMore && !this.data.loading) this.loadMore();
  },

  onType(e) {
    const type = e.currentTarget.dataset.type;
    if (type === this.data.type) return;
    this.setData({ type }, () => this.reload());
  },

  resetType() {
    this.setData({ type: 'ALL' }, () => this.reload());
  },

  async reload() {
    this.setData({ loading: true, error: '', items: [], nextCursor: null, hasMore: false }, () => this.fetchPage(true));
  },

  async loadMore() {
    if (!this.data.hasMore || this.data.loading) return;
    this.setData({ loading: true });
    this.fetchPage(false);
  },

  async fetchPage(isReset) {
    try {
      const params = { cursor: isReset ? '' : this.data.nextCursor };
      if (this.data.type !== 'ALL') params.type = this.data.type;
      const data = await get('/api/v1/app/meditations', params);
      const tabs = (data.tabs || [{ type: 'ALL', typeLabel: '全部' }]).map((t) => ({
        type: t.type,
        typeLabel: t.typeLabel,
        count: t.count
      }));
      const items = (data.items || []).map((item) => ({
        contentId: item.contentId,
        type: item.type,
        typeLabel: item.typeLabel || '内容',
        title: item.title,
        summary: item.summary || '',
        category: item.category || '心理百科',
        durationMin: item.durationMin,
        bodyUrl: fmt.assetUrl(item.bodyUrl),
        coverUrl: fmt.assetUrl(item.coverUrl),
        publishedDate: fmt.formatDateTime(item.publishedAt).slice(0, 10),
        coverChar: fmt.initial(item.title),
        tone: fmt.contentTone(item.type)
      }));
      this.setData({
        tabs,
        items: isReset ? items : this.data.items.concat(items),
        nextCursor: data.nextCursor || null,
        hasMore: Boolean(data.nextCursor || data.hasMore),
        loading: false
      });
    } catch (e) {
      this.setData({ loading: false, error: e.message || '加载失败' });
      if (!isReset) showError(e);
    }
  },

  openDetail(e) {
    const id = Number(e.currentTarget.dataset.id);
    const item = this.data.items.find((x) => x.contentId === id);
    if (item) wx.setStorageSync('zs_active_content', item);
    wx.navigateTo({ url: `/pages/content-detail/content-detail?id=${id}` });
  }
});