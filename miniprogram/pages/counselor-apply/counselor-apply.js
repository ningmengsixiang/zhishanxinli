const { get } = require('../../utils/request');

const TYPE_META = {
  REAL_NAME: { sub: '身份认证/活体认证', icon: '/assets/icons/cert-realname.png' },
  PUBLIC_WELFARE: { sub: '学历/证书等职业资格', icon: '/assets/icons/cert-welfare.png' },
  LISTENER: { sub: '学历/证书等执业资格', icon: '/assets/icons/cert-listener.png' },
  COUNSELOR: { sub: '证书等执业资格', icon: '/assets/icons/cert-counselor.png' },
  SUPERVISOR: { sub: '证书等执业资格', icon: '/assets/icons/cert-supervisor.png' },
  PSYCHIATRIST: { sub: '证书等执业资格', icon: '/assets/icons/cert-psychiatrist.png' }
};

const ORDER = ['REAL_NAME', 'PUBLIC_WELFARE', 'LISTENER', 'COUNSELOR', 'SUPERVISOR', 'PSYCHIATRIST'];

const STATUS_VIEW = {
  APPROVED: { cta: '已认证', tone: 'done' },
  PENDING: { cta: '审核中', tone: 'pending' },
  REJECTED: { cta: '重新认证', tone: 'action' },
  NONE: { cta: '去认证', tone: 'action' }
};

Page({
  data: {
    loading: true,
    error: '',
    items: [],
    summary: {},
    canEnter: false
  },

  onShow() { this.loadCerts(); },

  async loadCerts() {
    this.setData({ loading: true, error: '' });
    try {
      const data = await get('/api/v1/app/counselor/certifications', {});
      const map = {};
      (data.certifications || []).forEach((c) => { map[c.type] = c; });
      const items = ORDER.map((type) => {
        const c = map[type] || { type, status: 'NONE' };
        const meta = TYPE_META[type] || { sub: '', icon: '' };
        const status = c.status || 'NONE';
        const view = STATUS_VIEW[status] || STATUS_VIEW.NONE;
        const sub = status === 'REJECTED' && c.rejectReason ? `${meta.sub} · 驳回原因：${c.rejectReason}` : meta.sub;
        return {
          type,
          label: c.label || type,
          sub,
          icon: meta.icon,
          status,
          cta: view.cta,
          tone: view.tone
        };
      });
      const summary = data.summary || {};
      this.setData({ loading: false, items, summary, canEnter: Boolean(summary.canReceiveDispatch) });
    } catch (e) {
      this.setData({ loading: false, error: e.message || '加载失败' });
    }
  },

  openCert(e) {
    const type = e.currentTarget.dataset.type;
    wx.navigateTo({ url: `/pages/counselor-cert-form/counselor-cert-form?type=${type}` });
  },

  goWorkbench() {
    wx.navigateTo({ url: '/pages/counselor-workbench/counselor-workbench' });
  }
});
