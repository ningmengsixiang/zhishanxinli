const { get, post, showError } = require('../../utils/request');
const C = require('../../utils/counselor');

const FILTERS = [
  { key: 'ALL', label: '全部' },
  { key: 'GOOD', label: '好评' },
  { key: 'MEDIUM', label: '中评' },
  { key: 'BAD', label: '差评' }
];

function satisfactionOf(rating) {
  const r = Number(rating || 0);
  if (r >= 4) return '满意';
  if (r === 3) return '一般';
  return '不满意';
}

function itemView(it) {
  const rating = Number(it.rating || 0);
  return {
    evaluationId: it.evaluationId,
    userName: it.anonymous ? '匿名用户' : (it.userName || '来访者'),
    avatar: it.anonymous ? '/assets/counselor/default-avatar.png' : C.usableAvatar(it.userAvatar),
    dateText: `${C.fmtDate(it.createdAt)}发布`,
    rating,
    satisfaction: satisfactionOf(rating),
    topicLabel: `咨询主题:${it.topic || it.productTitle || '心理咨询'}`,
    content: it.content || '这位来访者没有填写文字评价',
    tags: it.tags || [],
    replyContent: it.replyContent || '',
    repliedAtText: it.repliedAt ? C.fmtDate(it.repliedAt) : ''
  };
}

Page({
  data: {
    statusBarHeight: 20,
    loading: true,
    error: '',
    counselorId: 0,
    averageText: '0.0',
    total: 0,
    counts: { ALL: 0, GOOD: 0, MEDIUM: 0, BAD: 0 },
    filters: [],
    filter: 'ALL',
    items: [],
    allItems: [],
    avatars: [],
    nextCursor: null,
    loadingMore: false,
    showReply: false,
    replyTarget: null,
    replyText: '',
    replyCount: 0,
    submitting: false
  },

  onLoad() {
    this.setData({ statusBarHeight: C.statusBarHeight() });
  },

  onShow() { this.loadInitial(); },

  async loadInitial() {
    this.setData({ loading: true, error: '' });
    try {
      let counselorId = this.data.counselorId;
      if (!counselorId) {
        const p = await get('/api/v1/app/counselor/profile');
        counselorId = p && p.counselor ? p.counselor.id : (p && p.id);
      }
      if (!counselorId) throw new Error('未获取到咨询师信息');
      this.setData({ counselorId });
      await this.fetchPage(null, true);
    } catch (e) {
      this.setData({ loading: false, error: e.message || '加载失败' });
    }
  },

  async fetchPage(cursor, replace) {
    const d = await get(`/api/v1/app/counselors/${this.data.counselorId}/evaluations`, cursor ? { cursor } : {});
    const incoming = (d.items || []).map(itemView);
    const allItems = replace ? incoming : this.data.allItems.concat(incoming);
    const counts = d.counts || { ALL: d.total || 0, GOOD: 0, MEDIUM: 0, BAD: 0 };
    const filters = FILTERS.map((f) => ({ key: f.key, label: f.label, text: `${f.label}(${counts[f.key] || 0})` }));
    const avatars = [];
    for (let i = 0; i < incoming.length && avatars.length < 3; i++) {
      if (incoming[i].avatar) avatars.push(incoming[i].avatar);
    }
    this.setData({
      loading: false,
      error: '',
      allItems,
      averageText: Number(d.averageRating || 0).toFixed(1),
      total: d.total || 0,
      counts,
      filters: filters.map((f) => Object.assign({}, f, { active: f.key === this.data.filter })),
      avatars: replace ? avatars : this.data.avatars,
      nextCursor: d.nextCursor || null
    });
    this.applyFilter();
  },

  applyFilter() {
    const f = this.data.filter;
    const items = f === 'ALL' ? this.data.allItems : this.data.allItems.filter((it) => {
      if (f === 'GOOD') return it.rating >= 4;
      if (f === 'MEDIUM') return it.rating === 3;
      if (f === 'BAD') return it.rating <= 2;
      return true;
    });
    this.setData({ items });
  },

  async onFilterTap(e) {
    const key = e.currentTarget.dataset.key;
    if (key === this.data.filter) return;
    const filters = FILTERS.map((f) => ({ key: f.key, label: f.label, text: `${f.label}(${this.data.counts[f.key] || 0})`, active: f.key === key }));
    this.setData({ filter: key, filters });
    // 本地已加载完则直接筛选；未加载完则在后台补齐剩余页，保证筛选结果完整。
    let guard = 0;
    while (this.data.nextCursor && guard < 10) {
      guard++;
      try {
        await this.fetchPage(this.data.nextCursor, false);
      } catch (err) { break; }
    }
    this.applyFilter();
  },

  async onReachBottom() {
    if (this.data.loadingMore || !this.data.nextCursor) return;
    this.setData({ loadingMore: true });
    try {
      await this.fetchPage(this.data.nextCursor, false);
    } catch (e) { showError(e); }
    this.setData({ loadingMore: false });
  },

  onOpenReply(e) {
    const id = e.currentTarget.dataset.id;
    const target = this.data.items.find((it) => String(it.evaluationId) === String(id)) || null;
    if (!target) return;
    this.setData({ showReply: true, replyTarget: target, replyText: '', replyCount: 0 });
  },

  closeReply() { if (!this.data.submitting) this.setData({ showReply: false }); },
  stopClose() {},

  onReplyInput(e) {
    const value = e.detail.value || '';
    this.setData({ replyText: value, replyCount: value.length });
  },

  async submitReply() {
    if (this.data.submitting) return;
    const target = this.data.replyTarget;
    if (!target) return;
    const content = (this.data.replyText || '').trim();
    if (!content) { wx.showToast({ title: '请填写回复内容', icon: 'none' }); return; }
    if (content.length > 500) { wx.showToast({ title: '回复不能超过500字', icon: 'none' }); return; }
    this.setData({ submitting: true });
    try {
      await post(`/api/v1/app/evaluations/${target.evaluationId}/reply`, { content });
      const updated = this.data.allItems.map((it) => String(it.evaluationId) === String(target.evaluationId)
        ? Object.assign({}, it, { replyContent: content, repliedAtText: C.fmtDate(new Date()) })
        : it);
      this.setData({ submitting: false, showReply: false, allItems: updated });
      this.applyFilter();
      wx.showToast({ title: '回复成功', icon: 'success' });
    } catch (e) {
      this.setData({ submitting: false });
      showError(e);
    }
  },

  onBack() { C.goBack('/pages/counselor-workbench/counselor-workbench'); }
});
