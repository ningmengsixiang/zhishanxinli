const { get, patch, showError } = require('../../utils/request');
const C = require('../../utils/counselor');

const MAX_TITLES = 3;
const MAX_LEN = 20;

Page({
  data: {
    statusBarHeight: 20,
    loading: true,
    error: '',
    submitting: false,
    draft: '',
    titles: []
  },

  onLoad() {
    this.setData({ statusBarHeight: C.statusBarHeight() });
    this.load();
  },

  async load() {
    this.setData({ loading: true, error: '' });
    try {
      const d = await get('/api/v1/app/counselor/profile');
      const section = (d.sections || {}).PRACTICE_TITLES || {};
      const row = (section.items || [])[0] || null;
      const p = Object.assign({}, (row && row.payload) || {});
      this._payload = p;
      let titles = Array.isArray(p.titles) ? p.titles.slice() : [];
      if (!titles.length && d.counselor && Array.isArray(d.counselor.titleTags)) titles = d.counselor.titleTags.slice(0, MAX_TITLES);
      this.setData({ loading: false, titles });
    } catch (e) {
      this.setData({ loading: false, error: e.message || '加载失败' });
    }
  },

  onBack() { C.goBack('/pages/counselor-archive/counselor-archive'); },
  onDraftInput(e) { this.setData({ draft: e.detail.value || '' }); },

  addDraft() {
    const text = (this.data.draft || '').trim();
    if (!text) return;
    if (text.length > MAX_LEN) { wx.showToast({ title: `单个头衔不超过 ${MAX_LEN} 字`, icon: 'none' }); return; }
    if (this.data.titles.length >= MAX_TITLES) { wx.showToast({ title: `最多添加 ${MAX_TITLES} 个头衔`, icon: 'none' }); return; }
    if (this.data.titles.indexOf(text) >= 0) { wx.showToast({ title: '该头衔已添加', icon: 'none' }); return; }
    this.setData({ titles: this.data.titles.concat([text]), draft: '' });
  },

  onDraftConfirm() { this.addDraft(); },

  removeTitle(e) {
    const idx = Number(e.currentTarget.dataset.index);
    const titles = this.data.titles.slice();
    if (idx < 0 || idx >= titles.length) return;
    titles.splice(idx, 1);
    this.setData({ titles });
  },

  onClear() { this.setData({ titles: [], draft: '' }); },

  async submit() {
    if (this.data.submitting) return;
    let titles = this.data.titles.slice();
    const pendingText = (this.data.draft || '').trim();
    if (pendingText && titles.indexOf(pendingText) < 0) {
      if (pendingText.length > MAX_LEN) { wx.showToast({ title: `单个头衔不超过 ${MAX_LEN} 字`, icon: 'none' }); return; }
      if (titles.length >= MAX_TITLES) { wx.showToast({ title: `最多添加 ${MAX_TITLES} 个头衔`, icon: 'none' }); return; }
      titles = titles.concat([pendingText]);
      this.setData({ titles, draft: '' });
    }
    if (!titles.length) { wx.showToast({ title: '请至少添加 1 个头衔', icon: 'none' }); return; }
    if (titles.length > MAX_TITLES) { wx.showToast({ title: `最多添加 ${MAX_TITLES} 个头衔`, icon: 'none' }); return; }
    this.setData({ submitting: true });
    try {
      const payload = Object.assign({}, this._payload || {}, { titles });
      await patch('/api/v1/app/counselor/profile', { category: 'PRACTICE_TITLES', payload });
      this.setData({ submitting: false });
      wx.showToast({ title: '已提交审核', icon: 'success' });
      setTimeout(() => C.goBack('/pages/counselor-archive/counselor-archive'), 600);
    } catch (e) {
      this.setData({ submitting: false });
      showError(e, '提交失败');
    }
  }
});
