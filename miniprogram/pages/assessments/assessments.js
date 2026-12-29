const { get, showError } = require('../../utils/request');
const fmt = require('../../utils/format');

Page({
  data: {
    loading: true,
    error: '',
    items: []
  },

  onShow() {
    if (!this.data.items.length) this.loadData();
  },

  async loadData() {
    this.setData({ loading: true, error: '' });
    try {
      const data = await get('/api/v1/app/assessments', { cursor: '' });
      const items = (data.items || []).map((a) => ({
        assessmentId: a.assessmentId,
        title: a.title,
        description: a.description,
        coverChar: fmt.initial(a.title),
        questionCount: a.questionCount,
        estimatedMinutes: a.estimatedMinutes,
        priceCent: a.priceCent,
        priceText: fmt.price(a.priceCent),
        isFree: Number(a.priceCent || 0) === 0
      }));
      this.setData({ loading: false, items });
    } catch (e) {
      this.setData({ loading: false, error: e.message || '加载失败' });
      showError(e);
    }
  },

  openDetail(e) {
    wx.navigateTo({ url: `/pages/assessment-detail/assessment-detail?id=${e.currentTarget.dataset.id}` });
  }
});