Component({
  properties: { items: { type: Array, value: ['全部', '进行中', '已完成'] }, current: { type: Number, value: 0 } },
  methods: { onTap(e) { this.triggerEvent('change', { index: Number(e.currentTarget.dataset.index) }); } }
});
