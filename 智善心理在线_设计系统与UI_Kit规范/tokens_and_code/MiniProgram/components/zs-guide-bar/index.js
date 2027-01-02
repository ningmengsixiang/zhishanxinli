Component({
  properties: { question: { type: String, value: '第一次做心理咨询，我该准备什么？' } },
  methods: { onTap() { this.triggerEvent('tap'); } }
});
