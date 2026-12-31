import type { RouteRecordRaw } from 'vue-router';

import { LOGIN_PATH } from '@vben/constants';
import { preferences } from '@vben/preferences';

import { $t } from '#/locales';

const BasicLayout = () => import('#/layouts/basic.vue');
const AuthPageLayout = () => import('#/layouts/auth.vue');
/** 全局404页面 */
const fallbackNotFoundRoute: RouteRecordRaw = {
  component: () => import('#/views/_core/fallback/not-found.vue'),
  meta: {
    hideInBreadcrumb: true,
    hideInMenu: true,
    hideInTab: true,
    title: '404',
  },
  name: 'FallbackNotFound',
  path: '/:path(.*)*',
};

/** 基本路由，这些路由是必须存在的 */
const coreRoutes: RouteRecordRaw[] = [
  {
    path: '/zhishan-admin/login',
    name: 'ZhishanAdminLogin',
    component: () => import('#/views/zhishan/admin/Login.vue'),
    meta: {
      hideInMenu: true,
      hideInTab: true,
      title: '智善心理运营管理平台登录',
    },
  },
  {
    path: '/zhishan-admin',
    name: 'ZhishanAdmin',
    component: () => import('#/views/zhishan/admin/AdminShell.vue'),
    redirect: '/zhishan-admin/dashboard',
    meta: { hideInMenu: true, hideInTab: true, title: '智善心理运营管理平台' },
    children: [
      {
        path: 'dashboard',
        name: 'ZhishanAdminDashboard',
        component: () => import('#/views/zhishan/admin/Dashboard.vue'),
        meta: { hideInMenu: true, hideInTab: true, title: '工作台' },
      },
      {
        path: 'analytics',
        name: 'ZhishanAdminAnalytics',
        component: () => import('#/views/zhishan/admin/Analytics.vue'),
        meta: { hideInMenu: true, hideInTab: true, title: '数据看板' },
      },
      {
        path: 'accounts',
        name: 'ZhishanAdminAccounts',
        component: () => import('#/views/zhishan/admin/Accounts.vue'),
        meta: { hideInMenu: true, hideInTab: true, title: '账号与权限' },
      },
      {
        path: 'users',
        name: 'ZhishanAdminUsers',
        component: () => import('#/views/zhishan/admin/Users.vue'),
        meta: { hideInMenu: true, hideInTab: true, title: '用户管理' },
      },
      {
        path: 'counselors',
        name: 'ZhishanAdminCounselors',
        component: () => import('#/views/zhishan/admin/Counselors.vue'),
        meta: { hideInMenu: true, hideInTab: true, title: '咨询师管理' },
      },
      {
        path: 'reviews',
        name: 'ZhishanAdminReviews',
        component: () => import('#/views/zhishan/admin/Reviews.vue'),
        meta: { hideInMenu: true, hideInTab: true, title: '认证与资料审核' },
      },
      {
        path: 'product-review',
        name: 'ZhishanAdminProductReview',
        component: () => import('#/views/zhishan/admin/ProductReview.vue'),
        meta: { hideInMenu: true, hideInTab: true, title: '商品审核' },
      },
      {
        path: 'catalog',
        name: 'ZhishanAdminCatalog',
        component: () => import('#/views/zhishan/admin/Catalog.vue'),
        meta: { hideInMenu: true, hideInTab: true, title: '内容与运营位' },
      },
      {
        path: 'orders',
        name: 'ZhishanAdminOrders',
        component: () => import('#/views/zhishan/admin/Orders.vue'),
        meta: { hideInMenu: true, hideInTab: true, title: '订单管理' },
      },
      {
        path: 'dispatch',
        name: 'ZhishanAdminDispatch',
        component: () => import('#/views/zhishan/admin/Dispatch.vue'),
        meta: { hideInMenu: true, hideInTab: true, title: '派单监管' },
      },
      {
        path: 'listening-packages',
        name: 'ZhishanAdminListeningPackages',
        component: () => import('#/views/zhishan/admin/ListeningPackages.vue'),
        meta: { hideInMenu: true, hideInTab: true, title: '倾听服务包' },
      },
      {
        path: 'tickets',
        name: 'ZhishanAdminTickets',
        component: () => import('#/views/zhishan/admin/Tickets.vue'),
        meta: { hideInMenu: true, hideInTab: true, title: '投诉举报与工单' },
      },
      {
        path: 'finance',
        name: 'ZhishanAdminFinance',
        component: () => import('#/views/zhishan/admin/Finance.vue'),
        meta: { hideInMenu: true, hideInTab: true, title: '钱包与财务' },
      },
      {
        path: 'marketing',
        name: 'ZhishanAdminMarketing',
        component: () => import('#/views/zhishan/admin/Marketing.vue'),
        meta: { hideInMenu: true, hideInTab: true, title: '营销配置' },
      },
      {
        path: 'config',
        name: 'ZhishanAdminConfig',
        component: () => import('#/views/zhishan/admin/Config.vue'),
        meta: { hideInMenu: true, hideInTab: true, title: '系统配置' },
      },
      {
        path: 'audit',
        name: 'ZhishanAdminAudit',
        component: () => import('#/views/zhishan/admin/Audit.vue'),
        meta: { hideInMenu: true, hideInTab: true, title: '审计日志' },
      },
    ],
  },
  {
    path: '/zhishan-design-preview',
    name: 'ZhishanDesignPreview',
    component: () => import('#/views/zhishan/DesignPreview.vue'),
    meta: { hideInMenu: true, hideInTab: true, title: '智善心理设计验收页' },
  },
  {
    path: '/zhishan-admin-theme-preview',
    name: 'ZhishanAdminThemePreview',
    component: () => import('#/views/zhishan/AdminThemePreview.vue'),
    meta: {
      hideInMenu: true,
      hideInTab: true,
      title: '智善心理运营后台主题验收',
    },
  },
  {
    path: '/zhishan-pdd-walkthrough',
    name: 'ZhishanPddWalkthrough',
    component: () => import('#/views/zhishan/PddWalkthrough.vue'),
    meta: { hideInMenu: true, hideInTab: true, title: '智善心理PDD页面走查' },
  },
  /**
   * 根路由
   * 使用基础布局，作为所有页面的父级容器，子级就不必配置BasicLayout。
   * 此路由必须存在，且不应修改
   */
  {
    component: BasicLayout,
    meta: {
      hideInBreadcrumb: true,
      title: 'Root',
    },
    name: 'Root',
    path: '/',
    redirect: preferences.app.defaultHomePath,
    children: [],
  },
  {
    component: AuthPageLayout,
    meta: {
      hideInTab: true,
      title: 'Authentication',
    },
    name: 'Authentication',
    path: '/auth',
    redirect: LOGIN_PATH,
    children: [
      {
        name: 'Login',
        path: 'login',
        component: () => import('#/views/_core/authentication/login.vue'),
        meta: {
          title: $t('page.auth.login'),
        },
      },
      {
        name: 'CodeLogin',
        path: 'code-login',
        component: () => import('#/views/_core/authentication/code-login.vue'),
        meta: {
          title: $t('page.auth.codeLogin'),
        },
      },
      {
        name: 'QrCodeLogin',
        path: 'qrcode-login',
        component: () =>
          import('#/views/_core/authentication/qrcode-login.vue'),
        meta: {
          title: $t('page.auth.qrcodeLogin'),
        },
      },
      {
        name: 'ForgetPassword',
        path: 'forget-password',
        component: () =>
          import('#/views/_core/authentication/forget-password.vue'),
        meta: {
          title: $t('page.auth.forgetPassword'),
        },
      },
      {
        name: 'Register',
        path: 'register',
        component: () => import('#/views/_core/authentication/register.vue'),
        meta: {
          title: $t('page.auth.register'),
        },
      },
    ],
  },
];

export { coreRoutes, fallbackNotFoundRoute };
