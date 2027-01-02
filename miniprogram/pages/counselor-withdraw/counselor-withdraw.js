const { get, post, idempotencyKey, showError } = require('../../utils/request');

function yuan(cent) { return (Number(cent || 0) / 100).toFixed(2); }

Page({
  data: {
    balanceType: 'WECHAT',
    balanceLabel: '微信收付通余额',
    availableText: '0.00',
    minWithdrawText: '10.00',
    availableCent: 0,
    minCent: 1000,
    form: { amount: '', bankName: '', accountName: '', cardNo: '', reservedPhone: '' },
    submitting: false
  },

  onLoad(options) {
    const type = options.balanceType === 'PLATFORM' ? 'PLATFORM' : 'WECHAT';
    this.setData({ balanceType: type, balanceLabel: type === 'PLATFORM' ? '平台余额' : '微信收付通余额' });
    this.loadAvailable();
  },

  async loadAvailable() {
    try {
      const w = await get('/api/v1/app/wallet', {});
      const available = this.data.balanceType === 'PLATFORM'
        ? Number(w.platformWithdrawableCent || 0) : Number(w.wechatWithdrawableCent || 0);
      const minCent = Number(w.minWithdrawCent || 1000);
      this.setData({ availableCent: available, minCent, availableText: yuan(available), minWithdrawText: yuan(minCent) });
    } catch (e) { showError(e, '余额加载失败'); }
  },

  onInput(e) {
    const field = e.currentTarget.dataset.field;
    this.setData({ [`form.${field}`]: e.detail.value });
  },

  fillAll() {
    const amount = yuan(this.data.balanceType === 'PLATFORM'
      ? this.data.availableCent : this.data.availableCent);
    this.setData({ 'form.amount': amount });
  },

  async onSubmit() {
    if (this.data.submitting) return;
    const f = this.data.form;
    const amountNum = Number(f.amount);
    if (!f.amount || Number.isNaN(amountNum) || amountNum <= 0) { wx.showToast({ title: '请输入正确的提现金额', icon: 'none' }); return; }
    const amountCent = Math.round(amountNum * 100);
    if (amountCent < this.data.minCent) { wx.showToast({ title: `提现金额不能低于 ${this.data.minWithdrawText} 元`, icon: 'none' }); return; }
    if (amountCent > this.data.availableCent) { wx.showToast({ title: '提现金额不能超过可提现金额', icon: 'none' }); return; }
    if (!f.bankName.trim()) { wx.showToast({ title: '请输入开户银行', icon: 'none' }); return; }
    if (!f.accountName.trim()) { wx.showToast({ title: '请输入开户人姓名', icon: 'none' }); return; }
    if (!/^\d{16,19}$/.test(f.cardNo.trim())) { wx.showToast({ title: '请输入 16-19 位银行卡号', icon: 'none' }); return; }
    if (!/^1\d{10}$/.test(f.reservedPhone.trim())) { wx.showToast({ title: '请输入正确的 11 位预留手机号', icon: 'none' }); return; }

    this.setData({ submitting: true });
    try {
      const res = await post('/api/v1/app/wallet/withdrawals', {
        amountCent,
        balanceType: this.data.balanceType,
        bankInfo: {
          bankName: f.bankName.trim(),
          accountName: f.accountName.trim(),
          cardNo: f.cardNo.trim(),
          reservedPhone: f.reservedPhone.trim()
        }
      }, { header: { 'Idempotency-Key': idempotencyKey('wd') } });
      this.setData({ submitting: false });
      wx.showModal({
        title: '提现申请已提交',
        content: `提现单号：${(res && res.withdrawNo) || '—'}\n提现金额：¥${yuan(amountCent)}\n请等待财务审核，审核通过后打款至银行卡。`,
        showCancel: false,
        confirmText: '好的',
        success: () => wx.navigateBack()
      });
    } catch (e) {
      this.setData({ submitting: false });
      showError(e, '提现申请失败');
    }
  }
});
