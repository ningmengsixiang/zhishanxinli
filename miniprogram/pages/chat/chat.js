const { get, post, showError } = require('../../utils/request');
const fmt = require('../../utils/format');

Page({
  data: {
    sessionId: null,
    title: '会话',
    initial: '善',
    session: {},
    messages: [],
    draft: '',
    loading: true,
    sending: false,
    scrollTarget: '',
    viewerRole: 'USER',
    latestSeq: 0
  },

  onLoad(query) {
    const title = query.title ? decodeURIComponent(query.title) : '会话';
    this.setData({ sessionId: Number(query.sessionId), title, initial: fmt.initial(title) });
    wx.setNavigationBarTitle({ title });
    this.loadAll();
  },

  onShow() {
    this.startPolling();
  },

  onHide() {
    this.stopPolling();
  },

  onUnload() {
    this.stopPolling();
  },

  startPolling() {
    this.stopPolling();
    this.timer = setInterval(() => {
      if (!this.data.sending) this.loadMessages(true);
    }, 4000);
  },

  stopPolling() {
    if (this.timer) {
      clearInterval(this.timer);
      this.timer = null;
    }
  },

  async loadAll() {
    this.setData({ loading: true });
    try {
      const [detail, msgData] = await Promise.all([
        get(`/api/v1/app/sessions/${this.data.sessionId}`, {}),
        get(`/api/v1/app/sessions/${this.data.sessionId}/messages`, { limit: 50 })
      ]);
      const session = {
        sessionId: detail.sessionId,
        type: detail.type,
        typeLabel: detail.typeLabel,
        statusLabel: detail.statusLabel,
        inputEnabled: detail.inputEnabled !== false,
        inputDisabledReason: detail.inputDisabledReason,
        order: detail.order || null
      };
      this.setData({
        session,
        viewerRole: detail.viewerRole || 'USER',
        title: detail.title || this.data.title,
        initial: fmt.initial(detail.title || this.data.title)
      });
      wx.setNavigationBarTitle({ title: detail.title || this.data.title });
      this.applyMessages(msgData);
      this.setData({ loading: false });
      if (msgData.latestSeq) {
        post(`/api/v1/app/sessions/${this.data.sessionId}/read`, { lastSeq: msgData.latestSeq }).catch(() => {});
      }
    } catch (e) {
      this.setData({ loading: false });
      showError(e);
    }
  },

  async loadMessages(silent) {
    try {
      const msgData = await get(`/api/v1/app/sessions/${this.data.sessionId}/messages`, { seq: this.data.latestSeq, limit: 50 });
      if (msgData.items && msgData.items.length) {
        this.applyMessages(msgData);
        if (msgData.latestSeq) {
          post(`/api/v1/app/sessions/${this.data.sessionId}/read`, { lastSeq: msgData.latestSeq }).catch(() => {});
        }
      }
    } catch (e) {
      if (!silent) showError(e);
    }
  },

  applyMessages(msgData) {
    const viewerRole = this.data.viewerRole || 'USER';
    const mapped = (msgData.items || []).map((m) => this.mapMessage(m, viewerRole));
    const merged = this.mergeMessages(this.data.messages, mapped);
    const latestSeq = Math.max(Number(msgData.latestSeq || 0), ...merged.map((m) => Number(m.seq || 0)), 0);
    this.setData({ messages: merged, latestSeq }, () => this.scrollToBottom());
  },

  mergeMessages(existing, incoming) {
    const map = {};
    existing.concat(incoming).forEach((m) => {
      const key = m.messageId || `${m.seq}-${m.clientMsgId}`;
      map[key] = m;
    });
    return Object.keys(map).map((k) => map[k]).sort((a, b) => Number(a.seq) - Number(b.seq));
  },

  mapMessage(m, viewerRole) {
    const type = m.type || 'TEXT';
    const text = (m.content && m.content.text) || m.displayText || '';
    return {
      messageId: m.messageId,
      seq: m.seq,
      clientMsgId: m.clientMsgId,
      isSelf: m.senderRole === viewerRole && type !== 'SYSTEM_TIP',
      isTip: type === 'SYSTEM_TIP',
      displayText: m.recalled ? '消息已撤回' : text,
      initial: m.senderRole === viewerRole ? '我' : fmt.initial(this.data.title),
      timeText: fmt.formatTime(m.createdAt)
    };
  },

  scrollToBottom() {
    this.setData({ scrollTarget: '' });
    setTimeout(() => this.setData({ scrollTarget: 'msg-bottom' }), 60);
  },

  onDraftInput(e) {
    this.setData({ draft: e.detail.value });
  },

  async sendMessage() {
    const text = (this.data.draft || '').trim();
    if (!text || this.data.sending) return;
    if (!this.data.session.inputEnabled) {
      wx.showToast({ title: this.data.session.inputDisabledReason || '当前会话不可发送', icon: 'none' });
      return;
    }
    this.setData({ sending: true });
    try {
      const sent = await post(`/api/v1/app/sessions/${this.data.sessionId}/messages`, {
        type: 'TEXT',
        content: { text },
        clientMsgId: `mp-${Date.now()}-${Math.random().toString(36).slice(2, 8)}`
      });
      this.setData({ draft: '' });
      this.applyMessages({ items: [sent], latestSeq: sent.seq });
      if (sent.crisisCard) {
        wx.showModal({ title: '我们很关心你', content: '如果你正处在危险中，请立即拨打当地急救电话或心理援助热线。', showCancel: false });
      }
    } catch (e) {
      showError(e);
    } finally {
      this.setData({ sending: false });
    }
  },

  openOrder() {
    const order = this.data.session.order || {};
    const id = order.orderId || order.id;
    if (id) wx.navigateTo({ url: `/pages/order-detail/order-detail?id=${id}` });
  }
});