const config = require('../config');

function buildQuery(params) {
  if (!params) return '';
  const parts = [];
  Object.keys(params).forEach((key) => {
    const value = params[key];
    if (value === undefined || value === null || value === '') return;
    parts.push(`${encodeURIComponent(key)}=${encodeURIComponent(value)}`);
  });
  return parts.length ? `?${parts.join('&')}` : '';
}

function request(method, url, data, options = {}) {
  const token = wx.getStorageSync('zs_token');
  const header = Object.assign({ 'Content-Type': 'application/json' }, options.header || {});
  if (options.auth !== false && token) {
    header.Authorization = `Bearer ${token}`;
  }
  const query = method === 'GET' ? buildQuery(data) : '';
  return new Promise((resolve, reject) => {
    wx.request({
      url: `${config.BASE_URL}${url}${query}`,
      method,
      data: method === 'GET' ? undefined : (data || {}),
      header,
      timeout: options.timeout || 15000,
      success(res) {
        const body = res.data || {};
        if (res.statusCode >= 200 && res.statusCode < 300 && body.code === 0) {
          resolve(body.data);
          return;
        }
        const err = new Error(body.msg || `请求失败（${res.statusCode}）`);
        err.code = body.code;
        err.statusCode = res.statusCode;
        err.traceId = body.traceId;
        if (res.statusCode === 401 || body.code === 'AUTH_TOKEN_INVALID' || body.code === 'AUTH_TOKEN_EXPIRED') {
          wx.removeStorageSync('zs_token');
          wx.removeStorageSync('zs_user');
        }
        reject(err);
      },
      fail(e) {
        const err = new Error('网络连接失败，请确认本地后端已启动（默认 8080 端口）');
        err.detail = e;
        reject(err);
      }
    });
  });
}

function upload(url, filePath, options = {}) {
  const token = wx.getStorageSync('zs_token');
  return new Promise((resolve, reject) => {
    wx.uploadFile({
      url: `${config.BASE_URL}${url}`,
      filePath,
      name: options.name || 'file',
      header: token ? { Authorization: `Bearer ${token}` } : {},
      timeout: options.timeout || 30000,
      success(res) {
        let body = {};
        try { body = JSON.parse(res.data || '{}'); } catch (e) { body = {}; }
        if (res.statusCode >= 200 && res.statusCode < 300 && body.code === 0) {
          resolve(body.data);
          return;
        }
        const err = new Error(body.msg || `上传失败（${res.statusCode}）`);
        err.code = body.code;
        err.statusCode = res.statusCode;
        reject(err);
      },
      fail(e) {
        const err = new Error('图片上传失败，请检查网络连接');
        err.detail = e;
        reject(err);
      }
    });
  });
}

function showError(err, fallback = '操作失败，请稍后重试') {
  const message = (err && err.message) || fallback;
  wx.showToast({ title: message.length > 26 ? `${message.slice(0, 26)}…` : message, icon: 'none', duration: 2400 });
}

function idempotencyKey(prefix = 'mp') {
  return `${prefix}-${Date.now()}-${Math.random().toString(36).slice(2, 10)}`;
}

module.exports = {
  get: (url, params, options) => request('GET', url, params, options),
  post: (url, data, options) => request('POST', url, data, options),
  patch: (url, data, options) => request('PATCH', url, data, options),
  del: (url, data, options) => request('DELETE', url, data, options),
  upload,
  showError,
  idempotencyKey,
  BASE_URL: config.BASE_URL
};