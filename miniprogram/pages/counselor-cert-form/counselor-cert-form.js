const { get, post, upload, showError } = require('../../utils/request');

const TYPE_LABEL = {
  REAL_NAME: '实名认证',
  PUBLIC_WELFARE: '公益解答师认证',
  LISTENER: '倾听师认证',
  COUNSELOR: '心理咨询师认证',
  SUPERVISOR: '督导师认证',
  PSYCHIATRIST: '精神科医师认证'
};

function emptyUpload() { return { preview: '', url: '', uploading: false }; }

Page({
  data: {
    type: 'REAL_NAME',
    label: '实名认证',
    isRealName: true,
    warmBg: false,
    uploadTitle: '上传执业证书',
    loading: true,
    error: '',
    status: 'NONE',
    rejectReason: '',
    submitting: false,
    form: { realName: '', idNumber: '', validPeriod: '', certNo: '', issueDate: '' },
    idFront: emptyUpload(),
    idBack: emptyUpload(),
    certImage: emptyUpload()
  },

  onLoad(query) {
    const type = query && TYPE_LABEL[query.type] ? query.type : 'REAL_NAME';
    const label = TYPE_LABEL[type];
    this.setData({ type, label, isRealName: type === 'REAL_NAME', warmBg: type !== 'REAL_NAME' && type !== 'PUBLIC_WELFARE', uploadTitle: type === 'PUBLIC_WELFARE' ? '上传公益解答师证书' : '上传执业证书' });
    wx.setNavigationBarTitle({ title: label });
  },

  onShow() { this.loadCert(); },

  async loadCert() {
    this.setData({ loading: true, error: '' });
    try {
      const data = await get('/api/v1/app/counselor/certifications', { type: this.data.type });
      const cert = (data.certifications || [])[0] || { status: 'NONE' };
      const payload = cert.payload || {};
      const form = Object.assign({}, this.data.form);
      if (payload.realName) form.realName = payload.realName;
      if (payload.certNo) form.certNo = payload.certNo;
      if (payload.issueDate) form.issueDate = String(payload.issueDate);
      if (payload.validFrom || payload.validTo) {
        form.validPeriod = `${payload.validFrom || ''}${payload.validFrom && payload.validTo ? '-' : ''}${payload.validTo || ''}`;
      }
      const status = cert.status || 'NONE';
      const warmBg = status === 'PENDING' || status === 'APPROVED' || (this.data.type !== 'REAL_NAME' && this.data.type !== 'PUBLIC_WELFARE');
      wx.setNavigationBarTitle({ title: status === 'PENDING' ? '审核中' : (status === 'APPROVED' ? '审核通过' : this.data.label) });
      const patch = { loading: false, status, warmBg, rejectReason: cert.rejectReason || '', form };
      if (payload.idFrontUrl) patch.idFront = { preview: payload.idFrontUrl, url: payload.idFrontUrl, uploading: false };
      if (payload.idBackUrl) patch.idBack = { preview: payload.idBackUrl, url: payload.idBackUrl, uploading: false };
      if (Array.isArray(payload.certImages) && payload.certImages[0]) {
        patch.certImage = { preview: payload.certImages[0], url: payload.certImages[0], uploading: false };
      }
      this.setData(patch);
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

  onIssueDateChange(e) {
    const form = Object.assign({}, this.data.form);
    form.issueDate = String(e.detail.value || '');
    this.setData({ form });
  },

  pickRealNameImage(e) {
    const side = e.currentTarget.dataset.side === 'back' ? 'idBack' : 'idFront';
    this.chooseAndUpload(side, '身份证照片');
  },

  pickCertImage() { this.chooseAndUpload('certImage', '执业证书'); },

  chooseAndUpload(field, label) {
    if (this.data[field].uploading) return;
    wx.chooseMedia({
      count: 1,
      mediaType: ['image'],
      sizeType: ['compressed'],
      sourceType: ['album', 'camera'],
      success: (res) => {
        const file = res.tempFiles && res.tempFiles[0];
        if (!file || !file.tempFilePath) return;
        const previewUrl = file.tempFilePath;
        this.setData({ [`${field}.preview`]: previewUrl, [`${field}.url`]: '', [`${field}.uploading`]: true });
        upload('/api/v1/app/files', previewUrl).then((out) => {
          this.setData({ [`${field}.url`]: out.url, [`${field}.uploading`]: false });
        }).catch((err) => {
          this.setData({ [`${field}.preview`]: '', [`${field}.url`]: '', [`${field}.uploading`]: false });
          showError(err, `${label}上传失败`);
        });
      }
    });
  },

  showShootTips() {
    wx.showModal({
      title: '拍摄要求',
      content: '请在光线充足处拍摄证书原件，保证四角完整、文字清晰、无遮挡反光；支持 JPG / PNG / WEBP，单张不超过 5MB。',
      showCancel: false,
      confirmText: '我知道了'
    });
  },

  onSubmit() {
    if (this.data.submitting) return;
    if (this.data.isRealName) this.submitRealName();
    else this.submitProfessional();
  },

  async submitRealName() {
    if (this.data.submitting) return;
    const f = this.data.form;
    const realName = (f.realName || '').trim();
    const idNumber = (f.idNumber || '').trim().toUpperCase();
    if (realName.length < 2) { wx.showToast({ title: '请填写真实姓名（2-30 字）', icon: 'none' }); return; }
    if (!/^\d{17}[\dX]$/.test(idNumber)) { wx.showToast({ title: '请输入正确的 18 位身份证号', icon: 'none' }); return; }
    if (!this.data.idFront.url || !this.data.idBack.url) { wx.showToast({ title: '请上传身份证头像面与国徽面', icon: 'none' }); return; }
    const payload = { realName, idNumber, idFrontUrl: this.data.idFront.url, idBackUrl: this.data.idBack.url };
    const period = (f.validPeriod || '').trim().replace(/\s+/g, '');
    const parts = period.split(/[-~至]/).filter(Boolean);
    if (parts.length === 2) { payload.validFrom = parts[0]; payload.validTo = parts[1]; }
    await this.submitCert('REAL_NAME', payload, '实名认证已提交');
  },

  async submitProfessional() {
    if (this.data.submitting) return;
    const f = this.data.form;
    const certNo = (f.certNo || '').trim();
    if (!certNo) { wx.showToast({ title: '请填写证书编号', icon: 'none' }); return; }
    if (!this.data.certImage.url) { wx.showToast({ title: '请上传执业证书照片', icon: 'none' }); return; }
    const payload = { certNo, issueDate: f.issueDate || '', certImages: [this.data.certImage.url] };
    await this.submitCert(this.data.type, payload, `${this.data.label}已提交`);
  },

  async submitCert(type, payload, successText) {
    this.setData({ submitting: true });
    try {
      await post('/api/v1/app/counselor/certifications', { type, payload });
      wx.showToast({ title: successText, icon: 'success' });
      this.setData({ submitting: false, status: 'PENDING' });
      this.loadCert();
    } catch (e) {
      this.setData({ submitting: false });
      showError(e, '提交失败');
    }
  },

  goBack() {
    const pages = getCurrentPages();
    if (pages.length > 1) wx.navigateBack();
    else wx.redirectTo({ url: '/pages/counselor-apply/counselor-apply' });
  },

  goProfile() { wx.redirectTo({ url: '/pages/counselor-mine/counselor-mine' }); },
  goWorkbench() {
    wx.redirectTo({ url: '/pages/counselor-workbench/counselor-workbench' });
  }
});
