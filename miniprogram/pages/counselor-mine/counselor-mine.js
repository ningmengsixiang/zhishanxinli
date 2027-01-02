const { get } = require('../../utils/request');

function usableAvatar(url) {
  if (!url || typeof url !== 'string') return '/assets/counselor/default-avatar.png';
  if (!/^https?:\/\//i.test(url)) return url;
  if (/example\.com/i.test(url)) return '/assets/counselor/default-avatar.png';
  return url;
}

function sectionCount(profile, key) {
  const sec = profile && profile.sections && profile.sections[key];
  if (!sec || !Array.isArray(sec.items)) return 0;
  let total = 0;
  sec.items.forEach((it) => {
    const p = it && it.payload ? it.payload : {};
    const hours = Number(p.hours || p.durationHours || 0);
    if (hours > 0) total += hours;
  });
  return total || sec.items.length;
}

Page({
  data: {
    statusBarHeight: 20,
    loading: true,
    error: '',
    avatarSrc: '/assets/counselor/default-avatar.png',
    name: '咨询师',
    titleText: '点击添加',
    specialties: [],
    fansText: '粉丝 0',
    viewsText: '浏览 0',
    stats: [
      { value: '0+', label: '服务时长' },
      { value: '0', label: '专业受训' },
      { value: '0', label: '督导时长' },
      { value: '0', label: '个人体验' }
    ]
  },

  onLoad() {
    let statusBarHeight = 20;
    try {
      const info = wx.getWindowInfo ? wx.getWindowInfo() : wx.getSystemInfoSync();
      if (info && info.statusBarHeight) statusBarHeight = info.statusBarHeight;
    } catch (e) { /* 保持默认状态栏高度 */ }
    this.setData({ statusBarHeight });
  },

  onShow() { this.loadData(); },

  async loadData() {
    this.setData({ loading: true, error: '' });
    try {
      const [profile, workbench] = await Promise.all([
        get('/api/v1/app/counselor/profile', {}),
        get('/api/v1/app/counselor/workbench', {}).catch(() => ({}))
      ]);
      const c = (profile && profile.counselor) || {};
      const tags = Array.isArray(c.titleTags) ? c.titleTags.filter(Boolean) : [];
      const specialties = Array.isArray(c.specialties) ? c.specialties.filter(Boolean).slice(0, 4) : [];
      const visitors = (workbench && workbench.today && workbench.today.profileVisitors) || 0;
      this.setData({
        loading: false,
        avatarSrc: usableAvatar(c.avatar),
        name: c.name || '咨询师',
        titleText: tags.join(' / ') || '点击添加',
        specialties,
        viewsText: `浏览 ${visitors}`,
        stats: [
          { value: `${sectionCount(profile, 'CONSULTING_EXPERIENCE')}+`, label: '服务时长' },
          { value: String(sectionCount(profile, 'TRAINING')), label: '专业受训' },
          { value: String(sectionCount(profile, 'SUPERVISION')), label: '督导时长' },
          { value: String(sectionCount(profile, 'PERSONAL_EXPERIENCE')), label: '个人体验' }
        ]
      });
    } catch (e) {
      this.setData({ loading: false, error: e.message || '加载失败' });
    }
  },

  goApply() { wx.navigateTo({ url: '/pages/counselor-apply/counselor-apply' }); },
  goPublicHome() { wx.navigateTo({ url: '/pages/counselor/counselor' }); },
  goAbout() { wx.navigateTo({ url: '/pages/about/about' }); },
  toast(e) {
    const label = e.currentTarget.dataset.label || '';
    wx.showToast({ title: `${label}即将开放`, icon: 'none' });
  },

  onTabTap(e) {
    const tab = e.currentTarget.dataset.tab;
    if (tab === 'mine') return;
    if (tab === 'work') { wx.redirectTo({ url: '/pages/counselor-workbench/counselor-workbench' }); return; }
    if (tab === 'message') { wx.switchTab({ url: '/pages/messages/messages' }); return; }
    wx.showToast({ title: '日程即将开放', icon: 'none' });
  }
});
