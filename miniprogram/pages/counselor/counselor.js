const { get, post, del, showError } = require('../../utils/request');
const fmt = require('../../utils/format');

Page({
  data: {
    id: null,
    loading: true,
    error: '',
    counselor: {},
    slots: [],
    selectedSlot: null,
    services: [],
    evaluation: { total: 0, averageRating: null, items: [] }
  },

  onLoad(query) {
    this.setData({ id: Number(query.id) });
    this.loadData();
  },

  async loadData() {
    this.setData({ loading: true, error: '' });
    try {
      const [detail, evalData] = await Promise.all([
        get(`/api/v1/app/counselors/${this.data.id}`, { tab: 'PROFILE' }),
        get(`/api/v1/app/counselors/${this.data.id}/evaluations`, {}).catch(() => null)
      ]);
      const exp = detail.serviceExperience || {};
      const counselor = {
        id: detail.id,
        name: detail.name,
        avatarUrl: fmt.assetUrl(detail.avatar),
        initial: fmt.initial(detail.name),
        bio: detail.bio,
        city: detail.city,
        district: detail.district,
        yearsExp: exp.yearsExp || '',
        auditBadgeYear: exp.auditBadgeYear || '',
        serviceCount: exp.serviceCount || detail.serviceCount,
        ratingText: detail.rating !== null && detail.rating !== undefined ? Number(detail.rating).toFixed(1) : '暂无',
        workStatus: detail.workStatus,
        followed: Boolean(detail.followed),
        followerCount: detail.followerCount || 0,
        specialties: detail.specialties || [],
        tags: (detail.titleTags || detail.tags || []).concat((detail.specialties || []).slice(0, 1)),
        availability: detail.availability || {}
      };
      const slots = (detail.nextSlots || []).map((s) => ({
        id: s.id,
        dateLabel: (s.date || '').slice(5),
        startTime: s.startTime,
        endTime: s.endTime
      }));
      const services = (detail.services || []).map((s) => ({
        id: s.id,
        title: s.title,
        modes: s.modes || [],
        modesText: (s.modes || []).map((m) => fmt.SERVICE_MODE[m.mode] || m.mode).join(' / ') || '线上咨询',
        durationText: (s.durationOptions || []).length ? `${(s.durationOptions || []).join('/')} 分钟` : '按次预约',
        topicTags: s.topicTags || [],
        priceFromCent: s.priceFromCent,
        priceText: fmt.price(s.priceFromCent)
      }));
      let evaluation = { total: 0, averageRating: null, items: [] };
      if (evalData) {
        evaluation = {
          total: evalData.total || 0,
          averageRating: evalData.averageRating,
          items: (evalData.items || []).slice(0, 3).map((ev) => ({
            evaluationId: ev.evaluationId,
            userName: ev.userName || '匿名用户',
            rating: ev.rating,
            starText: '★'.repeat(ev.rating || 5),
            content: ev.content || '',
            tags: ev.tags || [],
            replyContent: ev.replyContent || ''
          }))
        };
      }
      this.setData({ loading: false, counselor, slots, services, evaluation });
    } catch (e) {
      this.setData({ loading: false, error: e.message || '加载失败' });
    }
  },

  onSelectSlot(e) {
    this.setData({ selectedSlot: Number(e.currentTarget.dataset.id) });
  },

  onSelectService(e) {
    const productId = Number(e.currentTarget.dataset.id);
    this.goBooking(productId);
  },

  startBooking() {
    const productId = (this.data.services[0] || {}).id;
    this.goBooking(productId);
  },

  goBooking(productId) {
    const query = [`counselorId=${this.data.id}`];
    if (productId) query.push(`productId=${productId}`);
    if (this.data.selectedSlot) query.push(`slotId=${this.data.selectedSlot}`);
    wx.navigateTo({ url: `/pages/booking/booking?${query.join('&')}` });
  },

  async toggleFollow() {
    const followed = this.data.counselor.followed;
    try {
      const data = followed
        ? await del(`/api/v1/app/counselors/${this.data.id}/follow`)
        : await post(`/api/v1/app/counselors/${this.data.id}/follow`, {});
      this.setData({
        'counselor.followed': Boolean(data.followed),
        'counselor.followerCount': data.followerCount || 0
      });
      wx.showToast({ title: data.followed ? '已关注' : '已取消关注', icon: 'none' });
    } catch (e) {
      showError(e);
    }
  },

  async openPresale() {
    wx.showLoading({ title: '正在连接…' });
    try {
      const data = await post(`/api/v1/app/counselors/${this.data.id}/presale-session`, {});
      wx.hideLoading();
      wx.navigateTo({
        url: `/pages/chat/chat?sessionId=${data.conversationId}&title=${encodeURIComponent(this.data.counselor.name)}`
      });
    } catch (e) {
      wx.hideLoading();
      showError(e);
    }
  }
});