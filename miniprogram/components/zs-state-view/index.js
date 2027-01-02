const META = {
  loading: { icon: '', title: '正在加载内容…' },
  empty: { icon: '○', title: '暂无内容' },
  error: { icon: '!', title: '加载失败，请检查网络后重试' },
  forbidden: { icon: '🔒', title: '暂无权限查看该内容' },
  submitting: { icon: '⋯', title: '提交中…' },
  success: { icon: '✓', title: '操作成功' },
  readonly: { icon: '◉', title: '当前为只读状态' }
};
Component({
  properties: {
    kind: { type: String, value: 'empty' },
    message: { type: String, value: '' },
    actionText: { type: String, value: '' }
  },
  data: { icon: '', title: '' },
  observers: { kind(kind) { const meta = META[kind] || META.empty; this.setData({ icon: meta.icon, title: meta.title }); } },
  lifetimes: { attached() { const meta = META[this.data.kind] || META.empty; this.setData({ icon: meta.icon, title: meta.title }); } },
  methods: { onAction() { this.triggerEvent('action'); } }
});
