Component({
  properties: {
    title: { type: String, value: '咨询师数据' },
    icon: { type: String, value: '' },
    iconImage: { type: String, value: '' },
    theme: { type: String, value: 'blue' },
    metrics: { type: Array, value: [
      { value: '128', title: '服务人次', subtitle: '本月 +12' },
      { value: '4.9', title: '综合评分', subtitle: '共 86 条' },
      { value: '¥3,280', title: '本月收益', subtitle: '待结算 ¥860' }
    ] }
  }
});
