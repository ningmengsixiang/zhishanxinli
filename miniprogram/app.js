App({
  globalData: {
    user: null,
    pendingRoute: null
  },
  onLaunch() {
    const user = wx.getStorageSync('zs_user');
    if (user) this.globalData.user = user;
  }
});