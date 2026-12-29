const { get, post, showError } = require('../../utils/request');
const { isLoggedIn, clearSession, getUser } = require('../../utils/auth');
const fmt = require('../../utils/format');

Page({
  data: {
    user: {},
    initial: '善',
    avatarUrl: ''
  },

  onShow() {
    if (!isLoggedIn()) {
      wx.navigateTo({ url: '/pages/login/login' });
      return;
    }
    const cached = getUser() || {};
    this.setData({ user: cached, initial: fmt.initial(cached.nickname || '善') });
    this.loadProfile();
  },

  async loadProfile() {
    try {
      const me = await get('/api/v1/app/users/me', {});
      wx.setStorageSync('zs_user', Object.assign({}, getUser() || {}, me));
      this.setData({ user: me, initial: fmt.initial(me.nickname || '善'), avatarUrl: fmt.assetUrl(me.avatar) });
    } catch (e) {
      // 保留本地缓存展示；未登录状态由请求层清理
    }
  },

  goPage(e) {
    wx.navigateTo({ url: e.currentTarget.dataset.url });
  },

  goProfile() {
    wx.navigateTo({ url: '/pages/profile/profile' });
  },

  goListen() {
    wx.switchTab({ url: '/pages/listen/listen' });
  },

  logout() {
    wx.showModal({
      title: '退出登录',
      content: '确认退出当前账号吗？',
      confirmColor: '#FF883D',
      success: async (res) => {
        if (!res.confirm) return;
        try {
          await post('/api/v1/app/auth/logout', {});
        } catch (e) {
          // 本地也清理 token
        }
        clearSession();
        wx.reLaunch({ url: '/pages/login/login' });
      }
    });
  }
});