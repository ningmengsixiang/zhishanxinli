/**
 * 智善心理运营管理端 API 客户端（/admin/*）。
 * 与 RuoYi 系统账号隔离：独立 adminToken（Bearer），不走 Vben 默认请求拦截器。
 */
export interface AdminProfile {
  adminId: number;
  createdAt?: string;
  displayName: string;
  lastLoginAt?: string;
  locked?: boolean;
  loginName: string;
  permissions: string[];
  roleCode: string;
  roleName: string;
  status: string;
  updatedAt?: string;
}

export interface AdminMenu {
  [key: string]: unknown;
}

export interface AdminLoginResult {
  admin: AdminProfile;
  adminToken: string;
  menus: string[];
}

export type AdminRow = Record<string, any>;

const API_BASE = (import.meta.env.VITE_GLOB_API_URL || '/api').replace(
  /\/+$/,
  '',
);
const TOKEN_KEY = 'zhishan-admin-token';
const PROFILE_KEY = 'zhishan-admin-profile';

export function getAdminToken(): string {
  return localStorage.getItem(TOKEN_KEY) || '';
}

export function getStoredAdmin(): AdminProfile | null {
  const raw = localStorage.getItem(PROFILE_KEY);
  if (!raw) return null;
  try {
    return JSON.parse(raw) as AdminProfile;
  } catch {
    return null;
  }
}

export function saveAdminSession(token: string, admin: AdminProfile) {
  localStorage.setItem(TOKEN_KEY, token);
  localStorage.setItem(PROFILE_KEY, JSON.stringify(admin));
}

export function clearAdminSession() {
  localStorage.removeItem(TOKEN_KEY);
  localStorage.removeItem(PROFILE_KEY);
}

export function hasAdminPermission(
  admin: AdminProfile | null,
  permission?: string,
) {
  if (!permission) return true;
  if (!admin) return false;
  return (
    admin.permissions.includes('*') || admin.permissions.includes(permission)
  );
}

export function buildQuery(params: Record<string, unknown> = {}) {
  const query = new URLSearchParams();
  for (const [key, value] of Object.entries(params)) {
    if (value === undefined || value === null || value === '') continue;
    query.set(key, String(value));
  }
  const text = query.toString();
  return text ? `?${text}` : '';
}

async function adminRequest<T = AdminRow>(
  path: string,
  options: { body?: unknown; method?: string } = {},
): Promise<T> {
  const token = getAdminToken();
  const headers: Record<string, string> = { Accept: 'application/json' };
  if (token) headers.Authorization = `Bearer ${token}`;
  if (options.body !== undefined) headers['Content-Type'] = 'application/json';
  const response = await fetch(`${API_BASE}${path}`, {
    body: options.body === undefined ? undefined : JSON.stringify(options.body),
    headers,
    method: options.method || 'GET',
  });
  let envelope: AdminRow;
  try {
    envelope = (await response.json()) as AdminRow;
  } catch {
    throw new Error(`请求失败（HTTP ${response.status}）`);
  }
  if (!response.ok || (envelope.code !== 0 && envelope.code !== 200)) {
    if (response.status === 401 || response.status === 403) {
      const message = String(envelope.msg || '登录已失效，请重新登录');
      if (message.includes('登录') || response.status === 401) {
        clearAdminSession();
      }
      throw new Error(message);
    }
    throw new Error(
      String(envelope.msg || `请求失败（HTTP ${response.status}）`),
    );
  }
  return envelope.data as T;
}

// ------------------------------------------------------------------ 认证
export function adminLogin(body: {
  captcha: string;
  loginName: string;
  password: string;
}) {
  return adminRequest<AdminLoginResult>('/admin/auth/login', {
    body,
    method: 'POST',
  });
}
export function adminMe() {
  return adminRequest<{ admin: AdminProfile; menus: string[] }>(
    '/admin/auth/me',
  );
}
export function adminLogout() {
  return adminRequest('/admin/auth/logout', { body: {}, method: 'POST' });
}

// ------------------------------------------------------------------ 工作台/看板
export function getDashboard(params: Record<string, unknown> = {}) {
  return adminRequest<AdminRow>(`/admin/dashboard${buildQuery(params)}`);
}

// ------------------------------------------------------------------ 账号与权限
export function listAdmins(cursor?: string) {
  return adminRequest<AdminRow>(`/admin/admins${buildQuery({ cursor })}`);
}
export function createAdmin(body: AdminRow) {
  return adminRequest('/admin/admins', { body, method: 'POST' });
}
export function updateAdminStatus(id: number, body: AdminRow) {
  return adminRequest(`/admin/admins/${id}/status`, { body, method: 'POST' });
}
export function listRoles(cursor?: string) {
  return adminRequest<AdminRow>(`/admin/roles${buildQuery({ cursor })}`);
}
export function createRole(body: AdminRow) {
  return adminRequest('/admin/roles', { body, method: 'POST' });
}
export function updateRolePermissions(id: number, body: AdminRow) {
  return adminRequest(`/admin/roles/${id}/permissions`, {
    body,
    method: 'PUT',
  });
}
export function listAuditLogs(params: Record<string, unknown> = {}) {
  return adminRequest<AdminRow>(`/admin/audit-logs${buildQuery(params)}`);
}

// ------------------------------------------------------------------ 用户/咨询师
export function listUsers(params: Record<string, unknown> = {}) {
  return adminRequest<AdminRow>(`/admin/users${buildQuery(params)}`);
}
export function getUserDetail(id: number) {
  return adminRequest<AdminRow>(`/admin/users/${id}`);
}
export function updateUserStatus(id: number, body: AdminRow) {
  return adminRequest(`/admin/users/${id}/status`, { body, method: 'POST' });
}
export function listCounselors(params: Record<string, unknown> = {}) {
  return adminRequest<AdminRow>(`/admin/counselors${buildQuery(params)}`);
}
export function getCounselorDetail(id: number) {
  return adminRequest<AdminRow>(`/admin/counselors/${id}`);
}
export function restrictCounselor(id: number, body: AdminRow) {
  return adminRequest(`/admin/counselors/${id}/restrict`, {
    body,
    method: 'POST',
  });
}

// ------------------------------------------------------------------ 审核
export function listReviews(params: Record<string, unknown> = {}) {
  return adminRequest<AdminRow>(`/admin/reviews${buildQuery(params)}`);
}
export function getReviewDetail(id: string) {
  return adminRequest<AdminRow>(`/admin/reviews/${encodeURIComponent(id)}`);
}
export function reviewDecision(id: string, body: AdminRow) {
  return adminRequest(`/admin/reviews/${encodeURIComponent(id)}/decision`, {
    body,
    method: 'POST',
  });
}

// ------------------------------------------------------------------ 内容与运营位
export function forceOffShelf(productId: number, body: AdminRow) {
  return adminRequest(`/admin/products/${productId}/force-off-shelf`, {
    body,
    method: 'POST',
  });
}
export function listHomeSlots(cursor?: string) {
  return adminRequest<AdminRow>(`/admin/home-slots${buildQuery({ cursor })}`);
}
export function updateHomeSlot(id: number, body: AdminRow) {
  return adminRequest(`/admin/home-slots/${id}`, { body, method: 'PUT' });
}
export function listContents(params: Record<string, unknown> = {}) {
  return adminRequest<AdminRow>(`/admin/contents${buildQuery(params)}`);
}
export function updateContentStatus(id: number, body: AdminRow) {
  return adminRequest(`/admin/contents/${id}/status`, { body, method: 'POST' });
}
export function listAssessments(params: Record<string, unknown> = {}) {
  return adminRequest<AdminRow>(`/admin/assessments${buildQuery(params)}`);
}
export function updateAssessmentStatus(id: number, body: AdminRow) {
  return adminRequest(`/admin/assessments/${id}/status`, {
    body,
    method: 'POST',
  });
}

// ------------------------------------------------------------------ 订单/退款/派单
export function listOrders(params: Record<string, unknown> = {}) {
  return adminRequest<AdminRow>(`/admin/orders${buildQuery(params)}`);
}
export function getOrderDetail(id: string) {
  return adminRequest<AdminRow>(`/admin/orders/${encodeURIComponent(id)}`);
}
export function createRefund(body: AdminRow) {
  return adminRequest('/admin/refunds', { body, method: 'POST' });
}
export function reviewRefund(id: number, body: AdminRow) {
  return adminRequest(`/admin/refunds/${id}/review`, { body, method: 'POST' });
}
export function listDispatchRecords(params: Record<string, unknown> = {}) {
  return adminRequest<AdminRow>(`/admin/dispatch-records${buildQuery(params)}`);
}

export function listListeningPackages(params: Record<string, unknown> = {}) {
  return adminRequest<AdminRow>(`/admin/listening-packages${buildQuery(params)}`);
}
export function updateListeningPackageStatus(id: number, body: AdminRow) {
  return adminRequest(`/admin/listening-packages/${id}/status`, { body, method: 'POST' });
}

// ------------------------------------------------------------------ 工单与会话调阅
export function listTickets(params: Record<string, unknown> = {}) {
  return adminRequest<AdminRow>(`/admin/tickets${buildQuery(params)}`);
}
export function ticketAction(id: string, body: AdminRow) {
  return adminRequest(`/admin/tickets/${encodeURIComponent(id)}/actions`, {
    body,
    method: 'POST',
  });
}
export function createConversationAccess(body: AdminRow) {
  return adminRequest('/admin/conversation-access', { body, method: 'POST' });
}
export function reviewConversationAccess(id: string, body: AdminRow) {
  return adminRequest(
    `/admin/conversation-access/${encodeURIComponent(id)}/review`,
    {
      body,
      method: 'POST',
    },
  );
}
export function getConversationMessages(
  conversationId: string,
  requestId: string,
) {
  return adminRequest<AdminRow>(
    `/admin/conversations/${encodeURIComponent(conversationId)}/messages${buildQuery({ requestId })}`,
  );
}

// ------------------------------------------------------------------ 财务
export function listWithdrawals(params: Record<string, unknown> = {}) {
  return adminRequest<AdminRow>(`/admin/withdrawals${buildQuery(params)}`);
}
export function getWithdrawalDetail(id: string) {
  return adminRequest<AdminRow>(`/admin/withdrawals/${encodeURIComponent(id)}`);
}
export function reviewWithdrawal(id: string, body: AdminRow) {
  return adminRequest(`/admin/withdrawals/${encodeURIComponent(id)}/review`, {
    body,
    method: 'POST',
  });
}
export function getReconciliation(params: Record<string, unknown> = {}) {
  return adminRequest<AdminRow>(
    `/admin/finance/reconciliation${buildQuery(params)}`,
  );
}
export function createExport(body: AdminRow) {
  return adminRequest<AdminRow>('/admin/exports', { body, method: 'POST' });
}

// ------------------------------------------------------------------ 系统配置
export function getConfigs() {
  return adminRequest<AdminRow>('/admin/configs');
}
export function saveConfigDraft(id: string, body: AdminRow) {
  return adminRequest(`/admin/configs/${encodeURIComponent(id)}`, {
    body,
    method: 'PUT',
  });
}
export function publishConfig(id: string, body: AdminRow) {
  return adminRequest(`/admin/configs/${encodeURIComponent(id)}/publish`, {
    body,
    method: 'POST',
  });
}
export function rollbackConfig(id: string, body: AdminRow) {
  return adminRequest(`/admin/configs/${encodeURIComponent(id)}/rollback`, {
    body,
    method: 'POST',
  });
}
