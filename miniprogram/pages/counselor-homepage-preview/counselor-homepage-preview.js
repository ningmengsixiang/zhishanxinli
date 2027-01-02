const { get, post, upload, showError } = require('../../utils/request');
const C = require('../../utils/counselor');

const TABS = [
  { key: 'intro', label: '个人介绍' },
  { key: 'specialty', label: '擅长方向' },
  { key: 'columns', label: '个人专栏' },
  { key: 'reviews', label: '咨询感受' },
  { key: 'time', label: '可约时间' }
];

const SPECIALTY_LABEL = {
  specialties: '擅长方向', audience: '擅长群体', styles: '咨询风格',
  services: '擅长服务', schools: '咨询流派', languages: '语言能力'
};

function fmtDayLabel(dateStr, today) {
  if (dateStr === today) return `今天(${dateStr.slice(5).replace('-', '.')})`;
  const d = C.parseDateLocal(dateStr);
  const week = d ? C.weekdayCN(dateStr).replace('周', '周') : '';
  return `${week}(${dateStr.slice(5).replace('-', '.')})`;
}

function maskName(name) {
  const s = String(name || '匿名用户');
  if (s.length <= 1) return s;
  return s.slice(0, 1) + '...';
}

Page({
  data: {
    statusBarHeight: 20,
    loading: true,
    error: '',
    tabs: TABS,
    activeTab: 'intro',
    vm: null,
    evaluations: [],
    showCoverSheet: false,
    showShareSheet: false,
    uploading: false
  },

  onLoad() {
    this.setData({ statusBarHeight: C.statusBarHeight() });
    this.load();
  },

  async load() {
    this.setData({ loading: true, error: '' });
    try {
      const d = await get('/api/v1/app/counselor/profile');
      const c = d.counselor || {};
      const hp = d.homepage || {};
      const sections = d.sections || {};
      const stats = d.stats || {};
      const cid = c.id;
      const [evalRes, albumRes, prodRes] = await Promise.all([
        cid ? get(`/api/v1/app/counselors/${cid}/evaluations`, { pageSize: 10 }).catch(() => ({})) : Promise.resolve({}),
        get('/api/v1/app/counselor/albums').catch(() => ({})),
        cid ? get(`/api/v1/app/counselors/${cid}/products`).catch(() => ({})) : Promise.resolve({})
      ]);

      const basicSection = sections.PRACTICE_BASIC || {};
      const basic = ((basicSection.items || [])[0] || {}).payload || {};
      const trainingItems = ((sections.TRAINING || {}).items || []).map((it) => {
        const p = it.payload || {};
        const range = [p.startAt, p.endAt].filter(Boolean).join('–');
        return { id: it.id, range: range || '—', name: p.name || p.organizer || '培训经历' };
      });
      const specPayload = (((sections.SPECIALTY || {}).items || [])[0] || {}).payload || {};
      const specGroups = Object.keys(SPECIALTY_LABEL).map((key) => {
        const tags = Array.isArray(specPayload[key]) ? specPayload[key] : [];
        return { key, label: SPECIALTY_LABEL[key], tags, tagsText: tags.join('、') };
      }).filter((g) => g.tags.length);
      const products = (prodRes && prodRes.items) || [];
      let priceText = '价格待定';
      if (products.length) {
        const prices = products.map((p) => Number(p.priceFromCent || 0)).filter((n) => n > 0);
        if (prices.length) priceText = `¥${C.yuanPlain(Math.min.apply(null, prices))}/次`;
      }
      const evals = (evalRes && evalRes.items) || [];
      const avg = Number(evalRes && evalRes.averageRating ? evalRes.averageRating : 0);
      const goodRate = avg > 0 ? `${Math.round((avg / 5) * 100)}%` : '暂无';
      const albums = (albumRes && albumRes.items) || [];
      const coverItem = albums.find((a) => a.isCover) || albums[0] || null;
      const cover = coverItem ? coverItem.imageUrl : C.usableAvatar(c.avatar || hp.avatar);
      const titleTags = (hp.titleTags && hp.titleTags.length ? hp.titleTags : (c.titleTags || hp.specialties || c.specialties || [])).slice(0, 6);
      const venue = hp.venue || {};
      const location = [venue.venueRegion, venue.venueAddress].filter(Boolean).join(' ') || basic.location || c.city || '地区待完善';

      const availDays = await this.loadAvailableDays();
      const now = new Date();
      const next7 = [];
      for (let i = 0; i < 7; i++) {
        const dt = new Date(now.getFullYear(), now.getMonth(), now.getDate() + i);
        const ds = C.dateStrOf(dt);
        const found = availDays[ds];
        let hours = 0;
        if (found) {
          const slots = [];
          ['MORNING', 'AFTERNOON', 'EVENING'].forEach((k) => { slots.push.apply(slots, ((found.groups || {})[k] || [])); });
          slots.forEach((s) => {
            if (s.status !== 'AVAILABLE') return;
            const a = C.hmMinutes(s.startTime);
            const b = C.hmMinutes(s.endTime);
            if (b > a) hours += (b - a) / 60;
          });
        }
        next7.push({
          date: ds,
          label: fmtDayLabel(ds, C.todayStr()),
          hours,
          hoursText: hours > 0 ? `${Number.isInteger(hours) ? hours : hours.toFixed(1)}小时可约` : '暂无可约'
        });
      }

      const vm = {
        id: cid,
        name: c.name || '咨询师',
        cover,
        priceText,
        subtitle: titleTags.join(' / ') || '专业心理咨询师',
        tags: titleTags,
        serviceHoursText: `${stats.serviceHours || 0}小时`,
        yearsText: basic.yearsExp || '—',
        trainingText: `${trainingItems.length}段`,
        goodRate,
        location,
        intro: hp.intro || c.bio || '',
        message: hp.message || '',
        trainingItems,
        specGroups,
        venueText: [venue.venueType, venue.venueRegion, venue.venueAddress].filter(Boolean).join(' ') || '待完善',
        availableDays: next7
      };

      const evaluations = evals.map((e) => ({
        evaluationId: e.evaluationId,
        userName: maskName(e.anonymous ? '匿名用户' : e.userName),
        avatarText: (e.anonymous ? '匿' : String(e.userName || '用')).slice(0, 1),
        rating: Number(e.rating || 0),
        ratingText: Number(e.rating || 0) >= 4.5 ? '优质评价' : '真实评价',
        content: e.content || '',
        date: C.fmtDate(e.createdAt),
        tags: e.tags || []
      }));
      this.setData({ loading: false, vm, evaluations });
    } catch (e) {
      this.setData({ loading: false, error: e.message || '加载失败' });
    }
  },

  async loadAvailableDays() {
    const now = new Date();
    const months = [C.monthKey(now.getFullYear(), now.getMonth() + 1)];
    const next = new Date(now.getFullYear(), now.getMonth() + 1, 1);
    months.push(C.monthKey(next.getFullYear(), next.getMonth() + 1));
    const map = {};
    for (let i = 0; i < months.length; i++) {
      try {
        const d = await get('/api/v1/app/counselor/schedule', { month: months[i] });
        (d.days || []).forEach((day) => { map[day.date] = day; });
      } catch (e) { /* 忽略单月失败 */ }
    }
    return map;
  },

  onBack() { C.goBack('/pages/counselor-album/counselor-album'); },
  switchTab(e) {
    const key = e.currentTarget.dataset.key;
    if (key && key !== this.data.activeTab) this.setData({ activeTab: key });
  },
  goReviews() { this.setData({ activeTab: 'reviews' }); },
  goTime() { this.setData({ activeTab: 'time' }); },
  goTimeRules() { wx.navigateTo({ url: '/pages/counselor-time-settings/counselor-time-settings' }); },

  openCoverSheet() { this.setData({ showCoverSheet: true }); },
  closeCoverSheet() { if (!this.data.uploading) this.setData({ showCoverSheet: false }); },
  openShareSheet() { this.setData({ showShareSheet: true }); },
  closeShareSheet() { this.setData({ showShareSheet: false }); },
  noop() {},

  chooseCover(e) {
    const source = e.currentTarget.dataset.source;
    const sourceType = source === 'camera' ? ['camera'] : ['album'];
    if (this.data.uploading) return;
    wx.chooseMedia({
      count: 1,
      mediaType: ['image'],
      sizeType: ['compressed'],
      sourceType,
      success: async (res) => {
        const file = (res.tempFiles || [])[0];
        if (!file || !file.tempFilePath) return;
        this.setData({ uploading: true });
        try {
          const out = await upload('/api/v1/app/files', file.tempFilePath);
          if (!out || !out.url) throw new Error('上传失败');
          await post('/api/v1/app/counselor/albums', { action: 'add', items: [{ imageUrl: out.url, title: '' }] });
          const albums = await get('/api/v1/app/counselor/albums');
          const items = (albums && albums.items) || [];
          let target = items.find((it) => it.imageUrl === out.url);
          if (!target && items.length) target = items[items.length - 1];
          if (target) await post('/api/v1/app/counselor/albums', { action: 'setCover', id: target.id });
          this.setData({ uploading: false, showCoverSheet: false });
          wx.showToast({ title: '封面已更新', icon: 'success' });
          this.load();
        } catch (err) {
          this.setData({ uploading: false });
          showError(err, '封面上传失败');
        }
      }
    });
  },

  onShareTap(e) {
    const type = e.currentTarget.dataset.type;
    this.setData({ showShareSheet: false });
    if (type === 'wechat') {
      wx.showToast({ title: '请点击右上角「···」转发给好友', icon: 'none' });
    } else if (type === 'moments') {
      const text = `推荐咨询师 ${this.data.vm ? this.data.vm.name : ''}，来智善心理在线预约咨询`;
      wx.setClipboardData({ data: text, success: () => wx.showToast({ title: '已复制主页介绍，可粘贴分享', icon: 'none' }) });
    } else if (type === 'qq') {
      wx.showToast({ title: '请先复制主页介绍后打开 QQ 分享', icon: 'none' });
    } else if (type === 'weibo') {
      const text = `推荐咨询师 ${this.data.vm ? this.data.vm.name : ''}，来智善心理在线预约咨询`;
      wx.setClipboardData({ data: text, success: () => wx.showToast({ title: '已复制主页介绍，可粘贴到微博', icon: 'none' }) });
    }
  },

  onShareAppMessage() {
    const vm = this.data.vm || {};
    return {
      title: `推荐咨询师 ${vm.name || ''}｜智善心理在线`,
      path: `/pages/counselor-homepage-preview/counselor-homepage-preview?id=${vm.id || ''}`
    };
  }
});
