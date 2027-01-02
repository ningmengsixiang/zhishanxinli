const { get, showError } = require('../../utils/request');
const fmt = require('../../utils/format');

const CATEGORIES = [
  { label: '恋爱情感', category: '恋爱情感', icon: '/assets/design/wiki-cat-love.jpg' },
  { label: '婚姻家庭', category: '婚姻家庭', icon: '/assets/design/wiki-cat-marriage.jpg' },
  { label: '情绪压力', category: '情绪压力', icon: '/assets/design/wiki-cat-emotion.jpg' },
  { label: '人际关系', category: '人际关系', icon: '/assets/design/wiki-cat-social.jpg' },
  { label: '亲子教育', category: '亲子教育', icon: '/assets/design/wiki-cat-parent.jpg' },
  { label: '职场发展', category: '职场发展', icon: '/assets/design/wiki-cat-career.jpg' },
  { label: '心理健康', category: '心理健康', icon: '/assets/design/wiki-cat-mind.jpg' },
  { label: '个人成长', category: '个人成长', icon: '/assets/design/wiki-cat-growth.jpg' }
];

const BOTTOM_TABS = [
  { key: 'article', label: '心理百科', type: 'ARTICLE', icon: '/assets/design/wiki-tab-wiki.jpg' },
  { key: 'video', label: '解压视频', type: 'VIDEO', icon: '/assets/design/wiki-tab-video.jpg' },
  { key: 'course', label: '家长课堂', type: 'COURSE', icon: '/assets/design/wiki-tab-course.jpg' },
  { key: 'meditation', label: '冥想', type: 'MEDITATION', icon: '/assets/design/wiki-tab-meditation.jpg' }
];

const DOT_COLORS = ['#FF8A3D', '#7C6DFF', '#34C759', '#4A90E2', '#FF6EB4', '#FFB020'];

Page({
  data: {
    keyword: '',
    categories: CATEGORIES,
    bottomTabs: BOTTOM_TABS,
    activeTab: 'article',
    activeCategory: '',
    categoryLabel: '全部百科',
    allPanel: false,
    allItems: [],
    items: [],
    loading: true,
    error: ''
  },

  onLoad(query) {
    const type = query && query.type ? String(query.type).toUpperCase() : '';
    const tab = BOTTOM_TABS.find((x) => x.type === type);
    if (tab) this.setData({ activeTab: tab.key });
    this.reload();
  },

  onKeywordInput(e) {
    this.setData({ keyword: e.detail.value }, () => this.applyFilter());
  },

  onSearch(e) {
    this.setData({ keyword: (e.detail.value || '').trim() }, () => this.applyFilter());
  },

  onCategory(e) {
    const category = e.currentTarget.dataset.category || '';
    this.setData({
      activeCategory: this.data.activeCategory === category ? '' : category,
      categoryLabel: this.data.activeCategory === category ? '全部百科' : (category || '全部百科'),
      allPanel: false
    }, () => this.applyFilter());
  },

  toggleAll() {
    this.setData({ allPanel: !this.data.allPanel });
  },

  closeAll() {
    this.setData({ allPanel: false });
  },

  onAllOption(e) {
    const category = e.currentTarget.dataset.category || '';
    this.setData({
      activeCategory: category,
      categoryLabel: category || '全部百科',
      allPanel: false
    }, () => this.applyFilter());
  },

  onBottomTab(e) {
    const key = e.currentTarget.dataset.key;
    if (key === this.data.activeTab) return;
    this.setData({
      activeTab: key,
      activeCategory: '',
      categoryLabel: '全部百科',
      keyword: '',
      allPanel: false,
      allItems: [],
      items: []
    }, () => this.reload());
  },

  async reload() {
    this.setData({ loading: true, error: '', items: [], allItems: [] });
    try {
      const tab = BOTTOM_TABS.find((x) => x.key === this.data.activeTab) || BOTTOM_TABS[0];
      let all = [];
      let cursor = '';
      let page = 0;
      do {
        const data = await get('/api/v1/app/meditations', { type: tab.type, cursor: cursor || '' });
        all = all.concat(data.items || []);
        cursor = data.nextCursor || '';
        page += 1;
      } while (cursor && page < 4);
      const allItems = all.map((item, index) => ({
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
        dotColor: DOT_COLORS[index % DOT_COLORS.length]
      }));
      this.setData({ loading: false, allItems }, () => this.applyFilter());
    } catch (e) {
      this.setData({ loading: false, error: e.message || '加载失败' });
      showError(e);
    }
  },

  applyFilter() {
    const keyword = (this.data.keyword || '').trim();
    let items = this.data.allItems.slice();
    if (this.data.activeCategory) {
      items = items.filter((x) => x.category === this.data.activeCategory);
    }
    if (keyword) {
      items = items.filter((x) => (x.title + x.summary + x.category).indexOf(keyword) >= 0);
    }
    this.setData({ items });
  },

  openDetail(e) {
    const id = Number(e.currentTarget.dataset.id);
    const item = this.data.items.find((x) => x.contentId === id) || this.data.allItems.find((x) => x.contentId === id);
    if (item) wx.setStorageSync('zs_active_content', item);
    wx.navigateTo({ url: `/pages/content-detail/content-detail?id=${id}` });
  }
});