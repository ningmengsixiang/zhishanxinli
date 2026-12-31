<script lang="ts" setup>
import { onMounted, reactive, ref } from 'vue';

import { BaseStatusTag } from '@base/ui-kit';
import { Button, Input, Pagination, Select, Table, message } from 'ant-design-vue';

import {
  listListeningPackages,
  updateListeningPackageStatus,
} from '#/api/zhishan-admin';

const loading = ref(false);
const error = ref('');
const rows = ref<any[]>([]);
const total = ref(0);
const pageSize = ref(20);
const actingId = ref<number | null>(null);
const filters = reactive({
  keyword: '',
  page: 1,
  status: undefined as string | undefined,
});

const statusOptions = [
  { label: '销售中', value: 'ON_SALE' },
  { label: '已下架', value: 'OFF_SHELF' },
];
const columns = [
  { dataIndex: 'id', key: 'id', title: '服务包 ID', width: 100 },
  { dataIndex: 'counselorName', key: 'counselorName', title: '倾听师', width: 140 },
  { dataIndex: 'name', key: 'name', title: '服务包名称' },
  { key: 'durationMin', title: '时长', width: 100 },
  { key: 'priceCent', title: '价格', width: 130 },
  { key: 'isWelfare', title: '公益', width: 90 },
  { key: 'status', title: '状态', width: 110 },
  { key: 'actions', title: '操作', width: 120 },
];

async function load() {
  loading.value = true;
  error.value = '';
  try {
    const cursor = filters.page > 1 ? `p:${(filters.page - 1) * pageSize.value}` : undefined;
    const data = await listListeningPackages({
      keyword: filters.keyword.trim(),
      status: filters.status,
      cursor,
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
function resetFilters() {
  filters.keyword = '';
  filters.status = undefined;
  filters.page = 1;
  load();
}
async function toggleStatus(record: any) {
  const next = record.status === 'ON_SALE' ? 'OFF_SHELF' : 'ON_SALE';
  actingId.value = record.id;
  try {
    await updateListeningPackageStatus(record.id, { status: next });
    message.success(next === 'ON_SALE' ? '已上架该服务包' : '已下架该服务包');
    load();
  } catch (error_) {
    message.error(error_ instanceof Error ? error_.message : '操作失败');
  } finally {
    actingId.value = null;
  }
}
function priceText(cent: number) {
  if (cent === 0) return '免费';
  return `¥${(Number(cent || 0) / 100).toFixed(2)}`;
}
onMounted(load);
</script>

<template>
  <div class="admin-page">
    <div class="admin-toolbar">
      <Input
        v-model:value="filters.keyword"
        allow-clear
        placeholder="服务包名称 / 倾听师"
        style="width: 220px"
        @press-enter="search"
      />
      <Select
        v-model:value="filters.status"
        :options="statusOptions"
        allow-clear
        placeholder="销售状态"
        style="width: 150px"
      />
      <Button type="primary" @click="search">查询</Button>
      <Button @click="resetFilters">重置</Button>
    </div>

    <div v-if="error" class="admin-error">{{ error }}</div>

    <div class="admin-card">
      <div class="admin-card-title">
        倾听服务包（时长 / 价格）监管（共 {{ total }} 条）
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
          <template v-if="column.key === 'durationMin'">
            {{ record.durationMin }} 分钟
          </template>
          <template v-else-if="column.key === 'priceCent'">
            {{ priceText(record.priceCent) }}
          </template>
          <template v-else-if="column.key === 'isWelfare'">
            <BaseStatusTag
              :semantic="record.isWelfare ? 'positive' : 'neutral'"
              :text="record.isWelfare ? '公益' : '付费'"
            />
          </template>
          <template v-else-if="column.key === 'status'">
            <BaseStatusTag
              :semantic="record.status === 'ON_SALE' ? 'positive' : 'warning'"
              :text="record.statusLabel || record.status"
            />
          </template>
          <template v-else-if="column.key === 'actions'">
            <Button
              :danger="record.status === 'ON_SALE'"
              :loading="actingId === record.id"
              size="small"
              @click="toggleStatus(record)"
            >
              {{ record.status === 'ON_SALE' ? '下架' : '上架' }}
            </Button>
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
  </div>
</template>
