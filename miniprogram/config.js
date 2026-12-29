/**
 * 本地调试配置。
 * 微信开发者工具模拟器：http://127.0.0.1:8080
 * 真机预览：把 BASE_URL 改为同一局域网内 Mac 的 IP，例如 http://192.168.1.20:8080
 */
module.exports = {
  BASE_URL: 'http://127.0.0.1:8080',
  PRIVACY_VERSION: '2026-12',
  // 仅本地联调使用：支付成功后由小程序直接调用本地支付回调模拟入账。
  // 对应后端默认 callback-secret=zhishan-local-pay-secret；上线前必须改为 false，并改由服务端回调。
  DEV_MOCK_PAY: true,
  DEV_PAY_SECRET: 'zhishan-local-pay-secret',
  CHANNEL: 'WECHAT'
};