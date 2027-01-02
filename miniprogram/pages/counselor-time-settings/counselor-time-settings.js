const { get, post, del, showError } = require('../../utils/request');
const C = require('../../utils/counselor');

function groupCards(day) {
  if (!day || !day.groups) return [];
  return [].concat(day.groups.MORNING || [], day.groups.AFTERNOON || [], day.groups.EVENING || []);
}

function cardView(s, index) {
  const status = s.status || 'AVAILABLE';
  const available = status === 'AVAILABLE';
  let modeLabel = '';
  if (s.serviceMode === 'VIDEO') modeLabel = '视频';
  else if (s.serviceMode === 'IN_PERSON') modeLabel = '当面';
  else if (s.serviceMode === 'VOICE') modeLabel = '语音';
  else if (s.serviceMode === 'TEXT') modeLabel = '图文';
  else modeLabel = available ? '可约' : (status === 'BOOKED' ? '已预约' : '已锁定');
  return {
    id: s.id,
    startTime: s.startTime || '',
    endTime: s.endTime || '',
    range: `${s.startTime || ''}-${s.endTime || ''}`,
    duration: C.durationText(s.startTime, s.endTime),
    status,
    available,
    topic: s.topic || (available ? '可预约时段' : (status === 'BOOKED' ? '已预约咨询' : '时段已锁定')),
    visitor: s.visitorNickname || s.contactName || '',
    modeLabel,
    index
  };
}

Page({
  data: {
    statusBarHeight: 20,
    loading: true,
    error: '',
    year: 2027,
    month: 1,
    monthLabel: '',
    weekNames: ['一', '二', '三', '四', '五', '六', '日'],
    cells: [],
    selectedDate: '',
    selectedLabel: '',
    slots: [],
    showAdd: false,
    saving: false,
    addStartDate: '',
    addEndDate: '',
    addDaysText: '共1天',
    addRows: []
  },

  onLoad() {
    const now = new Date();
    this.setData({ statusBarHeight: C.statusBarHeight(), year: now.getFullYear(), month: now.getMonth() + 1 });
  },

  onShow() { this.loadMonth(); },

  async loadMonth() {
    const { year, month } = this.data;
    this.setData({ loading: true, error: '' });
    try {
      const key = C.monthKey(year, month);
      const d = await get('/api/v1/app/counselor/schedule', { month: key });
      const totals = new Date(year, month, 0).getDate();
      const today = C.todayStr();
      const thisMonth = key === today.slice(0, 7);
      const selected = this.data.selectedDate && this.data.selectedDate.slice(0, 7) === key
        ? this.data.selectedDate
        : (thisMonth ? today : `${key}-01`);
      this.dayMap = {};
      (d.days || []).forEach((day) => {
        this.dayMap[day.date] = (groupCards(day)).map(cardView);
      });
      const cells = C.buildCalendar(year, month).map((c) => Object.assign({}, c, { selected: !c.empty && c.date === selected }));
      this.setData({
        loading: false,
        monthLabel: `${year}/${C.pad2(month)}`,
        cells,
        selectedDate: selected,
        selectedLabel: C.dateCn(selected),
        slots: (this.dayMap[selected] || []).map((s, i) => Object.assign({}, s, { index: i }))
      });
    } catch (e) {
      this.setData({ loading: false, error: e.message || '加载失败' });
    }
  },

  onPrevMonth() {
    let { year, month } = this.data;
    month -= 1;
    if (month < 1) { month = 12; year -= 1; }
    this.dayMap = {};
    this.setData({ year, month, selectedDate: '', slots: [] }, () => this.loadMonth());
  },

  onNextMonth() {
    let { year, month } = this.data;
    month += 1;
    if (month > 12) { month = 1; year += 1; }
    this.dayMap = {};
    this.setData({ year, month, selectedDate: '', slots: [] }, () => this.loadMonth());
  },

  onPickCell(e) {
    const date = e.currentTarget.dataset.date;
    if (!date) return;
    const cells = this.data.cells.map((c) => Object.assign({}, c, { selected: !c.empty && c.date === date }));
    this.setData({
      selectedDate: date,
      selectedLabel: C.dateCn(date),
      cells,
      slots: (this.dayMap && this.dayMap[date] ? this.dayMap[date] : []).map((s, i) => Object.assign({}, s, { index: i }))
    });
  },

  onSlotTap(e) {
    const idx = e.currentTarget.dataset.index;
    const slot = this.data.slots[idx];
    if (!slot) return;
    if (slot.available) {
      wx.showModal({
        title: '删除可约时段',
        content: `确定删除 ${slot.range} 这个可约时段吗？`,
        confirmText: '删除',
        confirmColor: '#FF883D',
        success: async (res) => {
          if (!res.confirm) return;
          try {
            await del('/api/v1/app/counselor/slots', { ids: [slot.id] });
            wx.showToast({ title: '已删除', icon: 'success' });
            this.loadMonth();
          } catch (err) { showError(err); }
        }
      });
      return;
    }
    wx.showModal({
      title: slot.topic || '已预约时段',
      content: `${slot.range}${slot.visitor ? `\n来访者：${slot.visitor}` : ''}${slot.modeLabel ? `\n方式：${slot.modeLabel}` : ''}`,
      showCancel: false,
      confirmText: '知道了'
    });
  },

  openAdd() {
    const base = this.data.selectedDate || `${C.monthKey(this.data.year, this.data.month)}-01`;
    this.setData({
      showAdd: true,
      addStartDate: base,
      addEndDate: base,
      addDaysText: '共1天',
      addRows: [
        { start: '08:00', end: '12:00', duration: '4小时' },
        { start: '13:00', end: '18:00', duration: '5小时' },
        { start: '', end: '', duration: '' }
      ]
    });
  },

  closeAdd() { if (!this.data.saving) this.setData({ showAdd: false }); },
  stopClose() {},

  onAddStartDate(e) {
    const start = e.detail.value;
    let end = this.data.addEndDate;
    if (end < start) end = start;
    this.applyRange(start, end);
  },

  onAddEndDate(e) {
    const end = e.detail.value;
    let start = this.data.addStartDate;
    if (end < start) start = end;
    this.applyRange(start, end);
  },

  applyRange(start, end) {
    const s = C.parseDateLocal(start);
    const e = C.parseDateLocal(end);
    const days = Math.round((e - s) / 86400000) + 1;
    this.setData({ addStartDate: start, addEndDate: end, addDaysText: `共${days > 0 ? days : 1}天` });
  },

  onRowTime(e) {
    const idx = e.currentTarget.dataset.index;
    const field = e.currentTarget.dataset.field;
    const value = e.detail.value;
    const rows = this.data.addRows.map((r) => Object.assign({}, r));
    rows[idx][field] = value;
    rows[idx].duration = (rows[idx].start && rows[idx].end) ? C.durationText(rows[idx].start, rows[idx].end) : '';
    this.setData({ addRows: rows });
  },

  addRow() {
    const rows = this.data.addRows.concat([{ start: '', end: '', duration: '' }]);
    if (rows.length > 8) { wx.showToast({ title: '单日最多添加8个时段', icon: 'none' }); return; }
    this.setData({ addRows: rows });
  },

  removeRow(e) {
    const idx = e.currentTarget.dataset.index;
    const rows = this.data.addRows.filter((_, i) => i !== idx);
    this.setData({ addRows: rows.length ? rows : [{ start: '', end: '', duration: '' }] });
  },

  async submitAdd() {
    if (this.data.saving) return;
    const rows = (this.data.addRows || []).filter((r) => r.start || r.end);
    if (!rows.length) { wx.showToast({ title: '请至少填写一个时间段', icon: 'none' }); return; }
    for (let i = 0; i < rows.length; i++) {
      const r = rows[i];
      if (!r.start || !r.end) { wx.showToast({ title: `第${i + 1}个时间段请填写完整`, icon: 'none' }); return; }
      if (C.hmMinutes(r.end) - C.hmMinutes(r.start) < 15) { wx.showToast({ title: `第${i + 1}个时段不少于15分钟`, icon: 'none' }); return; }
    }
    const slots = rows.map((r) => ({ start: r.start, end: r.end }));
    const { addStartDate, addEndDate } = this.data;
    const payload = addStartDate === addEndDate
      ? { date: addStartDate, slots }
      : { startDate: addStartDate, endDate: addEndDate, slots };
    this.setData({ saving: true });
    try {
      const out = await post('/api/v1/app/counselor/slots', payload);
      this.setData({ saving: false, showAdd: false });
      wx.showToast({ title: `已添加 ${out.added || slots.length} 个时段`, icon: 'none' });
      this.loadMonth();
    } catch (e) {
      this.setData({ saving: false });
      showError(e);
    }
  },

  onBack() { C.goBack('/pages/counselor-workbench/counselor-workbench'); }
});
