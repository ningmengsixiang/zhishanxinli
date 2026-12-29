const { get, post, showError } = require('../../utils/request');

Page({
  data: {
    mode: 'about',
    about: {},
    fbType: 'FEEDBACK',
    content: '',
    contact: '',
    submitting: false
  },

  onLoad(query) {
    const mode = query.type || 'about';
    const titles = { agreement: '用户服务协议', privacy: '隐私政策', feedback: '意见反馈', guide: '咨询指南', about: '关于我们' };
    this.setData({ mode });
    wx.setNavigationBarTitle({ title: titles[mode] || '关于我们' });
    if (mode === 'about' || mode === 'guide') this.loadAbout();
  },

  async loadAbout() {
    try {
      const about = await get('/api/v1/app/about', {});
      this.setData({ about: about || {} });
    } catch (e) {
      // 使用默认文案
    }
  },

  callService() {
    const phone = (this.data.about.servicePhone || '0537-2215666').replace(/[^\d]/g, '');
    if (!phone) return;
    wx.makePhoneCall({ phoneNumber: phone });
  },

  goBack() {
    wx.navigateBack();
  },

  goPage(e) {
    wx.navigateTo({ url: e.currentTarget.dataset.url });
  },

  onFbType(e) {
    this.setData({ fbType: e.currentTarget.dataset.type });
  },

  onContent(e) {
    this.setData({ content: e.detail.value });
  },

  onContact(e) {
    this.setData({ contact: e.detail.value });
  },

  async submitFeedback() {
    if (this.data.submitting) return;
    const content = (this.data.content || '').trim();
    if (!content) {
      wx.showToast({ title: '请填写反馈内容', icon: 'none' });
      return;
    }
    this.setData({ submitting: true });
    try {
      await post('/api/v1/app/feedback', {
        type: this.data.fbType,
        content,
        contact: (this.data.contact || '').trim()
      });
      this.setData({ submitting: false, content: '', contact: '' });
      wx.showToast({ title: '提交成功，感谢你的反馈', icon: 'none' });
    } catch (e) {
      this.setData({ submitting: false });
      showError(e);
    }
  }
});