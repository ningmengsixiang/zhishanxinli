const { get } = require('../../utils/request');
const fmt = require('../../utils/format');

const DEFAULT_PARAGRAPHS = {
  '情绪压力': [
    '情绪从来不是需要被消灭的敌人，它更像是一封来自内心的信，提醒我们有些需要没有被看见。焦虑的背后，往往是对不确定的担忧；低落的背后，可能是长期消耗后的疲惫。',
    '当你愿意停下来，给情绪留一点空间，不急着评价它、赶走它，你会发现身体的紧绷慢慢松动，思绪也有了可以落脚的地方。',
    '可以试着从很小的事情开始：规律吃饭和睡觉，把担心写下来，和信任的人说上几句。如果情绪持续影响生活，请让专业的心理咨询师陪你一起梳理。'
  ],
  '亲子教育': [
    '亲子关系的修复，往往不始于“讲道理”，而始于被看见。孩子需要的不是一个永远正确的家长，而是一个愿意蹲下来听自己说话的大人。',
    '当冲突发生时，先照顾彼此的情绪，再讨论事情的解决。你可以说：“我现在也有点着急，我们都先缓一缓，等会儿再聊。”',
    '稳定的边界和温和的态度并不矛盾。把规则说清楚，同时给选择留下余地，孩子更容易在安全的关系里学会自我负责。'
  ],
  '婚姻家庭': [
    '亲密关系里的很多争执，表面上看是小事，底下却常常藏着“我有没有被你重视”的期待。先说出感受，再说出需要，比指责更容易被听见。',
    '沟通时可以用“我感到……我希望……”代替“你总是……”，让对方接到的是邀请而不是攻击。',
    '如果同一类矛盾反复出现，不妨一起看看它背后的循环模式，必要时也可以借助专业咨询，为关系找到新的相处方式。'
  ],
  '默认': [
    '心理健康不是永远积极，而是能够识别自己的感受，并且在需要的时候为自己寻求支持。',
    '你不需要一个人扛住所有事情。把注意力放回当下，从呼吸、睡眠、行走和与人连接这些小事开始，慢慢恢复内在的稳定感。',
    '如果最近的情绪或压力已经影响到睡眠、工作和日常关系，欢迎预约专业心理咨询师，获得更有针对性的陪伴与支持。'
  ]
};

Page({
  data: {
    id: null,
    loading: true,
    error: '',
    item: {},
    sections: [],
    activeKey: 'overview',
    activeSection: null
  },

  onLoad(query) {
    this.setData({ id: Number(query.id) });
    this.loadItem();
  },

  async loadItem() {
    this.setData({ loading: true, error: '' });
    try {
      let raw = wx.getStorageSync('zs_active_content');
      if (raw && raw.contentId !== this.data.id) raw = null;
      if (!raw) {
        const cached = wx.getStorageSync('zs_content_cache') || [];
        raw = cached.find((x) => x.contentId === this.data.id) || null;
      }
      if (!raw) {
        const data = await get('/api/v1/app/meditations', { cursor: '' });
        const found = (data.items || []).find((x) => x.contentId === this.data.id);
        if (found) {
          raw = Object.assign({}, found, { tone: fmt.contentTone(found.type) });
        }
      }
      if (!raw) throw new Error('内容不存在或已下架');
      const item = {
        contentId: raw.contentId,
        type: raw.type,
        typeLabel: raw.typeLabel || '内容',
        title: raw.title,
        summary: raw.summary || '',
        category: raw.category || '心理百科',
        durationMin: raw.durationMin,
        publishedDate: raw.publishedAt ? fmt.formatDateTime(raw.publishedAt).slice(0, 10) : (raw.publishedDate || ''),
        coverChar: fmt.initial(raw.title),
        tone: raw.tone || fmt.contentTone(raw.type),
        isMedia: raw.type === 'VIDEO' || raw.type === 'MEDITATION'
      };
      const paragraphs = DEFAULT_PARAGRAPHS[item.category] || DEFAULT_PARAGRAPHS['默认'];
      const sections = [
        { key: 'overview', tab: '概述', heading: `关于「${item.title}」`, body: paragraphs[0] },
        { key: 'understand', tab: '理解', heading: '多一点理解', body: paragraphs[1] },
        { key: 'action', tab: '行动', heading: '可以怎么做', body: paragraphs[2] }
      ];
      wx.setNavigationBarTitle({ title: item.type === 'ARTICLE' ? '心理百科' : item.typeLabel });
      this.setData({
        loading: false,
        item,
        sections,
        activeKey: 'overview',
        activeSection: sections[0]
      });
    } catch (e) {
      this.setData({ loading: false, error: e.message || '加载失败' });
    }
  },

  onSection(e) {
    const key = e.currentTarget.dataset.key;
    const activeSection = this.data.sections.find((s) => s.key === key) || this.data.sections[0];
    this.setData({ activeKey: key, activeSection });
  },

  onPlay() {
    wx.showToast({ title: '本地调试环境暂未接入媒体播放', icon: 'none' });
  },

  goConsult() {
    wx.switchTab({ url: '/pages/consult/consult' });
  },

  goContent() {
    wx.navigateBack();
  }
});