const { get, patch, showError } = require('../../utils/request');
const C = require('../../utils/counselor');

const VENUE_OPTIONS = ['机构提供', '个人工作室', '医院', '学校', '线上', '其他'];

function parseRegion(text) {
  const fallback = ['山东省', '济宁市', '任城区'];
  if (!text) return fallback;
  const m = String(text).match(/^(.+?(?:省|自治区|北京市|上海市|天津市|重庆市))(.+?(?:市|自治州|地区|盟))(.*)$/);
  if (m) return [m[1], m[2], m[3] || ''];
  return fallback;
}

Page({
  data: {
    statusBarHeight: 20,
    loading: true,
    error: '',
    saving: false,
    venueOptions: VENUE_OPTIONS,
    venueIndex: 0,
    venueType: '',
    region: ['山东省', '济宁市', '任城区'],
    venueRegion: '',
    venueAddress: ''
  },

  onLoad() {
    this.setData({ statusBarHeight: C.statusBarHeight() });
    this.load();
  },

  async load() {
    this.setData({ loading: true, error: '' });
    try {
      const d = await get('/api/v1/app/counselor/profile');
      const section = (d.sections || {}).PRACTICE_INTRO || {};
      const row = (section.items || [])[0] || null;
      const p = Object.assign({}, (row && row.payload) || {});
      this._payload = p;
      const venueType = p.venueType || '';
      let venueIndex = VENUE_OPTIONS.indexOf(venueType);
      if (venueIndex < 0) venueIndex = 0;
      const venueRegion = p.venueRegion || '';
      this.setData({
        loading: false,
        venueType,
        venueIndex,
        venueRegion,
        venueAddress: p.venueAddress || '',
        region: parseRegion(venueRegion)
      });
    } catch (e) {
      this.setData({ loading: false, error: e.message || '加载失败' });
    }
  },

  onBack() { C.goBack('/pages/counselor-archive/counselor-archive'); },
  onVenueChange(e) {
    const i = Number(e.detail.value);
    const label = VENUE_OPTIONS[i] || '';
    this.setData({ venueIndex: i, venueType: label });
  },
  onRegionChange(e) {
    const region = e.detail.value || [];
    this.setData({ region, venueRegion: region.join('') });
  },
  onAddressInput(e) { this.setData({ venueAddress: e.detail.value || '' }); },

  async save() {
    if (this.data.saving) return;
    const venueAddress = (this.data.venueAddress || '').trim();
    if (venueAddress.length > 200) { wx.showToast({ title: '详细地址不超过 200 字', icon: 'none' }); return; }
    const payload = Object.assign({}, this._payload || {}, {
      venueType: this.data.venueType || '',
      venueRegion: (this.data.venueRegion || '').trim(),
      venueAddress
    });
    this.setData({ saving: true });
    try {
      await patch('/api/v1/app/counselor/profile', { category: 'PRACTICE_INTRO', payload });
      this.setData({ saving: false });
      wx.showToast({ title: '已保存', icon: 'success' });
      setTimeout(() => C.goBack('/pages/counselor-archive/counselor-archive'), 500);
    } catch (e) {
      this.setData({ saving: false });
      showError(e, '保存失败');
    }
  }
});
