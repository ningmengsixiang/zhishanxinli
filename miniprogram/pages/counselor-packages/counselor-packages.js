const { get, post, patch, showError } = require('../../utils/request');

const MODE_LABEL = { TEXT: '文字', VOICE: '语音', VIDEO: '视频', ONSITE: '面询' };
const MODE_OPTIONS = [
  { value: 'TEXT', label: '文字' },
  { value: 'VOICE', label: '语音' },
  { value: 'VIDEO', label: '视频' }
];
const DURATION_OPTIONS = [30, 45, 60, 90];

function emptyForm() {
  return { title: '', category: '情绪管理', description: '', mode: 'VIDEO', priceYuan: '', durationMin: 60 };
}

function pad(n) { return `${n}`.padStart(2, '0'); }

function formatUpdated(raw) {
  if (!raw) return '';
  const m = String(raw).match(/^(\d{4})-(\d{2})-(\d{2})[T ](\d{2}):(\d{2})/);
  if (m) return `${m[1]}.${m[2]}.${m[3]} ${m[4]}:${m[5]}更新`;
  const d = new Date(String(raw).replace(/-/g, '/').replace('T', ' '));
  if (Number.isNaN(d.getTime())) return '';
  return `${d.getFullYear()}.${pad(d.getMonth() + 1)}.${pad(d.getDate())} ${pad(d.getHours())}:${pad(d.getMinutes())}更新`;
}

function decorate(p) {
  const modes = Array.isArray(p.modes) ? p.modes : [];
  const modeText = modes.map((m) => MODE_LABEL[m.mode] || m.mode).filter(Boolean).join(' / ') || '视频';
  const priceCent = Number(p.priceFromCent || 0);
  const priceText = priceCent > 0 ? `¥${(priceCent / 100).toFixed(1)}起` : '待定价';
  const status = p.status || 'DRAFT';
  let primaryAction = '';
  if (status === 'OFF_SHELF' || status === 'REJECTED') primaryAction = '重新上架';
  else if (status === 'DRAFT') primaryAction = '提交审核';
  return {
    id: p.id,
    title: p.title || '未命名商品',
    category: p.category || '',
    description: p.description || '',
    topicTags: p.topicTags || [],
    modes,
    durationOptions: p.durationOptions || [],
    modeText,
    priceText,
    updatedText: formatUpdated(p.updatedAt),
    status,
    statusLabel: p.statusLabel || status,
    onSale: status === 'ON_SALE',
    pending: status === 'PENDING_REVIEW',
    primaryAction,
    primaryActionKind: status === 'DRAFT' ? 'SUBMIT' : 'RELIST'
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
    showForm: false,
    showSort: false,
    sortItems: [],
    sortSaving: false,
    editingId: null,
    submitting: false,
    modeOptions: MODE_OPTIONS,
    durationOptions: DURATION_OPTIONS,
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
    const onSale = allItems.filter((p) => p.status === 'ON_SALE');
    const offShelf = allItems.filter((p) => p.status !== 'ON_SALE');
    this.setData({
      items: tab === 'ON_SALE' ? onSale : offShelf,
      onSaleCount: onSale.length,
      offShelfCount: offShelf.length
    });
  },

  async loadData() {
    this.setData({ loading: true, error: '' });
    try {
      const res = await get('/api/v1/app/counselor/products', {});
      const allItems = (res.items || []).map(decorate);
      this.setData({ loading: false, allItems });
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
    const p = this.data.allItems.find((x) => x.id === id);
    if (!p) return;
    if (p.pending) {
      wx.showToast({ title: '审核中的商品暂不可编辑', icon: 'none' });
      return;
    }
    const firstMode = (p.modes[0] && p.modes[0].mode) || 'VIDEO';
    const firstPrice = (p.modes[0] && p.modes[0].priceCent) || 0;
    const firstDuration = (p.durationOptions[0]) || 60;
    const fill = () => {
      this.setData({
        showForm: true,
        editingId: id,
        form: {
          title: p.title,
          category: p.category || '情绪管理',
          description: p.description || '',
          mode: firstMode,
          priceYuan: firstPrice ? (firstPrice / 100).toFixed(2) : '',
          durationMin: firstDuration
        }
      });
    };
    if (p.status === 'ON_SALE') {
      wx.showModal({
        title: '编辑销售中商品',
        content: '销售中的商品需先下架后编辑，下架后用户将无法购买，确认继续吗？',
        confirmText: '下架并编辑',
        success: async (r) => {
          if (!r.confirm) return;
          try {
            await patch('/api/v1/app/counselor/products', { id, action: 'OFF_SHELF' });
            fill();
            this.loadData();
          } catch (err) { showError(err, '下架失败'); }
        }
      });
      return;
    }
    fill();
  },

  async primaryAction(e) {
    const id = Number(e.currentTarget.dataset.id);
    const action = e.currentTarget.dataset.action;
    const p = this.data.allItems.find((x) => x.id === id);
    if (!p || !action) return;
    try {
      await patch('/api/v1/app/counselor/products', { id, action });
      wx.showToast({ title: action === 'SUBMIT' ? '已提交审核' : '已重新提交上架', icon: 'success' });
      this.setData({ activeTab: 'OFF_SHELF' });
      this.loadData();
    } catch (err) { showError(err, '操作失败'); }
  },

  onSortTap() {
    const onSale = this.data.allItems.filter((x) => x.onSale).map((x) => ({ id: x.id, title: x.title }));
    if (onSale.length < 2) {
      wx.showToast({ title: '至少两个销售中的商品才能排序', icon: 'none' });
      return;
    }
    this.setData({ showSort: true, sortItems: onSale });
  },

  onSortMove(e) {
    const idx = Number(e.currentTarget.dataset.index);
    const dir = Number(e.currentTarget.dataset.dir);
    const target = idx + dir;
    const items = this.data.sortItems.slice();
    if (target < 0 || target >= items.length) return;
    const tmp = items[idx];
    items[idx] = items[target];
    items[target] = tmp;
    this.setData({ sortItems: items });
  },

  closeSort() {
    if (this.data.sortSaving) return;
    this.setData({ showSort: false });
  },

  async saveSort() {
    if (this.data.sortSaving) return;
    this.setData({ sortSaving: true });
    try {
      await patch('/api/v1/app/counselor/products', { action: 'SORT', ids: this.data.sortItems.map((x) => x.id) });
      this.setData({ sortSaving: false, showSort: false });
      wx.showToast({ title: '排序已保存', icon: 'success' });
      this.loadData();
    } catch (err) {
      this.setData({ sortSaving: false });
      showError(err, '排序保存失败');
    }
  },

  closeForm() { if (!this.data.submitting) this.setData({ showForm: false }); },
  noop() {},

  onInput(e) {
    const key = e.currentTarget.dataset.key;
    const form = Object.assign({}, this.data.form);
    form[key] = e.detail.value;
    this.setData({ form });
  },

  selectMode(e) {
    const form = Object.assign({}, this.data.form);
    form.mode = e.currentTarget.dataset.value;
    this.setData({ form });
  },

  selectDuration(e) {
    const form = Object.assign({}, this.data.form);
    form.durationMin = Number(e.currentTarget.dataset.value);
    this.setData({ form });
  },

  async submitForm() {
    if (this.data.submitting) return;
    const f = this.data.form;
    const title = (f.title || '').trim();
    const category = (f.category || '').trim();
    const description = (f.description || '').trim();
    const durationMin = Number(f.durationMin);
    const priceCent = Math.round(Number(f.priceYuan) * 100);
    if (title.length < 2 || title.length > 50) { wx.showToast({ title: '商品名称需为 2-50 字', icon: 'none' }); return; }
    if (!category) { wx.showToast({ title: '请填写咨询分类', icon: 'none' }); return; }
    if (!description) { wx.showToast({ title: '请填写商品说明', icon: 'none' }); return; }
    if (!priceCent || priceCent < 100 || priceCent > 9999900) { wx.showToast({ title: '咨询单价需在 1-99999 元', icon: 'none' }); return; }
    if (!durationMin) { wx.showToast({ title: '请选择咨询时长', icon: 'none' }); return; }
    const content = {
      title,
      category,
      description,
      modes: [{ mode: f.mode, priceCent }],
      durationOptions: [durationMin],
      minDurationMin: durationMin
    };
    this.setData({ submitting: true });
    try {
      if (this.data.editingId) {
        await patch('/api/v1/app/counselor/products', Object.assign({ id: this.data.editingId, action: 'SAVE' }, content));
        wx.showToast({ title: '商品已保存', icon: 'success' });
      } else {
        await post('/api/v1/app/counselor/products', content);
        wx.showToast({ title: '商品已保存为草稿', icon: 'success' });
        this.setData({ activeTab: 'OFF_SHELF' });
      }
      this.setData({ showForm: false, submitting: false, editingId: null, form: emptyForm() });
      this.loadData();
    } catch (e) {
      this.setData({ submitting: false });
      showError(e, '保存失败');
    }
  }
});
