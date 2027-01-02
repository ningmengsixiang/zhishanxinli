Component({
  properties: {
    value: { type: String, value: '' },
    placeholder: { type: String, value: '搜索咨询师、倾诉师、内容' },
    surface: { type: String, value: 'standard' }
  },
  methods: {
    onInput(e) { this.triggerEvent('input', { value: e.detail.value }); },
    onConfirm(e) { this.triggerEvent('search', { value: e.detail.value }); },
    onClear() { this.triggerEvent('input', { value: '' }); this.triggerEvent('clear'); }
  }
});
