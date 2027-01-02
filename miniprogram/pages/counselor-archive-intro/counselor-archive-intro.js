const { get, patch, showError } = require('../../utils/request');
const C = require('../../utils/counselor');

const CONFIG = {
  intro: {
    title: '个人介绍', max: 500,
    placeholder: '介绍你的专业背景、擅长领域与咨询理念，让来访者更了解你',
    samples: [
      '我是一名专注情绪压力与亲密关系领域的心理咨询师，擅长以温暖、稳定的陪伴帮助来访者看见情绪背后的需要，逐步建立更有力量的生活方式。',
      '在心理咨询工作中，我相信每个人都有自我成长的能力。我会结合认知行为与心理动力学方法，陪你一起梳理困扰、探索资源，找到适合自己的改变节奏。'
    ]
  },
  message: {
    title: '咨询师寄语', max: 500,
    placeholder: '写一句想对来访者说的话，展示在个人主页',
    samples: [
      '你不必独自扛下所有情绪。在这里，我会认真倾听你的故事，陪你慢慢找到属于自己的答案。',
      '改变不是一蹴而就的事，但每一次愿意面对，都是向前的一步。期待与你相遇，一起走过这段路。'
    ]
  }
};

Page({
  data: {
    statusBarHeight: 20,
    loading: true,
    error: '',
    saving: false,
    type: 'intro',
    title: '个人介绍',
    max: 500,
    placeholder: '',
    value: '',
    count: 0
  },

  onLoad(options) {
    const type = options.type === 'message' ? 'message' : 'intro';
    const cfg = CONFIG[type];
    this.setData({
      statusBarHeight: C.statusBarHeight(),
      type,
      title: cfg.title,
      max: cfg.max,
      placeholder: cfg.placeholder
    });
    this.load();
  },

  async load() {
    this.setData({ loading: true, error: '' });
    try {
      const d = await get('/api/v1/app/counselor/profile');
      const section = (d.sections || {}).PRACTICE_INTRO || {};
      const row = (section.items || [])[0] || null;
      const payload = Object.assign({}, (row && row.payload) || {});
      this._payload = payload;
      const value = payload[this.data.type] || '';
      this.setData({ loading: false, value, count: value.length });
    } catch (e) {
      this.setData({ loading: false, error: e.message || '加载失败' });
    }
  },

  onBack() { C.goBack('/pages/counselor-archive/counselor-archive'); },

  onInput(e) {
    const value = e.detail.value || '';
    this.setData({ value, count: value.length });
  },

  onClear() { this.setData({ value: '', count: 0 }); },

  onSample() {
    const samples = CONFIG[this.data.type].samples;
    wx.showActionSheet({
      itemList: samples.map((s) => s.slice(0, 18) + '…'),
      success: (res) => {
        const value = samples[res.tapIndex] || '';
        this.setData({ value, count: value.length });
      }
    });
  },

  async save() {
    if (this.data.saving) return;
    const value = (this.data.value || '').trim();
    if (value.length > this.data.max) {
      wx.showToast({ title: `最多输入 ${this.data.max} 字`, icon: 'none' });
      return;
    }
    const payload = Object.assign({}, this._payload || {});
    payload[this.data.type] = value;
    this.setData({ saving: true });
    try {
      await patch('/api/v1/app/counselor/profile', { category: 'PRACTICE_INTRO', payload });
      this.setData({ saving: false });
      wx.showToast({ title: '已保存', icon: 'success' });
      setTimeout(() => C.goBack('/pages/counselor-archive/counselor-archive'), 500);
    } catch (e) {
      this.setData({ saving: false });
      showError(e, '保存失败');
    }
  }
});
