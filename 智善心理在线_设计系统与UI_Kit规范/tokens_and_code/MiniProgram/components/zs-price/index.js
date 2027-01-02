Component({
  properties: {
    amount: { type: String, value: '0' },
    suffix: { type: String, value: '起' },
    size: { type: String, value: 'md' },
    freeText: { type: String, value: '免费' }
  },
  data: { isFree: false },
  observers: { amount(v) { this.setData({ isFree: v === '0' || v === '0.00' }); } },
  lifetimes: { attached() { this.setData({ isFree: this.data.amount === '0' || this.data.amount === '0.00' }); } }
});
