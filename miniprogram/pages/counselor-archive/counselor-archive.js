const { get, patch, upload, showError } = require('../../utils/request');
const C = require('../../utils/counselor');

function genderText(g) {
  if (g === 'MALE' || g === '男') return '男';
  if (g === 'FEMALE' || g === '女') return '女';
  return '';
}

Page({
  data: {
    statusBarHeight: 20,
    loading: true,
    error: '',
    uploading: false,
    vm: null
  },

  onLoad() { this.setData({ statusBarHeight: C.statusBarHeight() }); },
  onShow() { this.load(); },

  async load() {
    this.setData({ loading: true, error: '' });
    try {
      const d = await get('/api/v1/app/counselor/profile');
      const c = d.counselor || {};
      const hp = d.homepage || {};
      const sections = d.sections || {};
      const basicItems = (sections.PRACTICE_BASIC && sections.PRACTICE_BASIC.items) || [];
      const basic = (basicItems[0] && basicItems[0].payload) || {};
      const gender = genderText(basic.gender || c.gender);
      const basicText = [basic.realName || '', gender, basic.location || ''].filter(Boolean).join(' ') || '待完善';
      const titles = (c.titleTags && c.titleTags.length ? c.titleTags : (hp.titleTags || []));
      const introRow = (((sections.PRACTICE_INTRO || {}).items || [])[0]) || null;
      this._introPayload = Object.assign({}, (introRow && introRow.payload) || {});
      const venue = hp.venue || {};
      const venueText = [venue.venueRegion || '', venue.venueAddress || ''].filter(Boolean).join(' ') || '待完善';
      const vm = {
        avatar: C.usableAvatar(c.avatar || hp.avatar),
        intro: hp.intro || c.bio || '待完善',
        introFilled: !!(hp.intro || c.bio),
        completeness: d.completeness || 0,
        basicText,
        titlesText: titles.length ? titles.join(' / ') : '待完善',
        message: hp.message || '待完善',
        messageFilled: !!hp.message,
        venueText,
        venueFilled: !!(venue.venueRegion || venue.venueAddress)
      };
      this.setData({ loading: false, vm });
    } catch (e) {
      this.setData({ loading: false, error: e.message || '加载失败' });
    }
  },

  onBack() { C.goBack('/pages/counselor-mine/counselor-mine'); },

  goEdit(category) {
    wx.navigateTo({ url: `/pages/counselor-profile-edit/counselor-profile-edit?category=${category}` });
  },

  onIntroTap() { wx.navigateTo({ url: '/pages/counselor-archive-intro/counselor-archive-intro?type=intro' }); },
  onMessageTap() { wx.navigateTo({ url: '/pages/counselor-archive-intro/counselor-archive-intro?type=message' }); },
  onVenueTap() { wx.navigateTo({ url: '/pages/counselor-archive-venue/counselor-archive-venue' }); },
  onBasicTap() { wx.navigateTo({ url: '/pages/counselor-archive-basic/counselor-archive-basic' }); },
  onTitleTap() { wx.navigateTo({ url: '/pages/counselor-archive-titles/counselor-archive-titles' }); },
  onProfileTap() { wx.navigateTo({ url: '/pages/counselor-profile-info/counselor-profile-info' }); },

  onChangeAvatar() {
    if (this.data.uploading) return;
    wx.chooseMedia({
      count: 1,
      mediaType: ['image'],
      sizeType: ['compressed'],
      sourceType: ['album', 'camera'],
      success: async (res) => {
        const file = res.tempFiles && res.tempFiles[0];
        if (!file || !file.tempFilePath) return;
        this.setData({ uploading: true });
        try {
          const out = await upload('/api/v1/app/files', file.tempFilePath);
          if (!out || !out.url) throw new Error('上传失败');
          const payload = Object.assign({}, this._introPayload || {}, { avatar: out.url });
          await patch('/api/v1/app/counselor/profile', { category: 'PRACTICE_INTRO', payload });
          this._introPayload = payload;
          wx.showToast({ title: '头像已更新', icon: 'success' });
          this.setData({ uploading: false });
          this.load();
        } catch (err) {
          this.setData({ uploading: false });
          showError(err, '头像更新失败');
        }
      }
    });
  }
});
