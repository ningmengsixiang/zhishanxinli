const { post, get, showError } = require('../../utils/request');

Page({
  data: {
    sessionId: null,
    callType: 'VOICE',
    peerName: '倾听师',
    avatarUrl: '/assets/design/mine-avatar.jpg',
    callId: null,
    status: 'DIALING',
    statusLabel: '正在呼叫…',
    elapsedSec: 0,
    elapsedText: '00:00',
    muted: false,
    speaker: true,
    localSim: false,
    starting: true
  },

  onLoad(query) {
    this.setData({
      sessionId: Number(query.sessionId),
      callType: (query.callType || 'VOICE').toUpperCase() === 'VIDEO' ? 'VIDEO' : 'VOICE',
      peerName: query.title ? decodeURIComponent(query.title) : '倾听师',
      avatarUrl: query.avatar ? decodeURIComponent(query.avatar) : '/assets/design/mine-avatar.jpg'
    });
    wx.setNavigationBarTitle({ title: this.data.callType === 'VIDEO' ? '视频通话' : '语音通话' });
    this.startCall();
  },

  onUnload() {
    this.clearTimers();
  },

  clearTimers() {
    if (this.timer) { clearInterval(this.timer); this.timer = null; }
    if (this.poll) { clearInterval(this.poll); this.poll = null; }
  },

  async startCall() {
    try {
      const res = await post(`/api/v1/app/sessions/${this.data.sessionId}/calls`, { callType: this.data.callType });
      this.setData({ callId: res.callId, starting: false });
      this.poll = setInterval(() => this.pollCall(), 3000);
    } catch (e) {
      this.setData({ starting: false, status: 'FAILED', statusLabel: e.message || '呼叫失败' });
      showError(e, '呼叫失败');
    }
  },

  async pollCall() {
    if (!this.data.callId || this.data.status === 'ENDED' || this.data.localSim) return;
    try {
      const res = await get(`/api/v1/app/sessions/${this.data.sessionId}/calls`, {});
      const list = res.items || [];
      const cur = list.find((c) => String(c.callId) === String(this.data.callId));
      if (!cur) return;
      if (cur.status === 'ACCEPTED') {
        this.beginTimer('通话中');
      } else if (['ENDED', 'CANCELED', 'REJECTED', 'MISSED', 'FAILED'].indexOf(cur.status) >= 0) {
        this.clearTimers();
        this.setData({ status: 'ENDED', statusLabel: cur.statusLabel || '通话已结束' });
        setTimeout(() => wx.navigateBack({ delta: 1 }), 1200);
      }
    } catch (e) { /* 轮询失败忽略 */ }
  },

  beginTimer(label) {
    if (this.timer) return;
    this.setData({ status: 'TALKING', statusLabel: label || '通话中' });
    this.timer = setInterval(() => {
      const n = this.data.elapsedSec + 1;
      const m = String(Math.floor(n / 60)).padStart(2, '0');
      const s = String(n % 60).padStart(2, '0');
      this.setData({ elapsedSec: n, elapsedText: `${m}:${s}` });
    }, 1000);
  },

  onSimAnswer() {
    // 本地联调：同机演示时没有第二台设备接听，这里只切换通话计时界面；挂断时按取消处理。
    this.setData({ localSim: true });
    this.beginTimer('通话中（本地演示）');
  },

  toggleMute() { this.setData({ muted: !this.data.muted }); },
  toggleSpeaker() { this.setData({ speaker: !this.data.speaker }); },
  onExtraTime() {
    wx.showToast({ title: '请在订单详情使用加时功能', icon: 'none' });
  },

  async hangup() {
    if (this.hanging) return;
    this.hanging = true;
    this.clearTimers();
    try {
      if (this.data.callId && this.data.status !== 'ENDED') {
        const action = this.data.status === 'TALKING' && !this.data.localSim ? 'HANGUP' : 'CANCEL';
        try {
          await post('/api/v1/app/hangup', { callId: this.data.callId, action });
        } catch (e) {
          if (action === 'HANGUP') await post('/api/v1/app/hangup', { callId: this.data.callId, action: 'CANCEL' });
        }
      }
    } catch (e) { /* 已结束忽略 */ }
    this.setData({ status: 'ENDED', statusLabel: '通话已结束' });
    wx.navigateBack({ delta: 1, fail: () => wx.redirectTo({ url: '/pages/messages/messages' }) });
  }
});
