Component({
  properties: {
    label: { type: String, value: '' },
    placeholder: { type: String, value: '' },
    value: { type: String, value: '' },
    required: { type: Boolean, value: false },
    error: { type: String, value: '' },
    password: { type: Boolean, value: false },
    type: { type: String, value: 'text' },
    maxlength: { type: Number, value: 140 }
  },
  methods: {
    onInput(e) { this.triggerEvent('input', { value: e.detail.value }); },
    onFocus() { this.triggerEvent('focus'); },
    onBlur(e) { this.triggerEvent('blur', { value: e.detail.value }); }
  }
});
