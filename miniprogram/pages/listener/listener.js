const { get, post, showError, idempotencyKey } = require('../../utils/request');
const fmt = require('../../utils/format');

const MODES = [
  { value: 'TEXT', label: '文字倾诉', glyph: '字' },
  { value: 'VOICE', label: '语音倾诉', glyph: '声' },
  { value: 'VIDEO', label: '视频倾诉', glyph: '面' }
];

Page({
  data: {
    id: null,
    loading: true,
    error: '',
    item: {},
    packages: [],
    selectedPackageId: null,
    selectedPackage: null,
    modes: MODES,
    selectedMode: 'TEXT',
    evaluations: { total: 0, averageRating: null, items: [] },
    submitting: false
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
        avatarUrl: fmt.assetUrl(detail.avatar),
        initial: fmt.initial(detail.name),
        bio: detail.bio,
        workStatus: detail.workStatus,
        workStatusLabel: detail.workStatusLabel,
        city: detail.city,
        genderLabel: detail.gender === 'FEMALE' ? '女' : detail.gender === 'MALE' ? '男' : '专业倾听',
        yearsExp: detail.yearsExp,
        education: detail.education,
        serviceCount: detail.serviceCount,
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
        items: (ev.items || []).slice(0, 3).map((x) => ({
          evaluationId: x.evaluationId,
          userName: x.userName || '匿名用户',
          starText: '★'.repeat(x.rating || 5),
          content: x.content || ''
        }))
      };
      this.setData({
        loading: false,
        item,
        packages,
        selectedPackageId: selected ? selected.packageId : null,
        selectedPackage: selected,
        evaluations
      });
    } catch (e) {
      this.setData({ loading: false, error: e.message || '加载失败' });
    }
  },

  onSelectPackage(e) {
    const id = Number(e.currentTarget.dataset.id);
    const selected = this.data.packages.find((p) => p.packageId === id);
    this.setData({ selectedPackageId: id, selectedPackage: selected || null });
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