const { get } = require('../../utils/request');

function yuan(cent) {
  const n = Number(cent || 0);
  return (n / 100).toFixed(2);
}

Page({
  data: {
    statusBarHeight: 20,
    loading: true,
    error: '',
    totalText: '0.00',
    minWithdrawText: '10.00',
    platform: { balanceText: '0.00', withdrawableText: '0.00', canWithdraw: false },
    wechat: { balanceText: '0.00', withdrawableText: '0.00', canWithdraw: false }
  },

  onLoad() {
    let statusBarHeight = 20;
    try {
      const info = wx.getWindowInfo ? wx.getWindowInfo() : wx.getSystemInfoSync();
      if (info && info.statusBarHeight) statusBarHeight = info.statusBarHeight;
    } catch (e) { /* 保持默认状态栏高度 */ }
    this.setData({ statusBarHeight });
  },

  onShow() { this.loadData(); },

  async loadData() {
    this.setData({ loading: true, error: '' });
    try {
      const w = await get('/api/v1/app/wallet', {});
      const minCent = Number(w.minWithdrawCent || 1000);
      const platformWithdrawable = Number(w.platformWithdrawableCent || 0);
      const wechatWithdrawable = Number(w.wechatWithdrawableCent || 0);
      this.setData({
        loading: false,
        totalText: yuan(w.totalBalanceCent),
        minWithdrawText: yuan(minCent),
        platform: {
          balanceText: yuan(w.platformBalanceCent),
          withdrawableText: yuan(platformWithdrawable),
          canWithdraw: platformWithdrawable >= minCent && platformWithdrawable > 0
        },
        wechat: {
          balanceText: yuan(w.wechatBalanceCent),
          withdrawableText: yuan(wechatWithdrawable),
          canWithdraw: wechatWithdrawable >= minCent && wechatWithdrawable > 0
        }
      });
    } catch (e) {
      this.setData({ loading: false, error: e.message || '加载失败' });
    }
  },

  onBack() {
    const pages = getCurrentPages();
    if (pages.length > 1) wx.navigateBack();
    else wx.redirectTo({ url: '/pages/counselor-workbench/counselor-workbench' });
  },

  onWithdraw(e) {
    const type = e.currentTarget.dataset.type;
    const target = type === 'PLATFORM' ? this.data.platform : this.data.wechat;
    if (!target.canWithdraw) {
      wx.showToast({ title: `可提现金额不足 ${this.data.minWithdrawText} 元`, icon: 'none' });
      return;
    }
    wx.navigateTo({ url: `/pages/counselor-withdraw/counselor-withdraw?balanceType=${type}` });
  },

  goRecords() { wx.navigateTo({ url: '/pages/counselor-withdrawals/counselor-withdrawals' }); },
  goTxns() { wx.navigateTo({ url: '/pages/counselor-wallet-txns/counselor-wallet-txns' }); },

  showRules() {
    wx.showModal({
      title: '提现规则说明',
      content: `单笔提现最低 ${this.data.minWithdrawText} 元；金额较大时需财务双人复核；提现申请提交后余额将冻结，审核通过后打款至填写的银行卡。`,
      showCancel: false,
      confirmText: '我知道了'
    });
  },

  contactFinance() {
    wx.showModal({
      title: '联系财务',
      content: '请在意见反馈中留言，或联系平台客服协助处理提现与对账问题。',
      showCancel: false,
      confirmText: '知道了'
    });
  }
});
