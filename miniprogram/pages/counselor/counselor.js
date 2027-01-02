const { get, post, del, showError } = require('../../utils/request');
const fmt = require('../../utils/format');
const design = require('../../utils/design');

Page({
  data: {
    id: null,
    loading: true,
    error: '',
    activeTab: 'eval',
    tabs: [],
    counselor: {},
    stats: [],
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
      const specialties = detail.specialties || [];
      const titleTags = detail.titleTags || [];
      const serviceCount = exp.serviceCount || detail.serviceCount || 0;
      const ratingText = detail.rating !== null && detail.rating !== undefined ? Number(detail.rating).toFixed(1) : '暂无';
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
      const slots = (detail.nextSlots || []).map((s) => ({
        id: s.id,
        dateLabel: (s.date || '').slice(5),
        startTime: s.startTime,
        endTime: s.endTime
      }));
      let evaluation = { total: 0, averageRating: null, items: [] };
      if (evalData) {
        evaluation = {
          total: evalData.total || 0,
          averageRating: evalData.averageRating,
          items: (evalData.items || []).slice(0, 5).map((ev) => ({
            evaluationId: ev.evaluationId,
            userName: ev.userName || '匿名用户',
            initial: fmt.initial(ev.userName || '匿'),
            rating: ev.rating,
            starText: '★'.repeat(ev.rating || 5),
            content: ev.content || '',
            tags: ev.tags || [],
            replyContent: ev.replyContent || ''
          }))
        };
      }
      const counselor = {
        id: detail.id,
        name: detail.name,
        avatarUrl: design.counselorAvatar(detail.avatar, detail.id),
        initial: fmt.initial(detail.name),
        bio: detail.bio || '专注倾听与陪伴，帮助你看见情绪背后的需要，找到属于自己的力量。',
        city: detail.city || '',
        district: detail.district || '',
        yearsExp: exp.yearsExp || '多年',
        auditBadgeYear: exp.auditBadgeYear || '',
        serviceCount,
        ratingText,
        workStatus: detail.workStatus,
        followed: Boolean(detail.followed),
        followerCount: detail.followerCount || 0,
        specialties,
        titleTags,
        credentialText: titleTags.length ? titleTags.join(' / ') : '专业心理咨询师 · 严选认证',
        priceText: fmt.price((detail.priceFromCent !== null && detail.priceFromCent !== undefined) ? detail.priceFromCent : (services[0] ? services[0].priceFromCent : 0)),
        availability: detail.availability || {},
        availabilityText: (detail.availability && (detail.availability.nextSlotText || detail.availability.message)) || '可预约时间以预约页为准',
        modeSummary: services.length ? services[0].modesText : '视频 / 语音',
        locationText: [detail.city, detail.district].filter(Boolean).join(' · ') || '线上咨询'
      };
      const stats = [
        { value: `${serviceCount}+`, label: '服务经验' },
        { value: counselor.yearsExp, label: '从业年限' },
        { value: `${specialties.length}个`, label: '擅长方向' },
        { value: ratingText, label: '用户评分' }
      ];
      const tabs = [
        { key: 'eval', label: `咨询感受(${evaluation.total})` },
        { key: 'intro', label: '个人介绍' },
        { key: 'specialty', label: '擅长方向' },
        { key: 'services', label: '服务项目' }
      ];
      wx.setNavigationBarTitle({ title: counselor.name || '咨询师主页' });
      this.setData({
        loading: false,
        counselor,
        stats,
        slots,
        services,
        evaluation,
        tabs,
        activeTab: evaluation.total > 0 ? 'eval' : 'intro'
      });
    } catch (e) {
      this.setData({ loading: false, error: e.message || '加载失败' });
    }
  },

  onTab(e) {
    this.setData({ activeTab: e.currentTarget.dataset.key });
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