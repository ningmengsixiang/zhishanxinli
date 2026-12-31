const { get, post, showError } = require('../../utils/request');

const STATUS_LABEL = { NONE: '未提交', PENDING: '审核中', APPROVED: '已通过', REJECTED: '已驳回' };

Page({
  data: {
    loading: true,
    error: '',
    submitting: false,
    realName: { status: 'NONE', statusLabel: '未提交', rejectReason: '' },
    listener: { status: 'NONE', statusLabel: '未提交', rejectReason: '' },
    canEnter: false,
    form: {
      realName: '测试倾听师',
      idNumber: '11010519491231002X',
      idFrontUrl: 'https://cdn.example.com/cert/id-front.jpg',
      idBackUrl: 'https://cdn.example.com/cert/id-back.jpg',
      specialty: '情绪疏导、亲密关系、职场压力',
      yearsExp: '3年',
      intro: '愿意认真倾听你的故事，陪你一起梳理情绪。',
      certImage: 'https://cdn.example.com/cert/listener-cert.jpg'
    }
  },

  onShow() {
    this.loadCerts();
  },

  async loadCerts() {
    this.setData({ loading: true, error: '' });
    try {
      const data = await get('/api/v1/app/counselor/certifications', {});
      const map = {};
      (data.certifications || []).forEach((c) => { map[c.type] = c; });
      const view = (c) => ({
        status: (c && c.status) || 'NONE',
        statusLabel: STATUS_LABEL[(c && c.status) || 'NONE'] || '未提交',
        rejectReason: (c && c.rejectReason) || '',
        recordId: c && c.recordId
      });
      const realName = view(map.REAL_NAME);
      const listener = view(map.LISTENER);
      const summary = data.summary || {};
      const canEnter = Boolean(summary.canReceiveDispatch);
      const form = Object.assign({}, this.data.form);
      if (map.REAL_NAME && map.REAL_NAME.payload && map.REAL_NAME.payload.realName) form.realName = map.REAL_NAME.payload.realName;
      this.setData({ loading: false, realName, listener, canEnter, form });
    } catch (e) {
      this.setData({ loading: false, error: e.message || '加载失败' });
    }
  },

  onInput(e) {
    const key = e.currentTarget.dataset.key;
    const form = Object.assign({}, this.data.form);
    form[key] = e.detail.value;
    this.setData({ form });
  },

  async submitRealName() {
    if (this.data.submitting) return;
    const f = this.data.form;
    if (!f.realName || !f.idNumber) { wx.showToast({ title: '请填写姓名和身份证号', icon: 'none' }); return; }
    this.setData({ submitting: true });
    try {
      await post('/api/v1/app/counselor/certifications', {
        type: 'REAL_NAME',
        payload: { realName: f.realName.trim(), idNumber: f.idNumber.trim(), idFrontUrl: f.idFrontUrl.trim(), idBackUrl: f.idBackUrl.trim() }
      });
      wx.showToast({ title: '实名认证已提交', icon: 'success' });
      this.loadCerts();
    } catch (e) { showError(e); } finally { this.setData({ submitting: false }); }
  },

  async submitListener() {
    if (this.data.submitting) return;
    const f = this.data.form;
    if (!f.specialty || !f.certImage) { wx.showToast({ title: '请填写擅长领域和资质图片', icon: 'none' }); return; }
    this.setData({ submitting: true });
    try {
      await post('/api/v1/app/counselor/certifications', {
        type: 'LISTENER',
        payload: {
          specialty: f.specialty.trim(),
          yearsExp: f.yearsExp.trim(),
          intro: f.intro.trim(),
          certImages: [f.certImage.trim()]
        }
      });
      wx.showToast({ title: '倾听师认证已提交', icon: 'success' });
      this.loadCerts();
    } catch (e) { showError(e); } finally { this.setData({ submitting: false }); }
  },

  goWorkbench() {
    wx.navigateTo({ url: '/pages/counselor-workbench/counselor-workbench' });
  }
});
