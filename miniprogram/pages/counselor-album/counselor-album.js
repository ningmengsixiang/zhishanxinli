const { get, post, del, upload, showError } = require('../../utils/request');
const C = require('../../utils/counselor');

const MAX = 100;

Page({
  data: {
    statusBarHeight: 20,
    loading: true,
    error: '',
    uploading: false,
    mode: 'normal',
    items: [],
    selectedCount: 0,
    allSelected: false,
    showTitleModal: false,
    titleDraft: '',
    titleTargetId: null,
    showUploadSheet: false,
    showShareSheet: false
  },

  onLoad() {
    this.setData({ statusBarHeight: C.statusBarHeight() });
    this.load();
  },

  async load() {
    if (!this.data.items.length) this.setData({ loading: true, error: '' });
    try {
      const d = await get('/api/v1/app/counselor/albums');
      const items = (d.items || []).map((it) => ({
        id: it.id,
        imageUrl: it.imageUrl,
        title: it.title || '',
        titleDisplay: it.title || '添加标题...',
        isCover: !!it.isCover,
        selected: false
      }));
      this.setData({ loading: false, items, selectedCount: 0, allSelected: false });
    } catch (e) {
      this.setData({ loading: false, error: e.message || '加载失败' });
    }
  },

  onBack() { C.goBack('/pages/counselor-mine/counselor-mine'); },

  onTopAction() {
    if (this.data.mode === 'sort') {
      this.onCancelSort();
      return;
    }
    if (this.data.mode === 'normal') {
      this.setData({ mode: 'edit', selectedCount: 0, items: this.data.items.map((it) => Object.assign({}, it, { selected: false })) });
    } else {
      this.setData({ mode: 'normal', items: this.data.items.map((it) => Object.assign({}, it, { selected: false })), selectedCount: 0, allSelected: false });
    }
  },

  onCardTap(e) {
    const idx = Number(e.currentTarget.dataset.index);
    const it = this.data.items[idx];
    if (!it) return;
    if (this.data.mode === 'edit') {
      const items = this.data.items.slice();
      const selected = !items[idx].selected;
      items[idx] = Object.assign({}, items[idx], { selected });
      const count = items.filter((x) => x.selected).length;
      this.setData({ items, selectedCount: count, allSelected: count > 0 && count === items.length });
      return;
    }
    if (this.data.mode === 'sort') return;
    const urls = this.data.items.map((x) => x.imageUrl);
    wx.previewImage({ current: it.imageUrl, urls });
  },

  onMoreTap(e) {
    const id = e.currentTarget.dataset.id;
    const idx = this.data.items.findIndex((x) => x.id === id);
    const it = this.data.items[idx];
    if (!it) return;
    const options = ['预览大图', '设为封面', '修改标题', '删除'];
    wx.showActionSheet({
      itemList: options,
      success: (res) => {
        const label = options[res.tapIndex];
        if (label === '预览大图') {
          wx.previewImage({ current: it.imageUrl, urls: this.data.items.map((x) => x.imageUrl) });
        } else if (label === '设为封面') {
          this.setCover(it.id);
        } else if (label === '修改标题') {
          this.openTitleModal(it);
        } else if (label === '删除') {
          this.confirmDelete([it.id]);
        }
      }
    });
  },

  onTitleTap(e) {
    if (this.data.mode !== 'normal') return;
    const id = e.currentTarget.dataset.id;
    const it = this.data.items.find((x) => x.id === id);
    if (it) this.openTitleModal(it);
  },

  openTitleModal(it) {
    this.setData({ showTitleModal: true, titleDraft: it.title || '', titleTargetId: it.id });
  },
  onTitleInput(e) { this.setData({ titleDraft: e.detail.value || '' }); },
  closeTitleModal() { this.setData({ showTitleModal: false, titleTargetId: null }); },
  stopClose() {},

  async saveTitle() {
    const id = this.data.titleTargetId;
    const title = (this.data.titleDraft || '').trim();
    if (title.length > 50) { wx.showToast({ title: '标题不能超过 50 字', icon: 'none' }); return; }
    try {
      await post('/api/v1/app/counselor/albums', { action: 'updateTitle', id, title });
      this.setData({ showTitleModal: false, titleTargetId: null });
      wx.showToast({ title: '标题已更新', icon: 'success' });
      this.load();
    } catch (e) { showError(e); }
  },

  async setCover(id) {
    try {
      await post('/api/v1/app/counselor/albums', { action: 'setCover', id });
      wx.showToast({ title: '封面已更新', icon: 'success' });
      this.load();
    } catch (e) { showError(e); }
  },

  async confirmDelete(ids) {
    if (!ids.length) return;
    wx.showModal({
      title: '删除图片',
      content: `确认删除选中的 ${ids.length} 张图片吗？删除后不可恢复。`,
      confirmText: '删除',
      confirmColor: '#FF3444',
      success: async (res) => {
        if (!res.confirm) return;
        try {
          await del('/api/v1/app/counselor/albums', { ids });
          wx.showToast({ title: '已删除', icon: 'success' });
          this.setData({ mode: 'normal', selectedCount: 0, allSelected: false });
          this.load();
        } catch (e) { showError(e); }
      }
    });
  },

  onSelectAll() {
    const allSelected = !this.data.allSelected;
    const items = this.data.items.map((it) => Object.assign({}, it, { selected: allSelected }));
    this.setData({ items, allSelected, selectedCount: allSelected ? items.length : 0 });
  },

  onDeleteSelected() {
    const ids = this.data.items.filter((x) => x.selected).map((x) => x.id);
    if (!ids.length) { wx.showToast({ title: '请先选择图片', icon: 'none' }); return; }
    this.confirmDelete(ids);
  },

  onPreview() {
    wx.navigateTo({ url: '/pages/counselor-homepage-preview/counselor-homepage-preview' });
  },

  onSort() {
    if (this.data.items.length < 2) { wx.showToast({ title: '至少两张图片才能排序', icon: 'none' }); return; }
    this._sortBackup = this.data.items.map((x) => x.id);
    this.setData({ mode: 'sort' });
  },

  onMove(e) {
    const idx = Number(e.currentTarget.dataset.index);
    const dir = Number(e.currentTarget.dataset.dir);
    const target = idx + dir;
    const items = this.data.items.slice();
    if (target < 0 || target >= items.length) return;
    const tmp = items[idx];
    items[idx] = items[target];
    items[target] = tmp;
    this.setData({ items });
  },

  onCancelSort() {
    if (this._sortBackup) {
      const map = {};
      this.data.items.forEach((it) => { map[it.id] = it; });
      const items = this._sortBackup.map((id) => map[id]).filter(Boolean);
      this.setData({ items, mode: 'normal' });
    } else {
      this.setData({ mode: 'normal' });
    }
  },

  async onDoneSort() {
    try {
      await post('/api/v1/app/counselor/albums', { action: 'sort', ids: this.data.items.map((x) => x.id) });
      this.setData({ mode: 'normal' });
      wx.showToast({ title: '排序已保存', icon: 'success' });
      this.load();
    } catch (e) { showError(e); }
  },

  onShare() {
    this.setData({ showShareSheet: true });
  },
  closeShareSheet() { this.setData({ showShareSheet: false }); },
  onShareTap(e) {
    const type = e.currentTarget.dataset.type;
    this.setData({ showShareSheet: false });
    const items = this.data.items;
    const text = `我的咨询师相册（${items.length} 张）：${items.map((x) => x.title || '我的相册').slice(0, 3).join('、')}`;
    if (type === 'wechat') {
      wx.showToast({ title: '请点击右上角「···」转发给好友', icon: 'none' });
    } else {
      wx.setClipboardData({
        data: text,
        success: () => wx.showToast({ title: type === 'moments' ? '已复制相册简介，可粘贴到朋友圈' : '已复制相册简介，可粘贴分享', icon: 'none' })
      });
    }
  },
  onShareAppMessage() {
    return { title: '我的咨询师相册｜智善心理在线', path: '/pages/counselor-homepage-preview/counselor-homepage-preview' };
  },

  openUploadSheet() {
    if (this.data.uploading) return;
    const remain = MAX - this.data.items.length;
    if (remain <= 0) { wx.showToast({ title: '相册最多保存 100 张图片', icon: 'none' }); return; }
    this.setData({ showUploadSheet: true });
  },
  closeUploadSheet() { if (!this.data.uploading) this.setData({ showUploadSheet: false }); },

  onAddTap() { this.openUploadSheet(); },

  chooseUpload(e) {
    const source = e.currentTarget.dataset.source;
    const sourceType = source === 'camera' ? ['camera'] : ['album'];
    const remain = MAX - this.data.items.length;
    if (remain <= 0) { wx.showToast({ title: '相册最多保存 100 张图片', icon: 'none' }); this.setData({ showUploadSheet: false }); return; }
    this.setData({ showUploadSheet: false });
    wx.chooseMedia({
      count: Math.min(9, remain),
      mediaType: ['image'],
      sizeType: ['compressed'],
      sourceType,
      success: async (res) => {
        const files = (res.tempFiles || []).map((f) => f.tempFilePath).filter(Boolean);
        if (!files.length) return;
        this.setData({ uploading: true });
        try {
          const addItems = [];
          for (let i = 0; i < files.length; i++) {
            const out = await upload('/api/v1/app/files', files[i]);
            if (out && out.url) addItems.push({ imageUrl: out.url, title: '' });
          }
          if (addItems.length) {
            await post('/api/v1/app/counselor/albums', { action: 'add', items: addItems });
          }
          wx.showToast({ title: '已添加', icon: 'success' });
          this.setData({ uploading: false });
          this.load();
        } catch (e) {
          this.setData({ uploading: false });
          showError(e, '上传失败');
        }
      }
    });
  }
});
