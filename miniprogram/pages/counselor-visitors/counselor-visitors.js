const { get, showError } = require('../../utils/request');
const C = require('../../utils/counselor');

const PROGRESS_OPTIONS = [
  { label: '全部进度', value: 'ALL' }, { label: '待服务', value: 'PENDING_SERVICE' },
  { label: '服务中', value: 'SERVING' }, { label: '待评价', value: 'PENDING_EVALUATE' },
  { label: '已完成', value: 'COMPLETED' }, { label: '已结束', value: 'CLOSED' }
];
const LAST_OPTIONS = [
  { label: '全部时间', value: 'ALL' }, { label: '7天内', value: '7D' },
  { label: '30天内', value: '30D' }, { label: '30天以上', value: 'ABOVE_30D' }, { label: '从未服务', value: 'NEVER' }
];
const SORT_OPTIONS = [
  { label: '最近服务优先', value: 'LAST_SERVICE_DESC' }, { label: '最近服务最久优先', value: 'LAST_SERVICE_ASC' },
  { label: '服务次数从多到少', value: 'TOTAL_ORDERS_DESC' }, { label: '服务次数从少到多', value: 'TOTAL_ORDERS_ASC' },
  { label: '最近下单优先', value: 'LAST_ORDER_DESC' }
];

function genderText(g) {
  if (g === 'MALE' || g === '男') return '男';
  if (g === 'FEMALE' || g === '女') return '女';
  return '';
}

function letterOf(name) {
  const ch = String(name || '').trim().charAt(0);
  if (!ch) return '#';
  if (/[a-zA-Z]/.test(ch)) return ch.toUpperCase();
  if (/[0-9]/.test(ch)) return '#';
  return '#';
}

function mapItem(it) {
  return {
    visitorId: it.visitorId,
    nickname: it.nickname || '来访者',
    avatar: C.usableAvatar(it.avatar),
    genderText: genderText(it.gender),
    ageRange: it.ageRange || '',
    city: it.city || '',
    lastServiceLabel: it.lastServiceLabel || '',
    progressLabel: it.progressLabel || '',
    bizLabels: it.bizTypeLabels || [],
    totalOrders: it.totalOrders || 0,
    totalPaidText: C.yuanPlain(it.totalPaidCent),
    quickTags: (it.quickTags || []).map((t) => t.label || t),
    letter: letterOf(it.nickname)
  };
}

function groupByLetter(items) {
  const map = {};
  items.forEach((it) => {
    if (!map[it.letter]) map[it.letter] = [];
    map[it.letter].push(it);
  });
  const letters = Object.keys(map).sort((a, b) => {
    if (a === '#') return 1;
    if (b === '#') return -1;
    return a < b ? -1 : 1;
  });
  return { groups: letters.map((l) => ({ letter: l, items: map[l] })), letters };
}

Page({
  data: {
    statusBarHeight: 20,
    loading: true,
    error: '',
    keyword: '',
    progress: 'ALL',
    lastService: 'ALL',
    sort: 'LAST_SERVICE_DESC',
    tag: 'ALL',
    quickTags: [],
    progressLabel: '履约进度',
    lastLabel: '距上一次',
    sortLabel: '服务次数',
    total: 0,
    items: [],
    groups: [],
    letters: [],
    nextCursor: null,
    loadingMore: false
  },

  onLoad() {
    this.setData({ statusBarHeight: C.statusBarHeight() });
  },

  onShow() { this.loadVisitors(true); },

  async loadVisitors(reset) {
    if (reset) this.setData({ loading: true, error: '', nextCursor: null, loadingMore: false });
    try {
      const params = {};
      if (this.data.keyword.trim()) params.keyword = this.data.keyword.trim();
      if (this.data.progress !== 'ALL') params.progress = this.data.progress;
      if (this.data.lastService !== 'ALL') params.lastService = this.data.lastService;
      if (this.data.sort !== 'LAST_SERVICE_DESC') params.sort = this.data.sort;
      if (this.data.tag !== 'ALL') params.tag = this.data.tag;
      if (!reset && this.data.nextCursor) params.cursor = this.data.nextCursor;
      const d = await get('/api/v1/app/counselor/visitors', params);
      const mapped = (d.items || []).map(mapItem);
      const allItems = reset ? mapped : this.data.items.concat(mapped);
      const grouped = groupByLetter(allItems);
      this.setData({
        loading: false,
        total: d.total || 0,
        items: allItems,
        groups: grouped.groups,
        letters: grouped.letters,
        quickTags: d.quickTags || [],
        nextCursor: d.nextCursor || null
      });
    } catch (e) {
      if (reset) this.setData({ loading: false, error: e.message || '加载失败' });
      else showError(e);
    }
  },

  async onReachBottom() {
    if (this.data.loadingMore || !this.data.nextCursor) return;
    this.setData({ loadingMore: true });
    await this.loadVisitors(false);
    this.setData({ loadingMore: false });
  },

  onKeywordInput(e) { this.setData({ keyword: e.detail.value || '' }); },
  onSearch() { this.loadVisitors(true); },
  clearKeyword() { this.setData({ keyword: '' }, () => this.loadVisitors(true)); },

  pickOption(title, options, current, onChange) {
    wx.showActionSheet({
      itemList: options.map((o) => o.label),
      success: (res) => {
        const chosen = options[res.tapIndex];
        if (!chosen) return;
        onChange(chosen);
      }
    });
  },

  onProgressTap() {
    this.pickOption('履约进度', PROGRESS_OPTIONS, this.data.progressLabel, (o) => {
      this.setData({ progress: o.value, progressLabel: o.value === 'ALL' ? '履约进度' : o.label }, () => this.loadVisitors(true));
    });
  },

  onLastTap() {
    this.pickOption('距上一次', LAST_OPTIONS, this.data.lastLabel, (o) => {
      this.setData({ lastService: o.value, lastLabel: o.value === 'ALL' ? '距上一次' : o.label }, () => this.loadVisitors(true));
    });
  },

  onSortTap() {
    this.pickOption('服务次数', SORT_OPTIONS, this.data.sortLabel, (o) => {
      this.setData({ sort: o.value, sortLabel: o.value === 'LAST_SERVICE_DESC' ? '服务次数' : o.label }, () => this.loadVisitors(true));
    });
  },

  onFilterTap() {
    const tags = this.data.quickTags || [];
    if (!tags.length) return;
    wx.showActionSheet({
      itemList: tags.map((t) => `${t.label}(${t.count})`),
      success: (res) => {
        const chosen = tags[res.tapIndex];
        if (!chosen) return;
        this.setData({ tag: chosen.key }, () => this.loadVisitors(true));
      }
    });
  },

  onTagTap(e) {
    const key = e.currentTarget.dataset.key;
    if (key === this.data.tag) return;
    this.setData({ tag: key }, () => this.loadVisitors(true));
  },

  onVisitorTap(e) {
    const id = e.currentTarget.dataset.id;
    wx.navigateTo({ url: `/pages/counselor-visitor-home/counselor-visitor-home?visitorId=${id}` });
  },

  onLetterTap(e) {
    const letter = e.currentTarget.dataset.letter;
    const query = wx.createSelectorQuery();
    query.select(`#letter-${letter === '#' ? 'other' : letter}`).boundingClientRect();
    query.selectViewport().scrollOffset();
    query.exec((res) => {
      if (res && res[0] && res[1]) {
        wx.pageScrollTo({ scrollTop: res[1].scrollTop + res[0].top - 90, duration: 100 });
      }
    });
  },

  onBack() { C.goBack('/pages/counselor-workbench/counselor-workbench'); }
});
