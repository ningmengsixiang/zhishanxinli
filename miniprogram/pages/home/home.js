const { get, showError } = require('../../utils/request');
const { isLoggedIn, getUser } = require('../../utils/auth');
const fmt = require('../../utils/format');
const design = require('../../utils/design');

const HOME_CATEGORIES = [
  { title: '恋爱情感', icon: '/assets/design/home-cat-1.jpg' },
  { title: '婚姻家庭', icon: '/assets/design/home-cat-2.jpg' },
  { title: '情绪压力', icon: '/assets/design/home-cat-3.jpg' },
  { title: '人际关系', icon: '/assets/design/home-cat-4.jpg' },
  { title: '个人成长', icon: '/assets/design/home-cat-5.jpg' }
];

const HOME_BENTOS = [
  { key: 'consult', link: '/counselors', image: '/assets/design/home-bento-consult.jpg', title: '心理咨询' },
  { key: 'test', link: '/assessments', image: '/assets/design/home-bento-test.jpg', title: '情绪自测' },
  { key: 'hotline', link: '/listen', image: '/assets/design/home-bento-hotline.jpg', title: '公益热线' },
  { key: 'wiki', link: '/meditations', image: '/assets/design/home-bento-wiki.jpg', title: '心理百科' }
];

Page({
  data: {
    statusBarHeight: 20,
    loading: true,
    error: '',
    keyword: '',
    categories: HOME_CATEGORIES,
    bentos: HOME_BENTOS,
    activeTab: 'counselor',
    sectionTabs: [
      { key: 'counselor', label: '推荐咨询师' },
      { key: 'assessment', label: '心理测评' },
      { key: 'content', label: '心理百科' }
    ],
    banners: [],
    guide: null,
    contents: [],
    assessments: [],
    counselors: [],
    totalCounselors: 0
  },

  onLoad() {
    try {
      const info = typeof wx.getWindowInfo === 'function' ? wx.getWindowInfo() : wx.getSystemInfoSync();
      this.setData({ statusBarHeight: (info && info.statusBarHeight) || 20 });
    } catch (e) {
      this.setData({ statusBarHeight: 20 });
    }
  },

  onShow() {
    if (!isLoggedIn()) {
      wx.navigateTo({ url: '/pages/login/login' });
      return;
    }
    this.loadData();
  },

  async loadData() {
    this.setData({ loading: true, error: '' });
    try {
      const [content, counselorPage, assessmentPage, me] = await Promise.all([
        get('/api/v1/app/meditations', {}),
        get('/api/v1/app/counselors', { cursor: '' }),
        get('/api/v1/app/assessments', { cursor: '' }).catch(() => ({ items: [] })),
        get('/api/v1/app/users/me', {}).catch(() => null)
      ]);
      const home = content.home || {};
      const banners = (home.banners || []).map((b) => ({
        slotId: b.slotId,
        title: b.title,
        linkValue: b.linkValue
      }));
      const guideRaw = (home.guides || [])[0];
      const guide = guideRaw
        ? { title: guideRaw.title || '咨询指南', linkValue: guideRaw.linkValue }
        : { title: '咨询指南', linkValue: '/guides' };
      const contents = (content.items || []).slice(0, 6).map((item) => ({
        contentId: item.contentId,
        type: item.type,
        typeLabel: item.typeLabel || '内容',
        title: item.title,
        summary: item.summary || '',
        category: item.category || '心理百科',
        durationMin: item.durationMin,
        publishedAt: item.publishedAt,
        coverChar: fmt.initial(item.title),
        tone: fmt.contentTone(item.type),
        dotColor: item.type === 'VIDEO' ? '#7C6DFF' : item.type === 'COURSE' ? '#5395FF' : item.type === 'MEDITATION' ? '#FF883D' : '#FF6EB4'
      }));
      const assessments = (assessmentPage.items || []).slice(0, 2).map((a) => ({
        assessmentId: a.assessmentId,
        title: a.title,
        description: a.description || '',
        coverUrl: '/assets/design/assessment-cover.jpg',
        priceText: fmt.price(a.priceCent),
        isFree: Number(a.priceCent || 0) === 0,
        metaText: `${a.questionCount || 0}题 · ${a.estimatedMinutes || 0}分钟`
      }));
      const counselors = (counselorPage.items || []).slice(0, 2).map((c, index) => design.counselorCard(c, index));
      if (me && me.nickname) {
        wx.setStorageSync('zs_user', Object.assign({}, getUser() || {}, me));
      }
      this.setData({
        loading: false,
        banners,
        guide,
        contents,
        assessments,
        counselors,
        totalCounselors: counselorPage.total || counselors.length
      });
    } catch (e) {
      this.setData({ loading: false, error: e.message || '加载失败' });
      showError(e);
    }
  },

  onKeywordInput(e) {
    this.setData({ keyword: e.detail.value });
  },

  onSearch(e) {
    const keyword = (e.detail.value || '').trim();
    wx.setStorageSync('zs_consult_keyword', keyword);
    wx.switchTab({ url: '/pages/consult/consult' });
  },

  onCategory(e) {
    const category = e.currentTarget.dataset.category || '全部';
    wx.setStorageSync('zs_consult_category', category);
    wx.switchTab({ url: '/pages/consult/consult' });
  },

  goBento(e) {
    this.goLinkValue(e.currentTarget.dataset.link || '');
  },

  goLinkValue(link) {
    if (link.indexOf('/counselors') === 0) {
      wx.switchTab({ url: '/pages/consult/consult' });
    } else if (link.indexOf('/listen') === 0) {
      wx.switchTab({ url: '/pages/listen/listen' });
    } else if (link.indexOf('/assessments') === 0) {
      wx.navigateTo({ url: '/pages/assessments/assessments' });
    } else {
      wx.navigateTo({ url: '/pages/content/content' });
    }
  },

  onBanner(e) {
    this.goLinkValue(e.currentTarget.dataset.link || '');
  },

  openGuide() {
    wx.navigateTo({ url: '/pages/about/about?type=guide' });
  },

  onSectionTab(e) {
    this.setData({ activeTab: e.currentTarget.dataset.key });
  },

  goSectionMore() {
    if (this.data.activeTab === 'assessment') {
      wx.navigateTo({ url: '/pages/assessments/assessments' });
    } else if (this.data.activeTab === 'content') {
      wx.navigateTo({ url: '/pages/content/content' });
    } else {
      wx.switchTab({ url: '/pages/consult/consult' });
    }
  },

  goConsult() {
    wx.switchTab({ url: '/pages/consult/consult' });
  },

  goContent() {
    wx.navigateTo({ url: '/pages/content/content' });
  },

  openCounselor(e) {
    wx.navigateTo({ url: `/pages/counselor/counselor?id=${e.currentTarget.dataset.id}` });
  },

  openAssessment(e) {
    wx.navigateTo({ url: `/pages/assessment-detail/assessment-detail?id=${e.currentTarget.dataset.id}` });
  },

  openContent(e) {
    const { id } = e.currentTarget.dataset;
    wx.setStorageSync('zs_content_cache', this.data.contents);
    wx.navigateTo({ url: `/pages/content-detail/content-detail?id=${id}` });
  },

  goListenHot() {
    wx.switchTab({ url: '/pages/listen/listen' });
  }
});