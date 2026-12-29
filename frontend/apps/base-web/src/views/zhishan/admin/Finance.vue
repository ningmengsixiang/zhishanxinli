<script lang="ts" setup>
import { computed, onMounted, reactive, ref } from 'vue';

import { BaseStatusTag } from '@base/ui-kit';
import {
  Button,
  Input,
  message,
  Pagination,
  Select,
  Table,
} from 'ant-design-vue';

import {
  createExport,
  getReconciliation,
  getStoredAdmin,
  getWithdrawalDetail,
  hasAdminPermission,
  listWithdrawals,
  reviewWithdrawal,
} from '#/api/zhishan-admin';

import {
  centsToYuan,
  formatTime,
  listOf,
  tagByKey,
  text,
  yuanText,
} from './admin-utils';
import AdminDetailModal from './AdminDetailModal.vue';
import AdminFormModal from './AdminFormModal.vue';

const admin = getStoredAdmin();
function can(perm: string) {
  return hasAdminPermission(admin, perm);
}
function defaultTab(): 'export' | 'reconciliation' | 'withdrawals' {
  if (can('WITHDRAWAL_READ')) return 'withdrawals';
  if (can('RECONCILIATION_READ')) return 'reconciliation';
  return 'export';
}
const tab = ref<'export' | 'reconciliation' | 'withdrawals'>(defaultTab());
const loading = ref(false);
const error = ref('');

const wFilters = reactive({
  maxAmountYuan: '',
  minAmountYuan: '',
  page: 1,
  status: undefined as string | undefined,
  timeRange: 'ALL',
});
const wStatusOptions = [
  { label: '待审核', value: 'PENDING' },
  { label: '已打款', value: 'PAID' },
  { label: '已驳回', value: 'REJECTED' },
  { label: '打款失败', value: 'FAILED' },
];
const timeOptions = [
  { label: '全部时间', value: 'ALL' },
  { label: '今日', value: 'TODAY' },
  { label: '近 7 天', value: '7D' },
  { label: '近 30 天', value: '30D' },
];
const channelOptions = [
  { label: '全部渠道', value: 'ALL' },
  { label: '微信 WECHAT', value: 'WECHAT' },
  { label: '支付宝 ALIPAY', value: 'ALIPAY' },
];
const wColumns = [
  { key: 'withdrawNo', title: '提现单' },
  { dataIndex: 'counselorName', key: 'counselorName', title: '咨询师' },
  { key: 'amount', title: '申请金额' },
  { dataIndex: 'feeCent', key: 'fee', title: '手续费(分)' },
  { key: 'actual', title: '实到金额' },
  { dataIndex: 'balanceTypeLabel', key: 'balanceTypeLabel', title: '余额类型' },
  { key: 'bank', title: '收款账户' },
  { key: 'status', title: '状态' },
  { key: 'reviewer', title: '审核人' },
  { key: 'createdAt', title: '申请时间' },
  { key: 'actions', title: '操作', width: 110 },
];
const batchCols = [
  { dataIndex: 'batchNo', key: 'batchNo', title: '批次号' },
  { dataIndex: 'channel', key: 'channel', title: '渠道' },
  { dataIndex: 'bizDate', key: 'bizDate', title: '业务日' },
  { dataIndex: 'totalCount', key: 'totalCount', title: '笔数' },
  { key: 'local', title: '本地金额' },
  { key: 'channelAmount', title: '渠道金额' },
  { key: 'diff', title: '差异' },
  { key: 'status', title: '状态' },
];
const diffCols = [
  { dataIndex: 'refNo', key: 'refNo', title: '业务单号' },
  { dataIndex: 'refType', key: 'refType', title: '类型' },
  { dataIndex: 'diffType', key: 'diffType', title: '差异类型' },
  { key: 'expected', title: '本地金额' },
  { key: 'actual', title: '渠道金额' },
];

const withdrawals = ref<any[]>([]);
const wTotal = ref(0);
const wPageSize = ref(20);
const detailOpen = ref(false);
const detailLoading = ref(false);
const withdrawalDetail = ref<any>(null);
const saving = ref(false);
const reviewOpen = ref(false);
const reviewForm = reactive({
  decision: 'APPROVE',
  needSecondReview: false,
  note: '',
  reasonCode: '',
  withdrawNo: '',
  withdrawalId: '',
});
const decisionOptions = [
  { label: '通过 (APPROVE)', value: 'APPROVE' },
  { label: '驳回 (REJECT)', value: 'REJECT' },
];

const rFilters = reactive({ channel: 'ALL', period: '' });
const reconciliation = ref<any>(null);

const exportForm = reactive({ reason: '', reportType: 'RECONCILIATION' });
const exportTypeOptions = [
  { label: '财务对账报表 (RECONCILIATION)', value: 'RECONCILIATION' },
  { label: '工作台经营报表 (DASHBOARD)', value: 'DASHBOARD' },
  { label: '审核统计报表 (REVIEW_STATS)', value: 'REVIEW_STATS' },
];
const exportResult = ref<any>(null);
const exportError = ref('');
const exporting = ref(false);

const reconCards = computed(() => {
  const s = reconciliation.value?.summary || {};
  const money = (key: string) => `¥${centsToYuan(s[key])}`;
  return [
    { brand: true, label: '订单实收', value: money('orderIncomeCent') },
    { brand: true, label: '加时收入', value: money('extraTimeIncomeCent') },
    { label: '退款金额', value: money('refundCent') },
    { label: '平台佣金', value: money('commissionCent') },
    { label: '已打款提现', value: money('withdrawalCent') },
    { label: '平台钱包余额', value: money('platformBalanceCent') },
    { label: '微信钱包余额', value: money('walletWechatCent') },
    { label: '冻结余额', value: money('walletFrozenCent') },
    { label: '本地净收入', value: money('localNetCent') },
    { label: '渠道账单金额', value: money('channelBillAmountCent') },
    { label: '差异金额', value: money('diffAmountCent') },
    {
      label: '批次数 / 差异数',
      value: `${s.batchCount ?? 0} / ${s.diffCount ?? 0}`,
    },
  ];
});

async function loadWithdrawals() {
  loading.value = true;
  error.value = '';
  try {
    const minAmountCent = wFilters.minAmountYuan
      ? Math.round(Number(wFilters.minAmountYuan) * 100)
      : undefined;
    const maxAmountCent = wFilters.maxAmountYuan
      ? Math.round(Number(wFilters.maxAmountYuan) * 100)
      : undefined;
    const data = await listWithdrawals({
      maxAmountCent,
      minAmountCent,
      page: wFilters.page,
      status: wFilters.status,
      timeRange: wFilters.timeRange,
    });
    withdrawals.value = data.items || [];
    wTotal.value = data.total || 0;
    wPageSize.value = data.pageSize || 20;
  } catch (error_) {
    error.value = error_ instanceof Error ? error_.message : '加载失败';
  } finally {
    loading.value = false;
  }
}
function searchWithdrawals() {
  wFilters.page = 1;
  loadWithdrawals();
}
function resetWithdrawals() {
  wFilters.status = undefined;
  wFilters.timeRange = 'ALL';
  wFilters.minAmountYuan = '';
  wFilters.maxAmountYuan = '';
  wFilters.page = 1;
  loadWithdrawals();
}

async function openWithdrawal(record: any) {
  detailOpen.value = true;
  detailLoading.value = true;
  withdrawalDetail.value = null;
  try {
    withdrawalDetail.value = await getWithdrawalDetail(
      String(record.withdrawalId),
    );
  } catch (error_) {
    message.error(error_ instanceof Error ? error_.message : '加载详情失败');
  } finally {
    detailLoading.value = false;
  }
}

function openWithdrawalReview(record: any) {
  Object.assign(reviewForm, {
    decision: 'APPROVE',
    needSecondReview: Boolean(record.needSecondReview),
    note: '',
    reasonCode: '',
    withdrawNo: record.withdrawNo,
    withdrawalId: String(record.withdrawalId),
  });
  reviewOpen.value = true;
}
async function submitWithdrawalReview() {
  if (
    reviewForm.decision === 'REJECT' &&
    (!reviewForm.reasonCode.trim() || !reviewForm.note.trim())
  ) {
    message.warning('驳回须填写原因码与说明');
    return;
  }
  saving.value = true;
  try {
    await reviewWithdrawal(reviewForm.withdrawalId, {
      decision: reviewForm.decision,
      note: reviewForm.note.trim() || undefined,
      reasonCode: reviewForm.reasonCode.trim() || undefined,
    });
    message.success('提现审核已提交');
    reviewOpen.value = false;
    await loadWithdrawals();
  } catch (error_) {
    message.error(error_ instanceof Error ? error_.message : '审核失败');
  } finally {
    saving.value = false;
  }
}

async function loadReconciliation() {
  loading.value = true;
  error.value = '';
  try {
    reconciliation.value = await getReconciliation({
      channel: rFilters.channel,
      period: rFilters.period.trim() || undefined,
    });
  } catch (error_) {
    error.value = error_ instanceof Error ? error_.message : '对账加载失败';
  } finally {
    loading.value = false;
  }
}

async function submitExport() {
  exportError.value = '';
  exportResult.value = null;
  if (!exportForm.reason.trim()) {
    exportError.value = '请填写导出原因';
    return;
  }
  exporting.value = true;
  try {
    exportResult.value = await createExport({
      reason: exportForm.reason.trim(),
      reportType: exportForm.reportType,
    });
    message.success('受控导出已生成并记录审计');
  } catch (error_) {
    exportError.value = error_ instanceof Error ? error_.message : '导出失败';
  } finally {
    exporting.value = false;
  }
}

function downloadExport() {
  if (!exportResult.value?.content) return;
  const blob = new Blob(['\uFEFF', String(exportResult.value.content)], {
    type: 'text/csv;charset=utf-8',
  });
  const url = URL.createObjectURL(blob);
  const link = document.createElement('a');
  link.href = url;
  link.download = exportResult.value.fileName || 'export.csv';
  link.click();
  URL.revokeObjectURL(url);
}

async function switchTab(next: 'export' | 'reconciliation' | 'withdrawals') {
  tab.value = next;
  if (next === 'withdrawals' && withdrawals.value.length === 0)
    await loadWithdrawals();
  if (next === 'reconciliation' && !reconciliation.value)
    await loadReconciliation();
}

onMounted(() => {
  if (tab.value === 'withdrawals') loadWithdrawals();
  else if (tab.value === 'reconciliation') loadReconciliation();
});
</script>

<template>
  <!-- eslint-disable vue/html-closing-bracket-newline -->
  <div class="admin-page">
    <div class="admin-tabs">
      <button
        v-if="can('WITHDRAWAL_READ')"
        class="admin-tab"
        :class="[{ 'is-active': tab === 'withdrawals' }]"
        @click="switchTab('withdrawals')"
      >
        提现审核
      </button>
      <button
        v-if="can('RECONCILIATION_READ')"
        class="admin-tab"
        :class="[{ 'is-active': tab === 'reconciliation' }]"
        @click="switchTab('reconciliation')"
      >
        财务对账
      </button>
      <button
        v-if="can('EXPORT')"
        class="admin-tab"
        :class="[{ 'is-active': tab === 'export' }]"
        @click="switchTab('export')"
      >
        受控导出
      </button>
    </div>

    <div v-if="error" class="admin-error">{{ error }}</div>

    <template v-if="tab === 'withdrawals'">
      <div class="admin-toolbar">
        <Select
          v-model:value="wFilters.status"
          :options="wStatusOptions"
          allow-clear
          placeholder="提现状态"
          style="width: 130px"
        />
        <Select
          v-model:value="wFilters.timeRange"
          :options="timeOptions"
          style="width: 130px"
        />
        <Input
          v-model:value="wFilters.minAmountYuan"
          allow-clear
          placeholder="最小金额（元）"
          style="width: 140px"
        />
        <Input
          v-model:value="wFilters.maxAmountYuan"
          allow-clear
          placeholder="最大金额（元）"
          style="width: 140px"
        />
        <Button type="primary" @click="searchWithdrawals">查询</Button>
        <Button @click="resetWithdrawals">重置</Button>
      </div>
      <div class="admin-card">
        <div class="admin-card-title">提现审核（共 {{ wTotal }} 笔）</div>
        <Table
          :columns="wColumns"
          :data-source="withdrawals"
          :loading="loading"
          :pagination="false"
          :scroll="{ x: 1150 }"
          row-key="withdrawalId"
          size="small"
        >
          <template #bodyCell="{ column, record }">
            <template v-if="column.key === 'withdrawNo'">
              <div style="font-weight: 500">{{ record.withdrawNo }}</div>
              <div class="admin-muted">{{ record.withdrawalId }}</div>
            </template>
            <template v-else-if="column.key === 'amount'">
              {{ yuanText(record, 'amountCent') }}
            </template>
            <template v-else-if="column.key === 'actual'">
              {{ yuanText(record, 'actualAmountCent') }}
            </template>
            <template v-else-if="column.key === 'bank'">
              {{ text(record.bankInfo?.bankName) }} ·
              {{
                text(
                  record.bankInfo?.cardNoMasked || record.bankInfo?.cardNoTail,
                )
              }}
            </template>
            <template v-else-if="column.key === 'status'">
              <BaseStatusTag
                :semantic="tagByKey(record.status).semantic"
                :text="record.statusLabel || tagByKey(record.status).label"
              />
              <div v-if="record.needSecondReview" class="admin-muted">
                大额 · {{ record.reviewStageLabel || record.reviewStage }}
              </div>
            </template>
            <template v-else-if="column.key === 'reviewer'">
              {{ text(record.firstReviewerName)
              }}<span v-if="record.secondReviewerName">
                / {{ record.secondReviewerName }}</span
              >
            </template>
            <template v-else-if="column.key === 'createdAt'">
              {{ formatTime(record.createdAt) }}
            </template>
            <template v-else-if="column.key === 'actions'">
              <button class="admin-link" @click="openWithdrawal(record)">
                详情
              </button>
              <span
                v-if="record.status === 'PENDING'"
                style="margin: 0 6px; color: #d9d9d9"
                >|</span
              >
              <button
                v-if="record.status === 'PENDING'"
                class="admin-link"
                @click="openWithdrawalReview(record)"
              >
                审核
              </button>
            </template>
          </template>
        </Table>
        <div
          v-if="wTotal > 0"
          class="admin-toolbar"
          style="justify-content: flex-end; margin-top: 12px"
        >
          <Pagination
            v-model:current="wFilters.page"
            :page-size="wPageSize"
            :total="wTotal"
            show-less-items
            @change="loadWithdrawals"
          />
        </div>
      </div>
    </template>

    <template v-else-if="tab === 'reconciliation'">
      <div class="admin-toolbar">
        <Input
          v-model:value="rFilters.period"
          allow-clear
          placeholder="账期：yyyy-MM 或 yyyy-MM-dd（默认今日）"
          style="width: 270px"
          @press-enter="loadReconciliation"
        />
        <Select
          v-model:value="rFilters.channel"
          :options="channelOptions"
          style="width: 140px"
          @change="loadReconciliation"
        />
        <Button :loading="loading" type="primary" @click="loadReconciliation">
          查询对账
        </Button>
      </div>
      <template v-if="reconciliation">
        <div class="admin-card">
          <div class="admin-card-title">
            对账汇总 · {{ reconciliation.period }}（{{
              reconciliation.fromDate
            }}
            ~ {{ reconciliation.toDate }} / {{ reconciliation.channel }}）
          </div>
          <div class="admin-grid-4">
            <div v-for="card in reconCards" :key="card.label" class="admin-kpi">
              <div class="admin-kpi-label">{{ card.label }}</div>
              <div
                class="admin-kpi-value"
                :class="[{ 'is-brand': card.brand }]"
              >
                {{ card.value }}
              </div>
            </div>
          </div>
        </div>
        <div class="admin-card">
          <div class="admin-card-title">
            对账批次（{{ listOf(reconciliation.batches).length }}）
          </div>
          <div
            v-if="listOf(reconciliation.batches).length === 0"
            class="admin-empty"
          >
            暂无对账批次
          </div>
          <Table
            v-else
            :columns="batchCols"
            :data-source="listOf(reconciliation.batches)"
            :pagination="false"
            :scroll="{ x: 950 }"
            row-key="batchId"
            size="small"
          >
            <template #bodyCell="{ column, record }">
              <template v-if="column.key === 'local'">
                {{ yuanText(record, 'localAmountCent') }}
              </template>
              <template v-else-if="column.key === 'channelAmount'">
                {{ yuanText(record, 'channelAmountCent') }}
              </template>
              <template v-else-if="column.key === 'diff'">
                <span :style="record.diffCount > 0 ? 'color: #b42318' : ''"
                  >{{ yuanText(record, 'diffAmountCent') }}（{{
                    record.diffCount
                  }}
                  笔）</span
                >
              </template>
              <template v-else-if="column.key === 'status'">
                <BaseStatusTag
                  :semantic="record.status === 'MATCHED' ? 'positive' : 'risk'"
                  :text="record.statusLabel || record.status"
                />
              </template>
            </template>
          </Table>
        </div>
        <div class="admin-card">
          <div class="admin-card-title">
            差异清单（{{ listOf(reconciliation.diffs).length }}）
          </div>
          <div
            v-if="listOf(reconciliation.diffs).length === 0"
            class="admin-empty"
          >
            当期无差异，账实一致
          </div>
          <Table
            v-else
            :columns="diffCols"
            :data-source="listOf(reconciliation.diffs)"
            :pagination="false"
            row-key="diffId"
            size="small"
          >
            <template #bodyCell="{ column, record }">
              <template v-if="column.key === 'expected'">
                {{ yuanText(record, 'expectedAmountCent') }}
              </template>
              <template v-else-if="column.key === 'actual'">
                {{ yuanText(record, 'actualAmountCent') }}
              </template>
            </template>
          </Table>
        </div>
      </template>
    </template>

    <template v-else>
      <div class="admin-card">
        <div class="admin-card-title">受控数据导出</div>
        <div class="admin-page">
          <div class="admin-muted">
            导出将写入审计日志（含操作人、原因、时间水印），同一管理员每分钟最多
            5 次；导出结果不含会话原文。
          </div>
          <div style="display: grid; grid-template-columns: 1fr 2fr; gap: 10px">
            <div>
              <div class="admin-muted" style="margin-bottom: 4px">
                报表类型*
              </div>
              <Select
                v-model:value="exportForm.reportType"
                :options="exportTypeOptions"
                style="width: 100%"
              />
            </div>
            <div>
              <div class="admin-muted" style="margin-bottom: 4px">
                导出原因*（≤500 字）
              </div>
              <Input
                v-model:value="exportForm.reason"
                placeholder="请填写导出用途与必要性"
              />
            </div>
          </div>
          <div class="admin-toolbar">
            <Button :loading="exporting" type="primary" @click="submitExport">
              生成受控导出
            </Button>
            <Button v-if="exportResult" @click="downloadExport">
              下载 CSV 文件
            </Button>
          </div>
          <div v-if="exportError" class="admin-error">{{ exportError }}</div>
          <div
            v-if="exportResult"
            class="admin-card"
            style="background: #fafbfc"
          >
            <div class="admin-detail-grid">
              <div class="admin-detail-key">任务号</div>
              <div class="admin-detail-val">{{ exportResult.taskNo }}</div>
              <div class="admin-detail-key">文件名</div>
              <div class="admin-detail-val">{{ exportResult.fileName }}</div>
              <div class="admin-detail-key">行数 / 截断</div>
              <div class="admin-detail-val">
                {{ exportResult.rowCount }} 行 /
                {{ exportResult.truncated ? '已截断' : '完整' }}
              </div>
              <div class="admin-detail-key">水印</div>
              <div class="admin-detail-val">{{ exportResult.watermark }}</div>
            </div>
            <div class="admin-muted" style="margin: 10px 0 4px">
              CSV 内容预览（前 4000 字符）
            </div>
            <div class="admin-json">
              {{ String(exportResult.content || '').slice(0, 4000) }}
            </div>
          </div>
        </div>
      </div>
    </template>

    <AdminDetailModal
      :open="detailOpen"
      :title="`提现详情 · ${withdrawalDetail?.withdrawal?.withdrawNo || ''}`"
      @close="detailOpen = false"
    >
      <div v-if="detailLoading" class="admin-empty">加载中…</div>
      <template v-else-if="withdrawalDetail">
        <div class="admin-card">
          <div class="admin-card-title">提现单信息</div>
          <div class="admin-detail-grid">
            <div class="admin-detail-key">提现单号</div>
            <div class="admin-detail-val">
              {{ withdrawalDetail.withdrawal?.withdrawNo }}
            </div>
            <div class="admin-detail-key">申请咨询师</div>
            <div class="admin-detail-val">
              {{ text(withdrawalDetail.counselor?.name) }}（ID
              {{ text(withdrawalDetail.withdrawal?.counselorId) }}）
            </div>
            <div class="admin-detail-key">提现金额 / 手续费 / 实到</div>
            <div class="admin-detail-val">
              {{ yuanText(withdrawalDetail.withdrawal || {}, 'amountCent') }} /
              {{ yuanText(withdrawalDetail.withdrawal || {}, 'feeCent') }} /
              {{
                yuanText(withdrawalDetail.withdrawal || {}, 'actualAmountCent')
              }}
            </div>
            <div class="admin-detail-key">余额类型</div>
            <div class="admin-detail-val">
              {{ text(withdrawalDetail.withdrawal?.balanceTypeLabel) }}
            </div>
            <div class="admin-detail-key">收款账户</div>
            <div class="admin-detail-val">
              {{ text(withdrawalDetail.withdrawal?.bankInfo?.bankName) }} ·
              {{
                text(
                  withdrawalDetail.withdrawal?.bankInfo?.cardNoMasked ||
                    withdrawalDetail.withdrawal?.bankInfo?.cardNoTail,
                )
              }}
            </div>
            <div class="admin-detail-key">状态 / 阶段</div>
            <div class="admin-detail-val">
              <BaseStatusTag
                :semantic="
                  tagByKey(withdrawalDetail.withdrawal?.status).semantic
                "
                :text="
                  withdrawalDetail.withdrawal?.statusLabel ||
                  tagByKey(withdrawalDetail.withdrawal?.status).label
                "
              />
              ·
              {{
                text(
                  withdrawalDetail.withdrawal?.reviewStageLabel ||
                    withdrawalDetail.withdrawal?.reviewStage,
                )
              }}
              <span
                v-if="withdrawalDetail.withdrawal?.needSecondReview"
                class="admin-chip"
                >大额双人复核</span
              >
            </div>
            <div class="admin-detail-key">审核人</div>
            <div class="admin-detail-val">
              {{ text(withdrawalDetail.withdrawal?.firstReviewerName) }} /
              {{ text(withdrawalDetail.withdrawal?.secondReviewerName) }}
            </div>
            <div class="admin-detail-key">驳回原因</div>
            <div class="admin-detail-val">
              {{ text(withdrawalDetail.withdrawal?.rejectReason) }}
            </div>
            <div class="admin-detail-key">渠道流水号</div>
            <div class="admin-detail-val">
              {{ text(withdrawalDetail.withdrawal?.channelTxnNo) }}
            </div>
            <div class="admin-detail-key">申请时间 / 审核 / 打款</div>
            <div class="admin-detail-val">
              {{ formatTime(withdrawalDetail.withdrawal?.createdAt) }} /
              {{ formatTime(withdrawalDetail.withdrawal?.reviewedAt) }} /
              {{ formatTime(withdrawalDetail.withdrawal?.paidAt) }}
            </div>
          </div>
        </div>
        <div class="admin-card">
          <div class="admin-card-title">咨询师钱包</div>
          <div class="admin-grid-3">
            <div class="admin-kpi">
              <div class="admin-kpi-label">平台余额</div>
              <div class="admin-kpi-value is-brand">
                {{
                  yuanText(withdrawalDetail.wallet || {}, 'platformBalanceCent')
                }}
              </div>
            </div>
            <div class="admin-kpi">
              <div class="admin-kpi-label">微信余额</div>
              <div class="admin-kpi-value is-brand">
                {{
                  yuanText(withdrawalDetail.wallet || {}, 'wechatBalanceCent')
                }}
              </div>
            </div>
            <div class="admin-kpi">
              <div class="admin-kpi-label">冻结金额</div>
              <div class="admin-kpi-value">
                {{ yuanText(withdrawalDetail.wallet || {}, 'frozenCent') }}
              </div>
            </div>
          </div>
        </div>
        <div class="admin-card">
          <div class="admin-card-title">
            账变流水（{{ listOf(withdrawalDetail.transactions).length }}）
          </div>
          <div
            v-if="listOf(withdrawalDetail.transactions).length === 0"
            class="admin-empty"
          >
            暂无流水
          </div>
          <div v-else class="admin-list">
            <div
              v-for="tr in listOf(withdrawalDetail.transactions)"
              :key="tr.transactionId"
              class="admin-list-item"
            >
              <div class="admin-list-main">
                <div class="admin-list-title">
                  {{ tr.typeLabel || tr.bizType }} · {{ tr.direction }} ¥{{
                    centsToYuan(tr.amountCent)
                  }}
                </div>
                <div class="admin-list-sub">
                  余额 {{ tr.balanceTypeLabel || tr.balanceType }} →
                  {{ yuanText(tr, 'balanceAfterCent') }} · {{ tr.remark }} ·
                  {{ formatTime(tr.createdAt) }}
                </div>
              </div>
            </div>
          </div>
        </div>
      </template>
    </AdminDetailModal>

    <AdminFormModal
      :loading="saving"
      :open="reviewOpen"
      :title="`提现审核 · ${reviewForm.withdrawNo}`"
      @close="reviewOpen = false"
      @ok="submitWithdrawalReview"
    >
      <div class="admin-muted" style="margin-bottom: 8px">
        {{
          reviewForm.needSecondReview
            ? '该笔为大额提现，需双人复核（初审 + 超管复核）'
            : '请确认提现申请信息后审核'
        }}
      </div>
      <div style="display: grid; grid-template-columns: 1fr 1fr; gap: 10px">
        <div>
          <div class="admin-muted" style="margin-bottom: 4px">审核决定*</div>
          <Select
            v-model:value="reviewForm.decision"
            :options="decisionOptions"
            style="width: 100%"
          />
        </div>
        <div>
          <div class="admin-muted" style="margin-bottom: 4px">
            原因码{{ reviewForm.decision === 'REJECT' ? '*' : '（选填）' }}
          </div>
          <Input
            v-model:value="reviewForm.reasonCode"
            placeholder="如 INFO_MISMATCH / RISK"
          />
        </div>
      </div>
      <div class="admin-muted" style="margin: 10px 0 4px">
        审核说明{{ reviewForm.decision === 'REJECT' ? '*' : '（选填）' }}
      </div>
      <Input.TextArea
        v-model:value="reviewForm.note"
        :rows="3"
        placeholder="驳回须填写原因码与说明"
      />
    </AdminFormModal>
  </div>
</template>
