const { get, showError } = require('../../utils/request');
const { isLoggedIn } = require('../../utils/auth');
const fmt = require('../../utils/format');
const design = require('../../utils/design');

function monthDay(value) {
  const text = fmt.formatDateTime(value);
  if (!text) return '';
  const parts = text.slice(5, 10).split('-');
  if (parts.length === 2) return `${Number(parts[0])}月${Number(parts[1])}日`;
  return text.slice(5, 10);
}

Page({
  data: {
    view: 'list',
    sessions: [],
    sessionUnread: 0,
    loadingSessions: true,
    notifications: [],
    unreadTotal: 0,
    loadingNotifications: true,
    latestNotice: '您有新的订单信息',
    latestNoticeDate: '',
    supportPhone: '0537-2215666'
  },

  onShow() {
    if (!isLoggedIn()) {
      wx.navigateTo({ url: '/pages/login/login' });
      return;
    }
    this.loadSessions();
    this.loadNotifications();
    this.loadAbout();
  },

  onPullDownRefresh() {
    Promise.all([this.loadSessions(), this.loadNotifications()]).finally(() => wx.stopPullDownRefresh());
  },

  async loadAbout() {
    try {
      const about = await get('/api/v1/app/about', {});
      if (about && about.servicePhone) this.setData({ supportPhone: about.servicePhone });
    } catch (e) {
      // 使用默认客服电话
    }
  },

  async loadSessions() {
    this.setData({ loadingSessions: true });
    try {
      const data = await get('/api/v1/app/sessions', { type: 'ALL' });
      const sessions = (data.items || []).map((s, index) => {
        const last = s.lastMessage || {};
        return {
          sessionId: s.sessionId,
          title: s.title || '会话',
          avatarUrl: design.listenerAvatar(s.avatar, Number(s.sessionId) || index),
          initial: fmt.initial(s.title),
          typeLabel: s.typeLabel || (s.type === 'PRESALE' ? '售前咨询' : '咨询会话'),
          unread: s.unread || 0,
          lastText: last.displayText || '点击开始聊天',
          dateText: monthDay(last.createdAt || s.lastMessageAt || s.updatedAt || s.startedAt)
        };
      });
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
      const raw = data.items || [];
      const notifications = raw.map((n) => ({
        notificationId: n.notificationId,
        type: n.type,
        title: n.title,
        body: n.body,
        refType: n.refType,
        refId: n.refId,
        read: Boolean(n.read),
        dateText: monthDay(n.createdAt)
      }));
      this.setData({
        loadingNotifications: false,
        notifications,
        unreadTotal: data.unreadTotal || 0,
        latestNotice: raw[0] ? raw[0].title : '您有新的订单信息',
        latestNoticeDate: raw[0] ? monthDay(raw[0].createdAt) : ''
      });
    } catch (e) {
      this.setData({ loadingNotifications: false });
    }
  },

  openService() {
    this.setData({ view: 'notifications' });
  },

  backList() {
    this.setData({ view: 'list' });
  },

  openSupport() {
    wx.showModal({
      title: '联系客服',
      content: `客服电话：${this.data.supportPhone}\n服务时间：工作日 9:00-17:00`,
      confirmText: '拨打',
      confirmColor: '#FF883D',
      success: (res) => {
        if (res.confirm) {
          wx.makePhoneCall({ phoneNumber: this.data.supportPhone, fail: () => {} });
        }
      }
    });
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
    wx.showModal({
      title: item ? item.title : '通知',
      content: item ? (item.body || '暂无详情') : '',
      showCancel: false,
      confirmColor: '#FF883D'
    });
  },

  openChat(e) {
    const { id, title } = e.currentTarget.dataset;
    wx.navigateTo({ url: `/pages/chat/chat?sessionId=${id}&title=${encodeURIComponent(title || '会话')}` });
  },

  goConsult() {
    wx.switchTab({ url: '/pages/consult/consult' });
  }
});