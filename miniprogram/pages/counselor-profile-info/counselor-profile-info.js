const { get } = require('../../utils/request');
const C = require('../../utils/counselor');

const ORDER = ['QUALIFICATION', 'SPECIALTY', 'EDUCATION', 'HONOR', 'TRAINING', 'CONSULTING_EXPERIENCE', 'SUPERVISION', 'WORK_EXPERIENCE', 'PERSONAL_EXPERIENCE', 'PATENT'];
const STATUS_TEXT = { APPROVED: '已认证', PENDING: '审核中', REJECTED: '已驳回', DRAFT: '待完善' };
const CONSULT_TYPE = { INDIVIDUAL: '个体咨询', GROUP: '团体咨询', FAMILY: '家庭咨询' };
const SUPERVISION_TYPE = { INDIVIDUAL: '个体督导', GROUP: '团体督导' };
const SPECIALTY_FIELDS = [
  { key: 'specialties', label: '擅长方向' },
  { key: 'audience', label: '擅长群体' },
  { key: 'styles', label: '咨询风格' },
  { key: 'services', label: '擅长服务' },
  { key: 'schools', label: '咨询流派' },
  { key: 'languages', label: '语言能力' }
];

function dateRange(p) {
  const a = p.startAt || '';
  const b = p.endAt || '';
  if (!a && !b) return '';
  return `${a}${a && b ? '–' : ''}${b}`;
}

function statusOf(it) {
  const s = it.status || '';
  if (s === 'APPROVED') return { statusText: '已认证', statusClass: 'is-ok' };
  if (s === 'PENDING') return { statusText: '审核中', statusClass: 'is-pending' };
  if (s === 'REJECTED') return { statusText: '已驳回', statusClass: 'is-reject' };
  return { statusText: STATUS_TEXT[s] || '待完善', statusClass: 'is-todo' };
}

function summarize(cat, it) {
  const p = it.payload || {};
  const st = statusOf(it);
  let date = '';
  let title = '';
  if (cat === 'QUALIFICATION') {
    title = p.name || '资质证书';
  } else if (cat === 'EDUCATION') {
    date = dateRange(p);
    title = [p.school, p.major, p.degree].filter(Boolean).join(' ');
  } else if (cat === 'HONOR') {
    date = p.issuedAt || '';
    title = p.name || '荣誉';
  } else if (cat === 'TRAINING') {
    date = dateRange(p);
    title = p.name || '培训经历';
  } else if (cat === 'CONSULTING_EXPERIENCE') {
    date = dateRange(p);
    title = `${CONSULT_TYPE[p.consultType] || '咨询'} ${p.address || ''}`.trim();
  } else if (cat === 'SUPERVISION') {
    date = dateRange(p);
    title = `${SUPERVISION_TYPE[p.supervisionType] || '督导'} ${p.supervisor || ''}`.trim();
  } else if (cat === 'WORK_EXPERIENCE') {
    date = dateRange(p);
    title = p.organization || '工作经历';
  } else if (cat === 'PERSONAL_EXPERIENCE') {
    date = dateRange(p);
    title = `个人体验 ${p.leader || ''}`.trim();
  } else if (cat === 'PATENT') {
    title = `${p.type || '专利著作'} ${p.description || ''}`.trim();
  }
  return Object.assign({ id: it.id, date, title, rejectReason: it.rejectReason || '', _raw: it }, st);
}

function buildCard(cat, section) {
  const items = ((section && section.items) || []).map((it) => summarize(cat, it));
  return {
    category: cat,
    label: (section && section.label) || cat,
    audited: !!(section && section.audited),
    single: !!(section && section.single),
    items,
    visibleItems: items.slice(0, 3),
    expandable: items.length > 3
  };
}

function buildSpecialty(section) {
  const list = (section && section.items) || [];
  const item = list[0] || null;
  const p = (item && item.payload) || {};
  const rows = SPECIALTY_FIELDS.map((f) => {
    const raw = p[f.key];
    const arr = Array.isArray(raw) ? raw : [];
    return {
      key: f.key,
      label: f.label,
      value: arr.length ? arr.join(' / ') : '待完善',
      missing: !arr.length
    };
  });
  const st = item ? statusOf(item) : { statusText: '待完善', statusClass: 'is-todo' };
  return { id: item ? item.id : null, statusText: st.statusText, statusClass: st.statusClass, rows };
}

Page({
  data: {
    statusBarHeight: 20,
    loading: true,
    error: '',
    completeness: 0,
    specialty: null,
    cards: []
  },

  onLoad() {
    this.setData({ statusBarHeight: C.statusBarHeight() });
  },

  onShow() { this.load(); },

  async load() {
    this.setData({ loading: true, error: '' });
    try {
      const d = await get('/api/v1/app/counselor/profile');
      const sections = d.sections || {};
      const specialty = buildSpecialty(sections.SPECIALTY);
      const cards = ORDER.filter((c) => c !== 'SPECIALTY').map((cat) => buildCard(cat, sections[cat]));
      this.setData({ loading: false, completeness: d.completeness || 0, specialty, cards });
    } catch (e) {
      this.setData({ loading: false, error: e.message || '加载失败' });
    }
  },

  onBack() { C.goBack('/pages/counselor-mine/counselor-mine'); },

  onSpecialtyTap(e) {
    const key = (e && e.currentTarget && e.currentTarget.dataset && e.currentTarget.dataset.key) || 'specialties';
    const allowed = ['specialties', 'audience', 'styles', 'services', 'schools', 'languages'];
    const dimension = allowed.indexOf(key) >= 0 ? key : 'specialties';
    wx.navigateTo({ url: `/pages/counselor-specialty-tags/counselor-specialty-tags?dimension=${dimension}` });
  },

  onAddTap(e) {
    const cat = e.currentTarget.dataset.cat;
    wx.navigateTo({ url: `/pages/counselor-profile-edit/counselor-profile-edit?category=${cat}` });
  },

  onItemTap(e) {
    const cat = e.currentTarget.dataset.cat;
    const id = e.currentTarget.dataset.id;
    wx.navigateTo({ url: `/pages/counselor-profile-edit/counselor-profile-edit?category=${cat}&id=${id}` });
  },

  onToggle(e) {
    const cat = e.currentTarget.dataset.cat;
    const cards = this.data.cards.map((card) => {
      if (card.category !== cat) return card;
      const expanded = !card.expanded;
      return Object.assign({}, card, { expanded, visibleItems: expanded ? card.items : card.items.slice(0, 3) });
    });
    this.setData({ cards });
  }
});
