<script lang="ts" setup>
import { onMounted, reactive, ref } from 'vue';

import { BaseStatusTag } from '@base/ui-kit';
import { Button, Input, message, Select, Table } from 'ant-design-vue';

import {
  createAdmin,
  createRole,
  listAdmins,
  listRoles,
  updateAdminStatus,
  updateRolePermissions,
} from '#/api/zhishan-admin';

import { formatTime, statusTag } from './admin-utils';
import AdminFormModal from './AdminFormModal.vue';

const PERMISSIONS = [
  'DASHBOARD_READ',
  'ADMIN_READ',
  'ADMIN_WRITE',
  'ROLE_WRITE',
  'USER_READ',
  'USER_WRITE',
  'COUNSELOR_READ',
  'REVIEW_READ',
  'REVIEW_WRITE',
  'CONTENT_READ',
  'CONTENT_WRITE',
  'ASSESSMENT_READ',
  'ASSESSMENT_WRITE',
  'ORDER_READ',
  'REFUND_REVIEW',
  'TICKET_READ',
  'TICKET_WRITE',
  'ACCESS_APPLY',
  'ACCESS_REVIEW',
  'WITHDRAWAL_READ',
  'WITHDRAWAL_REVIEW',
  'RECONCILIATION_READ',
  'EXPORT',
  'CONFIG_READ',
  'CONFIG_WRITE',
  'CONFIG_PUBLISH',
  'CONFIG_REVIEW',
  'AUDIT_READ',
];

const tab = ref<'admins' | 'roles'>('admins');
const loading = ref(false);
const saving = ref(false);
const error = ref('');
const admins = ref<any[]>([]);
const roles = ref<any[]>([]);
const adminCursor = ref<string | undefined>();
const roleCursor = ref<string | undefined>();
const nextCursor = ref<string | undefined>();

const adminColumns = [
  { dataIndex: 'loginName', key: 'loginName', title: '登录名' },
  { dataIndex: 'displayName', key: 'displayName', title: '姓名' },
  { key: 'role', title: '角色' },
  { key: 'perm', title: '权限范围' },
  { key: 'status', title: '状态' },
  { key: 'lastLoginAt', title: '最近登录' },
  { key: 'actions', title: '操作', width: 110 },
];
const roleColumns = [
  { dataIndex: 'code', key: 'code', title: '角色编码' },
  { dataIndex: 'name', key: 'name', title: '角色名称' },
  { key: 'permissions', title: '权限范围' },
  { dataIndex: 'createdAt', key: 'createdAt', title: '创建时间' },
  { key: 'actions', title: '操作', width: 100 },
];

const roleOptions = ref<any[]>([]);

const createAdminOpen = ref(false);
const adminForm = reactive({
  displayName: '',
  loginName: '',
  password: '',
  roleCode: undefined as string | undefined,
});
const statusOpen = ref(false);
const statusForm = reactive({
  adminId: 0,
  displayName: '',
  reason: '',
  status: 'ACTIVE',
});
const createRoleOpen = ref(false);
const roleForm = reactive({ code: '', name: '', permissions: [] as string[] });
const editRoleOpen = ref(false);
const editRoleForm = reactive({
  code: '',
  name: '',
  permissions: [] as string[],
  roleId: 0,
});

async function loadAdmins(append = false) {
  loading.value = true;
  error.value = '';
  try {
    const data = await listAdmins(append ? adminCursor.value : undefined);
    admins.value = append
      ? [...admins.value, ...(data.items || [])]
      : data.items || [];
    adminCursor.value = data.nextCursor || undefined;
    nextCursor.value =
      tab.value === 'admins' ? adminCursor.value : roleCursor.value;
  } catch (error_) {
    error.value = error_ instanceof Error ? error_.message : '加载失败';
  } finally {
    loading.value = false;
  }
}

async function loadRoles(append = false) {
  loading.value = true;
  error.value = '';
  try {
    const data = await listRoles(append ? roleCursor.value : undefined);
    roles.value = append
      ? [...roles.value, ...(data.items || [])]
      : data.items || [];
    roleCursor.value = data.nextCursor || undefined;
    nextCursor.value =
      tab.value === 'roles' ? roleCursor.value : adminCursor.value;
    roleOptions.value = roles.value.map((r) => ({
      label: `${r.name} (${r.code})`,
      value: r.code,
    }));
  } catch (error_) {
    error.value = error_ instanceof Error ? error_.message : '加载失败';
  } finally {
    loading.value = false;
  }
}

async function switchTab(next: 'admins' | 'roles') {
  tab.value = next;
  nextCursor.value = next === 'admins' ? adminCursor.value : roleCursor.value;
  if (next === 'admins' && admins.value.length === 0) await loadAdmins();
  if (next === 'roles' && roles.value.length === 0) await loadRoles();
}

function loadMore() {
  if (tab.value === 'admins') loadAdmins(true);
  else loadRoles(true);
}

async function openCreateAdmin() {
  if (roles.value.length === 0) await loadRoles();
  Object.assign(adminForm, {
    displayName: '',
    loginName: '',
    password: '',
    roleCode: undefined,
  });
  createAdminOpen.value = true;
}

async function submitCreateAdmin() {
  if (
    !adminForm.loginName.trim() ||
    !adminForm.displayName.trim() ||
    !adminForm.password ||
    !adminForm.roleCode
  ) {
    message.warning('请完整填写登录名、姓名、密码与角色');
    return;
  }
  saving.value = true;
  try {
    await createAdmin({
      displayName: adminForm.displayName.trim(),
      loginName: adminForm.loginName.trim(),
      password: adminForm.password,
      roleCode: adminForm.roleCode,
    });
    message.success('管理员已创建');
    createAdminOpen.value = false;
    await loadAdmins();
  } catch (error_) {
    message.error(error_ instanceof Error ? error_.message : '创建失败');
  } finally {
    saving.value = false;
  }
}

function openAdminStatus(record: any) {
  if (record.adminId === 1) {
    message.warning('不能禁用当前登录账号');
    return;
  }
  Object.assign(statusForm, {
    adminId: record.adminId,
    displayName: record.displayName || record.loginName,
    reason: '',
    status: record.status === 'ACTIVE' ? 'DISABLED' : 'ACTIVE',
  });
  statusOpen.value = true;
}

async function submitAdminStatus() {
  if (statusForm.status === 'DISABLED' && !statusForm.reason.trim()) {
    message.warning('请填写禁用原因');
    return;
  }
  saving.value = true;
  try {
    await updateAdminStatus(statusForm.adminId, {
      reason: statusForm.reason.trim(),
      status: statusForm.status,
    });
    message.success('状态已更新');
    statusOpen.value = false;
    await loadAdmins();
  } catch (error_) {
    message.error(error_ instanceof Error ? error_.message : '操作失败');
  } finally {
    saving.value = false;
  }
}

function openCreateRole() {
  Object.assign(roleForm, { code: '', name: '', permissions: [] });
  createRoleOpen.value = true;
}

async function submitCreateRole() {
  if (!roleForm.code.trim() || !roleForm.name.trim()) {
    message.warning('请填写角色编码与名称');
    return;
  }
  saving.value = true;
  try {
    await createRole({
      code: roleForm.code.trim().toUpperCase(),
      name: roleForm.name.trim(),
      permissions: roleForm.permissions,
    });
    message.success('角色已创建');
    createRoleOpen.value = false;
    await loadRoles();
  } catch (error_) {
    message.error(error_ instanceof Error ? error_.message : '创建失败');
  } finally {
    saving.value = false;
  }
}

function openEditRole(record: any) {
  if ((record.permissions || []).includes('*')) {
    message.info('超级管理员角色保持全部权限（*），不支持拆分');
    return;
  }
  Object.assign(editRoleForm, {
    code: record.code,
    name: record.name,
    permissions: [...(record.permissions || [])],
    roleId: record.roleId,
  });
  editRoleOpen.value = true;
}

async function submitEditRole() {
  saving.value = true;
  try {
    await updateRolePermissions(editRoleForm.roleId, {
      permissions: editRoleForm.permissions,
    });
    message.success('角色权限已更新');
    editRoleOpen.value = false;
    await loadRoles();
  } catch (error_) {
    message.error(error_ instanceof Error ? error_.message : '更新失败');
  } finally {
    saving.value = false;
  }
}

onMounted(loadAdmins);
</script>

<template>
  <!-- eslint-disable vue/html-closing-bracket-newline -->
  <div class="admin-page">
    <div class="admin-toolbar">
      <Button
        :type="tab === 'admins' ? 'primary' : 'default'"
        @click="switchTab('admins')"
      >
        管理员账号
      </Button>
      <Button
        :type="tab === 'roles' ? 'primary' : 'default'"
        @click="switchTab('roles')"
      >
        角色与权限
      </Button>
      <span style="flex: 1"></span>
      <Button v-if="tab === 'admins'" type="primary" @click="openCreateAdmin">
        新建管理员
      </Button>
      <Button v-else type="primary" @click="openCreateRole">新建角色</Button>
    </div>

    <div v-if="error" class="admin-error">{{ error }}</div>

    <div v-if="tab === 'admins'" class="admin-card">
      <div class="admin-card-title">管理员账号（{{ admins.length }}）</div>
      <Table
        :columns="adminColumns"
        :data-source="admins"
        :loading="loading"
        :pagination="false"
        :scroll="{ x: 900 }"
        row-key="adminId"
        size="small"
      >
        <template #bodyCell="{ column, record }">
          <template v-if="column.key === 'role'">
            <span class="admin-chip">{{
              record.roleName || record.roleCode
            }}</span>
            <div class="admin-muted">{{ record.roleCode }}</div>
          </template>
          <template v-else-if="column.key === 'status'">
            <BaseStatusTag
              :semantic="statusTag(record).semantic"
              :text="statusTag(record).label"
            />
          </template>
          <template v-else-if="column.key === 'perm'">
            {{
              record.roleCode === 'SUPER_ADMIN'
                ? '全部权限 (*)'
                : `${(record.permissions || []).length} 项权限`
            }}
          </template>
          <template v-else-if="column.key === 'lastLoginAt'">
            {{ formatTime(record.lastLoginAt) }}
          </template>
          <template v-else-if="column.key === 'actions'">
            <button
              class="admin-link"
              :class="[{ 'is-danger': record.status === 'ACTIVE' }]"
              @click="openAdminStatus(record)"
            >
              {{ record.status === 'ACTIVE' ? '禁用账号' : '启用账号' }}
            </button>
          </template>
        </template>
      </Table>
    </div>

    <div v-else class="admin-card">
      <div class="admin-card-title">角色与权限（{{ roles.length }}）</div>
      <Table
        :columns="roleColumns"
        :data-source="roles"
        :loading="loading"
        :pagination="false"
        row-key="roleId"
        size="small"
      >
        <template #bodyCell="{ column, record }">
          <template v-if="column.key === 'permissions'">
            <span
              v-if="(record.permissions || []).includes('*')"
              class="admin-chip"
              >全部权限 (*)</span
            >
            <span v-else class="admin-muted"
              >{{ (record.permissions || []).length }} 项权限</span
            >
          </template>
          <template v-else-if="column.key === 'actions'">
            <button class="admin-link" @click="openEditRole(record)">
              编辑权限
            </button>
          </template>
        </template>
      </Table>
      <div class="admin-muted" style="margin-top: 10px">
        权限矩阵共 {{ PERMISSIONS.length }} 个权限点；超管为
        *，其余角色按最小权限原则授予。
      </div>
    </div>

    <div
      v-if="nextCursor"
      class="admin-toolbar"
      style="justify-content: center"
    >
      <Button :loading="loading" @click="loadMore">加载更多</Button>
    </div>

    <AdminFormModal
      :loading="saving"
      :open="createAdminOpen"
      title="新建管理员"
      @close="createAdminOpen = false"
      @ok="submitCreateAdmin"
    >
      <div
        class="base-form-grid-2"
        style="
          display: grid;
          grid-template-columns: repeat(2, minmax(0, 1fr));
          gap: 12px;
        "
      >
        <div>
          <div class="admin-muted" style="margin-bottom: 4px">登录名*</div>
          <Input
            v-model:value="adminForm.loginName"
            placeholder="如 operator02"
          />
        </div>
        <div>
          <div class="admin-muted" style="margin-bottom: 4px">姓名*</div>
          <Input v-model:value="adminForm.displayName" placeholder="显示名称" />
        </div>
        <div>
          <div class="admin-muted" style="margin-bottom: 4px">
            初始密码*（≥8 位）
          </div>
          <Input
            v-model:value="adminForm.password"
            placeholder="至少 8 位"
            type="password"
          />
        </div>
        <div>
          <div class="admin-muted" style="margin-bottom: 4px">角色*</div>
          <Select
            v-model:value="adminForm.roleCode"
            :options="roleOptions"
            placeholder="选择角色"
            style="width: 100%"
          />
        </div>
      </div>
    </AdminFormModal>

    <AdminFormModal
      :loading="saving"
      :open="statusOpen"
      :title="`${statusForm.status === 'ACTIVE' ? '启用' : '禁用'}管理员：${statusForm.displayName}`"
      @close="statusOpen = false"
      @ok="submitAdminStatus"
    >
      <div class="admin-muted" style="margin-bottom: 6px">
        操作原因{{ statusForm.status === 'DISABLED' ? '*' : '（选填）' }}
      </div>
      <Input v-model:value="statusForm.reason" placeholder="请输入操作原因" />
    </AdminFormModal>

    <AdminFormModal
      :loading="saving"
      :open="createRoleOpen"
      title="新建角色"
      @close="createRoleOpen = false"
      @ok="submitCreateRole"
    >
      <div style="display: grid; grid-template-columns: 1fr 1fr; gap: 12px">
        <div>
          <div class="admin-muted" style="margin-bottom: 4px">
            角色编码*（大写）
          </div>
          <Input v-model:value="roleForm.code" placeholder="如 AUDITOR" />
        </div>
        <div>
          <div class="admin-muted" style="margin-bottom: 4px">角色名称*</div>
          <Input v-model:value="roleForm.name" placeholder="如 审计专员" />
        </div>
      </div>
      <div class="admin-muted" style="margin: 12px 0 6px">权限点</div>
      <div class="admin-checkbox-grid">
        <label v-for="perm in PERMISSIONS" :key="perm" style="font-size: 12px">
          <input v-model="roleForm.permissions" :value="perm" type="checkbox" />
          {{ perm }}
        </label>
      </div>
    </AdminFormModal>

    <AdminFormModal
      :loading="saving"
      :open="editRoleOpen"
      :title="`编辑权限：${editRoleForm.name}`"
      @close="editRoleOpen = false"
      @ok="submitEditRole"
    >
      <div class="admin-checkbox-grid">
        <label v-for="perm in PERMISSIONS" :key="perm" style="font-size: 12px">
          <input
            v-model="editRoleForm.permissions"
            :value="perm"
            type="checkbox"
          />
          {{ perm }}
        </label>
      </div>
      <div class="admin-muted">当前为超级管理员角色时保持 * 权限不拆分。</div>
    </AdminFormModal>
  </div>
</template>
