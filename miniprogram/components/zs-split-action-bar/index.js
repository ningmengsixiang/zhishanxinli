Component({
  properties: { leftText: { type: String, value: '' }, rightText: { type: String, value: '立即预约' } },
  methods: {
    onLeft() { this.triggerEvent('left'); },
    onRight() { this.triggerEvent('right'); }
  }
});
