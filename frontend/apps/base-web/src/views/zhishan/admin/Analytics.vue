<script lang="ts" setup>
import { computed, onMounted, ref } from 'vue';

import { Button, Select } from 'ant-design-vue';

import { getDashboard } from '#/api/zhishan-admin';

import { centsToYuan, text } from './admin-utils';

const loading = ref(false);
const error = ref('');
const range = ref('30D');
const data = ref<any>(null);
const rangeOptions = [
  { label: '今日', value: 'TODAY' },
  { label: '近 7 天', value: '7D' },
  { label: '近 30 天', value: '30D' },
];

const labels: Record<string, string> = {
  avgOrderValueCent: '客单价',
  avgOrderValueYuan: '客单价',
  avgRating: '平均评分',
  cancelRate: '取消率',
  canceledOrderCount: '取消订单数',
  consultOrderCount: '咨询订单数',
  goodReviewRate: '好评率',
  gmvCent: 'GMV',
  gmvYuan: 'GMV',
  listeningOrderCount: '倾听订单数',
  orderTotalCount: '订单总数',
  paidAmountCent: '支付成功金额',
  paidAmountYuan: '支付成功金额',
  paidOrderCount: '支付订单数',
  refundAmountCent: '退款金额',
  refundAmountYuan: '退款金额',
  refundCount: '退款单数',
  refundRate: '退款率',
  reviewCount: '评价数',
};

const metricRows = computed(() => {
  const m = data.value?.metrics || {};
  if (!m || Object.keys(m).length === 0) return [];
  const rows: { label: string; value: string }[] = [];
  for (const [key, value] of Object.entries(m)) {
    if (['fromAt', 'fromDate', 'range', 'toAt', 'toDate'].includes(key))
      continue;
    if (
      key === 'avgOrderValueYuan' ||
      key === 'gmvYuan' ||
      key === 'paidAmountYuan' ||
      key === 'refundAmountYuan'
    )
      continue;
    let display: string;
    if (key.endsWith('Cent')) display = `¥${centsToYuan(value)}`;
    else if (
      key.endsWith('Rate') ||
      key === 'cancelRate' ||
      key === 'refundRate'
    )
      display = `${(Number(value || 0) * 100).toFixed(2)}%`;
    else display = text(value ?? '—');
    rows.push({ label: labels[key] || key, value: display });
  }
  return rows;
});

const boardRows = computed(() => {
  const raw = data.value?.boards || {};
  const names: Record<string, string> = {
    counselors: '咨询师看板',
    evaluationsComplaints: '评价与投诉看板',
    finance: '财务看板',
    listening: '倾听看板',
    orders: '订单看板',
  };
  return Object.entries(raw)
    .filter(([, v]) => v && typeof v === 'object')
    .map(([key, value]) => {
      const items: { label: string; value: string }[] = [];
      const walk = (obj: any, prefix = '') => {
        if (!obj || typeof obj !== 'object') return;
        for (const [k, v] of Object.entries(obj)) {
          const label = prefix ? `${prefix}.${k}` : k;
          if (v && typeof v === 'object' && !Array.isArray(v)) walk(v, label);
          else if (!Array.isArray(v)) items.push({ label, value: String(v) });
        }
      };
      walk(value);
      return { key, label: names[key] || key, items };
    });
});

const definitions = computed(() => {
  const raw = data.value?.metricDefinitions;
  if (!raw) return [];
  if (Array.isArray(raw)) {
    return raw.map((item: any) => ({
      label: String(item.label || item.key || item.name || ''),
      desc: String(item.description || item.desc || item.note || ''),
    }));
  }
  return Object.entries(raw).map(([key, value]) => ({
    label: key,
    desc: String(value),
  }));
});

async function load() {
  loading.value = true;
  error.value = '';
  try {
    data.value = await getDashboard({ range: range.value });
  } catch (error_) {
    error.value = error_ instanceof Error ? error_.message : '加载失败';
  } finally {
    loading.value = false;
  }
}
onMounted(load);
</script>

<template>
  <!-- eslint-disable vue/html-closing-bracket-newline -->
  <div class="admin-page">
    <div class="admin-toolbar">
      <Select
        v-model:value="range"
        :options="rangeOptions"
        style="width: 150px"
        @change="load"
      />
      <Button :loading="loading" type="primary" @click="load">刷新</Button>
      <span class="admin-muted">按当前账号权限裁剪指标字段</span>
    </div>

    <div v-if="error" class="admin-error">{{ error }}</div>

    <div class="admin-card">
      <div class="admin-card-title">经营指标总览</div>
      <div v-if="metricRows.length === 0" class="admin-empty">暂无数据</div>
      <div v-else class="admin-grid-4">
        <div v-for="row in metricRows" :key="row.label" class="admin-kpi">
          <div class="admin-kpi-label">{{ row.label }}</div>
          <div class="admin-kpi-value is-brand">{{ row.value }}</div>
        </div>
      </div>
    </div>

    <div class="admin-card">
      <div class="admin-card-title">专项看板明细</div>
      <div v-if="boardRows.length === 0" class="admin-empty">
        当前角色暂无专项看板权限
      </div>
      <div v-else class="admin-grid-2">
        <div
          v-for="board in boardRows"
          :key="board.key"
          class="admin-card"
          style="background: #fafbfc"
        >
          <div class="admin-card-title">{{ board.label }}</div>
          <div class="admin-detail-grid">
            <template v-for="item in board.items" :key="item.label">
              <div class="admin-detail-key">{{ item.label }}</div>
              <div class="admin-detail-val">{{ item.value }}</div>
            </template>
          </div>
        </div>
      </div>
    </div>

    <div class="admin-card">
      <div class="admin-card-title">指标口径说明</div>
      <div v-if="definitions.length === 0" class="admin-empty">
        暂无口径说明
      </div>
      <div v-else class="admin-detail-grid">
        <template v-for="def in definitions" :key="def.label">
          <div class="admin-detail-key">{{ def.label }}</div>
          <div class="admin-detail-val">{{ def.desc }}</div>
        </template>
      </div>
    </div>
  </div>
</template>
