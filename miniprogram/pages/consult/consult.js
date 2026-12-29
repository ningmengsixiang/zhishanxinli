const { get, showError } = require('../../utils/request');
const { isLoggedIn } = require('../../utils/auth');
const fmt = require('../../utils/format');

Page({
  data: {
    keyword: '',
    categories: ['全部', '情绪压力', '亲子教育', '婚姻家庭', '职场压力', '自我成长'],
    category: '全部',
    sortOptions: [
      { label: '综合推荐', value: '' },
      { label: '评分优先', value: 'RATING_DESC' },
      { label: '价格最低', value: 'PRICE_ASC' }
    ],
    sort: '',
    items: [],
    total: 0,
    nextCursor: null,
    hasMore: false,
    loading: true,
    error: ''
  },

  onShow() {
    if (!isLoggedIn()) {
      wx.navigateTo({ url: '/pages/login/login' });
      return;
    }
    const pending = wx.getStorageSync('zs_consult_keyword');
    if (pending !== undefined && pending !== '') {
      wx.removeStorageSync('zs_consult_keyword');
      this.setData({ keyword: pending, category: '全部' }, () => this.reload());
      return;
    }
    if (!this.data.items.length) this.reload();
  },

  onPullDownRefresh() {
    this.reload().finally(() => wx.stopPullDownRefresh());
  },

  onReachBottom() {
    if (this.data.hasMore && !this.data.loading) this.loadMore();
  },

  onKeywordInput(e) {
    this.setData({ keyword: e.detail.value });
  },

  onSearch(e) {
    this.setData({ keyword: (e.detail.value || '').trim() }, () => this.reload());
  },

  onClearSearch() {
    this.setData({ keyword: '' }, () => this.reload());
  },

  onCategory(e) {
    const value = e.currentTarget.dataset.value;
    if (value === this.data.category) return;
    this.setData({ category: value }, () => this.reload());
  },

  onSort(e) {
    const value = e.currentTarget.dataset.value;
    if (value === this.data.sort) return;
    this.setData({ sort: value }, () => this.reload());
  },

  clearFilter() {
    this.setData({ keyword: '', category: '全部', sort: '' }, () => this.reload());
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
      const keyword = this.data.keyword.trim();
      let data;
      if (keyword) {
        data = await get('/api/v1/app/search/counselors', {
          keyword,
          type: 'COUNSELOR',
          cursor: isReset ? '' : this.data.nextCursor
        });
      } else {
        const params = { cursor: isReset ? '' : this.data.nextCursor };
        if (this.data.category !== '全部') params.category = this.data.category;
        if (this.data.sort) params.sort = this.data.sort;
        data = await get('/api/v1/app/counselors', params);
      }
      const pageItems = (data.items || []).map((c) => ({
        id: c.id,
        name: c.name,
        avatarUrl: fmt.assetUrl(c.avatar),
        initial: fmt.initial(c.name),
        yearsExp: c.yearsExp,
        city: c.city,
        district: c.district,
        workStatus: c.workStatus,
        specialtiesText: (c.specialties || []).join(' · ') || '心理支持',
        tags: (c.specialties || []).slice(0, 3),
        priceFromCent: c.priceFromCent,
        priceText: fmt.price(c.priceFromCent),
        ratingText: c.rating !== null && c.rating !== undefined ? Number(c.rating).toFixed(1) : '暂无',
        serviceCount: c.serviceCount,
        availability: c.availability || {}
      }));
      this.setData({
        items: isReset ? pageItems : this.data.items.concat(pageItems),
        total: data.total || 0,
        nextCursor: data.nextCursor || null,
        hasMore: Boolean(data.hasMore || data.nextCursor),
        loading: false
      });
    } catch (e) {
      this.setData({ loading: false, error: e.message || '加载失败' });
      if (!isReset) showError(e);
    }
  },

  openDetail(e) {
    wx.navigateTo({ url: `/pages/counselor/counselor?id=${e.currentTarget.dataset.id}` });
  }
});