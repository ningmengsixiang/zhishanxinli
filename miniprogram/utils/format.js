function price(cents) {
  if (cents === null || cents === undefined) return '--';
  const n = Number(cents);
  if (Number.isNaN(n)) return '--';
  if (n % 100 === 0) return String(n / 100);
  return (n / 100).toFixed(2);
}

function pricePair(cents) {
  const value = price(cents);
  const parts = String(value).split('.');
  return { integer: parts[0], decimal: parts[1] ? `.${parts[1]}` : '' };
}

function isFree(cents) {
  return Number(cents || 0) === 0;
}

function assetUrl(url) {
  if (!url) return '';
  if (/cdn\.zhishan\.example|cdn\.example\.com|example\.com/.test(url)) return '';
  return url;
}

function initial(name) {
  if (!name) return '善';
  return String(name).trim().slice(0, 1);
}

function formatDateTime(value) {
  if (!value) return '';
  const text = String(value);
  if (text.length >= 16) return text.slice(0, 16).replace('T', ' ');
  return text;
}

function formatShortDate(value) {
  const s = formatDateTime(value);
  return s.length >= 16 ? s.slice(5) : s;
}

function formatTime(value) {
  const s = formatDateTime(value);
  return s.length >= 16 ? s.slice(11, 16) : '';
}

function formatMoney(cents) {
  return `¥${price(cents)}`;
}

const ORDER_STATUS = {
  PENDING_PAY: '待付款',
  PENDING_CONFIRM: '待确认',
  PENDING_CONSULT: '待咨询',
  PENDING_SERVE: '待服务',
  SERVING: '服务中',
  PENDING_EVALUATE: '待评价',
  COMPLETED: '已完成',
  CANCELED: '已取消',
  REFUNDED: '已退款'
};

const SERVICE_MODE = {
  VIDEO: '视频咨询',
  VOICE: '语音咨询',
  AUDIO: '语音咨询',
  TEXT: '文字咨询',
  ONSITE: '线下面询'
};

const CONTENT_TONE = {
  ARTICLE: { bg: 'linear-gradient(135deg,#FFE6D5,#FFD1AE)', label: '文章' },
  VIDEO: { bg: 'linear-gradient(135deg,#E8E4FF,#CEC6FF)', label: '视频' },
  AUDIO: { bg: 'linear-gradient(135deg,#DDF3E4,#BFE7CC)', label: '音频' },
  COURSE: { bg: 'linear-gradient(135deg,#DDEEFF,#BBD9FF)', label: '课程' },
  MEDITATION: { bg: 'linear-gradient(135deg,#FFE3EE,#FFC6DC)', label: '冥想' }
};

function contentTone(type) {
  return CONTENT_TONE[type] || { bg: 'linear-gradient(135deg,#FFE6D5,#FFD1AE)', label: '内容' };
}

function statusLabel(status, fallback) {
  return ORDER_STATUS[status] || fallback || status || '';
}

module.exports = {
  price,
  pricePair,
  isFree,
  assetUrl,
  initial,
  formatDateTime,
  formatShortDate,
  formatTime,
  formatMoney,
  statusLabel,
  contentTone,
  ORDER_STATUS,
  SERVICE_MODE
};