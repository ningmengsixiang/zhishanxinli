<script lang="ts" setup>
import type { AdminProfile } from '#/api/zhishan-admin';

import { computed, onMounted, ref } from 'vue';
import { useRoute, useRouter } from 'vue-router';

import { Button as AButton, message } from 'ant-design-vue';

import {
  adminLogout,
  adminMe,
  clearAdminSession,
  getAdminToken,
  getStoredAdmin,
  hasAdminPermission,
  saveAdminSession,
} from '#/api/zhishan-admin';

import './admin-ui.css';

interface MenuEntry {
  label: string;
  path: string;
  perm?: string;
  perms?: string[];
}

const route = useRoute();
const router = useRouter();
const admin = ref<AdminProfile | null>(getStoredAdmin());

const groups: { items: MenuEntry[]; label: string }[] = [
  {
    label: '总览',
    items: [
      { label: '工作台', path: '/dashboard', perm: 'DASHBOARD_READ' },
      { label: '数据看板', path: '/analytics', perm: 'DASHBOARD_READ' },
    ],
  },
  {
    label: '用户与供给',
    items: [
      { label: '账号与权限', path: '/accounts', perm: 'ADMIN_READ' },
      { label: '用户管理', path: '/users', perm: 'USER_READ' },
      { label: '咨询师管理', path: '/counselors', perm: 'COUNSELOR_READ' },
    ],
  },
  {
    label: '审核与内容',
    items: [
      { label: '认证与资料审核', path: '/reviews', perm: 'REVIEW_READ' },
      { label: '商品审核', path: '/product-review', perm: 'REVIEW_READ' },
      { label: '内容与运营位', path: '/catalog', perm: 'CONTENT_READ' },
    ],
  },
  {
    label: '交易与服务',
    items: [
      { label: '订单管理', path: '/orders', perm: 'ORDER_READ' },
      { label: '派单监管', path: '/dispatch', perm: 'ORDER_READ' },
      { label: '倾听服务包', path: '/listening-packages', perm: 'ORDER_READ' },
      { label: '投诉举报与工单', path: '/tickets', perm: 'TICKET_READ' },
    ],
  },
  {
    label: '财务与配置',
    items: [
      {
        label: '钱包与财务',
        path: '/finance',
        perms: ['WITHDRAWAL_READ', 'RECONCILIATION_READ'],
      },
      { label: '营销配置', path: '/marketing', perm: 'CONFIG_READ' },
      { label: '系统配置', path: '/config', perm: 'CONFIG_READ' },
    ],
  },
  {
    label: '安全',
    items: [{ label: '审计日志', path: '/audit', perm: 'AUDIT_READ' }],
  },
];

const visibleGroups = computed(() =>
  groups
    .map((group) => ({
      ...group,
      items: group.items.filter((item) => {
        if (admin.value?.permissions.includes('*')) return true;
        if (item.perms)
          return item.perms.some((p) => hasAdminPermission(admin.value, p));
        return hasAdminPermission(admin.value, item.perm);
      }),
    }))
    .filter((group) => group.items.length > 0),
);

const currentTitle = computed(() => {
  for (const group of groups) {
    const found = group.items.find((item) => route.path.endsWith(item.path));
    if (found) return found.label;
  }
  return '运营管理平台';
});

const avatarText = computed(() => {
  const name = admin.value?.displayName || admin.value?.loginName || '运';
  return name.slice(0, 1);
});

async function logout() {
  try {
    await adminLogout();
  } catch {
    // 忽略退出接口异常，仍清理本地会话
  }
  clearAdminSession();
  admin.value = null;
  message.success('已退出登录');
  await router.replace('/zhishan-admin/login');
}

onMounted(async () => {
  if (!getAdminToken()) {
    await router.replace('/zhishan-admin/login');
    return;
  }
  try {
    const result = await adminMe();
    admin.value = result.admin;
    saveAdminSession(getAdminToken(), result.admin);
  } catch {
    clearAdminSession();
    await router.replace('/zhishan-admin/login');
  }
});
</script>

<template>
  <!-- eslint-disable vue/html-closing-bracket-newline -->
  <div class="admin-shell">
    <aside class="admin-sidebar">
      <div class="admin-brand">
        <img class="admin-brand-mark" alt="智善心理在线" src="/brand/zhishan-logo-mark.svg" />
        <div>
          <div class="admin-brand-title">智善心理在线</div>
          <div class="admin-brand-sub">运营管理平台</div>
        </div>
      </div>
      <nav class="admin-nav">
        <template v-for="group in visibleGroups" :key="group.label">
          <div class="admin-nav-group">{{ group.label }}</div>
          <router-link
            v-for="item in group.items"
            :key="item.path"
            class="admin-nav-item"
            :class="[{ 'is-active': route.path.endsWith(item.path) }]"
            :to="`/zhishan-admin${item.path}`"
          >
            <span class="admin-nav-dot"></span>
            <span>{{ item.label }}</span>
          </router-link>
        </template>
      </nav>
    </aside>

    <div class="admin-main">
      <header class="admin-topbar">
        <div class="admin-topbar-title">{{ currentTitle }}</div>
        <div class="admin-topbar-user">
          <div class="admin-avatar">{{ avatarText }}</div>
          <span>{{
            admin?.displayName || admin?.loginName || '运营人员'
          }}</span>
          <span class="admin-chip">{{
            admin?.roleName || admin?.roleCode || '—'
          }}</span>
          <AButton size="small" type="text" @click="logout">退出登录</AButton>
        </div>
      </header>
      <main class="admin-content">
        <router-view />
      </main>
    </div>
  </div>
</template>
