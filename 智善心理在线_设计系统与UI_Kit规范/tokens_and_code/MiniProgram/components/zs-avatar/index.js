Component({
  properties: {
    name: { type: String, value: '' },
    src: { type: String, value: '' },
    size: { type: Number, value: 88 },
    status: { type: String, value: 'none' }
  },
  data: { initial: '' },
  observers: { name(v) { this.setData({ initial: v ? String(v).slice(0, 1) : '' }); } },
  lifetimes: { attached() { this.setData({ initial: this.data.name ? String(this.data.name).slice(0, 1) : '' }); } }
});
