const { get, put, showError } = require('../../utils/request');
const C = require('../../utils/counselor');

function rulePayload(list) {
  return list.map((r) => ({
    title: r.title,
    content: r.content,
    enabled: !!r.enabled,
    minSessions: r.minSessions == null ? null : r.minSessions
  }));
}

Page({
  data: {
    statusBarHeight: 20,
    loading: true,
    error: '',
    saving: false,
    platform: [],
    customRules: [],
    maxRules: 10
  },

  onLoad() {
    this.setData({ statusBarHeight: C.statusBarHeight() });
  },

  onShow() { this.loadRules(); },

  async loadRules() {
    this.setData({ loading: true, error: '' });
    try {
      const d = await get('/api/v1/app/counselor/agreements');
      this.setData({
        loading: false,
        platform: d.platform || [],
        customRules: d.customRules || []
      });
    } catch (e) {
      this.setData({ loading: false, error: e.message || '加载失败' });
    }
  },

  async onToggle(e) {
    if (this.data.saving) return;
    const id = e.currentTarget.dataset.id;
    const value = !!e.detail.value;
    const prev = this.data.customRules;
    const next = prev.map((r) => String(r.id) === String(id) ? Object.assign({}, r, { enabled: value }) : r);
    this.setData({ customRules: next, saving: true });
    try {
      await put('/api/v1/app/counselor/agreements', { customRules: rulePayload(next) });
      this.setData({ saving: false });
    } catch (err) {
      this.setData({ customRules: prev, saving: false });
      showError(err);
    }
  },

  onEditRule(e) {
    const id = e.currentTarget.dataset.id;
    wx.navigateTo({ url: `/pages/counselor-rule-edit/counselor-rule-edit?id=${id}` });
  },

  onAddRule() {
    if (this.data.customRules.length >= this.data.maxRules) {
      wx.showToast({ title: `最多添加${this.data.maxRules}条自拟约定`, icon: 'none' });
      return;
    }
    wx.navigateTo({ url: '/pages/counselor-rule-edit/counselor-rule-edit' });
  },

  noop() {},

  onBack() { C.goBack('/pages/counselor-workbench/counselor-workbench'); }
});
