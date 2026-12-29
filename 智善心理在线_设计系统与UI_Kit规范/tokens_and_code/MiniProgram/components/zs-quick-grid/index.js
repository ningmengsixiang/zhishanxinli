const DEFAULT_ITEMS = [
  { title: '我的预约', glyph: '◷', bg: '#FFF7F1', color: '#FF883D' },
  { title: '我的订单', glyph: '▤', bg: '#F1F6FF', color: '#4A90E2' },
  { title: '心理测评', glyph: '✎', bg: '#F3F0FF', color: '#9387FF' },
  { title: '倾诉记录', glyph: '☎', bg: '#FFF5E8', color: '#FF9F43' },
  { title: '优惠券', glyph: '◈', bg: '#FFF0F4', color: '#FF6EB4' },
  { title: '我的收藏', glyph: '☆', bg: '#EAF9EE', color: '#34C759' },
  { title: '帮助中心', glyph: '?', bg: '#F7F7F7', color: '#666666' },
  { title: '意见反馈', glyph: '✉', bg: '#FFF7F1', color: '#E3782E' }
];
Component({
  properties: { items: { type: Array, value: [] } },
  data: { list: DEFAULT_ITEMS },
  observers: { items(v) { this.setData({ list: v && v.length ? v : DEFAULT_ITEMS }); } },
  lifetimes: { attached() { this.setData({ list: this.data.items && this.data.items.length ? this.data.items : DEFAULT_ITEMS }); } },
  methods: { onTap(e) { this.triggerEvent('tap', { index: Number(e.currentTarget.dataset.index) }); } }
});
