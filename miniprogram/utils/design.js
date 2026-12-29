const fmt = require('./format');

const COUNSELOR_PORTRAITS = [
  '/assets/design/counselor-1.jpg',
  '/assets/design/counselor-2.jpg',
  '/assets/design/listener-2.jpg',
  '/assets/design/listener-1.jpg',
  '/assets/design/listener-3.jpg'
];

const LISTENER_PORTRAITS = [
  '/assets/design/listener-1.jpg',
  '/assets/design/listener-2.jpg',
  '/assets/design/listener-3.jpg'
];

function pick(list, seed) {
  const index = Math.abs(Number(seed) || 0) % list.length;
  return list[index];
}

function counselorAvatar(url, seed) {
  return fmt.assetUrl(url) || pick(COUNSELOR_PORTRAITS, seed);
}

function listenerAvatar(url, seed) {
  return fmt.assetUrl(url) || pick(LISTENER_PORTRAITS, seed);
}

function counselorCard(c, index) {
  const specialties = c.specialties || [];
  const titleTags = c.titleTags || [];
  const credential = titleTags.length ? titleTags.slice(0, 2).join(' ｜ ') : '专业心理咨询师 ｜ 严选认证';
  const city = [c.city, c.district].filter(Boolean).join('-') || '线上咨询';
  const years = c.yearsExp || '多年';
  const services = c.serviceCount !== null && c.serviceCount !== undefined ? c.serviceCount : 0;
  const rating = c.rating !== null && c.rating !== undefined ? Number(c.rating).toFixed(1) : '暂无';
  const avail = c.availability || {};
  let stripLeft = avail.nextSlotText || (avail.bookable ? '今日可约' : '预约咨询');
  if (stripLeft === '暂无可约时间') stripLeft = '查看排期';
  return {
    id: c.id,
    name: c.name || '专业咨询师',
    avatarUrl: counselorAvatar(c.avatar, (Number(c.id) || index || 0)),
    initial: fmt.initial(c.name),
    auditLabel: c.auditBadgeYear ? `${c.auditBadgeYear}年审` : '年审通过',
    credentialText: credential,
    metricsText: `${years}经验 ｜ ${services}条口碑 ｜ ${rating}评分`,
    tags: specialties.slice(0, 3).length ? specialties.slice(0, 3) : ['情绪压力', '个人成长'],
    locationText: city,
    priceText: fmt.price(c.priceFromCent !== undefined ? c.priceFromCent : c.priceCent),
    stripLeft,
    stripRight: avail.bookable === false ? '看排期' : '可约'
  };
}

function listenerCard(c, index) {
  const specialties = c.specialties || [];
  const ageText = c.ageRange && c.ageRange !== 'UNKNOWN' ? c.ageRange.replace(/^AGE_/, '').replace(/_/g, '-') : '';
  const infoParts = [c.city, ageText, c.education].concat(specialties.slice(0, 6)).filter(Boolean);
  const isOnline = c.workStatus === 'ONLINE';
  const titleTags = c.titleTags || [];
  return {
    id: c.counselorId || c.id,
    name: c.name || '倾听师',
    avatarUrl: listenerAvatar(c.avatar, (Number(c.counselorId || c.id) || index || 0)),
    initial: fmt.initial(c.name),
    statusLabel: c.workStatusLabel || (isOnline ? '在线' : '忙碌中'),
    statusTone: isOnline ? 'online' : 'busy',
    signature: titleTags[0] || c.signature || '成为你自己的那道光',
    responseRateText: c.responseRate !== null && c.responseRate !== undefined ? `${c.responseRate}%` : '100%',
    serviceCountText: c.serviceCount !== null && c.serviceCount !== undefined ? `${c.serviceCount}` : '0',
    ratingText: c.rating !== null && c.rating !== undefined ? Number(c.rating).toFixed(1) : '暂无',
    infoText: infoParts.join(' ｜ ') || '专业倾听 ｜ 温暖陪伴',
    priceText: fmt.price(c.priceCent !== undefined ? c.priceCent : c.priceFromCent),
    priceSuffix: c.durationMin ? `/${c.durationMin}分钟` : '/25分钟',
    isFree: Number(c.priceCent || c.priceFromCent || 0) === 0,
    canCall: c.canInitiate !== false && isOnline
  };
}

module.exports = {
  counselorAvatar,
  listenerAvatar,
  counselorCard,
  listenerCard
};