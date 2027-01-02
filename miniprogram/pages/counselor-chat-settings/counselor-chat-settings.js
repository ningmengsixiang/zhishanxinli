const { get, patch, showError } = require('../../utils/request');
const C = require('../../utils/counselor');

Page({
  data: {
    statusBarHeight: 20,
    loading: true,
    error: '',
    tab: 'first',
    firstDraft: '',
    offlineDraft: '',
    currentText: '',
    count: 0,
    saving: false
  },

  onLoad() {
    this.setData({ statusBarHeight: C.statusBarHeight() });
    this.loadSettings();
  },

  async loadSettings() {
    this.setData({ loading: true, error: '' });
    try {
      const d = await get('/api/v1/app/counselor/chat-settings');
      const firstDraft = d.firstReply || '';
      const offlineDraft = d.offlineReply || '';
      this.setData({
        loading: false,
        firstDraft,
        offlineDraft,
        currentText: this.data.tab === 'first' ? firstDraft : offlineDraft,
        count: (this.data.tab === 'first' ? firstDraft : offlineDraft).length
      });
    } catch (e) {
      this.setData({ loading: false, error: e.message || '加载失败' });
    }
  },

  onTabTap(e) {
    const tab = e.currentTarget.dataset.tab;
    if (tab === this.data.tab) return;
    const text = tab === 'first' ? this.data.firstDraft : this.data.offlineDraft;
    this.setData({ tab, currentText: text, count: text.length });
  },

  onInput(e) {
    const value = e.detail.value || '';
    const patchData = this.data.tab === 'first' ? { firstDraft: value } : { offlineDraft: value };
    patchData.currentText = value;
    patchData.count = value.length;
    this.setData(patchData);
  },

  async save() {
    if (this.data.saving) return;
    const first = (this.data.firstDraft || '').trim();
    const offline = (this.data.offlineDraft || '').trim();
    if (first.length > 500 || offline.length > 500) { wx.showToast({ title: '自动回复不能超过500字', icon: 'none' }); return; }
    this.setData({ saving: true });
    try {
      await patch('/api/v1/app/counselor/chat-settings', { firstReply: first, offlineReply: offline });
      this.setData({ saving: false, firstDraft: first, offlineDraft: offline });
      wx.showToast({ title: '保存成功', icon: 'success' });
    } catch (e) {
      this.setData({ saving: false });
      showError(e);
    }
  },

  onBack() { C.goBack('/pages/counselor-workbench/counselor-workbench'); }
});
