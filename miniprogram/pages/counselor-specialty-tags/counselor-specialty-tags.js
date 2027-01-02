const { get, patch, showError } = require('../../utils/request');
const C = require('../../utils/counselor');

const MAX_SELECTED = 12;

const DIMENSIONS = {
  specialties: {
    title: '擅长方向', searchPh: '搜索擅长方向名称', isDirection: true,
    groups: [
      { name: '亲子教育', tags: ['亲子沟通', '亲子冲突', '青春期叛逆', '厌学', '考试焦虑', '家庭教育', '亲子关系修复', '多动注意'] },
      { name: '情绪压力', tags: ['焦虑', '抑郁', '情绪管理', '压力管理', '失眠', '强迫倾向', '愤怒管理', '情绪调节'] },
      { name: '恋爱情感', tags: ['恋爱困扰', '失恋恢复', '亲密关系', '情感依赖', '恋爱沟通', '婚恋选择'] },
      { name: '婚姻家庭', tags: ['夫妻矛盾', '婚姻危机', '家庭关系', '婆媳关系', '出轨修复', '离婚调适', '家庭沟通'] },
      { name: '个人成长', tags: ['自我探索', '自我认同', '自信提升', '拖延', '原生家庭', '人生规划', '创伤修复'] },
      { name: '人际关系', tags: ['人际沟通', '社交焦虑', '职场人际', '讨好型人格', '边界建立', '孤独感', '信任问题'] },
      { name: '职场发展', tags: ['职业规划', '职场压力', '工作倦怠', '跳槽转型', '职场人际', '离职焦虑'] },
      { name: '心理健康', tags: ['焦虑症', '强迫症', '抑郁症', '双相情感', '创伤后应激', '疑病倾向', '睡眠障碍', '进食困扰'] },
      { name: '性心理', tags: ['性心理困扰', '两性沟通', '性取向认同', '性别认同', '亲密关系'] }
    ]
  },
  audience: {
    title: '擅长群体', searchPh: '搜索擅长群体标签',
    groups: [{ name: '擅长群体', tags: ['青少年咨询', '伴侣咨询', '中老年咨询', '精神康复者', '孕产妇', '儿童咨询', '家庭咨询', '成人个体咨询', '身心障碍者', '性少数群体', '留学生', '职场人士'] }]
  },
  styles: {
    title: '咨询风格', searchPh: '搜索咨询风格标签',
    groups: [{ name: '咨询风格', tags: ['温暖', '抱持', '沉稳', '耐心', '温和而坚定', '温和而真诚', '深刻而有力', '真实', '清晰', '简介', '赋能', '专业', '深入', '富有创造性', '包容', '幽默', '敏锐', '接纳'] }]
  },
  services: {
    title: '擅长服务', searchPh: '搜索擅长服务标签',
    groups: [{ name: '擅长服务', tags: ['关系改善', '情感分析', '情感陪伴', '恋爱指导', '婚姻修复', '家庭治疗', '亲子沟通', '情绪疏导', '压力管理', '职业规划', '自我探索', '创伤疗愈', '睡眠改善', '危机干预'] }]
  },
  schools: {
    title: '咨询流派', searchPh: '搜索咨询流派标签',
    groups: [
      { name: '系统及后现代类', tags: ['系统式家庭治疗', '叙事疗法', '焦点解决短期治疗', '合作对话', '开放对话', '教练技术', '正念冥想', 'NLP'] },
      { name: '认知行为类', tags: ['认知行为疗法(CBT)', '理性情绪行为疗法(REBT)', '辩证行为疗法(DBT)', '接纳承诺疗法(ACT)', '正念认知疗法(MBCT)', '暴露与反应阻止(ERP)'] },
      { name: '精神分析及心理动力类', tags: ['精神分析', '心理动力学', '客体关系', '自体心理学', '依恋理论', '沙盘游戏疗法', '催眠治疗', '艺术治疗'] },
      { name: '人本及存在类', tags: ['来访者中心疗法', '人本主义', '存在主义疗法', '格式塔疗法', '情绪聚焦疗法(EFT)', '交互分析(TA)'] }
    ]
  },
  languages: {
    title: '语言能力', searchPh: '搜索语言能力标签',
    groups: [{ name: '语言能力', tags: ['普通话', '英语', '俄语', '德语', '韩语', '西班牙语', '葡萄牙语', '意大利语', '阿拉伯语', '泰语', '丹麦语', '日语', '法语'] }]
  }
};

function plainTags(list) { return Array.isArray(list) ? list.map((x) => String(x)) : []; }

Page({
  data: {
    statusBarHeight: 20,
    loading: true,
    error: '',
    saving: false,
    dimension: 'specialties',
    title: '擅长方向',
    searchPh: '搜索擅长方向名称',
    isDirection: true,
    keyword: '',
    allGroups: [],
    groups: [],
    activeGroup: '',
    visibleGroups: [],
    selected: []
  },

  onLoad(options) {
    const dimension = options.dimension && DIMENSIONS[options.dimension] ? options.dimension : 'specialties';
    const def = DIMENSIONS[dimension];
    this.setData({
      statusBarHeight: C.statusBarHeight(),
      dimension,
      title: def.title,
      searchPh: def.searchPh,
      isDirection: !!def.isDirection,
      allGroups: def.groups,
      activeGroup: def.isDirection ? def.groups[0].name : ''
    });
    this.load();
  },

  async load() {
    this.setData({ loading: true, error: '' });
    try {
      const d = await get('/api/v1/app/counselor/profile');
      const section = (d.sections || {}).SPECIALTY || {};
      const item = (section.items || [])[0] || null;
      const payload = Object.assign({}, (item && item.payload) || {});
      if (!Array.isArray(payload.specialties)) payload.specialties = [];
      this._payload = payload;
      const selected = plainTags(payload[this.data.dimension]);
      this.setData({ loading: false, selected }, () => this.rebuild());
    } catch (e) {
      this.setData({ loading: false, error: e.message || '加载失败' });
    }
  },

  rebuild() {
    const { allGroups, selected, activeGroup, keyword, isDirection } = this.data;
    const kw = (keyword || '').trim().toLowerCase();
    const selSet = {};
    selected.forEach((t) => { selSet[t] = true; });
    const groups = allGroups.map((g) => ({
      name: g.name,
      tags: g.tags.map((t) => ({ tag: t, selected: !!selSet[t] }))
    }));
    let visibleGroups;
    if (kw) {
      visibleGroups = groups
        .map((g) => ({ name: g.name, tags: g.tags.filter((t) => t.tag.toLowerCase().indexOf(kw) >= 0) }))
        .filter((g) => g.tags.length);
      if (isDirection && visibleGroups.length) visibleGroups = visibleGroups.map((g, i) => Object.assign({}, g, { name: i === 0 && visibleGroups.length > 1 ? '搜索结果' : g.name }));
    } else if (isDirection) {
      visibleGroups = groups.filter((g) => g.name === activeGroup);
    } else {
      visibleGroups = groups;
    }
    this.setData({ groups, visibleGroups });
  },

  onBack() { C.goBack('/pages/counselor-profile-info/counselor-profile-info'); },

  onSearchInput(e) {
    this.setData({ keyword: e.detail.value || '' }, () => this.rebuild());
  },
  clearSearch() { this.setData({ keyword: '' }, () => this.rebuild()); },

  onGroupTap(e) {
    this.setData({ activeGroup: e.currentTarget.dataset.name, keyword: '' }, () => this.rebuild());
  },

  toggleTag(e) {
    const tag = e.currentTarget.dataset.tag;
    if (!tag) return;
    const selected = this.data.selected.slice();
    const idx = selected.indexOf(tag);
    if (idx >= 0) {
      selected.splice(idx, 1);
    } else {
      if (selected.length >= MAX_SELECTED) {
        wx.showToast({ title: `最多选择 ${MAX_SELECTED} 个标签`, icon: 'none' });
        return;
      }
      selected.push(tag);
    }
    this.setData({ selected }, () => this.rebuild());
  },

  removeSelected(e) { this.toggleTag(e); },

  async save() {
    if (this.data.saving) return;
    const dimension = this.data.dimension;
    const selected = this.data.selected;
    if (dimension === 'specialties' && !selected.length) {
      wx.showToast({ title: '请至少选择一个擅长方向', icon: 'none' });
      return;
    }
    const payload = Object.assign({}, this._payload || {});
    payload.specialties = Array.isArray(payload.specialties) ? payload.specialties : [];
    payload[dimension] = selected;
    this.setData({ saving: true });
    try {
      await patch('/api/v1/app/counselor/profile', { category: 'SPECIALTY', payload });
      this.setData({ saving: false });
      wx.showToast({ title: '已保存', icon: 'success' });
      setTimeout(() => C.goBack('/pages/counselor-profile-info/counselor-profile-info'), 500);
    } catch (e) {
      this.setData({ saving: false });
      showError(e, '保存失败');
    }
  }
});
