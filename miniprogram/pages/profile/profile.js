const { get, patch, post, showError } = require('../../utils/request');
const { clearSession, getUser } = require('../../utils/auth');
const fmt = require('../../utils/format');

Page({
  data: {
    phoneMasked: '',
    avatarUrl: '',
    initial: '善',
    saving: false,
    openPanel: '',
    form: { nickname: '', gender: '', ageRange: '', city: '' },
    genders: [
      { value: '', label: '暂不设置' },
      { value: 'FEMALE', label: '女' },
      { value: 'MALE', label: '男' },
      { value: 'UNKNOWN', label: '保密' }
    ],
    ageRanges: [
      { value: '', label: '暂不设置' },
      { value: 'BELOW_18', label: '18岁以下' },
      { value: 'AGE_18_25', label: '18-25岁' },
      { value: 'AGE_26_35', label: '26-35岁' },
      { value: 'AGE_36_45', label: '36-45岁' },
      { value: 'AGE_46_55', label: '46-55岁' },
      { value: 'ABOVE_55', label: '55岁以上' }
    ]
  },

  onLoad() {
    const cached = getUser() || {};
    this.applyUser(cached);
    this.loadProfile();
  },

  applyUser(me) {
    this.setData({
      phoneMasked: me.phoneMasked || me.phone || '',
      avatarUrl: fmt.assetUrl(me.avatar) || '/assets/design/mine-avatar.jpg',
      initial: fmt.initial(me.nickname || '善'),
      form: {
        nickname: me.nickname || '',
        gender: me.gender || '',
        ageRange: me.ageRange || '',
        city: me.city || ''
      }
    });
  },

  async loadProfile() {
    try {
      const me = await get('/api/v1/app/users/me', {});
      wx.setStorageSync('zs_user', Object.assign({}, getUser() || {}, me));
      this.applyUser(me);
    } catch (e) {
      showError(e);
    }
  },

  togglePanel(e) {
    const key = e.currentTarget.dataset.key;
    this.setData({ openPanel: this.data.openPanel === key ? '' : key });
  },

  onNickname(e) {
    this.setData({ 'form.nickname': e.detail.value });
  },

  onGender(e) {
    this.setData({ 'form.gender': e.currentTarget.dataset.value });
  },

  onAgeRange(e) {
    this.setData({ 'form.ageRange': e.currentTarget.dataset.value });
  },

  onCity(e) {
    this.setData({ 'form.city': e.detail.value });
  },

  async save() {
    if (this.data.saving) return;
    const form = this.data.form;
    if (!form.nickname.trim()) {
      wx.showToast({ title: '请输入昵称', icon: 'none' });
      return;
    }
    this.setData({ saving: true });
    try {
      const me = await patch('/api/v1/app/users/me', {
        nickname: form.nickname.trim(),
        gender: form.gender || null,
        ageRange: form.ageRange || null,
        city: form.city.trim() || null
      });
      wx.setStorageSync('zs_user', Object.assign({}, getUser() || {}, me));
      this.setData({ saving: false });
      wx.showToast({ title: '资料已保存', icon: 'success' });
      setTimeout(() => wx.navigateBack(), 500);
    } catch (e) {
      this.setData({ saving: false });
      showError(e);
    }
  },

  logout() {
    wx.showModal({
      title: '退出登录',
      content: '确认退出当前账号吗？',
      confirmText: '退出',
      confirmColor: '#FF883D',
      success: (res) => {
        if (!res.confirm) return;
        clearSession();
        wx.reLaunch({ url: '/pages/login/login' });
      }
    });
  },

  cancelAccount() {
    wx.showModal({
      title: '申请注销账号',
      content: '注销后无法恢复登录，历史订单和咨询记录仍会依法留存。确认继续吗？',
      confirmText: '确认注销',
      confirmColor: '#D64545',
      success: async (res) => {
        if (!res.confirm) return;
        try {
          await post('/api/v1/app/users/me/cancel', { confirm: true });
          clearSession();
          wx.showToast({ title: '账号已注销', icon: 'none' });
          setTimeout(() => wx.reLaunch({ url: '/pages/login/login' }), 600);
        } catch (e) {
          showError(e);
        }
      }
    });
  }
});