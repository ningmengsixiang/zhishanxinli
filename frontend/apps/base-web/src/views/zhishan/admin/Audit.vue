<script lang="ts" setup>
import { onMounted, reactive, ref } from 'vue';

import { Button, Input, Select, Table } from 'ant-design-vue';

import { listAuditLogs } from '#/api/zhishan-admin';

import { formatTime, parseJson, text } from './admin-utils';
import AdminDetailModal from './AdminDetailModal.vue';

const loading = ref(false);
const error = ref('');
const rows = ref<any[]>([]);
const total = ref(0);
const nextCursor = ref<string | undefined>();
const filters = reactive({
  action: undefined as string | undefined,
  adminName: '',
});

const actionOptions = [
  'LOGIN',
  'LOGOUT',
  'REVIEW_APPROVE',
  'REVIEW_REJECT',
  'USER_FREEZE',
  'USER_UNFREEZE',
  'COUNSELOR_RESTRICT',
  'PRODUCT_FORCE_OFF',
  'CONTENT_STATUS',
  'REFUND_APPLY',
  'REFUND_REVIEW',
  'TICKET_ACTION',
  'ACCESS_APPLY',
  'ACCESS_REVIEW',
  'ACCESS_VIEW',
  'WITHDRAWAL_REVIEW',
  'CONFIG_PUBLISH',
  'CONFIG_ROLLBACK',
  'ROLE_UPDATE',
  'EXPORT',
].map((a) => ({ label: a, value: a }));

const columns = [
  { dataIndex: 'auditId', key: 'auditId', title: 'ID', width: 70 },
  { dataIndex: 'adminName', key: 'adminName', title: '操作人' },
  { key: 'action', title: '动作' },
  { key: 'target', title: '对象' },
  { key: 'detail', title: '明细摘要' },
  { key: 'createdAt', title: '时间' },
  { key: 'actions', title: '操作', width: 70 },
];

const detailOpen = ref(false);
const selected = ref<any>(null);

function prettyDetail(detail: unknown) {
  const obj = parseJson(detail);
  return obj ? JSON.stringify(obj, null, 2) : text(detail);
}
function briefDetail(detail: unknown) {
  const str =
    typeof detail === 'string' ? detail : JSON.stringify(detail || '');
  return str.length > 80 ? `${str.slice(0, 80)}…` : str;
}

async function load(append = false) {
  loading.value = true;
  error.value = '';
  try {
    const data = await listAuditLogs({
      action: filters.action,
      adminName: filters.adminName.trim(),
      cursor: append ? nextCursor.value : undefined,
    });
    rows.value = append
      ? [...rows.value, ...(data.items || [])]
      : data.items || [];
    total.value = data.total || 0;
    nextCursor.value = data.hasMore ? data.nextCursor : undefined;
  } catch (error_) {
    error.value = error_ instanceof Error ? error_.message : '加载失败';
  } finally {
    loading.value = false;
  }
}
function search() {
  load();
}
function resetFilters() {
  filters.action = undefined;
  filters.adminName = '';
  load();
}
function openDetail(record: any) {
  selected.value = record;
  detailOpen.value = true;
}
onMounted(() => load());
</script>

<template>
  <!-- eslint-disable vue/html-closing-bracket-newline -->
  <div class="admin-page">
    <div class="admin-toolbar">
      <Select
        v-model:value="filters.action"
        :options="actionOptions"
        allow-clear
        placeholder="审计动作"
        style="width: 180px"
        @change="search"
      />
      <Input
        v-model:value="filters.adminName"
        allow-clear
        placeholder="操作人名称"
        style="width: 160px"
        @press-enter="search"
      />
      <Button type="primary" @click="search">查询</Button>
      <Button @click="resetFilters">重置</Button>
      <span class="admin-muted"
        >审计日志只读，不提供编辑/删除；共 {{ total }} 条</span
      >
    </div>

    <div v-if="error" class="admin-error">{{ error }}</div>

    <div class="admin-card">
      <div class="admin-card-title">审计日志</div>
      <Table
        :columns="columns"
        :data-source="rows"
        :loading="loading"
        :pagination="false"
        :scroll="{ x: 1000 }"
        row-key="auditId"
        size="small"
      >
        <template #bodyCell="{ column, record }">
          <template v-if="column.key === 'action'">
            <span class="admin-chip">{{ record.action }}</span>
          </template>
          <template v-else-if="column.key === 'target'">
            {{ text(record.targetType) }} #{{ text(record.targetId) }}
          </template>
          <template v-else-if="column.key === 'detail'">
            <span class="admin-muted">{{ briefDetail(record.detail) }}</span>
          </template>
          <template v-else-if="column.key === 'createdAt'">
            {{ formatTime(record.createdAt) }}
          </template>
          <template v-else-if="column.key === 'actions'">
            <button class="admin-link" @click="openDetail(record)">查看</button>
          </template>
        </template>
      </Table>
      <div
        v-if="nextCursor"
        class="admin-toolbar"
        style="justify-content: center; margin-top: 12px"
      >
        <Button :loading="loading" @click="load(true)">加载更多</Button>
      </div>
    </div>

    <AdminDetailModal
      :open="detailOpen"
      :title="`审计详情 · ${selected?.action || ''}`"
      @close="detailOpen = false"
    >
      <template v-if="selected">
        <div class="admin-card">
          <div class="admin-detail-grid">
            <div class="admin-detail-key">日志 ID</div>
            <div class="admin-detail-val">{{ selected.auditId }}</div>
            <div class="admin-detail-key">操作人</div>
            <div class="admin-detail-val">
              {{ text(selected.adminName) }}（ID {{ text(selected.adminId) }}）
            </div>
            <div class="admin-detail-key">动作</div>
            <div class="admin-detail-val">{{ selected.action }}</div>
            <div class="admin-detail-key">对象</div>
            <div class="admin-detail-val">
              {{ selected.targetType }} #{{ selected.targetId }}
            </div>
            <div class="admin-detail-key">Trace ID</div>
            <div class="admin-detail-val">{{ text(selected.traceId) }}</div>
            <div class="admin-detail-key">时间</div>
            <div class="admin-detail-val">
              {{ formatTime(selected.createdAt) }}
            </div>
          </div>
        </div>
        <div class="admin-card">
          <div class="admin-card-title">变更明细（before / after）</div>
          <div class="admin-json">{{ prettyDetail(selected.detail) }}</div>
        </div>
      </template>
    </AdminDetailModal>
  </div>
</template>
