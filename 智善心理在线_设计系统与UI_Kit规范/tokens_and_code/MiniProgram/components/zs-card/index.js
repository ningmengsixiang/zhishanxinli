Component({
  properties: {
    padded: { type: Boolean, value: true },
    tappable: { type: Boolean, value: false }
  },
  methods: { onTap() { if (this.data.tappable) this.triggerEvent('tap'); } }
});
