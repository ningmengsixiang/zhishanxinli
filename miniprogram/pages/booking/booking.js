const { get, post, showError, idempotencyKey } = require('../../utils/request');
const { getUser } = require('../../utils/auth');
const fmt = require('../../utils/format');

const MODE_LABEL = { VIDEO: '视频咨询', VOICE: '语音咨询', TEXT: '文字咨询', ONSITE: '线下面询' };
const MODE_SHORT = { VIDEO: '视频', VOICE: '语音', TEXT: '文字', ONSITE: '当面' };
const MODE_GLYPH = { VIDEO: '▣', VOICE: '✆', TEXT: '✉', ONSITE: '⌂' };
const PERIODS = [
  { key: 'morning', label: '上午' },
  { key: 'afternoon', label: '下午' },
  { key: 'evening', label: '晚上' }
];
const WEEK_NAMES = ['周日', '周一', '周二', '周三', '周四', '周五', '周六'];

function dayKey(offset) {
  const d = new Date();
  d.setHours(0, 0, 0, 0);
  d.setDate(d.getDate() + offset);
  const y = d.getFullYear();
  const m = `${d.getMonth() + 1}`.padStart(2, '0');
  const dd = `${d.getDate()}`.padStart(2, '0');
  return `${y}-${m}-${dd}`;
}

function shortDate(date) {
  const parts = String(date || '').split('-');
  if (parts.length < 3) return date || '';
  return `${Number(parts[1])}.${Number(parts[2])}`;
}

Page({
  data: {
    counselorId: null,
    presetProductId: null,
    presetSlotId: null,
    loading: true,
    error: '',
    counselor: {},
    services: [],
    selectedProductId: null,
    modes: [],
    selectedMode: '',
    unitPriceCent: 0,
    slots: [],
    dates: [],
    selectedDate: '',
    slotGroups: [],
    slotMessage: '',
    selectedSlotId: null,
    selectedSlotText: '',
    quantity: 1,
    consultationPerson: '本人',
    questionDesc: '',
    totalText: '0',
    submitting: false,
    periods: PERIODS
  },

  onLoad(query) {
    const user = getUser() || {};
    this.setData({
      counselorId: Number(query.counselorId),
      presetProductId: query.productId ? Number(query.productId) : null,
      presetSlotId: query.slotId ? Number(query.slotId) : null,
      consultationPerson: user.nickname ? user.nickname : '本人'
    });
    this.loadData();
  },

  async loadData() {
    this.setData({ loading: true, error: '' });
    try {
      const [detail, slotData] = await Promise.all([
        get(`/api/v1/app/counselors/${this.data.counselorId}`, { tab: 'SERVICES' }),
        get(`/api/v1/app/counselors/${this.data.counselorId}/slots`, {})
      ]);
      const exp = detail.serviceExperience || {};
      const counselor = {
        name: detail.name,
        avatarUrl: fmt.assetUrl(detail.avatar),
        initial: fmt.initial(detail.name),
        yearsExp: exp.yearsExp || '',
        city: detail.city
      };
      const services = (detail.services || []).map((s) => ({
        id: s.id,
        title: s.title,
        durationText: (s.durationOptions || []).length ? `${(s.durationOptions || []).join('/')} 分钟` : '按次预约',
        modes: (s.modes || []).map((m) => ({
          mode: m.mode,
          label: MODE_LABEL[m.mode] || m.mode,
          shortLabel: MODE_SHORT[m.mode] || m.mode,
          glyph: MODE_GLYPH[m.mode] || '·',
          priceCent: m.priceCent,
          priceText: fmt.price(m.priceCent)
        })),
        modesText: (s.modes || []).map((m) => MODE_LABEL[m.mode] || m.mode).join(' / ') || '线上咨询',
        priceFromCent: s.priceFromCent,
        priceText: fmt.price(s.priceFromCent)
      }));
      const slots = (slotData.slots || []).map((s) => this.mapSlot(s));
      let productId = this.data.presetProductId;
      if (!services.some((s) => s.id === productId)) productId = services.length ? services[0].id : null;
      let slotId = this.data.presetSlotId;
      if (!slots.some((s) => s.id === slotId)) slotId = slots.length ? slots[0].id : null;
      const patch = {
        loading: false,
        counselor,
        services,
        slots,
        slotMessage: slotData.message || '',
        selectedProductId: productId,
        selectedSlotId: slotId
      };
      const chosen = services.find((s) => s.id === productId);
      Object.assign(patch, this.modeState(chosen));
      this.setData(patch);
      this.buildSchedule(slotId);
      this.recalc();
    } catch (e) {
      this.setData({ loading: false, error: e.message || '加载失败' });
    }
  },

  mapSlot(s) {
    const date = s.date || '';
    let weekLabel = '';
    let period = 'morning';
    if (date) {
      const d = new Date(`${date}T00:00:00`);
      if (!Number.isNaN(d.getTime())) weekLabel = WEEK_NAMES[d.getDay()];
    }
    const hour = Number(String(s.startTime || '00:00').split(':')[0]) || 0;
    if (hour >= 12 && hour < 18) period = 'afternoon';
    else if (hour >= 18) period = 'evening';
    return {
      id: s.id,
      date,
      dateLabel: shortDate(date),
      weekLabel,
      period,
      startTime: s.startTime,
      endTime: s.endTime,
      timeText: `${s.startTime}-${s.endTime}`
    };
  },

  buildSchedule(slotId) {
    const slots = this.data.slots;
    const today = dayKey(0);
    const tomorrow = dayKey(1);
    const dates = [];
    slots.forEach((s) => {
      if (dates.some((d) => d.date === s.date)) return;
      let chipLabel = `${s.weekLabel}(${s.dateLabel})`;
      if (s.date === today) chipLabel = `今天(${s.dateLabel})`;
      else if (s.date === tomorrow) chipLabel = `明天(${s.dateLabel})`;
      dates.push({ date: s.date, chipLabel });
    });
    const current = slots.find((s) => s.id === slotId);
    const selectedDate = current ? current.date : (dates[0] ? dates[0].date : '');
    this.setData({ dates, selectedDate });
    this.applySlots(selectedDate, slotId);
  },

  applySlots(selectedDate, selectedSlotId) {
    const slots = this.data.slots.filter((s) => s.date === selectedDate);
    const slotGroups = PERIODS.map((p) => ({
      key: p.key,
      label: p.label,
      items: slots.filter((s) => s.period === p.key)
    })).filter((g) => g.items.length);
    const selected = this.data.slots.find((s) => s.id === selectedSlotId);
    this.setData({
      slotGroups,
      selectedSlotId,
      selectedSlotText: selected ? `${selected.dateLabel} ${selected.timeText}` : ''
    });
  },

  modeState(service) {
    const modes = service ? service.modes : [];
    const first = modes[0] || { mode: '', priceCent: 0 };
    return {
      modes,
      selectedMode: first.mode,
      unitPriceCent: first.priceCent || 0
    };
  },

  recalc() {
    const total = (Number(this.data.unitPriceCent) || 0) * (Number(this.data.quantity) || 1);
    this.setData({ totalText: fmt.price(total) });
  },

  onProduct(e) {
    const id = Number(e.currentTarget.dataset.id);
    const chosen = this.data.services.find((s) => s.id === id);
    if (!chosen) return;
    this.setData(Object.assign({ selectedProductId: id }, this.modeState(chosen)));
    this.recalc();
  },

  onMode(e) {
    const mode = e.currentTarget.dataset.mode;
    const found = this.data.modes.find((m) => m.mode === mode);
    if (!found) return;
    this.setData({ selectedMode: mode, unitPriceCent: found.priceCent || 0 });
    this.recalc();
  },

  onDate(e) {
    const date = e.currentTarget.dataset.date;
    if (date === this.data.selectedDate) return;
    const current = this.data.slots.find((s) => s.id === this.data.selectedSlotId);
    let slotId = this.data.selectedSlotId;
    if (!current || current.date !== date) {
      const first = this.data.slots.find((s) => s.date === date);
      slotId = first ? first.id : null;
    }
    this.setData({ selectedDate: date });
    this.applySlots(date, slotId);
  },

  onSlot(e) {
    const id = Number(e.currentTarget.dataset.id);
    const slot = this.data.slots.find((s) => s.id === id);
    this.setData({
      selectedSlotId: id,
      selectedSlotText: slot ? `${slot.dateLabel} ${slot.timeText}` : ''
    });
  },

  onPersonInput(e) {
    this.setData({ consultationPerson: e.detail.value });
  },

  onQuestionInput(e) {
    this.setData({ questionDesc: e.detail.value });
  },

  minusQty() {
    if (this.data.quantity <= 1) return;
    this.setData({ quantity: this.data.quantity - 1 });
    this.recalc();
  },

  plusQty() {
    if (this.data.quantity >= 10) return;
    this.setData({ quantity: this.data.quantity + 1 });
    this.recalc();
  },

  async submitOrder() {
    if (this.data.submitting) return;
    if (!this.data.selectedProductId) {
      wx.showToast({ title: '请选择咨询服务', icon: 'none' });
      return;
    }
    if (!this.data.selectedMode) {
      wx.showToast({ title: '请选择咨询方式', icon: 'none' });
      return;
    }
    if (!this.data.selectedSlotId) {
      wx.showToast({ title: '请选择预约时段', icon: 'none' });
      return;
    }
    const person = (this.data.consultationPerson || '').trim();
    if (!person) {
      wx.showToast({ title: '请填写咨询人称呼', icon: 'none' });
      return;
    }
    this.setData({ submitting: true });
    try {
      const data = await post('/api/v1/app/consult-orders', {
        productId: this.data.selectedProductId,
        serviceMode: this.data.selectedMode,
        quantity: this.data.quantity,
        appointmentSlotId: this.data.selectedSlotId,
        consultationPerson: person,
        questionDesc: this.data.questionDesc || ''
      }, { header: { 'Idempotency-Key': idempotencyKey('consult') } });
      wx.redirectTo({ url: `/pages/order-detail/order-detail?id=${data.orderId}&created=1` });
    } catch (e) {
      showError(e);
    } finally {
      this.setData({ submitting: false });
    }
  }
});