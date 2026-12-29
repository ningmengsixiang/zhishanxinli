const { get, showError } = require('../../utils/request');
const { isLoggedIn, getUser } = require('../../utils/auth');
const fmt = require('../../utils/format');

Page({
  data: {
    loading: true,
    error: '',
    keyword: '',
    greeting: '你好',
    nickname: '朋友',
    initial: '善',
    banners: [],
    guide: null,
    contents: [],
    counselors: []
  },

  onShow() {
    if (!isLoggedIn()) {
      wx.navigateTo({ url: '/pages/login/login' });
      return;
    }
    this.refreshGreeting();
    this.loadData();
  },

  refreshGreeting() {
    const hour = new Date().getHours();
    const greeting = hour < 6 ? '夜深了' : hour < 12 ? '早上好' : hour < 18 ? '下午好' : '晚上好';
    const user = getUser() || {};
    this.setData({
      greeting,
      nickname: user.nickname || '朋友',
      initial: fmt.initial(user.nickname || '善')
    });
  },

  async loadData() {
    this.setData({ loading: true, error: '' });
    try {
      const [content, counselorPage, me] = await Promise.all([
        get('/api/v1/app/meditations', {}),
        get('/api/v1/app/counselors', { cursor: '' }),
        get('/api/v1/app/users/me', {}).catch(() => null)
      ]);
      const home = content.home || {};
      const banners = (home.banners || []).map((b) => ({
        slotId: b.slotId,
        title: b.title,
        linkValue: b.linkValue
      }));
      const guideRaw = (home.guides || [])[0];
      const guide = guideRaw ? { title: guideRaw.title, linkValue: guideRaw.linkValue } : null;
      const contents = (content.items || []).slice(0, 5).map((item) => ({
        contentId: item.contentId,
        type: item.type,
        typeLabel: item.typeLabel || '内容',
        title: item.title,
        summary: item.summary || '',
        category: item.category || '心理百科',
        durationMin: item.durationMin,
        publishedAt: item.publishedAt,
        coverChar: fmt.initial(item.title),
        tone: fmt.contentTone(item.type)
      }));
      const counselors = (counselorPage.items || []).slice(0, 3).map((c) => ({
        id: c.id,
        name: c.name,
        avatarUrl: fmt.assetUrl(c.avatar),
        initial: fmt.initial(c.name),
        yearsExp: c.yearsExp,
        city: c.city,
        specialtiesText: (c.specialties || []).join(' · ') || '心理支持',
        firstSpecialty: (c.specialties || [])[0] || '专业咨询',
        priceFromCent: c.priceFromCent,
        priceText: fmt.price(c.priceFromCent),
        availability: c.availability || {}
      }));
      let nickname = this.data.nickname;
      if (me && me.nickname) {
        nickname = me.nickname;
        wx.setStorageSync('zs_user', Object.assign({}, getUser() || {}, me));
      }
      this.setData({
        loading: false,
        nickname,
        initial: fmt.initial(nickname),
        banners,
        guide,
        contents,
        counselors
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

  goLink(e) {
    const link = e.currentTarget.dataset.link || '';
    if (link.indexOf('/counselors') === 0) {
      wx.setStorageSync('zs_consult_keyword', '');
      wx.switchTab({ url: '/pages/consult/consult' });
    } else if (link.indexOf('/listen') === 0) {
      wx.switchTab({ url: '/pages/listen/listen' });
    } else if (link.indexOf('/assessments') === 0) {
      wx.navigateTo({ url: '/pages/assessments/assessments' });
    } else if (link.indexOf('/meditations') === 0) {
      wx.navigateTo({ url: '/pages/content/content' });
    } else {
      wx.navigateTo({ url: '/pages/content/content' });
    }
  },

  openGuide() {
    wx.navigateTo({ url: '/pages/content/content' });
  },

  goContent() {
    wx.navigateTo({ url: '/pages/content/content' });
  },

  goConsult() {
    wx.switchTab({ url: '/pages/consult/consult' });
  },

  goMine() {
    wx.switchTab({ url: '/pages/mine/mine' });
  },

  openCounselor(e) {
    wx.navigateTo({ url: `/pages/counselor/counselor?id=${e.currentTarget.dataset.id}` });
  },

  openContent(e) {
    const { id, mode } = e.currentTarget.dataset;
    wx.setStorageSync('zs_content_cache', this.data.contents);
    wx.navigateTo({ url: `/pages/content-detail/content-detail?id=${id}` });
  }
});