Component({
  properties: {
    items: { type: Array, value: [] },
    current: { type: Number, value: 0 }
  },
  methods: {
    onTap(e) { this.triggerEvent('change', { index: Number(e.currentTarget.dataset.index) }); }
  }
});
