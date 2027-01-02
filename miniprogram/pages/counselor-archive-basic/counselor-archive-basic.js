const { get, patch, showError } = require('../../utils/request');
const C = require('../../utils/counselor');

const GENDERS = [{ value: 'MALE', label: '男' }, { value: 'FEMALE', label: '女' }, { value: 'UNKNOWN', label: '保密' }];
const MARRIAGES = [{ value: '', label: '不设置' }, { value: '未婚', label: '未婚' }, { value: '已婚', label: '已婚' }, { value: '离异', label: '离异' }, { value: '丧偶', label: '丧偶' }, { value: '其他', label: '其他' }];
const ETHNICS = ['不设置', '汉族', '回族', '满族', '壮族', '维吾尔族', '蒙古族', '藏族', '其他'];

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
    submitting: false,
    genderOptions: GENDERS,
    marriageOptions: MARRIAGES,
    marriageIndex: 0,
    ethnicOptions: ETHNICS,
    ethnicIndex: 0,
    realName: '',
    realNameStatus: '',
    realNameStatusText: '未认证',
    gender: '',
    genderLabel: '请选择',
    birthday: '',
    maritalStatus: '',
    maritalLabel: '不设置',
    ethnicity: '',
    ethnicLabel: '不设置',
    wechat: '',
    email: '',
    location: '',
    region: ['山东省', '济宁市', '任城区']
  },

  onLoad() {
    this.setData({ statusBarHeight: C.statusBarHeight() });
    this.load();
  },

  async load() {
    this.setData({ loading: true, error: '' });
    try {
      const [d, certs] = await Promise.all([
        get('/api/v1/app/counselor/profile'),
        get('/api/v1/app/counselor/certifications', {}).catch(() => ({}))
      ]);
      const section = (d.sections || {}).PRACTICE_BASIC || {};
      const row = (section.items || [])[0] || null;
      const p = Object.assign({}, (row && row.payload) || {});
      this._payload = p;
      const cert = ((certs && certs.certifications) || []).find((c) => c.type === 'REAL_NAME') || {};
      const realName = p.realName || (d.counselor && d.counselor.name) || '';
      let gender = p.gender || '';
      if (gender === '男') gender = 'MALE';
      if (gender === '女') gender = 'FEMALE';
      const gOpt = GENDERS.find((g) => g.value === gender);
      const marital = p.maritalStatus || '';
      const mOpt = MARRIAGES.find((m) => m.value === marital);
      const ethnic = p.ethnicity || '';
      const eIdx = ETHNICS.indexOf(ethnic);
      const status = cert.status || 'NONE';
      const statusText = status === 'APPROVED' ? '已认证' : status === 'PENDING' ? '审核中' : status === 'REJECTED' ? '已驳回' : '未认证';
      const location = p.location || '';
      this.setData({
        loading: false,
        realName,
        realNameStatus: status,
        realNameStatusText: statusText,
        gender,
        genderLabel: gOpt ? gOpt.label : '请选择',
        birthday: p.birthday || '',
        maritalStatus: mOpt ? mOpt.value : '',
        maritalLabel: mOpt ? mOpt.label : '不设置',
        marriageIndex: mOpt ? MARRIAGES.findIndex((m) => m.value === mOpt.value) : 0,
        ethnicity: eIdx >= 0 ? ethnic : '',
        ethnicLabel: eIdx >= 0 ? ethnic : '不设置',
        ethnicIndex: eIdx >= 0 ? eIdx : 0,
        wechat: p.wechat || '',
        email: p.email || '',
        location,
        region: parseRegion(location)
      });
    } catch (e) {
      this.setData({ loading: false, error: e.message || '加载失败' });
    }
  },

  onBack() { C.goBack('/pages/counselor-archive/counselor-archive'); },
  onInput(e) { this.setData({ [e.currentTarget.dataset.key]: e.detail.value || '' }); },

  goRealName() { wx.navigateTo({ url: '/pages/counselor-apply/counselor-apply' }); },
  onGenderChange(e) {
    const i = Number(e.detail.value);
    const opt = GENDERS[i];
    if (opt) this.setData({ gender: opt.value, genderLabel: opt.label });
  },
  onBirthdayChange(e) { this.setData({ birthday: e.detail.value || '' }); },
  onMarriageChange(e) {
    const i = Number(e.detail.value);
    const opt = MARRIAGES[i];
    if (opt) this.setData({ maritalStatus: opt.value, maritalLabel: opt.label, marriageIndex: i });
  },
  onEthnicChange(e) {
    const i = Number(e.detail.value);
    const label = ETHNICS[i] || '不设置';
    this.setData({ ethnicity: label === '不设置' ? '' : label, ethnicLabel: label, ethnicIndex: i });
  },
  onRegionChange(e) {
    const region = e.detail.value || [];
    this.setData({ region, location: region.join('') });
  },

  async submit() {
    if (this.data.submitting) return;
    const realName = (this.data.realName || '').trim();
    const gender = this.data.gender;
    const email = (this.data.email || '').trim();
    if (realName.length < 2) { wx.showToast({ title: '姓名需为 2-30 个字符', icon: 'none' }); return; }
    if (!gender) { wx.showToast({ title: '请选择性别', icon: 'none' }); return; }
    if (email && !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email)) { wx.showToast({ title: '邮箱格式不正确', icon: 'none' }); return; }
    const payload = Object.assign({}, this._payload || {}, {
      realName,
      gender,
      birthday: (this.data.birthday || '').trim(),
      maritalStatus: this.data.maritalStatus || '',
      ethnicity: this.data.ethnicity || '',
      wechat: (this.data.wechat || '').trim(),
      email,
      location: (this.data.location || '').trim()
    });
    this.setData({ submitting: true });
    try {
      await patch('/api/v1/app/counselor/profile', { category: 'PRACTICE_BASIC', payload });
      this.setData({ submitting: false });
      wx.showToast({ title: '已提交审核', icon: 'success' });
      setTimeout(() => C.goBack('/pages/counselor-archive/counselor-archive'), 600);
    } catch (e) {
      this.setData({ submitting: false });
      showError(e, '提交失败');
    }
  }
});
