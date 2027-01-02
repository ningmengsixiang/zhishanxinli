<script lang="ts" setup>
import { onMounted, reactive, ref } from 'vue';
import { useRoute } from 'vue-router';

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
  createRefund,
  getOrderDetail,
  listOrders,
  reviewRefund,
} from '#/api/zhishan-admin';

import {
  centsToYuan,
  formatTime,
  listOf,
  statusTag,
  tagByKey,
  text,
  yuanText,
} from './admin-utils';
import AdminDetailModal from './AdminDetailModal.vue';
import AdminFormModal from './AdminFormModal.vue';

const route = useRoute();
const loading = ref(false);
const error = ref('');
const rows = ref<any[]>([]);
const total = ref(0);
const pageSize = ref(20);
const filters = reactive({
  orderNo: '',
  page: 1,
  phoneSuffix: '',
  status: undefined as string | undefined,
  type: undefined as string | undefined,
});

const typeOptions = [
  { label: '心理咨询', value: 'CONSULT' },
  { label: '心理倾听', value: 'LISTENING' },
  { label: '心理测评', value: 'ASSESSMENT' },
];
const statusOptions = [
  { label: '待支付', value: 'PENDING_PAY' },
  { label: '待确认', value: 'PENDING_CONFIRM' },
  { label: '待咨询', value: 'PENDING_CONSULT' },
  { label: '待服务', value: 'PENDING_SERVE' },
  { label: '服务中', value: 'SERVING' },
  { label: '待评价', value: 'PENDING_EVALUATE' },
  { label: '已完成', value: 'COMPLETED' },
  { label: '已取消', value: 'CANCELED' },
  { label: '已退款', value: 'REFUNDED' },
];
const responsibilityOptions = [
  { label: '平台责任 (PLATFORM)', value: 'PLATFORM' },
  { label: '咨询师责任 (COUNSELOR)', value: 'COUNSELOR' },
  { label: '用户责任 (USER)', value: 'USER' },
];
const refundTypeOptions = [
  { label: '全额退款 (FULL)', value: 'FULL' },
  { label: '部分退款 (PARTIAL)', value: 'PARTIAL' },
];
const decisionOptions = [
  { label: '通过 (APPROVE)', value: 'APPROVE' },
  { label: '驳回 (REJECT)', value: 'REJECT' },
];

const columns = [
  { key: 'orderNo', title: '订单号' },
  { dataIndex: 'typeLabel', key: 'typeLabel', title: '类型' },
  { dataIndex: 'userNickname', key: 'userNickname', title: '用户' },
  { dataIndex: 'phoneMasked', key: 'phoneMasked', title: '手机号' },
  { dataIndex: 'counselorName', key: 'counselorName', title: '咨询师' },
  { key: 'amount', title: '实付' },
  { key: 'status', title: '状态' },
  { dataIndex: 'refundStatus', key: 'refundStatus', title: '退款' },
  { key: 'createdAt', title: '下单时间' },
  { key: 'actions', title: '操作', width: 90 },
];

const detailOpen = ref(false);
const detailLoading = ref(false);
const detailError = ref('');
const detail = ref<any>(null);
const currentOrderId = ref('');

const saving = ref(false);
const refundOpen = ref(false);
const refundForm = reactive({
  amountYuan: '',
  reason: '',
  refundType: 'FULL',
  responsibility: 'PLATFORM',
});
const reviewOpen = ref(false);
const reviewForm = reactive({
  decision: 'APPROVE',
  note: '',
  reasonCode: '',
  refundId: 0,
  refundNo: '',
});

async function load() {
  loading.value = true;
  error.value = '';
  try {
    const data = await listOrders({
      orderNo: filters.orderNo.trim(),
      page: filters.page,
      phoneSuffix: filters.phoneSuffix.trim(),
      status: filters.status,
      type: filters.type,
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
  filters.orderNo = '';
  filters.phoneSuffix = '';
  filters.type = undefined;
  filters.status = undefined;
  filters.page = 1;
  load();
}

async function loadDetail(orderId: string) {
  detailLoading.value = true;
  detailError.value = '';
  try {
    detail.value = await getOrderDetail(orderId);
  } catch (error_) {
    detailError.value =
      error_ instanceof Error ? error_.message : '加载详情失败';
  } finally {
    detailLoading.value = false;
  }
}

async function openDetail(record: any) {
  currentOrderId.value = String(record.orderId);
  detailOpen.value = true;
  detail.value = null;
  await loadDetail(currentOrderId.value);
}

function openRefundForm() {
  Object.assign(refundForm, {
    amountYuan: detail.value?.order?.paidAmountYuan || '',
    reason: '',
    refundType: 'FULL',
    responsibility: 'PLATFORM',
  });
  refundOpen.value = true;
}

async function submitRefund() {
  const amount = Number(refundForm.amountYuan);
  if (!refundForm.amountYuan || Number.isNaN(amount) || amount <= 0) {
    message.warning('请填写正确的退款金额');
    return;
  }
  if (!refundForm.reason.trim()) {
    message.warning('请填写退款原因');
    return;
  }
  saving.value = true;
  try {
    await createRefund({
      amountCent: Math.round(amount * 100),
      orderId: currentOrderId.value,
      reason: refundForm.reason.trim(),
      refundType: refundForm.refundType,
      responsibility: refundForm.responsibility,
    });
    message.success('退款申请已发起，待复核');
    refundOpen.value = false;
    await loadDetail(currentOrderId.value);
    await load();
  } catch (error_) {
    message.error(error_ instanceof Error ? error_.message : '发起失败');
  } finally {
    saving.value = false;
  }
}

function openRefundReview(refund: any) {
  Object.assign(reviewForm, {
    decision: 'APPROVE',
    note: '',
    reasonCode: '',
    refundId: refund.refundOrderId ?? refund.refundId,
    refundNo: refund.refundNo,
  });
  reviewOpen.value = true;
}

async function submitRefundReview() {
  if (
    reviewForm.decision === 'REJECT' &&
    (!reviewForm.reasonCode.trim() || !reviewForm.note.trim())
  ) {
    message.warning('驳回须填写原因码与说明');
    return;
  }
  saving.value = true;
  try {
    await reviewRefund(reviewForm.refundId, {
      decision: reviewForm.decision,
      note: reviewForm.note.trim() || undefined,
      reasonCode: reviewForm.reasonCode.trim() || undefined,
    });
    message.success('退款复核已提交');
    reviewOpen.value = false;
    await loadDetail(currentOrderId.value);
    await load();
  } catch (error_) {
    message.error(error_ instanceof Error ? error_.message : '复核失败');
  } finally {
    saving.value = false;
  }
}

onMounted(() => {
  load();
  const queryId = route.query.id ? String(route.query.id) : '';
  if (queryId) {
    currentOrderId.value = queryId;
    detailOpen.value = true;
    loadDetail(queryId);
  }
});
</script>

<template>
  <!-- eslint-disable vue/html-closing-bracket-newline -->
  <div class="admin-page">
    <div class="admin-toolbar">
      <Input
        v-model:value="filters.orderNo"
        allow-clear
        placeholder="订单号"
        style="width: 200px"
        @press-enter="search"
      />
      <Input
        v-model:value="filters.phoneSuffix"
        allow-clear
        :maxlength="11"
        placeholder="手机号后 4-11 位"
        style="width: 150px"
        @press-enter="search"
      />
      <Select
        v-model:value="filters.type"
        :options="typeOptions"
        allow-clear
        placeholder="订单类型"
        style="width: 130px"
      />
      <Select
        v-model:value="filters.status"
        :options="statusOptions"
        allow-clear
        placeholder="订单状态"
        style="width: 150px"
      />
      <Button type="primary" @click="search">查询</Button>
      <Button @click="resetFilters">重置</Button>
    </div>

    <div v-if="error" class="admin-error">{{ error }}</div>

    <div class="admin-card">
      <div class="admin-card-title">订单列表（共 {{ total }} 单）</div>
      <Table
        :columns="columns"
        :data-source="rows"
        :loading="loading"
        :pagination="false"
        :scroll="{ x: 1150 }"
        row-key="orderId"
        size="small"
      >
        <template #bodyCell="{ column, record }">
          <template v-if="column.key === 'orderNo'">
            <div style="font-weight: 500">{{ text(record.orderNo) }}</div>
            <div class="admin-muted">{{ record.orderId }}</div>
          </template>
          <template v-else-if="column.key === 'status'">
            <BaseStatusTag
              :semantic="statusTag(record).semantic"
              :text="statusTag(record).label"
            />
          </template>
          <template v-else-if="column.key === 'amount'">
            {{ yuanText(record, 'paidAmountCent', 'paidAmountYuan') }}
          </template>
          <template v-else-if="column.key === 'createdAt'">
            {{ formatTime(record.createdAt) }}
          </template>
          <template v-else-if="column.key === 'actions'">
            <button class="admin-link" @click="openDetail(record)">
              查看详情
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

    <AdminDetailModal
      :open="detailOpen"
      :title="`订单详情 · ${detail?.order?.orderNo || ''}`"
      @close="detailOpen = false"
    >
      <div v-if="detailLoading" class="admin-empty">加载中…</div>
      <div v-else-if="detailError" class="admin-error">{{ detailError }}</div>
      <template v-else-if="detail">
        <div class="admin-card">
          <div class="admin-card-title">订单信息</div>
          <div class="admin-detail-grid">
            <div class="admin-detail-key">订单号</div>
            <div class="admin-detail-val">{{ detail.order?.orderNo }}</div>
            <div class="admin-detail-key">类型 / 状态</div>
            <div class="admin-detail-val">
              {{ detail.order?.typeLabel }}（{{ detail.order?.type }}） ·
              <BaseStatusTag
                :semantic="statusTag(detail.order || {}).semantic"
                :text="statusTag(detail.order || {}).label"
              />
            </div>
            <div class="admin-detail-key">用户</div>
            <div class="admin-detail-val">
              {{ text(detail.order?.userNickname) }}（{{
                text(detail.order?.phoneMasked)
              }}）
            </div>
            <div class="admin-detail-key">咨询师</div>
            <div class="admin-detail-val">
              {{ text(detail.order?.counselorName) }}
            </div>
            <div class="admin-detail-key">服务方式</div>
            <div class="admin-detail-val">
              {{
                text(
                  detail.order?.serviceModeLabel || detail.order?.serviceMode,
                )
              }}
            </div>
            <div class="admin-detail-key">金额</div>
            <div class="admin-detail-val">
              实付
              {{
                yuanText(detail.order || {}, 'paidAmountCent', 'paidAmountYuan')
              }}
              / 原价 {{ yuanText(detail.order || {}, 'totalAmountCent') }} /
              优惠 {{ yuanText(detail.order || {}, 'discountCent') }}
            </div>
            <div class="admin-detail-key">支付渠道</div>
            <div class="admin-detail-val">
              {{ text(detail.payment?.channel || detail.order?.payChannel) }} ·
              支付时间
              {{ formatTime(detail.payment?.paidAt || detail.order?.paidAt) }}
            </div>
            <div class="admin-detail-key">退款状态</div>
            <div class="admin-detail-val">
              {{ text(detail.order?.refundStatus) }}
            </div>
            <div class="admin-detail-key">下单时间</div>
            <div class="admin-detail-val">
              {{ formatTime(detail.order?.createdAt) }}
            </div>
            <div class="admin-detail-key">问题描述</div>
            <div class="admin-detail-val">
              {{ text(detail.order?.questionDesc) }}
            </div>
            <div class="admin-detail-key">取消原因</div>
            <div class="admin-detail-val">
              {{ text(detail.order?.cancelReason) }}
            </div>
            <div class="admin-detail-key">会话</div>
            <div class="admin-detail-val">
              {{
                detail.conversation?.conversationId
                  ? `会话 ${detail.conversation.conversationId}`
                  : '—'
              }}
            </div>
          </div>
        </div>

        <div class="admin-card">
          <div class="admin-card-title">
            退款记录（{{ listOf(detail.order?.refunds).length }}）
          </div>
          <div class="admin-toolbar" style="margin-bottom: 10px">
            <Button size="small" type="primary" @click="openRefundForm">
              发起退款 / 仲裁
            </Button>
            <span class="admin-muted"
              >大额退款进入双人复核；发起人不可自行复核同一退款</span
            >
          </div>
          <div
            v-if="listOf(detail.order?.refunds).length === 0"
            class="admin-empty"
          >
            暂无退款记录
          </div>
          <div v-else class="admin-list">
            <div
              v-for="refund in listOf(detail.order?.refunds)"
              :key="refund.refundOrderId || refund.refundId"
              class="admin-list-item"
            >
              <div class="admin-list-main">
                <div class="admin-list-title">
                  <span>{{ refund.refundNo }}</span>
                  <BaseStatusTag
                    :semantic="tagByKey(refund.status).semantic"
                    :text="refund.statusLabel || tagByKey(refund.status).label"
                  />
                  <span class="admin-chip">{{ refund.refundType }}</span>
                  <span v-if="refund.needSecondReview" class="admin-chip"
                    >双人复核</span
                  >
                  <span class="admin-chip"
                    >阶段 {{ refund.reviewStage || '—' }}</span
                  >
                </div>
                <div class="admin-list-sub">
                  金额 ¥{{ centsToYuan(refund.amountCent) }} · 责任方
                  {{ text(refund.responsibility) }} · 发起人
                  {{ text(refund.firstReviewerId) }} ·
                  {{ formatTime(refund.createdAt) }}
                </div>
              </div>
              <Button
                v-if="refund.status === 'PENDING_REVIEW'"
                size="small"
                type="primary"
                @click="openRefundReview(refund)"
              >
                复核
              </Button>
            </div>
          </div>
        </div>

        <div class="admin-card">
          <div class="admin-card-title">
            状态时间线（{{ listOf(detail.timeline).length }}）
          </div>
          <div v-if="listOf(detail.timeline).length === 0" class="admin-empty">
            暂无时间线
          </div>
          <div v-else class="admin-list">
            <div
              v-for="(item, idx) in listOf(detail.timeline)"
              :key="idx"
              class="admin-list-item"
            >
              <div class="admin-list-main">
                <div class="admin-list-title">
                  {{ item.fromStatus || '—' }} → {{ item.toStatus || '—' }}
                </div>
                <div class="admin-list-sub">
                  操作人 {{ text(item.actorRole) }} #{{ text(item.actorId) }} ·
                  {{ text(item.reason) }} · {{ formatTime(item.createdAt) }}
                </div>
              </div>
            </div>
          </div>
        </div>

        <div v-if="detail.evaluation" class="admin-card">
          <div class="admin-card-title">用户评价</div>
          <div class="admin-detail-grid">
            <div class="admin-detail-key">评分</div>
            <div class="admin-detail-val">
              {{ detail.evaluation.rating }} 星
            </div>
            <div class="admin-detail-key">内容</div>
            <div class="admin-detail-val">
              {{ text(detail.evaluation.content) }}
            </div>
            <div class="admin-detail-key">回复</div>
            <div class="admin-detail-val">
              {{ text(detail.evaluation.replyContent) }}
            </div>
          </div>
        </div>
      </template>
    </AdminDetailModal>

    <AdminFormModal
      :loading="saving"
      :open="refundOpen"
      title="发起退款 / 仲裁"
      @close="refundOpen = false"
      @ok="submitRefund"
    >
      <div style="display: grid; grid-template-columns: 1fr 1fr; gap: 10px">
        <div>
          <div class="admin-muted" style="margin-bottom: 4px">责任方*</div>
          <Select
            v-model:value="refundForm.responsibility"
            :options="responsibilityOptions"
            style="width: 100%"
          />
        </div>
        <div>
          <div class="admin-muted" style="margin-bottom: 4px">退款类型*</div>
          <Select
            v-model:value="refundForm.refundType"
            :options="refundTypeOptions"
            style="width: 100%"
          />
        </div>
        <div>
          <div class="admin-muted" style="margin-bottom: 4px">
            退款金额（元）*
          </div>
          <Input
            v-model:value="refundForm.amountYuan"
            placeholder="如 100.00"
          />
        </div>
      </div>
      <div class="admin-muted" style="margin: 10px 0 4px">退款原因*</div>
      <Input.TextArea
        v-model:value="refundForm.reason"
        :rows="3"
        placeholder="请填写退款原因"
      />
    </AdminFormModal>

    <AdminFormModal
      :loading="saving"
      :open="reviewOpen"
      :title="`退款复核 · ${reviewForm.refundNo}`"
      @close="reviewOpen = false"
      @ok="submitRefundReview"
    >
      <div style="display: grid; grid-template-columns: 1fr 1fr; gap: 10px">
        <div>
          <div class="admin-muted" style="margin-bottom: 4px">复核决定*</div>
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
            placeholder="如 RISK / EVIDENCE_INSUFFICIENT"
          />
        </div>
      </div>
      <div class="admin-muted" style="margin: 10px 0 4px">
        复核说明{{ reviewForm.decision === 'REJECT' ? '*' : '（选填）' }}
      </div>
      <Input.TextArea
        v-model:value="reviewForm.note"
        :rows="3"
        placeholder="驳回须填写原因码与说明"
      />
    </AdminFormModal>
  </div>
</template>
