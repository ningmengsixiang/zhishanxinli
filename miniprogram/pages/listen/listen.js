const { get, showError } = require('../../utils/request');
const { isLoggedIn } = require('../../utils/auth');
const fmt = require('../../utils/format');

Page({
  data: {
    sortOptions: [
      { label: '综合推荐', value: 'COMPREHENSIVE' },
      { label: '价格最低', value: 'PRICE_ASC' },
      { label: '评分优先', value: 'RATING_DESC' }
    ],
    sort: 'COMPREHENSIVE',
    genderOptions: [
      { label: '不限性别', value: '' },
      { label: '倾听师 · 女', value: 'FEMALE' },
      { label: '倾听师 · 男', value: 'MALE' }
    ],
    gender: '',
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
    if (!this.data.items.length) this.reload();
  },

  onPullDownRefresh() {
    this.reload().finally(() => wx.stopPullDownRefresh());
  },

  onReachBottom() {
    if (this.data.hasMore && !this.data.loading) this.loadMore();
  },

  onSort(e) {
    const value = e.currentTarget.dataset.value;
    if (value === this.data.sort) return;
    this.setData({ sort: value }, () => this.reload());
  },

  onGender(e) {
    const value = e.currentTarget.dataset.value;
    if (value === this.data.gender) return;
    this.setData({ gender: value }, () => this.reload());
  },

  clearFilter() {
    this.setData({ sort: 'COMPREHENSIVE', gender: '' }, () => this.reload());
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
      const params = { sort: this.data.sort, cursor: isReset ? '' : this.data.nextCursor };
      if (this.data.gender) params.gender = this.data.gender;
      const data = await get('/api/v1/app/listening/counselors', params);
      const page = (data.items || []).map((c) => ({
        counselorId: c.counselorId,
        name: c.name,
        avatarUrl: fmt.assetUrl(c.avatar),
        initial: fmt.initial(c.name),
        workStatus: c.workStatus,
        workStatusLabel: c.workStatusLabel,
        city: c.city,
        genderLabel: c.gender === 'FEMALE' ? '女' : c.gender === 'MALE' ? '男' : '专业倾听',
        education: c.education,
        ratingText: c.rating !== null && c.rating !== undefined ? Number(c.rating).toFixed(1) : '暂无',
        serviceCount: c.serviceCount,
        priceCent: c.priceCent,
        priceText: fmt.price(c.priceCent),
        isFree: Number(c.priceCent || 0) === 0,
        durationMin: c.durationMin,
        bio: c.bio,
        tags: (c.specialties || []).slice(0, 3)
      }));
      this.setData({
        items: isReset ? page : this.data.items.concat(page),
        total: data.total || 0,
        nextCursor: data.nextCursor || null,
        hasMore: Boolean(data.nextCursor),
        loading: false
      });
    } catch (e) {
      this.setData({ loading: false, error: e.message || '加载失败' });
      if (!isReset) showError(e);
    }
  },

  openDetail(e) {
    wx.navigateTo({ url: `/pages/listener/listener?id=${e.currentTarget.dataset.id}` });
  }
});