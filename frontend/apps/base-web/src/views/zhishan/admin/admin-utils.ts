import type { AdminRow } from '#/api/zhishan-admin';

export type TagSemantic =
  | 'attention'
  | 'info'
  | 'neutral'
  | 'positive'
  | 'risk'
  | 'special';

const STATUS_MAP: Record<string, { label: string; semantic: TagSemantic }> = {
  ACTIVE: { label: '正常', semantic: 'positive' },
  APPROVED: { label: '已通过', semantic: 'positive' },
  CLOSED: { label: '已关闭', semantic: 'neutral' },
  COMPLETED: { label: '已完成', semantic: 'positive' },
  DISABLED: { label: '已禁用', semantic: 'neutral' },
  DRAFT: { label: '草稿', semantic: 'info' },
  FROZEN: { label: '已冻结', semantic: 'risk' },
  OFFLINE: { label: '已下架', semantic: 'neutral' },
  OPEN: { label: '待处理', semantic: 'attention' },
  OVERDUE: { label: '已超时', semantic: 'risk' },
  PENDING: { label: '待审核', semantic: 'attention' },
  PENDING_REVIEW: { label: '待审核', semantic: 'attention' },
  PROCESSING: { label: '处理中', semantic: 'info' },
  PUBLISHED: { label: '已发布', semantic: 'positive' },
  REJECTED: { label: '已驳回', semantic: 'risk' },
  RESOLVED: { label: '已解决', semantic: 'positive' },
  RESTRICTED: { label: '已限制接单', semantic: 'attention' },
  URGENT: { label: '临近超时', semantic: 'attention' },
};

export function statusTag(
  row: AdminRow,
  statusKey = 'status',
  labelKey = 'statusLabel',
) {
  const key = String(row?.[statusKey] || '').toUpperCase();
  const mapped = STATUS_MAP[key];
  return {
    label: String(row?.[labelKey] || mapped?.label || key || '—'),
    semantic: mapped?.semantic || ('neutral' as TagSemantic),
  };
}

export function tagByKey(key: string, label?: string) {
  const upper = String(key || '').toUpperCase();
  const mapped = STATUS_MAP[upper];
  return {
    label: label || mapped?.label || upper || '—',
    semantic: mapped?.semantic || ('neutral' as TagSemantic),
  };
}

export function centsToYuan(value: unknown) {
  const cents = Number(value ?? 0);
  if (Number.isNaN(cents)) return '0.00';
  return (cents / 100).toFixed(2);
}

export function yuanText(row: AdminRow, centsKey: string, yuanKey?: string) {
  if (yuanKey && row?.[yuanKey] !== undefined && row?.[yuanKey] !== null) {
    return `¥${row[yuanKey]}`;
  }
  return `¥${centsToYuan(row?.[centsKey])}`;
}

export function formatTime(value: unknown) {
  if (!value) return '—';
  const text = String(value);
  return text
    .replace('T', ' ')
    .replace(/\.\d+.*$/, '')
    .replace(/\+08:00$/, '');
}

export function text(value: unknown, fallback = '—') {
  if (value === null || value === undefined || value === '') return fallback;
  return String(value);
}

export function parseJson(value: unknown) {
  if (!value) return null;
  if (typeof value === 'object') return value as AdminRow;
  try {
    return JSON.parse(String(value)) as AdminRow;
  } catch {
    return null;
  }
}

export function listOf(value: unknown): AdminRow[] {
  return Array.isArray(value) ? (value as AdminRow[]) : [];
}
