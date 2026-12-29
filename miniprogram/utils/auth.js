function getToken() {
  return wx.getStorageSync('zs_token') || '';
}

function getUser() {
  return wx.getStorageSync('zs_user') || null;
}

function setSession(data) {
  if (data && (data.token || data.accessToken)) {
    wx.setStorageSync('zs_token', data.token || data.accessToken);
  }
  if (data && data.user) {
    wx.setStorageSync('zs_user', data.user);
    const app = getApp();
    if (app) app.globalData.user = data.user;
  }
}

function clearSession() {
  wx.removeStorageSync('zs_token');
  wx.removeStorageSync('zs_user');
  const app = getApp();
  if (app) app.globalData.user = null;
}

function isLoggedIn() {
  return Boolean(getToken());
}

function ensureLogin() {
  if (isLoggedIn()) return true;
  wx.navigateTo({ url: '/pages/login/login' });
  return false;
}

module.exports = { getToken, getUser, setSession, clearSession, isLoggedIn, ensureLogin };