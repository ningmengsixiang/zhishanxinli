const { get, showError } = require('../../utils/request');
const { isLoggedIn } = require('../../utils/auth');
const design = require('../../utils/design');

const SORT_OPTIONS = [
  { label: '综合排序', value: 'COMPREHENSIVE' },
  { label: '价格最低', value: 'PRICE_ASC' },
  { label: '评价最高', value: 'RATING_DESC' },
  { label: '价格最高', value: 'PRICE_DESC' }
];

const GENDER_OPTIONS = [
  { label: '不限性别', value: '' },
  { label: '女倾听师', value: 'FEMALE' },
  { label: '男倾听师', value: 'MALE' }
];

const AGE_OPTIONS = [
  { label: '不限年龄', value: '' },
  { label: '18岁以下', value: 'BELOW_18' },
  { label: '18-25岁', value: 'AGE_18_25' },
  { label: '26-35岁', value: 'AGE_26_35' },
  { label: '36-45岁', value: 'AGE_36_45' },
  { label: '46-55岁', value: 'AGE_46_55' },
  { label: '55岁以上', value: 'ABOVE_55' }
];

const SPECIALTY_OPTIONS = [
  { label: '不限方向', value: '' },
  { label: '情绪压力', value: '情绪压力' },
  { label: '婚恋情感', value: '婚恋情感' },
  { label: '亲子教育', value: '亲子教育' },
  { label: '人际关系', value: '人际关系' },
  { label: '个人成长', value: '个人成长' }
];

Page({
  data: {
    keyword: '',
    panel: '',
    sortOptions: SORT_OPTIONS,
    genderOptions: GENDER_OPTIONS,
    ageOptions: AGE_OPTIONS,
    specialtyOptions: SPECIALTY_OPTIONS,
    sort: 'COMPREHENSIVE',
    gender: '',
    ageRange: '',
    specialty: '',
    sortLabel: '综合排序',
    genderAgeLabel: '性别年龄',
    specialtyLabel: '擅长方向',
    items: [],
    allItems: [],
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

  openPanel(e) {
    const panel = e.currentTarget.dataset.panel;
    this.setData({ panel: this.data.panel === panel ? '' : panel });
  },

  closePanel() {
    this.setData({ panel: '' });
  },

  onKeywordInput(e) {
    const keyword = (e.detail.value || '').trim();
    this.setData({ keyword });
    this.applyKeyword(keyword);
  },

  onSearch(e) {
    const keyword = (e.detail.value || '').trim();
    this.setData({ keyword });
    this.applyKeyword(keyword);
  },

  applyKeyword(keyword) {
    const all = this.data.allItems || [];
    const items = keyword ? all.filter((x) => (x.name || '').indexOf(keyword) >= 0) : all;
    this.setData({ items });
  },

  onSort(e) {
    const value = e.currentTarget.dataset.value;
    const found = SORT_OPTIONS.find((x) => x.value === value);
    this.setData({ sort: value, sortLabel: found ? found.label : '综合排序', panel: '' }, () => this.reload());
  },

  onGender(e) {
    const value = e.currentTarget.dataset.value;
    this.setData({ gender: value }, () => {
      this.updateGenderAgeLabel();
      this.reload();
    });
  },

  onAge(e) {
    const value = e.currentTarget.dataset.value;
    this.setData({ ageRange: value }, () => {
      this.updateGenderAgeLabel();
      this.reload();
    });
  },

  updateGenderAgeLabel() {
    const g = GENDER_OPTIONS.find((x) => x.value === this.data.gender);
    const a = AGE_OPTIONS.find((x) => x.value === this.data.ageRange);
    const parts = [];
    if (this.data.gender && g) parts.push(g.label.replace('倾听师', ''));
    if (this.data.ageRange && a) parts.push(a.label.replace('岁', ''));
    this.setData({ genderAgeLabel: parts.length ? parts.join(' · ') : '性别年龄' });
  },

  onSpecialty(e) {
    const value = e.currentTarget.dataset.value;
    const found = SPECIALTY_OPTIONS.find((x) => x.value === value);
    this.setData({ specialty: value, specialtyLabel: value && found ? found.label : '擅长方向', panel: '' }, () => this.reload());
  },

  clearFilter() {
    this.setData({
      keyword: '',
      sort: 'COMPREHENSIVE',
      sortLabel: '综合排序',
      gender: '',
      ageRange: '',
      genderAgeLabel: '性别年龄',
      specialty: '',
      specialtyLabel: '擅长方向',
      panel: ''
    }, () => this.reload());
  },

  reload() {
    this.setData({ loading: true, error: '', items: [], allItems: [], nextCursor: null, hasMore: false }, () => this.fetchPage(true));
  },

  loadMore() {
    if (!this.data.hasMore || this.data.loading) return;
    this.setData({ loading: true });
    this.fetchPage(false);
  },

  async fetchPage(isReset) {
    try {
      const params = { sort: this.data.sort, cursor: isReset ? '' : this.data.nextCursor };
      if (this.data.gender) params.gender = this.data.gender;
      if (this.data.ageRange) params.ageRange = this.data.ageRange;
      if (this.data.specialty) params.specialties = this.data.specialty;
      const data = await get('/api/v1/app/listening/counselors', params);
      const base = isReset ? 0 : this.data.allItems.length;
      const page = (data.items || []).map((c, index) => design.listenerCard(c, base + index));
      const allItems = isReset ? page : this.data.allItems.concat(page);
      const keyword = this.data.keyword.trim();
      const items = keyword ? allItems.filter((x) => (x.name || '').indexOf(keyword) >= 0) : allItems;
      this.setData({
        allItems,
        items,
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
  },

  callListener(e) {
    const id = e.currentTarget.dataset.id;
    const item = this.data.items.find((x) => String(x.id) === String(id));
    if (item && !item.canCall) {
      wx.showToast({ title: '倾听师忙碌中，可先查看主页', icon: 'none' });
      return;
    }
    wx.navigateTo({ url: `/pages/listener/listener?id=${id}` });
  }
});