<script lang="ts" setup>
import { onMounted, reactive, ref } from 'vue';

import { BaseStatusTag } from '@base/ui-kit';
import { Button, Input, Pagination, Select, Table } from 'ant-design-vue';

import { listDispatchRecords } from '#/api/zhishan-admin';

import { formatTime, statusTag } from './admin-utils';

const loading = ref(false);
const error = ref('');
const rows = ref<any[]>([]);
const total = ref(0);
const pageSize = ref(20);
const filters = reactive({
  counselorId: '',
  page: 1,
  status: undefined as string | undefined,
  timeRange: 'ALL',
});

const statusOptions = [
  { label: '等待接单', value: 'WAITING' },
  { label: '已接单', value: 'ACCEPTED' },
  { label: '超时失败', value: 'FAILED_TIMEOUT' },
  { label: '已取消', value: 'CANCELED' },
];
const timeOptions = [
  { label: '全部时间', value: 'ALL' },
  { label: '今日', value: 'TODAY' },
  { label: '近 7 天', value: '7D' },
  { label: '近 30 天', value: '30D' },
];
const columns = [
  { dataIndex: 'dispatchId', key: 'dispatchId', title: '派单 ID' },
  { dataIndex: 'orderNo', key: 'orderNo', title: '订单号' },
  { dataIndex: 'counselorName', key: 'counselorName', title: '咨询师' },
  { key: 'status', title: '状态' },
  { key: 'abnormal', title: '是否异常' },
  { dataIndex: 'waitSeconds', key: 'waitSeconds', title: '等待秒数' },
  { key: 'timeoutAt', title: '超时截止' },
  { dataIndex: 'failReason', key: 'failReason', title: '失败原因' },
  { key: 'acceptedAt', title: '接单时间' },
  { key: 'createdAt', title: '创建时间' },
];

async function load() {
  loading.value = true;
  error.value = '';
  try {
    const data = await listDispatchRecords({
      counselorId: filters.counselorId.trim(),
      page: filters.page,
      status: filters.status,
      timeRange: filters.timeRange,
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
  filters.counselorId = '';
  filters.status = undefined;
  filters.timeRange = 'ALL';
  filters.page = 1;
  load();
}
onMounted(load);
</script>

<template>
  <!-- eslint-disable vue/html-closing-bracket-newline -->
  <div class="admin-page">
    <div class="admin-toolbar">
      <Input
        v-model:value="filters.counselorId"
        allow-clear
        placeholder="咨询师 ID"
        style="width: 140px"
        @press-enter="search"
      />
      <Select
        v-model:value="filters.status"
        :options="statusOptions"
        allow-clear
        placeholder="派单状态"
        style="width: 160px"
      />
      <Select
        v-model:value="filters.timeRange"
        :options="timeOptions"
        style="width: 140px"
      />
      <Button type="primary" @click="search">查询</Button>
      <Button @click="resetFilters">重置</Button>
    </div>

    <div v-if="error" class="admin-error">{{ error }}</div>

    <div class="admin-card">
      <div class="admin-card-title">
        派单记录与异常监管（共 {{ total }} 条）
      </div>
      <Table
        :columns="columns"
        :data-source="rows"
        :loading="loading"
        :pagination="false"
        :scroll="{ x: 1050 }"
        row-key="dispatchId"
        size="small"
      >
        <template #bodyCell="{ column, record }">
          <template v-if="column.key === 'status'">
            <BaseStatusTag
              :semantic="statusTag(record).semantic"
              :text="statusTag(record).label"
            />
          </template>
          <template v-else-if="column.key === 'abnormal'">
            <BaseStatusTag
              :semantic="record.abnormal ? 'risk' : 'positive'"
              :text="record.abnormal ? '异常' : '正常'"
            />
          </template>
          <template v-else-if="column.key === 'acceptedAt'">
            {{ formatTime(record.acceptedAt) }}
          </template>
          <template v-else-if="column.key === 'timeoutAt'">
            {{ formatTime(record.timeoutAt) }}
          </template>
          <template v-else-if="column.key === 'createdAt'">
            {{ formatTime(record.createdAt) }}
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
