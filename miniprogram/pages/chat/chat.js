const { get, post, showError } = require('../../utils/request');
const fmt = require('../../utils/format');
const design = require('../../utils/design');

Page({
  data: {
    sessionId: null,
    title: '会话',
    initial: '善',
    session: {},
    profileCard: null,
    messages: [],
    draft: '',
    loading: true,
    sending: false,
    scrollTarget: '',
    viewerRole: 'USER',
    latestSeq: 0,
    canCall: false,
    callType: 'VOICE',
    chatAvatar: '/assets/design/mine-avatar.jpg',
    peerName: ''
  },

  onLoad(query) {
    const title = query.title ? decodeURIComponent(query.title) : '会话';
    this.setData({
      sessionId: Number(query.sessionId),
      title,
      initial: fmt.initial(title),
      profileCard: {
        avatarUrl: design.counselorAvatar(null, Number(query.sessionId)),
        name: title,
        metaText: '专业心理咨询师',
        stats: [],
        credentialText: '',
        bio: ''
      }
    });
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


  startCall() {
    if (!this.data.canCall) {
      wx.showToast({ title: '服务进行中且支持语音/视频时才可通话', icon: 'none' });
      return;
    }
    wx.navigateTo({
      url: `/pages/listen-call/listen-call?sessionId=${this.data.sessionId}&callType=${this.data.callType}&title=${encodeURIComponent(this.data.peerName || this.data.title)}&avatar=${encodeURIComponent(this.data.chatAvatar)}`
    });
  },

  goPackage() {
    wx.showToast({ title: '服务时长以订单为准，可在订单详情查看', icon: 'none' });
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
        status: detail.status,
        statusLabel: detail.statusLabel,
        inputEnabled: detail.inputEnabled !== false,
        inputDisabledReason: detail.inputDisabledReason,
        order: detail.order || null,
        peer: detail.peer || {}
      };
      const title = detail.title || this.data.title;
      const order = session.order || {};
      const canCall = session.type === 'ORDER' && order.serviceMode && order.serviceMode !== 'TEXT' && (detail.status === 'SERVING' || order.status === 'SERVING');
      this.setData({
        session,
        viewerRole: detail.viewerRole || 'USER',
        canCall,
        callType: order.serviceMode === 'VIDEO' ? 'VIDEO' : 'VOICE',
        chatAvatar: detail.avatar || '/assets/design/mine-avatar.jpg',
        peerName: title,
        title,
        initial: fmt.initial(title),
        profileCard: {
          avatarUrl: design.counselorAvatar(detail.avatar, (session.peer && session.peer.counselorId) || this.data.sessionId),
          name: title,
          metaText: session.typeLabel || '专业心理咨询师',
          stats: [],
          credentialText: '',
          bio: ''
        }
      });
      wx.setNavigationBarTitle({ title });
      this.applyMessages(msgData);
      this.setData({ loading: false });
      if (msgData.latestSeq) {
        post(`/api/v1/app/sessions/${this.data.sessionId}/read`, { lastSeq: msgData.latestSeq }).catch(() => {});
      }
      this.loadCounselorCard(session.peer || {});
    } catch (e) {
      this.setData({ loading: false });
      showError(e);
    }
  },

  async loadCounselorCard(peer) {
    const cid = peer.counselorId;
    if (!cid) return;
    try {
      const c = await get(`/api/v1/app/counselors/${cid}`, { tab: 'PROFILE' });
      if (!c) return;
      const exp = c.serviceExperience || {};
      const specialties = c.specialties || [];
      const titleTags = c.titleTags || [];
      const metaParts = [c.city, exp.yearsExp ? `${exp.yearsExp}从业` : '', titleTags[0] || ''].filter(Boolean);
      const ratingText = c.rating !== null && c.rating !== undefined ? `${Number(c.rating).toFixed(1)}分` : '暂无';
      this.setData({
        profileCard: {
          avatarUrl: design.counselorAvatar(c.avatar, cid),
          name: this.data.title || c.name,
          metaText: metaParts.join('  |  ') || '专业心理咨询师',
          stats: [
            { value: ratingText, label: '评分' },
            { value: exp.yearsExp || '多年', label: '从业年限' },
            { value: `${c.serviceCount || 0}`, label: '服务人次' },
            { value: `${specialties.length}`, label: '擅长方向' }
          ],
          credentialText: titleTags.length ? `专业资质  ${titleTags.join('，')}` : '专业资质  严选认证心理咨询师',
          bio: c.bio || ''
        }
      });
    } catch (e) {
      // 非咨询师会话或详情不可用时，保留基础名片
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
    if (!id) return;
    if (this.data.viewerRole === 'COUNSELOR') {
      wx.navigateTo({ url: `/pages/counselor-order-detail/counselor-order-detail?id=${id}` });
    } else {
      wx.navigateTo({ url: `/pages/order-detail/order-detail?id=${id}` });
    }
  }
});