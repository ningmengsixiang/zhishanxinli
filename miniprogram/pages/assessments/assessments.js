const { get, showError } = require('../../utils/request');
const fmt = require('../../utils/format');

const CATEGORIES = ['全部', '情感', '性格', '健康', '职场', '人际', '能力', '亲子'];

const SORT_OPTIONS = [
  { label: '综合排序', value: 'DEFAULT' },
  { label: '价格最低', value: 'PRICE_ASC' },
  { label: '价格最高', value: 'PRICE_DESC' },
  { label: '题目最多', value: 'QUESTION_DESC' }
];

function guessCategory(title, description) {
  const text = `${title || ''} ${description || ''}`;
  if (/恋|情感|婚|伴侣/.test(text)) return '情感';
  if (/性格|人格|MBTI|内向|外向/.test(text)) return '性格';
  if (/职场|职业|工作/.test(text)) return '职场';
  if (/人际|社交|沟通/.test(text)) return '人际';
  if (/能力|智力|专注/.test(text)) return '能力';
  if (/亲子|孩子|家庭|父母/.test(text)) return '亲子';
  return '健康';
}

Page({
  data: {
    loading: true,
    error: '',
    keyword: '',
    categories: CATEGORIES,
    category: '全部',
    sort: 'DEFAULT',
    sortLabel: '综合排序',
    sortOpen: false,
    sortOptions: SORT_OPTIONS,
    allItems: [],
    items: []
  },

  onShow() {
    if (!this.data.allItems.length) this.loadData();
  },

  async loadData() {
    this.setData({ loading: true, error: '' });
    try {
      const data = await get('/api/v1/app/assessments', { cursor: '' });
      const allItems = (data.items || []).map((a) => ({
        assessmentId: a.assessmentId,
        title: a.title,
        description: a.description || '',
        category: guessCategory(a.title, a.description),
        coverUrl: '/assets/design/assessment-cover.jpg',
        questionCount: a.questionCount || 0,
        estimatedMinutes: a.estimatedMinutes || 0,
        priceCent: a.priceCent,
        priceText: fmt.price(a.priceCent),
        isFree: Number(a.priceCent || 0) === 0,
        metaText: `${a.questionCount || 0}题 · 约${a.estimatedMinutes || 0}分钟`
      }));
      this.setData({ loading: false, allItems }, () => this.applyFilter());
    } catch (e) {
      this.setData({ loading: false, error: e.message || '加载失败' });
      showError(e);
    }
  },

  onKeywordInput(e) {
    this.setData({ keyword: e.detail.value }, () => this.applyFilter());
  },

  onSearch(e) {
    this.setData({ keyword: (e.detail.value || '').trim() }, () => this.applyFilter());
  },

  onCategory(e) {
    this.setData({ category: e.currentTarget.dataset.category }, () => this.applyFilter());
  },

  toggleSort() {
    this.setData({ sortOpen: !this.data.sortOpen });
  },

  onSort(e) {
    const value = e.currentTarget.dataset.value;
    const found = SORT_OPTIONS.find((x) => x.value === value);
    this.setData({ sort: value, sortLabel: found ? found.label : '综合排序', sortOpen: false }, () => this.applyFilter());
  },

  closeSort() {
    this.setData({ sortOpen: false });
  },

  applyFilter() {
    const keyword = (this.data.keyword || '').trim();
    let items = this.data.allItems.slice();
    if (this.data.category !== '全部') {
      items = items.filter((x) => x.category === this.data.category);
    }
    if (keyword) {
      items = items.filter((x) => (x.title + x.description).indexOf(keyword) >= 0);
    }
    const sort = this.data.sort;
    if (sort === 'PRICE_ASC') items.sort((a, b) => a.priceCent - b.priceCent);
    if (sort === 'PRICE_DESC') items.sort((a, b) => b.priceCent - a.priceCent);
    if (sort === 'QUESTION_DESC') items.sort((a, b) => b.questionCount - a.questionCount);
    this.setData({ items });
  },

  openDetail(e) {
    wx.navigateTo({ url: `/pages/assessment-detail/assessment-detail?id=${e.currentTarget.dataset.id}` });
  }
});