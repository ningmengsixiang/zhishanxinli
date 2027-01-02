const { get, post, showError } = require('../../utils/request');
const C = require('../../utils/counselor');

const GENDERS = ['男', '女', '其他'];
const OCCUPATIONS = ['私企员工', '国企员工', '公务员/事业单位', '学生', '教师', '医护人员', '自由职业', '个体经营', '其他'];
const MARRIAGES = ['未婚', '已婚', '离异', '丧偶', '其他'];

Page({
  data: {
    statusBarHeight: 20,
    loading: true,
    error: '',
    saving: false,
    orderId: '',
    genders: GENDERS,
    occupations: OCCUPATIONS,
    marriages: MARRIAGES,
    genderIndex: 0,
    occupationIndex: 0,
    marriageIndex: 0,
    clientName: '',
    gender: '',
    age: '',
    occupation: '',
    city: '',
    maritalStatus: '',
    familyBackground: '',
    topic: '',
    problemDesc: '',
    treatmentPlan: '',
    treatmentAdvice: '',
    extraInfo: ''
  },

  onLoad(options) {
    this.setData({ statusBarHeight: C.statusBarHeight(), orderId: options.orderId || '' });
    this.prefill();
  },

  async prefill() {
    this.setData({ loading: true, error: '' });
    try {
      const d = await get(`/api/v1/app/orders/${this.data.orderId}`);
      const up = d.userProfile || {};
      let gender = '';
      if (up.gender === 'MALE' || up.gender === '男') gender = '男';
      else if (up.gender === 'FEMALE' || up.gender === '女') gender = '女';
      else if (up.gender === 'OTHER' || up.gender === '其他') gender = '其他';
      const AGE_TEXT = {
        BELOW_18: '18岁以下', AGE_18_25: '18-25岁', AGE_26_35: '26-35岁',
        AGE_36_45: '36-45岁', AGE_46_55: '46-55岁', ABOVE_55: '55岁以上'
      };
      this.setData({
        loading: false,
        clientName: d.contactName || d.userNickname || '',
        gender,
        genderIndex: gender ? GENDERS.indexOf(gender) : 0,
        age: AGE_TEXT[up.ageRange] || up.ageRange || '',
        city: up.city || '',
        topic: d.productTitle || '',
        problemDesc: d.questionDesc || ''
      });
    } catch (e) {
      this.setData({ loading: false, error: e.message || '加载失败' });
    }
  },

  onInput(e) {
    const field = e.currentTarget.dataset.field;
    this.setData({ [field]: e.detail.value || '' });
  },

  onGenderChange(e) {
    const idx = Number(e.detail.value || 0);
    this.setData({ genderIndex: idx, gender: GENDERS[idx] });
  },

  onOccupationChange(e) {
    const idx = Number(e.detail.value || 0);
    this.setData({ occupationIndex: idx, occupation: OCCUPATIONS[idx] });
  },

  onMarriageChange(e) {
    const idx = Number(e.detail.value || 0);
    this.setData({ marriageIndex: idx, maritalStatus: MARRIAGES[idx] });
  },

  onDefer() { C.goBack('/pages/counselor-order-detail/counselor-order-detail?id=' + this.data.orderId); },

  async submit() {
    if (this.data.saving) return;
    const d = this.data;
    const checks = [
      ['clientName', '姓名', '请输入来访者姓名'],
      ['gender', '性别', '请选择性别'],
      ['age', '年龄', '请输入年龄'],
      ['occupation', '职业', '请选择职业'],
      ['maritalStatus', '婚姻状况', '请选择婚姻状况'],
      ['familyBackground', '家庭状况/成长史', '请填写家庭状况/成长史'],
      ['topic', '咨询主题', '请填写咨询主题'],
      ['problemDesc', '问题描述', '请填写问题描述'],
      ['treatmentPlan', '治疗方案', '请填写治疗方案与咨询小结']
    ];
    for (let i = 0; i < checks.length; i++) {
      const field = checks[i][0];
      if (!String(d[field] || '').trim()) {
        wx.showToast({ title: checks[i][2], icon: 'none' });
        return;
      }
    }
    const payload = {
      clientName: d.clientName.trim(),
      gender: d.gender,
      age: String(d.age).trim(),
      occupation: d.occupation,
      city: (d.city || '').trim(),
      maritalStatus: d.maritalStatus,
      familyBackground: d.familyBackground.trim(),
      topic: d.topic.trim(),
      problemDesc: d.problemDesc.trim(),
      treatmentPlan: d.treatmentPlan.trim(),
      summary: d.treatmentPlan.trim(),
      treatmentAdvice: (d.treatmentAdvice || '').trim(),
      extraInfo: (d.extraInfo || '').trim()
    };
    this.setData({ saving: true });
    try {
      await post(`/api/v1/app/consult-orders/${this.data.orderId}/records`, { payload });
      this.setData({ saving: false });
      wx.showToast({ title: '咨询记录已提交', icon: 'success' });
      setTimeout(() => C.goBack('/pages/counselor-order-detail/counselor-order-detail?id=' + this.data.orderId), 600);
    } catch (e) {
      this.setData({ saving: false });
      showError(e);
    }
  },

  onBack() { C.goBack('/pages/counselor-order-detail/counselor-order-detail?id=' + this.data.orderId); }
});
