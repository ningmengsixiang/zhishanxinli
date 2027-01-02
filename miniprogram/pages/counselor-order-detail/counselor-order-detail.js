const { get, post, showError } = require('../../utils/request');
const C = require('../../utils/counselor');

function genderLabel(g) {
  if (g === 'MALE' || g === '男') return '男';
  if (g === 'FEMALE' || g === '女') return '女';
  if (g === 'OTHER' || g === '其他') return '其他';
  return '未填写';
}

function modeSuffix(type) { return type === 'LISTENING' ? '倾诉' : '咨询'; }

const STATUS_HINTS = {
  PENDING_PAY: '等待来访者完成支付，支付后请及时确认接单。',
  PENDING_CONFIRM: '请在 24 小时内确认是否接单，超时未处理将自动全额退款。',
  PENDING_CONSULT: '请与来访者确认预约时间，按约定时间开展咨询并提交咨询记录。',
  PENDING_SERVE: '来访者已预约，请在约定时间准时开始服务。',
  SERVING: '服务进行中，可随时与来访者沟通或发起通话。',
  PENDING_EVALUATE: '咨询记录已提交，等待来访者评价。',
  COMPLETED: '本次服务已完成，感谢您的专业陪伴。',
  CANCELED: '订单已取消。',
  REFUNDED: '订单已退款。'
};

Page({
  data: {
    statusBarHeight: 20,
    loading: true,
    error: '',
    acting: false,
    orderId: '',
    detail: null,
    records: [],
    showRecords: false,
    showSchedule: false
  },

  onLoad(options) {
    this.setData({ statusBarHeight: C.statusBarHeight(), orderId: options.id || '' });
  },

  onShow() { if (this.data.orderId) this.load(); },

  async load() {
    this.setData({ loading: true, error: '' });
    try {
      const d = await get(`/api/v1/app/orders/${this.data.orderId}`);
      const appointments = (d.appointments || []).map((a) => ({
        appointmentId: a.appointmentId,
        seq: a.seq || 1,
        timeText: C.fmtMonthDayHm(a.startAt),
        rangeText: `${C.fmtTime(a.startAt)}–${C.fmtTime(a.endAt)}`,
        status: a.status,
        statusLabel: a.statusLabel || '待确认'
      }));
      const steps = ((d.progress && d.progress.steps) || []).map((s) => Object.assign({}, s));
      const currentIdx = steps.findIndex((s) => s.key === (d.progress && d.progress.currentStep));
      const mappedSteps = steps.map((s, i) => ({
        key: s.key,
        label: s.label,
        state: currentIdx < 0 ? 'todo' : (i < currentIdx ? 'done' : (i === currentIdx ? 'current' : 'todo'))
      }));
      const snap = d.snapshot || {};
      const up = d.userProfile || {};
      const conv = d.conversation || {};
      const sessionId = conv.conversationId || conv.sessionId || null;
      const modeLabel = d.serviceModeLabel || '';
      const status = d.status || '';
      const suffix = modeSuffix(d.type);
      const quantity = Number(d.quantity || 1);
      const used = Number(d.usedCount || 0);
      const remaining = Math.max(0, quantity - used);
      const durationMin = Number(d.durationMin || snap.durationMin || 0);
      const firstAppt = appointments[0] || null;
      const canConfirm = !!(d.permissions && d.permissions.canConfirm);
      const canReject = !!(d.permissions && d.permissions.canReject);
      const canCall = !!sessionId && conv.status === 'SERVING';
      const showRecord = d.type === 'CONSULT' && ['PENDING_CONSULT', 'PENDING_EVALUATE'].indexOf(status) >= 0;
      const rateBp = Number(d.commissionRateBp || snap.commissionRateBp || 0);
      const detail = {
        orderId: d.orderId,
        orderNo: d.orderNo,
        type: d.type,
        status,
        statusLabel: d.statusLabel || '',
        hint: STATUS_HINTS[status] || '',
        userNickname: d.userNickname || '来访者',
        avatar: C.usableAvatar(up.avatar),
        genderText: genderLabel(up.gender),
        ageRange: up.ageRange || '未填写',
        city: up.city || '未填写',
        contactName: d.contactName || d.userNickname || '未填写',
        questionDesc: d.questionDesc || '未填写',
        productTitle: d.productTitle || snap.productName || '心理咨询服务',
        modeText: modeLabel ? `${modeLabel}${suffix}` : suffix,
        serviceMode: d.serviceMode || snap.serviceMode || '',
        firstTimeText: firstAppt ? firstAppt.timeText : '待预约',
        unitPriceText: C.yuanPlain(d.unitPriceCent),
        totalAmountText: C.yuanPlain(d.totalAmountCent),
        paidAmountText: C.yuanPlain(d.paidAmountCent),
        durationText: durationMin ? `${durationMin}分钟` : '—',
        quantity,
        usedCount: used,
        remaining,
        rateText: `${(rateBp / 100).toFixed(rateBp % 100 === 0 ? 0 : 2)}%`,
        incomeText: C.yuanPlain(d.counselorIncomeCent),
        steps: mappedSteps,
        appointments,
        sessionId,
        callType: d.serviceMode === 'VIDEO' ? 'VIDEO' : 'VOICE',
        canConfirm,
        canReject,
        canCall,
        showRecord,
        isListening: d.type === 'LISTENING',
        createdAtText: C.fmtDateTime(d.createdAt),
        paidAtText: d.paidAt ? C.fmtDateTime(d.paidAt) : '—',
        payChannelText: d.payChannel || '—',
        commissionRateBp: rateBp,
        evalAvailable: status === 'PENDING_EVALUATE' || status === 'COMPLETED'
      };
      this.setData({ loading: false, detail });
      this.loadRecords();
    } catch (e) {
      this.setData({ loading: false, error: e.message || '加载失败' });
    }
  },

  async loadRecords() {
    try {
      const d = await get(`/api/v1/app/orders/${this.data.orderId}/records`);
      const records = (d.items || []).map((r) => ({
        recordId: r.recordId,
        submittedAtText: C.fmtDateTime(r.submittedAt),
        clientName: r.clientName || '—',
        genderText: genderLabel(r.gender),
        age: r.age || '—',
        occupation: r.occupation || '—',
        maritalStatus: r.maritalStatus || '—',
        city: r.city || '—',
        familyBackground: r.familyBackground || '—',
        topic: r.topic || '—',
        problemDesc: r.problemDesc || '—',
        summary: r.summary || '—',
        treatmentPlan: r.treatmentPlan || '',
        treatmentAdvice: r.treatmentAdvice || '',
        extraInfo: r.extraInfo || ''
      }));
      this.setData({ records });
    } catch (e) { /* 记录拉取失败不阻断详情 */ }
  },

  onBack() { C.goBack('/pages/counselor-orders/counselor-orders'); },

  onChat() {
    const d = this.data.detail;
    if (!d || !d.sessionId) { wx.showToast({ title: '当前订单暂未开启会话', icon: 'none' }); return; }
    wx.navigateTo({ url: `/pages/chat/chat?sessionId=${d.sessionId}` });
  },

  onCall() {
    const d = this.data.detail;
    if (!d || !d.sessionId) { wx.showToast({ title: '会话尚未建立，请稍后再试', icon: 'none' }); return; }
    const title = encodeURIComponent(d.userNickname || '来访者');
    const avatar = encodeURIComponent(d.avatar);
    wx.navigateTo({ url: `/pages/listen-call/listen-call?sessionId=${d.sessionId}&callType=${d.callType}&title=${title}&avatar=${avatar}` });
  },

  onOpenSchedule() {
    this.setData({ showSchedule: true });
  },
  closeSchedule() { this.setData({ showSchedule: false }); },
  stopClose() {},

  onManageSchedule() {
    this.setData({ showSchedule: false });
    wx.navigateTo({ url: '/pages/counselor-schedule/counselor-schedule' });
  },

  onOpenRecords() {
    this.loadRecords();
    this.setData({ showRecords: true });
  },
  closeRecords() { this.setData({ showRecords: false }); },

  onGoTimeSettings() {
    wx.navigateTo({ url: '/pages/counselor-time-settings/counselor-time-settings' });
  },

  onConfirm() {
    const d = this.data.detail;
    if (!d || this.data.acting) return;
    wx.showModal({
      title: '确认接单',
      content: '确认接下这笔订单后，请按约定时间与来访者开展服务。',
      confirmText: '确认接单',
      confirmColor: '#FF883D',
      success: async (res) => {
        if (!res.confirm) return;
        this.setData({ acting: true });
        try {
          await post(`/api/v1/app/consult-orders/${d.orderId}/confirm`, {});
          wx.showToast({ title: '已接单', icon: 'success' });
          this.setData({ acting: false });
          this.load();
        } catch (e) { this.setData({ acting: false }); showError(e); }
      }
    });
  },

  onReject() {
    const d = this.data.detail;
    if (!d || this.data.acting) return;
    const options = [
      { label: '时间冲突，无法按时服务', code: 'TIME_CONFLICT' },
      { label: '不擅长该来访者的问题', code: 'NOT_SPECIALTY' },
      { label: '其他原因', code: 'OTHER' }
    ];
    wx.showActionSheet({
      itemList: options.map((o) => o.label),
      success: (res) => {
        const chosen = options[res.tapIndex];
        if (!chosen) return;
        wx.showModal({
          title: '确认拒单',
          content: '拒单后订单将自动取消并全额退款给来访者，确认选择“' + chosen.label + '”吗？',
          confirmText: '确认拒单',
          confirmColor: '#FF883D',
          success: async (m) => {
            if (!m.confirm) return;
            this.setData({ acting: true });
            try {
              await post(`/api/v1/app/consult-orders/${d.orderId}/reject`, { reasonCode: chosen.code, reason: chosen.label });
              wx.showToast({ title: '已拒单', icon: 'success' });
              this.setData({ acting: false });
              this.load();
            } catch (e) { this.setData({ acting: false }); showError(e); }
          }
        });
      }
    });
  },

  onRecord() {
    wx.navigateTo({ url: `/pages/counselor-record-form/counselor-record-form?orderId=${this.data.orderId}` });
  },

  onMenuTap(e) {
    const key = e.currentTarget.dataset.key;
    const d = this.data.detail || {};
    if (key === 'ASSIST') {
      wx.showModal({ title: '订单服务助理', content: `订单 ${d.orderNo} 当前状态：${d.statusLabel}。${d.hint || ''}`, showCancel: false, confirmText: '知道了' });
    } else if (key === 'COMMISSION') {
      wx.showModal({ title: '佣金政策', content: `本单佣金比例 ${d.rateText || '—'}，预计应收 ¥${d.incomeText || '0'}。结算金额以订单完成后平台结算流水为准。`, showCancel: false, confirmText: '知道了' });
    } else if (key === 'FINANCE') {
      wx.showModal({ title: '联系财务', content: '如需核对结算或提现问题，可在“我的钱包”查看收支明细与提现记录，平台财务会按结算周期处理。', showCancel: false, confirmText: '知道了' });
    } else if (key === 'EVALUATION') {
      wx.navigateTo({ url: '/pages/counselor-evaluations/counselor-evaluations' });
    } else if (key === 'RECORDS') {
      this.onOpenRecords();
    } else if (key === 'NOTIFY') {
      wx.navigateTo({ url: '/pages/counselor-notifications/counselor-notifications' });
    } else if (key === 'AGREEMENT') {
      wx.showModal({ title: '咨询服务协议', content: '咨询师应按平台约定时间开展服务，遵守保密原则与伦理规范；如需取消或延迟，需提前 24 小时与来访者协商；咨询结束后应如实提交咨询记录。', showCancel: false, confirmText: '我知道了' });
    }
  },

  onBottomSecondary() {
    const d = this.data.detail;
    if (!d) return;
    if (d.canReject) { this.onReject(); return; }
    if (d.type === 'CONSULT') this.onRecord();
    else this.onChat();
  }
});
