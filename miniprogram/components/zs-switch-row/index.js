Component({
  properties: {
    title: { type: String, value: '' },
    subtitle: { type: String, value: '' },
    checked: { type: Boolean, value: false }
  },
  methods: {
    onChange(e) { this.triggerEvent('change', { value: !!e.detail.value }); },
    onToggle() { this.triggerEvent('change', { value: !this.data.checked }); }
  }
});
