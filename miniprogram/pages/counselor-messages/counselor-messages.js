const { get, showError } = require('../../utils/request');
const C = require('../../utils/counselor');

const FILTERS = [
  { key: 'ALL', label: '全部' },
  { key: 'ORDER', label: '我的来访' },
  { key: 'PRESALE', label: '意向来访' },
  { key: 'ADVISOR', label: '咨询顾问' }
];

function lastMessageText(it) {
  let raw = it.lastMessage;
  if (!raw) return '';
  if (typeof raw === 'string') {
    if (raw.charAt(0) === '{') {
      try {
        const obj = JSON.parse(raw);
        if (obj.text) return obj.text;
        if (obj.content) return obj.content;
      } catch (e) { /* 非 JSON 文本消息 */ }
    }
    return raw;
  }
  if (typeof raw === 'object') return raw.text || raw.content || raw.preview || '';
  return String(raw);
}

function sessionView(it) {
  const peer = it.peer || {};
  const unread = Number(it.unread || 0);
  return {
    sessionId: it.sessionId,
    title: it.title || peer.nickname || '来访者',
    avatar: C.usableAvatar(peer.avatar || it.avatar),
    lastMessage: lastMessageText(it) || '暂无消息',
    dateText: it.lastMessageAt ? C.fmtShortDate(it.lastMessageAt) : '',
    unread,
    badgeText: unread > 99 ? '99+' : String(unread),
    readOnly: !!it.readOnly,
    typeLabel: it.typeLabel || (it.type === 'PRESALE' ? '意向来访' : '我的来访')
  };
}

Page({
  data: {
    statusBarHeight: 20,
    mainTab: 'chat',
    filter: 'ALL',
    filters: FILTERS,
    loading: true,
    error: '',
    sessions: [],
    nextCursor: null,
    loadingMore: false,
    unreadTotal: 0,
    notifyLoading: false,
    notifySubtitle: '暂无新的服务通知',
    notifyDate: '',
    notifyUnread: false,
    notifyUnreadCount: 0
  },

  onLoad() {
    this.setData({ statusBarHeight: C.statusBarHeight() });
  },

  onShow() {
    if (this.data.mainTab === 'chat') this.loadSessions(true);
    else this.loadNotifications();
  },

  onMainTab(e) {
    const tab = e.currentTarget.dataset.tab;
    if (tab === this.data.mainTab) return;
    this.setData({ mainTab: tab }, () => {
      if (tab === 'chat') this.loadSessions(true);
      else this.loadNotifications();
    });
  },

  onFilterTap(e) {
    const key = e.currentTarget.dataset.key;
    if (key === this.data.filter) return;
    this.setData({ filter: key }, () => this.loadSessions(true));
  },

  async loadSessions(reset) {
    this.setData({ loading: !!reset, error: '', nextCursor: null, loadingMore: false });
    try {
      const params = {};
      const f = this.data.filter;
      if (f === 'ORDER') params.type = 'ORDER';
      else if (f === 'PRESALE') params.type = 'PRESALE';
      const d = await get('/api/v1/app/sessions', params);
      const items = (d.items || []).map(sessionView);
      this.setData({
        loading: false,
        sessions: items,
        unreadTotal: d.unreadTotal || 0,
        nextCursor: d.nextCursor || null
      });
    } catch (e) {
      this.setData({ loading: false, error: e.message || '加载失败' });
    }
  },

  async onReachBottom() {
    if (this.data.mainTab !== 'chat' || this.data.loadingMore || !this.data.nextCursor) return;
    this.setData({ loadingMore: true });
    try {
      const params = { cursor: this.data.nextCursor };
      if (this.data.filter === 'ORDER') params.type = 'ORDER';
      else if (this.data.filter === 'PRESALE') params.type = 'PRESALE';
      const d = await get('/api/v1/app/sessions', params);
      this.setData({
        sessions: this.data.sessions.concat((d.items || []).map(sessionView)),
        nextCursor: d.nextCursor || null,
        unreadTotal: d.unreadTotal == null ? this.data.unreadTotal : d.unreadTotal
      });
    } catch (e) { showError(e); }
    this.setData({ loadingMore: false });
  },

  onSessionTap(e) {
    const id = e.currentTarget.dataset.id;
    const item = this.data.sessions.find((s) => String(s.sessionId) === String(id));
    if (item && item.readOnly) {
      wx.showToast({ title: '该会话已关闭，仅可查看历史消息', icon: 'none' });
    }
    wx.navigateTo({ url: `/pages/chat/chat?sessionId=${id}` });
  },

  async loadNotifications() {
    this.setData({ notifyLoading: true });
    try {
      const d = await get('/api/v1/app/notifications', { userType: 'COUNSELOR' });
      const items = d.items || [];
      const latest = items[0];
      this.setData({
        notifyLoading: false,
        notifySubtitle: latest ? (latest.body || latest.title || '您有新的服务通知') : '暂无新的服务通知',
        notifyDate: latest ? C.fmtShortDate(latest.createdAt) : '',
        notifyUnreadCount: d.unreadTotal || 0,
        notifyUnread: (d.unreadTotal || 0) > 0
      });
    } catch (e) {
      this.setData({ notifyLoading: false, notifyUnread: false });
    }
  },

  onServiceNotify() {
    wx.navigateTo({ url: '/pages/counselor-notifications/counselor-notifications' });
  },

  onCustomerService() {
    wx.showModal({
      title: '客服消息',
      content: '暂无新的客服消息。如需帮助，可前往“我的-联系客服”联系平台财务或运营顾问。',
      showCancel: false,
      confirmText: '知道了'
    });
  },

  onTabTap(e) {
    C.switchCounselorTab(e.currentTarget.dataset.tab, 'message');
  }
});
