const { get, post } = require('../../utils/request');
const { isLoggedIn, clearSession, getUser } = require('../../utils/auth');
const fmt = require('../../utils/format');

const MENUS = [
  { key: 'redpacket', title: '我的红包', icon: '/assets/design/mine-menu-1.jpg' },
  { key: 'courses', title: '我的课程', icon: '/assets/design/mine-menu-2.jpg' },
  { key: 'wiki', title: '心理百科', icon: '/assets/design/mine-menu-3.jpg' },
  { key: 'help', title: '帮助中心', icon: '/assets/design/mine-menu-4.jpg' },
  { key: 'service', title: '联系客服', icon: '/assets/design/mine-menu-5.jpg' },
  { key: 'about', title: '关于我们', icon: '/assets/design/mine-menu-6.jpg' },
  { key: 'settings', title: '账号设置', icon: '/assets/design/mine-menu-7.jpg' }
];

Page({
  data: {
    user: {},
    initial: '善',
    nickname: '微信用户',
    avatarUrl: '/assets/design/mine-avatar.jpg',
    menus: MENUS
  },

  onShow() {
    if (!isLoggedIn()) {
      wx.navigateTo({ url: '/pages/login/login' });
      return;
    }
    const cached = getUser() || {};
    this.applyUser(cached);
    this.loadProfile();
  },

  applyUser(me) {
    this.setData({
      user: me || {},
      nickname: (me && me.nickname) || '微信用户',
      initial: fmt.initial((me && me.nickname) || '善'),
      avatarUrl: fmt.assetUrl(me && me.avatar) || '/assets/design/mine-avatar.jpg'
    });
  },

  async loadProfile() {
    try {
      const me = await get('/api/v1/app/users/me', {});
      wx.setStorageSync('zs_user', Object.assign({}, getUser() || {}, me));
      this.applyUser(me);
    } catch (e) {
      // 保留本地缓存展示
    }
  },

  goOrders(e) {
    const type = e.currentTarget.dataset.type || 'CONSULT';
    wx.navigateTo({ url: `/pages/orders/orders?type=${type}` });
  },

  onMenu(e) {
    const key = e.currentTarget.dataset.key;
    if (key === 'redpacket') {
      wx.showToast({ title: '暂无可用红包', icon: 'none' });
    } else if (key === 'courses') {
      wx.navigateTo({ url: '/pages/content/content?type=COURSE' });
    } else if (key === 'wiki') {
      wx.navigateTo({ url: '/pages/content/content' });
    } else if (key === 'help') {
      wx.navigateTo({ url: '/pages/about/about?type=guide' });
    } else if (key === 'service') {
      const phone = '0537-2215666';
      wx.showModal({
        title: '联系客服',
        content: `客服电话：${phone}\n服务时间：工作日 9:00-17:00`,
        confirmText: '拨打',
        confirmColor: '#FF883D',
        success: (res) => {
          if (res.confirm) wx.makePhoneCall({ phoneNumber: phone, fail: () => {} });
        }
      });
    } else if (key === 'about') {
      wx.navigateTo({ url: '/pages/about/about' });
    } else if (key === 'settings') {
      wx.navigateTo({ url: '/pages/profile/profile' });
    }
  },

  goProfile() {
    wx.navigateTo({ url: '/pages/profile/profile' });
  },

  goApply() {
    wx.navigateTo({ url: '/pages/counselor-apply/counselor-apply' });
  },

  goWorkbench() {
    wx.navigateTo({ url: '/pages/counselor-workbench/counselor-workbench' });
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