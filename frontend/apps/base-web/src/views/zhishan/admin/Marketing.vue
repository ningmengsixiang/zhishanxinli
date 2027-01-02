<script lang="ts" setup>
import { computed, onMounted, ref } from 'vue';

import { BaseStatusTag } from '@base/ui-kit';
import { Table } from 'ant-design-vue';

import { getConfigs } from '#/api/zhishan-admin';

import { formatTime, listOf, text } from './admin-utils';

const error = ref('');
const data = ref<any>(null);

const placeholder = computed(() => data.value?.couponPlaceholder);
const promotionItems = computed(() => {
  const items = (data.value?.items || []) as any[];
  return items.filter(
    (item) =>
      item.group === 'promotion' ||
      String(item.configKey || '').startsWith('promotion.'),
  );
});

const fieldLabels: Record<string, string> = {
  name: '券名称',
  type: '类型（满减/折扣/红包）',
  faceValueOrDiscount: '面值或折扣',
  threshold: '使用门槛',
  scope: '适用范围',
  validity: '有效期',
  totalQuota: '总库存',
  perUserLimit: '每人限领',
};
const placeholderFields = computed(() =>
  listOf(placeholder.value?.fields).map((field: any, index: number) => {
    const key = String(field);
    return {
      field: key,
      key: index,
      label: fieldLabels[key] || '占位字段',
    };
  }),
);
const fieldCols = [
  { key: 'field', title: '占位字段键' },
  { key: 'label', title: '字段说明' },
  { key: 'note', title: '本期状态' },
];
const itemCols = [
  { dataIndex: 'configKey', key: 'configKey', title: '配置键' },
  { dataIndex: 'configName', key: 'configName', title: '名称' },
  { key: 'value', title: '当前值' },
  { key: 'needReview', title: '复核要求' },
  { key: 'updatedAt', title: '发布时间' },
];

onMounted(async () => {
  try {
    data.value = await getConfigs();
  } catch (error_) {
    error.value = error_ instanceof Error ? error_.message : '加载失败';
  }
});
</script>

<template>
  <!-- eslint-disable vue/html-closing-bracket-newline -->
  <div class="admin-page">
    <div v-if="error" class="admin-error">{{ error }}</div>

    <div class="admin-card">
      <div class="admin-card-title">优惠券 / 红包（占位，本期不启用）</div>
      <div v-if="placeholder" class="admin-page">
        <div class="admin-toolbar">
          <BaseStatusTag
            :semantic="placeholder.enabled ? 'positive' : 'neutral'"
            :text="placeholder.enabled ? '已启用' : '未启用（占位）'"
          />
          <span class="admin-chip">{{ placeholder.status }}</span>
          <span class="admin-muted">{{ placeholder.note }}</span>
        </div>
        <Table
          :columns="fieldCols"
          :data-source="placeholderFields"
          :pagination="false"
          row-key="key"
          size="small"
        >
          <template #bodyCell="{ column, record }">
            <template v-if="column.key === 'field'">
              <span class="admin-chip">{{ record.field }}</span>
            </template>
            <template v-else-if="column.key === 'label'">
              {{ record.label }}
            </template>
            <template v-else>
              <span class="admin-muted">占位未启用，不参与本期结算</span>
            </template>
          </template>
        </Table>
      </div>
      <div v-else class="admin-empty">未读取到营销占位配置</div>
    </div>

    <div class="admin-card">
      <div class="admin-card-title">营销相关系统配置（只读）</div>
      <div v-if="promotionItems.length === 0" class="admin-empty">
        暂无营销配置项
      </div>
      <Table
        v-else
        :columns="itemCols"
        :data-source="promotionItems"
        :pagination="false"
        row-key="configId"
        size="small"
      >
        <template #bodyCell="{ column, record }">
          <template v-if="column.key === 'value'">
            <span class="admin-chip">{{ text(record.value) }}</span>
          </template>
          <template v-else-if="column.key === 'needReview'">
            {{ record.needReview ? '需复核' : '免复核' }}
          </template>
          <template v-else-if="column.key === 'updatedAt'">
            {{ formatTime(record.publishedAt || record.updatedAt) }}
          </template>
        </template>
      </Table>
      <div class="admin-muted" style="margin-top: 10px">
        营销开关默认关闭；如需启用或调整活动参数，请在「系统配置」中按草稿 →
        提交复核 → 发布流程操作，涉资金配置须双人复核。
      </div>
    </div>
  </div>
</template>
