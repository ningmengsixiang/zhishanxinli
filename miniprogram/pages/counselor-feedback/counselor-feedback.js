const { get, post, upload, showError } = require('../../utils/request');
const C = require('../../utils/counselor');

Page({
  data: {
    statusBarHeight: 20,
    type: 'FEEDBACK',
    content: '',
    images: [],
    uploading: false,
    name: '',
    contact: '',
    submitting: false
  },

  onLoad() {
    this.setData({ statusBarHeight: C.statusBarHeight() });
    this.prefill();
  },

  async prefill() {
    try {
      const d = await get('/api/v1/app/counselor/profile');
      const name = (d.counselor && d.counselor.name) || '';
      if (name) this.setData({ name });
    } catch (e) { /* 预填失败不影响反馈 */ }
  },

  onBack() { C.goBack('/pages/counselor-mine/counselor-mine'); },

  onTypeTap(e) {
    const type = e.currentTarget.dataset.type;
    if (type && type !== this.data.type) this.setData({ type });
  },

  onContentInput(e) { this.setData({ content: e.detail.value || '' }); },
  onNameInput(e) { this.setData({ name: e.detail.value || '' }); },
  onContactInput(e) { this.setData({ contact: e.detail.value || '' }); },

  onChooseImages() {
    if (this.data.uploading) return;
    const remain = 9 - this.data.images.length;
    if (remain <= 0) { wx.showToast({ title: '最多上传 9 张图片', icon: 'none' }); return; }
    wx.chooseMedia({
      count: remain,
      mediaType: ['image'],
      sizeType: ['compressed'],
      sourceType: ['album', 'camera'],
      success: async (res) => {
        const files = (res.tempFiles || []).map((f) => f.tempFilePath).filter(Boolean);
        if (!files.length) return;
        this.setData({ uploading: true });
        try {
          const urls = [];
          for (let i = 0; i < files.length; i++) {
            const out = await upload('/api/v1/app/files', files[i]);
            if (out && out.url) urls.push(out.url);
          }
          this.setData({ images: this.data.images.concat(urls).slice(0, 9), uploading: false });
        } catch (err) {
          this.setData({ uploading: false });
          showError(err, '图片上传失败');
        }
      }
    });
  },

  onRemoveImage(e) {
    const idx = Number(e.currentTarget.dataset.index);
    const images = this.data.images.slice();
    images.splice(idx, 1);
    this.setData({ images });
  },

  async onSubmit() {
    if (this.data.submitting) return;
    const content = (this.data.content || '').trim();
    if (!content) { wx.showToast({ title: '请输入反馈内容', icon: 'none' }); return; }
    if (content.length > 1000) { wx.showToast({ title: '反馈内容不能超过 1000 字', icon: 'none' }); return; }
    const name = (this.data.name || '').trim();
    const contact = (this.data.contact || '').trim();
    if (name.length > 50) { wx.showToast({ title: '姓名不能超过 50 字', icon: 'none' }); return; }
    if (contact.length > 100) { wx.showToast({ title: '联系方式不能超过 100 字', icon: 'none' }); return; }
    const body = { type: this.data.type, content, images: this.data.images };
    if (name) body.name = name;
    if (contact) body.contact = contact;
    this.setData({ submitting: true });
    try {
      await post('/api/v1/app/feedback', body);
      this.setData({ submitting: false });
      wx.showToast({ title: '提交成功', icon: 'success' });
      setTimeout(() => C.goBack('/pages/counselor-mine/counselor-mine'), 700);
    } catch (e) {
      this.setData({ submitting: false });
      showError(e);
    }
  }
});
