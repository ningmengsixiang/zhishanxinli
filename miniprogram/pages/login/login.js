const config = require('../../config');
const { post, showError } = require('../../utils/request');
const { setSession } = require('../../utils/auth');

Page({
  data: {
    phone: '13800138000',
    agreed: true,
    loading: false
  },
  onPhoneInput(e) {
    this.setData({ phone: e.detail.value });
  },
  toggleAgree() {
    this.setData({ agreed: !this.data.agreed });
  },
  openAgreement() {
    wx.navigateTo({ url: '/pages/about/about?type=agreement' });
  },
  openPrivacy() {
    wx.navigateTo({ url: '/pages/about/about?type=privacy' });
  },
  async onLogin() {
    const { phone, agreed, loading } = this.data;
    if (loading) return;
    if (!/^1[3-9]\d{9}$/.test(phone)) {
      wx.showToast({ title: '请输入正确的手机号', icon: 'none' });
      return;
    }
    if (!agreed) {
      wx.showToast({ title: '请先阅读并同意用户协议和隐私政策', icon: 'none' });
      return;
    }
    this.setData({ loading: true });
    try {
      const data = await post('/api/v1/app/auth/login/miniapp-phone', {
        code: `miniapp-local-${Date.now()}`,
        phoneCode: phone,
        agreed: true,
        privacyVersion: config.PRIVACY_VERSION
      }, { auth: false });
      setSession(data);
      wx.showToast({ title: data.isNew ? '注册成功' : '登录成功', icon: 'success' });
      setTimeout(() => {
        const pages = getCurrentPages();
        if (pages.length > 1) {
          wx.navigateBack();
        } else {
          wx.switchTab({ url: '/pages/home/home' });
        }
      }, 350);
    } catch (e) {
      showError(e, '登录失败，请确认本地后端已启动');
    } finally {
      this.setData({ loading: false });
    }
  }
});