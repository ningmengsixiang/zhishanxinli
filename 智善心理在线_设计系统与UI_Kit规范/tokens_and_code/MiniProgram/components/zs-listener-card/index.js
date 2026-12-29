Component({
  properties: { item: { type: Object, value: {} } },
  data: { initial: '' },
  observers: { item(v) { this.setData({ initial: v && v.name ? String(v.name).slice(0, 1) : '' }); } },
  lifetimes: { attached() { const v = this.data.item; this.setData({ initial: v && v.name ? String(v.name).slice(0, 1) : '' }); } },
  methods: {
    onTap() { this.triggerEvent('tap', { id: this.data.item.id || '' }); },
    onCall() { this.triggerEvent('call', { id: this.data.item.id || '' }); }
  }
});
