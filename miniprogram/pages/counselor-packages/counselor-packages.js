const { get, post, patch, showError } = require('../../utils/request');

function emptyForm() {
  return { name: '', durationMin: '30', priceYuan: '30', isWelfare: false };
}

function decorate(p) {
  const priceCent = Number(p.priceCent || 0);
  return {
    packageId: p.packageId,
    name: p.name,
    durationMin: p.durationMin,
    priceCent,
    priceText: p.isWelfare ? '免费' : `¥${(priceCent / 100).toFixed(1)}起`,
    isWelfare: Boolean(p.isWelfare),
    status: p.status,
    statusLabel: p.statusLabel || (p.status === 'ON_SALE' ? '销售中' : '已下架')
  };
}

Page({
  data: {
    loading: true,
    error: '',
    activeTab: 'ON_SALE',
    allItems: [],
    items: [],
    onSaleCount: 0,
    offShelfCount: 0,
    maxPackages: 20,
    showForm: false,
    editingId: null,
    submitting: false,
    form: emptyForm()
  },

  onShow() { this.loadData(); },

  switchTab(e) {
    const tab = e.currentTarget.dataset.tab;
    if (!tab || tab === this.data.activeTab) return;
    this.setData({ activeTab: tab });
    this.applyFilter(tab, this.data.allItems);
  },

  applyFilter(tab, allItems) {
    this.setData({
      items: allItems.filter((p) => p.status === tab),
      onSaleCount: allItems.filter((p) => p.status === 'ON_SALE').length,
      offShelfCount: allItems.filter((p) => p.status === 'OFF_SHELF').length
    });
  },

  async loadData() {
    this.setData({ loading: true, error: '' });
    try {
      const res = await get('/api/v1/app/counselor/listening-packages', {});
      const allItems = (res.items || []).map(decorate);
      this.setData({ loading: false, allItems, maxPackages: res.maxPackages || 20 });
      this.applyFilter(this.data.activeTab, allItems);
    } catch (e) {
      this.setData({ loading: false, error: e.message || '加载失败' });
    }
  },

  openCreate() {
    this.setData({ showForm: true, editingId: null, form: emptyForm() });
  },

  openEdit(e) {
    const id = Number(e.currentTarget.dataset.id);
    const p = this.data.allItems.find((x) => x.packageId === id);
    if (!p) return;
    this.setData({
      showForm: true,
      editingId: id,
      form: {
        name: p.name,
        durationMin: String(p.durationMin),
        priceYuan: (p.priceCent / 100).toFixed(2),
        isWelfare: p.isWelfare
      }
    });
  },

  closeForm() { if (!this.data.submitting) this.setData({ showForm: false }); },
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

  async submitForm() {
    if (this.data.submitting) return;
    const f = this.data.form;
    const name = (f.name || '').trim();
    const durationMin = Number(f.durationMin);
    const priceCent = f.isWelfare ? 0 : Math.round(Number(f.priceYuan) * 100);
    if (!name) { wx.showToast({ title: '请填写商品名称', icon: 'none' }); return; }
    if (!durationMin || durationMin < 5 || durationMin > 240) { wx.showToast({ title: '时长需在 5-240 分钟', icon: 'none' }); return; }
    if (!f.isWelfare && (!priceCent || priceCent < 100 || priceCent > 9999900)) { wx.showToast({ title: '付费商品价格需在 1-99999 元', icon: 'none' }); return; }
    const payload = { name, durationMin, priceCent, isWelfare: Boolean(f.isWelfare) };
    this.setData({ submitting: true });
    try {
      if (this.data.editingId) {
        await patch(`/api/v1/app/counselor/listening-packages/${this.data.editingId}`, payload);
        wx.showToast({ title: '商品已更新', icon: 'success' });
      } else {
        await post('/api/v1/app/counselor/listening-packages', Object.assign({ status: 'ON_SALE' }, payload));
        wx.showToast({ title: '商品已发布', icon: 'success' });
        this.setData({ activeTab: 'ON_SALE' });
      }
      this.setData({ showForm: false, submitting: false, editingId: null, form: emptyForm() });
      this.loadData();
    } catch (e) {
      this.setData({ submitting: false });
      showError(e, '保存失败');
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
