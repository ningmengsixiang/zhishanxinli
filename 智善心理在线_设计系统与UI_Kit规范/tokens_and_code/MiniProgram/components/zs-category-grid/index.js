const DEFAULT_ITEMS = [
  { title: '恋爱情感', glyph: '♡' }, { title: '婚姻家庭', glyph: '⌂' }, { title: '情绪压力', glyph: '☁' },
  { title: '人际关系', glyph: '☺' }, { title: '个人成长', glyph: '☘' }
];
Component({
  properties: { items: { type: Array, value: [] } },
  data: { list: DEFAULT_ITEMS },
  observers: { items(v) { this.setData({ list: v && v.length ? v : DEFAULT_ITEMS }); } },
  lifetimes: { attached() { this.setData({ list: this.data.items && this.data.items.length ? this.data.items : DEFAULT_ITEMS }); } },
  methods: { onTap(e) { this.triggerEvent('tap', { index: Number(e.currentTarget.dataset.index) }); } }
});
