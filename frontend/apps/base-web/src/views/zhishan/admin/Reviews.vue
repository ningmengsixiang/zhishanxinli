<script lang="ts" setup>
import { onMounted, reactive, ref } from 'vue';
import { useRoute } from 'vue-router';

import { BaseStatusTag } from '@base/ui-kit';
import { Button, Pagination, Select, Table } from 'ant-design-vue';

import { listReviews } from '#/api/zhishan-admin';

import { formatTime, tagByKey, text } from './admin-utils';
import ReviewDetailModal from './ReviewDetailModal.vue';

const route = useRoute();
const loading = ref(false);
const error = ref('');
const rows = ref<any[]>([]);
const total = ref(0);
const pageSize = ref(20);
const filters = reactive({
  page: 1,
  status: 'PENDING',
  type: 'CERT' as string | undefined,
});

const typeOptions = [
  { label: '全部审核类型', value: '' },
  { label: '认证审核（实名 + 职业）', value: 'CERT' },
  { label: '资料审核（专业信息 + 执业档案）', value: 'PROFILE' },
  { label: '商品审核', value: 'PRODUCT' },
  { label: '内容审核', value: 'CONTENT' },
];
const statusOptions = [
  { label: '待审核', value: 'PENDING' },
  { label: '已通过', value: 'APPROVED' },
  { label: '已驳回', value: 'REJECTED' },
  { label: '全部', value: 'ALL' },
];

const columns = [
  { key: 'title', title: '审核对象' },
  { dataIndex: 'targetTypeLabel', key: 'targetTypeLabel', title: '类型' },
  { key: 'status', title: '审核状态' },
  { dataIndex: 'bizStatus', key: 'bizStatus', title: '业务状态' },
  { key: 'submittedAt', title: '提交时间' },
  { key: 'slaDueAt', title: 'SLA 截止' },
  { key: 'actions', title: '操作', width: 120 },
];

const detailOpen = ref(false);
const selectedId = ref('');

async function load() {
  loading.value = true;
  error.value = '';
  try {
    const data = await listReviews({
      page: filters.page,
      status: filters.status,
      type: filters.type || undefined,
    });
    rows.value = data.items || [];
    total.value = data.total || 0;
    pageSize.value = data.pageSize || 20;
  } catch (error_) {
    error.value = error_ instanceof Error ? error_.message : '加载失败';
  } finally {
    loading.value = false;
  }
}

function search() {
  filters.page = 1;
  load();
}

function openDetail(record: any) {
  selectedId.value = record.id;
  detailOpen.value = true;
}

onMounted(() => {
  const queryId = route.query.id ? String(route.query.id) : '';
  if (queryId) {
    selectedId.value = queryId;
    detailOpen.value = true;
  }
  load();
});
</script>

<template>
  <!-- eslint-disable vue/html-closing-bracket-newline -->
  <div class="admin-page">
    <div class="admin-toolbar">
      <Select
        v-model:value="filters.type"
        :options="typeOptions"
        style="width: 210px"
        @change="search"
      />
      <Select
        v-model:value="filters.status"
        :options="statusOptions"
        style="width: 140px"
        @change="search"
      />
      <Button :loading="loading" type="primary" @click="load">刷新</Button>
    </div>

    <div v-if="error" class="admin-error">{{ error }}</div>

    <div class="admin-card">
      <div class="admin-card-title">
        认证与资料审核队列（共 {{ total }} 条）
      </div>
      <Table
        :columns="columns"
        :data-source="rows"
        :loading="loading"
        :pagination="false"
        :scroll="{ x: 980 }"
        row-key="id"
        size="small"
      >
        <template #bodyCell="{ column, record }">
          <template v-if="column.key === 'title'">
            <div style="font-weight: 500">{{ text(record.title) }}</div>
            <div class="admin-muted">{{ record.id }}</div>
          </template>
          <template v-else-if="column.key === 'status'">
            <BaseStatusTag
              :semantic="tagByKey(record.status).semantic"
              :text="tagByKey(record.status).label"
            />
          </template>
          <template v-else-if="column.key === 'slaDueAt'">
            <span :style="record.overdue ? 'color: #b42318' : ''">
              {{ formatTime(record.slaDueAt) }}
            </span>
            <span
              v-if="record.overdue"
              class="admin-chip"
              style="margin-left: 4px; color: #b42318; background: #fef3f2"
              >超时</span
            >
          </template>
          <template v-else-if="column.key === 'submittedAt'">
            {{ formatTime(record.submittedAt) }}
          </template>
          <template v-else-if="column.key === 'actions'">
            <button class="admin-link" @click="openDetail(record)">
              {{ record.status === 'PENDING' ? '查看并审核' : '查看详情' }}
            </button>
          </template>
        </template>
      </Table>
      <div
        v-if="total > 0"
        class="admin-toolbar"
        style="justify-content: flex-end; margin-top: 12px"
      >
        <Pagination
          v-model:current="filters.page"
          :page-size="pageSize"
          :total="total"
          show-less-items
          @change="load"
        />
      </div>
    </div>

    <ReviewDetailModal
      :open="detailOpen"
      :review-id="selectedId"
      @close="detailOpen = false"
      @refresh="load"
    />
  </div>
</template>
