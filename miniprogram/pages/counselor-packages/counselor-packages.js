const { get, post, patch, showError } = require('../../utils/request');
const fmt = require('../../utils/format');

Page({
  data: {
    loading: true,
    error: '',
    items: [],
    maxPackages: 20,
    showForm: false,
    submitting: false,
    form: { name: '', durationMin: '30', priceYuan: '30', isWelfare: false }
  },

  onShow() { this.loadData(); },

  async loadData() {
    this.setData({ loading: true, error: '' });
    try {
      const res = await get('/api/v1/app/counselor/listening-packages', {});
      const items = (res.items || []).map((p) => ({
        packageId: p.packageId,
        name: p.name,
        durationMin: p.durationMin,
        priceText: fmt.price(p.priceCent),
        isWelfare: p.isWelfare,
        status: p.status,
        statusLabel: p.statusLabel || (p.status === 'ON_SALE' ? '销售中' : '已下架')
      }));
      this.setData({ loading: false, items, maxPackages: res.maxPackages || 20 });
    } catch (e) {
      this.setData({ loading: false, error: e.message || '加载失败' });
    }
  },

  openForm() { this.setData({ showForm: true }); },
  closeForm() { this.setData({ showForm: false }); },
  noop() {},

  onInput(e) {
    const key = e.currentTarget.dataset.key;
    const form = Object.assign({}, this.data.form);
    form[key] = e.detail.value;
    this.setData({ form });
  },

  toggleWelfare() {
    const form = Object.assign({}, this.data.form);
    form.isWelfare = !form.isWelfare;
    if (form.isWelfare) form.priceYuan = '0';
    this.setData({ form });
  },

  async createPackage() {
    if (this.data.submitting) return;
    const f = this.data.form;
    const name = (f.name || '').trim();
    const durationMin = Number(f.durationMin);
    const priceCent = f.isWelfare ? 0 : Math.round(Number(f.priceYuan) * 100);
    if (!name) { wx.showToast({ title: '请填写服务包名称', icon: 'none' }); return; }
    if (!durationMin || durationMin < 5 || durationMin > 240) { wx.showToast({ title: '时长需在 5-240 分钟', icon: 'none' }); return; }
    this.setData({ submitting: true });
    try {
      await post('/api/v1/app/counselor/listening-packages', {
        name,
        durationMin,
        priceCent,
        isWelfare: Boolean(f.isWelfare),
        status: 'ON_SALE'
      });
      wx.showToast({ title: '服务包已创建', icon: 'success' });
      this.setData({ showForm: false, submitting: false, form: { name: '', durationMin: '30', priceYuan: '30', isWelfare: false } });
      this.loadData();
    } catch (e) {
      this.setData({ submitting: false });
      showError(e, '创建失败');
    }
  },

  async toggleStatus(e) {
    const id = Number(e.currentTarget.dataset.id);
    const status = e.currentTarget.dataset.status;
    const next = status === 'ON_SALE' ? 'OFF_SHELF' : 'ON_SALE';
    try {
      await patch(`/api/v1/app/counselor/listening-packages/${id}`, { status: next });
      wx.showToast({ title: next === 'ON_SALE' ? '已上架' : '已下架', icon: 'none' });
      this.loadData();
    } catch (err) { showError(err); }
  }
});
