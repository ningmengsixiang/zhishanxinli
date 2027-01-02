Component({
  properties: {
    title: { type: String, value: '' },
    showBack: { type: Boolean, value: true },
    rightText: { type: String, value: '' },
    background: { type: String, value: 'transparent' },
    placeholder: { type: Boolean, value: true }
  },
  data: { statusBarHeight: 20, navHeight: 44, rightSpace: 12 },
  lifetimes: {
    attached() {
      try {
        const win = wx.getWindowInfo ? wx.getWindowInfo() : wx.getSystemInfoSync();
        const menu = wx.getMenuButtonBoundingClientRect ? wx.getMenuButtonBoundingClientRect() : null;
        const statusBarHeight = win.statusBarHeight || 20;
        const navHeight = menu && menu.height ? Math.max(44, (menu.top - statusBarHeight) * 2 + menu.height) : 44;
        const rightSpace = menu && menu.left ? Math.max(12, win.windowWidth - menu.left + 8) : 12;
        this.setData({ statusBarHeight, navHeight, rightSpace });
      } catch (e) {}
    }
  },
  methods: {
    onBack() { this.triggerEvent('back'); },
    onRight() { this.triggerEvent('right'); }
  }
});
