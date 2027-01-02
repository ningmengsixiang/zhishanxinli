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
    ruleId: '',
    isEdit: false,
    title: '',
    content: '',
    contentCount: 0,
    titleCount: 0
  },

  onLoad(options) {
    this.setData({ statusBarHeight: C.statusBarHeight(), ruleId: options.id || '', isEdit: !!options.id });
    this.load();
  },

  async load() {
    this.setData({ loading: true, error: '' });
    try {
      const d = await get('/api/v1/app/counselor/agreements');
      this.allRules = d.customRules || [];
      if (this.data.ruleId) {
        const target = this.allRules.find((r) => String(r.id) === String(this.data.ruleId));
        if (!target) throw new Error('约定不存在或已被删除');
        this.setData({ loading: false, title: target.title || '', content: target.content || '', titleCount: (target.title || '').length, contentCount: (target.content || '').length });
      } else {
        this.setData({ loading: false });
      }
    } catch (e) {
      this.setData({ loading: false, error: e.message || '加载失败' });
    }
  },

  onTitleInput(e) {
    const title = e.detail.value || '';
    this.setData({ title, titleCount: title.length });
  },

  onContentInput(e) {
    const content = e.detail.value || '';
    this.setData({ content, contentCount: content.length });
  },

  async submit() {
    if (this.data.saving) return;
    const title = (this.data.title || '').trim();
    const content = (this.data.content || '').trim();
    if (!title) { wx.showToast({ title: '请输入约定主题', icon: 'none' }); return; }
    if (title.length > 30) { wx.showToast({ title: '约定主题不能超过30字', icon: 'none' }); return; }
    if (!content) { wx.showToast({ title: '请输入详细说明', icon: 'none' }); return; }
    if (content.length > 300) { wx.showToast({ title: '详细说明不能超过300字', icon: 'none' }); return; }
    const rules = (this.allRules || []).slice();
    let next;
    if (this.data.isEdit) {
      next = rules.map((r) => String(r.id) === String(this.data.ruleId) ? Object.assign({}, r, { title, content }) : r);
    } else {
      if (rules.length >= 10) { wx.showToast({ title: '最多添加10条自拟约定', icon: 'none' }); return; }
      next = rules.concat([{ title, content, enabled: true, minSessions: null }]);
    }
    this.setData({ saving: true });
    try {
      await put('/api/v1/app/counselor/agreements', { customRules: rulePayload(next) });
      this.setData({ saving: false });
      wx.showToast({ title: this.data.isEdit ? '已保存' : '已新增', icon: 'success' });
      setTimeout(() => C.goBack('/pages/counselor-special-rules/counselor-special-rules'), 500);
    } catch (e) {
      this.setData({ saving: false });
      showError(e);
    }
  },

  onDelete() {
    if (!this.data.isEdit || this.data.saving) return;
    wx.showModal({
      title: '删除约定',
      content: '确定删除这条自拟约定吗？',
      confirmText: '删除',
      confirmColor: '#FF883D',
      success: async (res) => {
        if (!res.confirm) return;
        const next = (this.allRules || []).filter((r) => String(r.id) !== String(this.data.ruleId));
        this.setData({ saving: true });
        try {
          await put('/api/v1/app/counselor/agreements', { customRules: rulePayload(next) });
          this.setData({ saving: false });
          wx.showToast({ title: '已删除', icon: 'success' });
          setTimeout(() => C.goBack('/pages/counselor-special-rules/counselor-special-rules'), 500);
        } catch (e) { this.setData({ saving: false }); showError(e); }
      }
    });
  },

  onBack() { C.goBack('/pages/counselor-special-rules/counselor-special-rules'); }
});
