Component({
  properties: { text: { type: String, value: '' }, selected: { type: Boolean, value: false }, value: { type: String, value: '' } },
  methods: { onTap() { this.triggerEvent('change', { selected: !this.data.selected, value: this.data.value }); } }
});
