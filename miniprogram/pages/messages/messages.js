const { get, showError } = require('../../utils/request');
const { isLoggedIn } = require('../../utils/auth');
const fmt = require('../../utils/format');

Page({
  data: {
    tab: 'sessions',
    sessions: [],
    sessionUnread: 0,
    loadingSessions: true,
    notifications: [],
    unreadTotal: 0,
    loadingNotifications: true
  },

  onShow() {
    if (!isLoggedIn()) {
      wx.navigateTo({ url: '/pages/login/login' });
      return;
    }
    this.loadSessions();
    this.loadNotifications();
  },

  onPullDownRefresh() {
    Promise.all([this.loadSessions(), this.loadNotifications()]).finally(() => wx.stopPullDownRefresh());
  },

  onTab(e) {
    this.setData({ tab: e.currentTarget.dataset.tab });
  },

  async loadSessions() {
    this.setData({ loadingSessions: true });
    try {
      const data = await get('/api/v1/app/sessions', { type: 'ALL' });
      const sessions = (data.items || []).map((s) => ({
        sessionId: s.sessionId,
        title: s.title || '会话',
        avatarUrl: fmt.assetUrl(s.avatar),
        initial: fmt.initial(s.title),
        typeLabel: s.typeLabel || (s.type === 'PRESALE' ? '售前咨询' : '咨询会话'),
        unread: s.unread || 0,
        lastText: (s.lastMessage && s.lastMessage.displayText) || '点击开始聊天',
        timeText: fmt.formatShortDate(s.lastMessageAt || s.updatedAt || s.startedAt)
      }));
      this.setData({
        loadingSessions: false,
        sessions,
        sessionUnread: data.unreadTotal || 0
      });
    } catch (e) {
      this.setData({ loadingSessions: false });
      showError(e);
    }
  },

  async loadNotifications() {
    this.setData({ loadingNotifications: true });
    try {
      const data = await get('/api/v1/app/notifications', { userType: 'USER', cursor: '' });
      const notifications = (data.items || []).map((n) => ({
        notificationId: n.notificationId,
        type: n.type,
        title: n.title,
        body: n.body,
        refType: n.refType,
        refId: n.refId,
        read: Boolean(n.read),
        timeText: fmt.formatShortDate(n.createdAt)
      }));
      this.setData({
        loadingNotifications: false,
        notifications,
        unreadTotal: data.unreadTotal || 0
      });
    } catch (e) {
      this.setData({ loadingNotifications: false });
    }
  },

  async markAllRead() {
    try {
      await get('/api/v1/app/notifications', { userType: 'USER', cursor: '', markRead: 'true' });
      await this.loadNotifications();
      wx.showToast({ title: '已全部标记为已读', icon: 'none' });
    } catch (e) {
      showError(e);
    }
  },

  openNotification(e) {
    const id = Number(e.currentTarget.dataset.id);
    const item = this.data.notifications.find((n) => n.notificationId === id);
    if (item && item.refType === 'ORDER' && item.refId) {
      wx.navigateTo({ url: `/pages/order-detail/order-detail?id=${item.refId}` });
      return;
    }
    wx.showToast({ title: item ? item.title : '通知', icon: 'none' });
  },

  openChat(e) {
    const { id, title } = e.currentTarget.dataset;
    wx.navigateTo({ url: `/pages/chat/chat?sessionId=${id}&title=${encodeURIComponent(title || '会话')}` });
  },

  goConsult() {
    wx.switchTab({ url: '/pages/consult/consult' });
  }
});