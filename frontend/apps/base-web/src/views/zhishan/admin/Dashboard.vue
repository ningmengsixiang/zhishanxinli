<script lang="ts" setup>
import { computed, onMounted, reactive, ref } from 'vue';
import { useRouter } from 'vue-router';

import { BaseStatusTag } from '@base/ui-kit';
import { Button, Select } from 'ant-design-vue';

import { getDashboard } from '#/api/zhishan-admin';

import { formatTime, text, yuanText } from './admin-utils';

const router = useRouter();
const loading = ref(false);
const error = ref('');
const data = ref<any>(null);
const filters = reactive({ urgency: 'ALL', range: 'TODAY' });

const rangeOptions = [
  { label: '今日', value: 'TODAY' },
  { label: '近 7 天', value: '7D' },
  { label: '近 30 天', value: '30D' },
];
const urgencyOptions = [
  { label: '全部待办', value: 'ALL' },
  { label: '已超时', value: 'OVERDUE' },
  { label: '临近超时', value: 'URGENT' },
  { label: '普通', value: 'NORMAL' },
];

const overview = computed(() => data.value?.overview || {});
const todos = computed(() => (data.value?.todos || []) as any[]);
const entries = computed(() => (data.value?.entries || []) as any[]);
const restrictedBoards = computed(
  () => (data.value?.restrictedBoards || []) as string[],
);
const metrics = computed(() => data.value?.metrics || {});

const overviewCards = computed(() => {
  const o = overview.value;
  const cards: {
    brand?: boolean;
    label: string;
    sub?: string;
    value: string;
  }[] = [
    { brand: true, label: '今日订单', value: text(o.todayOrders ?? 0) },
    {
      brand: true,
      label: '今日实付金额',
      value: yuanText(o, 'todayPaidAmountCent', 'todayPaidAmountYuan'),
    },
    {
      label: '今日退款金额',
      value: yuanText(o, 'todayRefundAmountCent', 'todayRefundAmountYuan'),
    },
    { label: '今日新增用户', value: text(o.todayNewUsers ?? 0) },
    { label: '在线咨询师', value: text(o.onlineCounselors ?? 0) },
    { label: '在线倾听师', value: text(o.onlineListeners ?? 0) },
  ];
  return cards.filter((c) => c.value !== '—');
});

const summaryChips = computed(() => {
  const s = data.value?.todoSummary || {};
  const map: Record<string, string> = {
    ACCESS: '调阅',
    CERT: '认证',
    CONTENT: '内容',
    DISPATCH: '派单异常',
    PRODUCT: '商品审核',
    PROFILE: '资料审核',
    REFUND: '退款',
    TICKET: '工单',
    WITHDRAWAL: '提现',
  };
  const chips = Object.entries(map)
    .filter(([key]) => s[key] !== undefined && s[key] !== null)
    .map(([key, label]) => ({ label, value: String(s[key] ?? 0) }));
  chips.push(
    { label: '合计', value: String(s.total ?? 0) },
    { label: '临近超时', value: String(s.urgentCount ?? 0) },
    { label: '已超时', value: String(s.overdueCount ?? 0) },
  );
  return chips;
});

const metricsCards = computed(() => {
  const m = metrics.value;
  if (!m || Object.keys(m).length === 0) return [];
  return [
    { label: 'GMV', value: yuanText(m, 'gmvCent', 'gmvYuan') },
    {
      label: '支付成功金额',
      value: yuanText(m, 'paidAmountCent', 'paidAmountYuan'),
    },
    { label: '支付订单数', value: text(m.paidOrderCount ?? 0) },
    {
      label: '客单价',
      value: yuanText(m, 'avgOrderValueCent', 'avgOrderValueYuan'),
    },
    { label: '订单总数', value: text(m.orderTotalCount ?? 0) },
    { label: '取消订单数', value: text(m.canceledOrderCount ?? 0) },
    { label: '取消率', value: rateText(m.cancelRate) },
    { label: '退款率', value: rateText(m.refundRate) },
    { label: '退款单数', value: text(m.refundCount ?? 0) },
    {
      label: '退款金额',
      value: yuanText(m, 'refundAmountCent', 'refundAmountYuan'),
    },
    { label: '咨询订单', value: text(m.consultOrderCount ?? 0) },
    { label: '倾听订单', value: text(m.listeningOrderCount ?? 0) },
    { label: '平均评分', value: text(m.avgRating ?? '—') },
    { label: '好评率', value: rateText(m.goodReviewRate) },
    { label: '评价数', value: text(m.reviewCount ?? 0) },
  ];
});

const boardLabels: Record<string, string> = {
  counselors: '咨询师看板',
  evaluationsComplaints: '评价与投诉',
  finance: '财务看板',
  listening: '倾听看板',
  orders: '订单看板',
};

function boardLabel(key: string) {
  return boardLabels[key] || key;
}

const boardFieldLabels: Record<string, string> = {
  avgAcceptSeconds: '平均接单秒',
  avgOrderValueCent: '客单价(分)',
  avgRating: '平均评分',
  avgResponseSeconds: '平均响应秒',
  cancelCount: '取消数',
  cancelRate: '取消率',
  channelBillAmountCent: '渠道账单(分)',
  commissionCent: '佣金(分)',
  complaintRate: '投诉率',
  complaintTotal: '投诉总数',
  diffAmountCent: '差异金额(分)',
  diffCount: '差异笔数',
  goodReviewCount: '好评数',
  goodReviewRate: '好评率',
  paidAmountCent: '实付金额(分)',
  paidOrderCount: '支付订单数',
  refundAmountCent: '退款金额(分)',
  successRate: '成功率',
  timeoutCount: '超时数',
  timeoutRate: '超时率',
  totalComplaints: '投诉数',
  totalCounselors: '咨询师总数',
  totalOrders: '订单总数',
  totalReviews: '评价总数',
  withdrawalSuccessRate: '提现成功率',
};

function formatBoardValue(key: string, value: unknown) {
  if (typeof value === 'boolean') return value ? '是' : '否';
  if (rateLikeKey(key)) return rateText(value);
  return String(value);
}

function scalarItems(obj: any): { label: string; value: string }[] {
  if (!obj || typeof obj !== 'object') return [];
  return Object.entries(obj)
    .filter(([, v]) => ['boolean', 'number', 'string'].includes(typeof v))
    .map(([k, v]) => ({
      label: boardFieldLabels[k] || k,
      value: formatBoardValue(k, v),
    }));
}

function rateLikeKey(key: string) {
  return /rate$/i.test(key) && !/amount/i.test(key);
}

function rateText(value: unknown) {
  const n = Number(value);
  if (Number.isNaN(n)) return '—';
  return `${(n * 100).toFixed(2)}%`;
}

const boards = computed(() => {
  const raw = data.value?.boards || {};
  return Object.entries(raw)
    .filter(([, v]) => v && typeof v === 'object')
    .map(([key, value]) => {
      const obj = value as any;
      const items = scalarItems(obj);
      if (obj.byType || obj.byStatus || obj.byServiceMode) {
        const wrap = obj.byType || obj.byStatus || obj.byServiceMode;
        if (Array.isArray(wrap)) {
          for (const r of wrap.slice(0, 6)) {
            const label =
              r.label || r.name || r.key || r.status || r.type || '';
            const val = r.count ?? r.value ?? r.amount ?? 0;
            items.push({ label: String(label), value: String(val) });
          }
        }
      }
      return { key, label: boardLabel(key), items };
    });
});

function urgencySemantic(u: string) {
  if (u === 'OVERDUE') return 'risk' as const;
  if (u === 'URGENT') return 'attention' as const;
  return 'neutral' as const;
}
function urgencyLabel(u: string) {
  if (u === 'OVERDUE') return '已超时';
  if (u === 'URGENT') return '临近超时';
  return '普通';
}

const entryRoutes: Record<string, string> = {
  ACCESS_APPLY: '/tickets',
  CONFIG_VIEW: '/config',
  ORDER_QUERY: '/orders',
  REVIEW_QUEUE: '/reviews',
  TICKET_CREATE: '/tickets',
  WITHDRAWAL_REVIEW: '/finance',
};

function openEntry(entry: any) {
  const target = entryRoutes[String(entry.key)];
  if (target) router.push(`/zhishan-admin${target}`);
}

function openTodo(todo: any) {
  const map: Record<string, string> = {
    CERT: '/reviews',
    CONTENT: '/catalog',
    DISPATCH: '/dispatch',
    PRODUCT: '/product-review',
    PROFILE: '/reviews',
    REFUND: '/orders',
    TICKET: '/tickets',
    WITHDRAWAL: '/finance',
  };
  const target = map[String(todo.type)] || '/dashboard';
  router.push({
    path: `/zhishan-admin${target}`,
    query: { id: String(todo.targetId || '') },
  });
}

async function load() {
  loading.value = true;
  error.value = '';
  try {
    data.value = await getDashboard({
      range: filters.range,
      urgency: filters.urgency,
    });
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
        v-model:value="filters.range"
        :options="rangeOptions"
        style="width: 140px"
        @change="load"
      />
      <Select
        v-model:value="filters.urgency"
        :options="urgencyOptions"
        style="width: 140px"
        @change="load"
      />
      <Button :loading="loading" type="primary" @click="load">刷新数据</Button>
      <span v-if="data" class="admin-muted">
        数据更新于 {{ formatTime(data.generatedAt) }}
      </span>
    </div>

    <div v-if="error" class="admin-error">{{ error }}</div>

    <div class="admin-kpi-grid">
      <div v-for="card in overviewCards" :key="card.label" class="admin-kpi">
        <div class="admin-kpi-label">{{ card.label }}</div>
        <div class="admin-kpi-value" :class="[{ 'is-brand': card.brand }]">
          {{ card.value }}
        </div>
        <div v-if="card.sub" class="admin-kpi-sub">{{ card.sub }}</div>
      </div>
    </div>

    <div class="admin-card">
      <div class="admin-card-title">待办总览</div>
      <div class="admin-toolbar">
        <span v-for="chip in summaryChips" :key="chip.label" class="admin-chip">
          {{ chip.label }} {{ chip.value }}
        </span>
        <span v-if="summaryChips.length === 0" class="admin-muted"
          >当前账号无待办聚合权限</span
        >
      </div>
    </div>

    <div class="admin-grid-2">
      <div class="admin-card">
        <div class="admin-card-title">待办事项（SLA 优先）</div>
        <div v-if="todos.length === 0" class="admin-empty">
          暂无待办，保持良好状态
        </div>
        <div v-else class="admin-list">
          <div
            v-for="todo in todos.slice(0, 12)"
            :key="todo.todoId"
            class="admin-list-item"
          >
            <div class="admin-list-main">
              <div class="admin-list-title">
                <BaseStatusTag
                  :semantic="urgencySemantic(todo.urgency)"
                  :text="urgencyLabel(todo.urgency)"
                />
                <span>{{ todo.title }}</span>
              </div>
              <div class="admin-list-sub">
                {{ todo.typeLabel }} · 提交 {{ formatTime(todo.submittedAt) }} ·
                截止
                {{ formatTime(todo.slaDeadline) }}
              </div>
            </div>
            <Button size="small" type="link" @click="openTodo(todo)">
              去处理
            </Button>
          </div>
        </div>
      </div>

      <div class="admin-card">
        <div class="admin-card-title">快捷入口</div>
        <div v-if="entries.length === 0" class="admin-empty">
          当前账号暂无可用快捷入口
        </div>
        <div class="admin-list">
          <div
            v-for="entry in entries"
            :key="entry.key"
            class="admin-list-item"
          >
            <div class="admin-list-main">
              <div class="admin-list-title">{{ entry.label }}</div>
              <div class="admin-list-sub">{{ entry.key }}</div>
            </div>
            <Button size="small" @click="openEntry(entry)">进入</Button>
          </div>
        </div>
      </div>
    </div>

    <div class="admin-card">
      <div class="admin-card-title">周期经营指标</div>
      <div v-if="metricsCards.length === 0" class="admin-empty">
        当前账号暂无经营指标
      </div>
      <div v-else class="admin-grid-4">
        <div v-for="card in metricsCards" :key="card.label" class="admin-kpi">
          <div class="admin-kpi-label">{{ card.label }}</div>
          <div class="admin-kpi-value is-brand">{{ card.value }}</div>
        </div>
      </div>
    </div>

    <div class="admin-card">
      <div class="admin-card-title">专项看板</div>
      <div
        v-if="restrictedBoards.length > 0"
        class="admin-muted"
        style="margin-bottom: 10px"
      >
        当前角色无权限查看：{{
          restrictedBoards.map((b: any) => boardLabel(b)).join('、')
        }}
      </div>
      <div v-if="boards.length === 0" class="admin-empty">
        当前账号暂无专项看板权限
      </div>
      <div v-else class="admin-grid-3">
        <div
          v-for="board in boards"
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
  </div>
</template>
