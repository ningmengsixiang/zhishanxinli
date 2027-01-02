Component({
  properties: {
    order: { type: Object, value: { orderNo: 'ZS202612290001', status: '待支付', statusType: 'warning', title: '心理咨询 · 50 分钟', detail: '咨询师：李明    时间：12-29 19:00', price: '299', actions: [{ key: 'cancel', label: '取消订单' }, { key: 'pay', label: '去支付', primary: true }] } }
  },
  methods: {
    onTap() { this.triggerEvent('tap', { orderNo: this.data.order.orderNo || '' }); },
    onAction(e) { this.triggerEvent('action', { key: e.currentTarget.dataset.key, orderNo: this.data.order.orderNo || '' }); }
  }
});
