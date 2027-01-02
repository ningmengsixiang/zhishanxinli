const DEFAULT_ITEMS = [
  { key: 'consult', title: '心理咨询', subtitle: '专业咨询师 1 对 1', glyph: '♥' },
  { key: 'test', title: '心理测评', subtitle: '科学量表 了解自己', glyph: '▤' },
  { key: 'hotline', title: '倾诉热线', subtitle: '24 小时温暖陪伴', glyph: '☎' },
  { key: 'wiki', title: '心理百科', subtitle: '专业科普 每日更新', glyph: '❏' }
];
Component({
  properties: { items: { type: Array, value: [] } },
  data: { list: DEFAULT_ITEMS },
  observers: { items(v) { this.setData({ list: v && v.length ? v : DEFAULT_ITEMS }); } },
  lifetimes: { attached() { this.setData({ list: this.data.items && this.data.items.length ? this.data.items : DEFAULT_ITEMS }); } },
  methods: { onTap(e) { this.triggerEvent('tap', { index: Number(e.currentTarget.dataset.index) }); } }
});
