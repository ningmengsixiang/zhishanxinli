const { get, patch, showError } = require('../../utils/request');
const C = require('../../utils/counselor');

Page({
  data: {
    statusBarHeight: 20,
    loading: true,
    error: '',
    saving: false,
    settings: {
      notifyShowDetail: true,
      notifyVisitorRemind: true,
      notifySound: true,
      notifyVibrate: true
    }
  },

  onLoad() {
    this.setData({ statusBarHeight: C.statusBarHeight() });
    this.loadSettings();
  },

  async loadSettings() {
    this.setData({ loading: true, error: '' });
    try {
      const d = await get('/api/v1/app/counselor/chat-settings');
      this.setData({
        loading: false,
        settings: {
          notifyShowDetail: d.notifyShowDetail !== false,
          notifyVisitorRemind: d.notifyVisitorRemind !== false,
          notifySound: d.notifySound !== false,
          notifyVibrate: d.notifyVibrate !== false
        }
      });
    } catch (e) {
      this.setData({ loading: false, error: e.message || '加载失败' });
    }
  },

  async onToggle(e) {
    if (this.data.saving) return;
    const field = e.currentTarget.dataset.field;
    const value = !!e.detail.value;
    const prev = Object.assign({}, this.data.settings);
    const next = Object.assign({}, prev);
    next[field] = value;
    this.setData({ settings: next, saving: true });
    try {
      const payload = {};
      payload[field] = value;
      await patch('/api/v1/app/counselor/chat-settings', payload);
      this.setData({ saving: false });
    } catch (err) {
      this.setData({ settings: prev, saving: false });
      showError(err);
    }
  },

  onBack() { C.goBack('/pages/counselor-workbench/counselor-workbench'); }
});
