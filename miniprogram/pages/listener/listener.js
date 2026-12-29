const { get, post, showError, idempotencyKey } = require('../../utils/request');
const fmt = require('../../utils/format');
const design = require('../../utils/design');

const MODES = [
  { value: 'TEXT', label: '文字倾诉' },
  { value: 'VOICE', label: '语音倾诉' },
  { value: 'VIDEO', label: '视频倾诉' }
];

Page({
  data: {
    id: null,
    loading: true,
    error: '',
    activeTab: 'eval',
    tabs: [],
    item: {},
    stats: [],
    packages: [],
    selectedPackageId: null,
    selectedPackage: null,
    modes: MODES,
    selectedMode: 'TEXT',
    evaluations: { total: 0, averageRating: null, items: [] },
    submitting: false,
    ctaText: '立即倾诉'
  },

  onLoad(query) {
    this.setData({ id: Number(query.id) });
    this.loadData();
  },

  async loadData() {
    this.setData({ loading: true, error: '' });
    try {
      const detail = await get(`/api/v1/app/listening/counselors/${this.data.id}`, {});
      const item = {
        counselorId: detail.counselorId,
        name: detail.name,
        avatarUrl: design.listenerAvatar(detail.avatar, detail.counselorId),
        initial: fmt.initial(detail.name),
        bio: detail.bio || '用心倾听你的故事，陪你一起整理情绪，找到内心的安定。',
        workStatus: detail.workStatus,
        workStatusLabel: detail.workStatusLabel || '在线',
        city: detail.city || '线上',
        genderLabel: detail.gender === 'FEMALE' ? '女' : detail.gender === 'MALE' ? '男' : '专业倾听',
        yearsExp: detail.yearsExp || '多年',
        education: detail.education || '',
        serviceCount: detail.serviceCount || 0,
        ratingText: detail.rating !== null && detail.rating !== undefined ? Number(detail.rating).toFixed(1) : '暂无',
        specialties: detail.specialties || [],
        certificates: detail.certificates || []
      };
      const packages = (detail.packages || []).filter((p) => p.status === 'ON_SALE').map((p) => ({
        packageId: p.packageId,
        name: p.name,
        priceCent: p.priceCent,
        priceText: fmt.price(p.priceCent),
        isFree: Number(p.priceCent || 0) === 0,
        isWelfare: Boolean(p.isWelfare) || Number(p.priceCent || 0) === 0,
        durationMin: p.durationMin
      }));
      let selected = packages.find((p) => p.packageId === this.data.selectedPackageId);
      if (!selected) selected = packages[0] || null;
      const ev = detail.evaluations || {};
      const evaluations = {
        total: ev.total || 0,
        averageRating: ev.averageRating,
        items: (ev.items || []).slice(0, 5).map((x) => ({
          evaluationId: x.evaluationId,
          userName: x.userName || '匿名用户',
          initial: fmt.initial(x.userName || '匿'),
          starText: '★'.repeat(x.rating || 5),
          content: x.content || ''
        }))
      };
      const ageText = detail.ageRange ? String(detail.ageRange).replace(/^AGE_/, '').replace(/_/g, '-') : item.genderLabel;
      const infoLine = [item.city, ageText, item.education].filter(Boolean).join(' | ');
      const stats = [
        { value: item.ratingText, label: '评分' },
        { value: `${item.serviceCount}`, label: '服务人次' },
        { value: item.yearsExp, label: '从业年限' },
        { value: `${item.certificates.length}`, label: '资质证书' }
      ];
      const tabs = [
        { key: 'eval', label: `评价(${evaluations.total})` },
        { key: 'intro', label: '介绍' },
        { key: 'qualification', label: '资质' },
        { key: 'specialty', label: '擅长' },
        { key: 'service', label: '服务' }
      ];
      wx.setNavigationBarTitle({ title: item.name || '倾听师主页' });
      this.setData({
        loading: false,
        item: Object.assign({}, item, { infoLine }),
        stats,
        packages,
        selectedPackageId: selected ? selected.packageId : null,
        selectedPackage: selected,
        evaluations,
        tabs,
        activeTab: evaluations.total > 0 ? 'eval' : 'intro',
        ctaText: selected ? (selected.isFree ? '首单免费倾诉' : `立即倾诉 ¥${selected.priceText}`) : '暂无可约服务'
      });
    } catch (e) {
      this.setData({ loading: false, error: e.message || '加载失败' });
    }
  },

  onTab(e) {
    this.setData({ activeTab: e.currentTarget.dataset.key });
  },

  onPrivateChat() {
    wx.showToast({ title: '请选择服务包后开始倾诉', icon: 'none' });
    this.setData({ activeTab: 'service' });
  },

  onSelectPackage(e) {
    const id = Number(e.currentTarget.dataset.id);
    const selected = this.data.packages.find((p) => p.packageId === id);
    this.setData({
      selectedPackageId: id,
      selectedPackage: selected || null,
      ctaText: selected ? (selected.isFree ? '首单免费倾诉' : `立即倾诉 ¥${selected.priceText}`) : '暂无可约服务'
    });
  },

  onSelectMode(e) {
    this.setData({ selectedMode: e.currentTarget.dataset.mode });
  },

  async createOrder() {
    if (this.data.submitting) return;
    if (!this.data.selectedPackageId) {
      wx.showToast({ title: '请选择倾诉服务包', icon: 'none' });
      return;
    }
    this.setData({ submitting: true });
    try {
      const data = await post('/api/v1/app/listening-orders', {
        packageId: this.data.selectedPackageId,
        serviceMode: this.data.selectedMode
      }, { header: { 'Idempotency-Key': idempotencyKey('listen') } });
      wx.redirectTo({ url: `/pages/order-detail/order-detail?id=${data.orderId}&type=LISTENING` });
    } catch (e) {
      showError(e);
    } finally {
      this.setData({ submitting: false });
    }
  }
});