const { get, showError } = require('../../utils/request');
const { isLoggedIn } = require('../../utils/auth');
const design = require('../../utils/design');

const CATEGORY_OPTIONS = [
  { label: '全部困扰', value: '' },
  { label: '恋爱情感', value: '恋爱情感' },
  { label: '婚姻家庭', value: '婚姻家庭' },
  { label: '情绪压力', value: '情绪压力' },
  { label: '人际关系', value: '人际关系' },
  { label: '个人成长', value: '个人成长' },
  { label: '亲子教育', value: '亲子教育' }
];

const CITY_OPTIONS = [
  { label: '不限地区', value: '' },
  { label: '济宁', value: '济宁' },
  { label: '杭州', value: '杭州' },
  { label: '北京', value: '北京' },
  { label: '上海', value: '上海' },
  { label: '广州', value: '广州' },
  { label: '深圳', value: '深圳' },
  { label: '成都', value: '成都' },
  { label: '南京', value: '南京' },
  { label: '武汉', value: '武汉' }
];

const SORT_OPTIONS = [
  { label: '综合推荐', value: 'RECOMMEND' },
  { label: '评分优先', value: 'RATING_DESC' },
  { label: '价格最低', value: 'PRICE_ASC' }
];

const MODE_OPTIONS = [
  { label: '不限方式', value: '' },
  { label: '视频咨询', value: 'VIDEO' },
  { label: '语音咨询', value: 'VOICE' },
  { label: '文字咨询', value: 'TEXT' },
  { label: '线下面询', value: 'ONSITE' }
];

const QUICK_TAGS = [
  { label: '现在有空', value: 'NOW_AVAILABLE' },
  { label: '今日可约', value: 'TODAY_AVAILABLE' },
  { label: '心理医生', value: 'PSYCHIATRIST' },
  { label: '海外专家', value: 'OVERSEAS' }
];

Page({
  data: {
    keyword: '',
    showSearch: false,
    filterPanel: '',
    categoryOptions: CATEGORY_OPTIONS,
    cityOptions: CITY_OPTIONS,
    sortOptions: SORT_OPTIONS,
    modeOptions: MODE_OPTIONS,
    quickTags: QUICK_TAGS,
    category: '',
    categoryLabel: '困扰',
    city: '',
    cityLabel: '地区',
    sort: 'RECOMMEND',
    sortLabel: '排序',
    mode: '',
    modeLabel: '筛选',
    quickTag: '',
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
    let changed = false;
    const pendingKeyword = wx.getStorageSync('zs_consult_keyword');
    if (pendingKeyword !== undefined && pendingKeyword !== '') {
      wx.removeStorageSync('zs_consult_keyword');
      this.setData({ keyword: pendingKeyword, showSearch: true, category: '', categoryLabel: '困扰' });
      changed = true;
    }
    const pendingCategory = wx.getStorageSync('zs_consult_category');
    if (pendingCategory !== undefined && pendingCategory !== '') {
      wx.removeStorageSync('zs_consult_category');
      const found = CATEGORY_OPTIONS.find((x) => x.value === pendingCategory);
      if (found) {
        this.setData({ category: found.value, categoryLabel: found.label === '全部困扰' ? '困扰' : found.label, keyword: '', showSearch: false });
        changed = true;
      }
    }
    if (changed || !this.data.items.length) this.reload();
  },

  onPullDownRefresh() {
    this.reload().finally(() => wx.stopPullDownRefresh());
  },

  onReachBottom() {
    if (this.data.hasMore && !this.data.loading) this.loadMore();
  },

  toggleSearch() {
    this.setData({ showSearch: !this.data.showSearch });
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

  openPanel(e) {
    const panel = e.currentTarget.dataset.panel;
    this.setData({ filterPanel: this.data.filterPanel === panel ? '' : panel });
  },

  closePanel() {
    this.setData({ filterPanel: '' });
  },

  onCategory(e) {
    const value = e.currentTarget.dataset.value;
    const found = CATEGORY_OPTIONS.find((x) => x.value === value);
    this.setData({
      category: value,
      categoryLabel: value ? (found ? found.label : value) : '困扰',
      filterPanel: '',
      keyword: ''
    }, () => this.reload());
  },

  onCity(e) {
    const value = e.currentTarget.dataset.value;
    this.setData({
      city: value,
      cityLabel: value || '地区',
      filterPanel: ''
    }, () => this.reload());
  },

  onSort(e) {
    const value = e.currentTarget.dataset.value;
    this.setData({
      sort: value,
      sortLabel: value === 'RECOMMEND' ? '排序' : (SORT_OPTIONS.find((x) => x.value === value) || {}).label,
      filterPanel: ''
    }, () => this.reload());
  },

  onMode(e) {
    const value = e.currentTarget.dataset.value;
    const found = MODE_OPTIONS.find((x) => x.value === value);
    this.setData({
      mode: value,
      modeLabel: value ? (found ? found.label.replace('咨询', '') : '筛选') : '筛选',
      filterPanel: ''
    }, () => this.reload());
  },

  onQuickTag(e) {
    const value = e.currentTarget.dataset.value;
    this.setData({ quickTag: this.data.quickTag === value ? '' : value }, () => this.reload());
  },

  clearFilter() {
    this.setData({
      keyword: '',
      category: '',
      categoryLabel: '困扰',
      city: '',
      cityLabel: '地区',
      sort: 'RECOMMEND',
      sortLabel: '排序',
      mode: '',
      modeLabel: '筛选',
      quickTag: '',
      filterPanel: ''
    }, () => this.reload());
  },

  reload() {
    this.setData({ loading: true, error: '', items: [], nextCursor: null, hasMore: false }, () => this.fetchPage(true));
  },

  loadMore() {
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
        if (this.data.category) params.category = this.data.category;
        if (this.data.city) params.city = this.data.city;
        if (this.data.mode) params.mode = this.data.mode;
        if (this.data.quickTag) params.quickTag = this.data.quickTag;
        if (this.data.sort && this.data.sort !== 'RECOMMEND') params.sort = this.data.sort;
        data = await get('/api/v1/app/counselors', params);
      }
      const base = isReset ? 0 : this.data.items.length;
      const pageItems = (data.items || []).map((c, index) => design.counselorCard(c, base + index));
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
  },

  openGuide() {
    wx.navigateTo({ url: '/pages/about/about?type=guide' });
  }
});