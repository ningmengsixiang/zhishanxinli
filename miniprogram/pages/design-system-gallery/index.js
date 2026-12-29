Page({
  data: {
    keyword: '',
    selectedOption: 0,
    switchOn: true,
    tabIndex: 0,
    tabs: ['全部', '进行中', '已完成'],
    tabItems: [
      { text: '首页', glyph: '⌂' }, { text: '倾诉', glyph: '☎' }, { text: '咨询', glyph: '♥' },
      { text: '消息', glyph: '✉' }, { text: '我的', glyph: '◉' }
    ],
    counselor: {
      id: 'c1', name: '李明', credential: '国家二级心理咨询师', hours: '3500小时', reviews: '1268',
      tags: ['焦虑抑郁', '婚恋情感'], city: '杭州', price: '299'
    },
    listener: {
      id: 'l1', name: '小暖', signature: '暖心倾听', responseRate: '99%', services: '3200',
      rating: '4.9', intro: '用温和与耐心陪你梳理情绪，找到内心的力量。', price: '39', duration: '30分钟'
    },
    order: {
      orderNo: 'ZS202612290001', status: '待支付', statusType: 'warning', title: '心理咨询 · 50 分钟',
      detail: '咨询师：李明    时间：12-29 19:00', price: '299',
      actions: [{ key: 'cancel', label: '取消订单' }, { key: 'pay', label: '去支付', primary: true }]
    }
  },
  onBack() { wx.navigateBack({ delta: 1 }); },
  onKeywordInput(e) { this.setData({ keyword: e.detail.value }); },
  onOptionChange(e) { this.setData({ selectedOption: e.detail.selected ? e.detail.value : '' }); },
  onSwitchChange(e) { this.setData({ switchOn: e.detail.value }); },
  onTabChange(e) { this.setData({ tabIndex: e.detail.index }); },
  noop() {}
});
