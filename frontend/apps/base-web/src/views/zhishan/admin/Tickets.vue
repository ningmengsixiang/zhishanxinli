<script lang="ts" setup>
import { onMounted, reactive, ref } from 'vue';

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
  createConversationAccess,
  getConversationMessages,
  listTickets,
  reviewConversationAccess,
  ticketAction,
} from '#/api/zhishan-admin';

import { formatTime, listOf, tagByKey, text } from './admin-utils';
import AdminDetailModal from './AdminDetailModal.vue';
import AdminFormModal from './AdminFormModal.vue';

const loading = ref(false);
const acting = ref(false);
const error = ref('');
const rows = ref<any[]>([]);
const total = ref(0);
const pageSize = ref(20);
const filters = reactive({
  orderId: '',
  page: 1,
  sourceType: undefined as string | undefined,
  status: undefined as string | undefined,
  type: undefined as string | undefined,
});

const statusOptions = [
  { label: '待处理', value: 'OPEN' },
  { label: '处理中', value: 'PROCESSING' },
  { label: '已解决', value: 'RESOLVED' },
  { label: '已驳回', value: 'REJECTED' },
  { label: '已关闭', value: 'CLOSED' },
];
const typeOptions = [
  { label: '服务态度', value: 'SERVICE_ATTITUDE' },
  { label: '资质造假', value: 'FAKE_QUALIFICATION' },
  { label: '内容违规', value: 'CONTENT_VIOLATION' },
  { label: '退款纠纷', value: 'REFUND_DISPUTE' },
  { label: '其他', value: 'OTHER' },
];
const sourceOptions = [
  { label: '用户投诉', value: 'USER_COMPLAINT' },
  { label: '用户举报', value: 'USER_REPORT' },
  { label: '意见反馈', value: 'USER_FEEDBACK' },
  { label: '投诉建议', value: 'USER_SUGGESTION' },
  { label: '订单纠纷', value: 'ORDER_DISPUTE' },
  { label: '客服代建', value: 'CS_CREATED' },
];
const scopeOptions = [
  { label: '文本 TEXT', value: 'TEXT' },
  { label: '图片 IMAGE', value: 'IMAGE' },
  { label: '语音 VOICE', value: 'VOICE' },
  { label: '通话 CALL', value: 'CALL' },
];
const accessTimeOptions = [
  { label: '全部', value: 'ALL' },
  { label: '近 24 小时', value: '24H' },
  { label: '近 7 天', value: '7D' },
  { label: '近 30 天', value: '30D' },
];
const accessDecisionOptions = [
  { label: '批准 (APPROVE)', value: 'APPROVE' },
  { label: '驳回 (REJECT)', value: 'REJECT' },
];

const columns = [
  { key: 'title', title: '工单' },
  { dataIndex: 'typeLabel', key: 'typeLabel', title: '类型' },
  { dataIndex: 'userNickname', key: 'userNickname', title: '提交用户' },
  { dataIndex: 'orderId', key: 'orderId', title: '关联订单' },
  { key: 'status', title: '状态' },
  { key: 'handler', title: '处理人' },
  { key: 'createdAt', title: '创建时间' },
  { key: 'actions', title: '操作', width: 110 },
];

const detailOpen = ref(false);
const selected = ref<any>(null);
const actionInput = reactive({ conclusion: '', note: '', reply: '' });
const accessForm = reactive({
  orderId: '',
  reason: '',
  scope: ['TEXT'] as string[],
  timeRange: 'ALL',
});
const createdAccess = ref<any>(null);

const accessReviewOpen = ref(false);
const accessReviewForm = reactive({
  decision: 'APPROVE',
  note: '',
  requestId: '',
});
const accessViewOpen = ref(false);
const accessViewLoading = ref(false);
const accessViewError = ref('');
const accessViewData = ref<any>(null);
const accessViewForm = reactive({ conversationId: '', requestId: '' });

async function load() {
  loading.value = true;
  error.value = '';
  try {
    const data = await listTickets({
      orderId: filters.orderId.trim(),
      page: filters.page,
      sourceType: filters.sourceType,
      status: filters.status,
      type: filters.type,
    });
    rows.value = data.items || [];
    total.value = data.total || 0;
    pageSize.value = data.pageSize || 20;
    if (selected.value) {
      const fresh = rows.value.find(
        (t) => t.ticketId === selected.value.ticketId,
      );
      if (fresh) selected.value = fresh;
    }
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
  filters.orderId = '';
  filters.status = undefined;
  filters.type = undefined;
  filters.sourceType = undefined;
  filters.page = 1;
  load();
}

function openDetail(record: any) {
  selected.value = record;
  Object.assign(actionInput, { conclusion: '', note: '', reply: '' });
  Object.assign(accessForm, {
    orderId: record.orderId ? String(record.orderId) : '',
    reason: '',
    scope: ['TEXT'],
    timeRange: 'ALL',
  });
  createdAccess.value = null;
  detailOpen.value = true;
}

async function doTicketAction(action: string) {
  const body: Record<string, any> = { action };
  if (action === 'REPLY') {
    if (!actionInput.reply.trim()) {
      message.warning('请填写回复内容');
      return;
    }
    body.reply = actionInput.reply.trim();
  }
  if (action === 'RESOLVE' || action === 'REJECT') {
    if (!actionInput.conclusion.trim() || !actionInput.note.trim()) {
      message.warning('请填写处理结论与处理记录');
      return;
    }
    body.conclusion = actionInput.conclusion.trim();
    body.note = actionInput.note.trim();
    if (actionInput.reply.trim()) body.reply = actionInput.reply.trim();
  }
  if (action === 'CLOSE') {
    if (!actionInput.conclusion.trim()) {
      message.warning('请填写关闭原因');
      return;
    }
    body.note = actionInput.conclusion.trim();
    if (actionInput.reply.trim()) body.reply = actionInput.reply.trim();
  }
  if (action === 'ACCEPT' && actionInput.reply.trim())
    body.reply = actionInput.reply.trim();
  acting.value = true;
  try {
    await ticketAction(String(selected.value.ticketId), body);
    message.success('工单处理成功');
    Object.assign(actionInput, { conclusion: '', note: '', reply: '' });
    await load();
  } catch (error_) {
    message.error(error_ instanceof Error ? error_.message : '操作失败');
  } finally {
    acting.value = false;
  }
}

async function submitAccess() {
  if (
    !accessForm.orderId.trim() ||
    !accessForm.reason.trim() ||
    accessForm.scope.length === 0
  ) {
    message.warning('请填写订单 ID、调阅范围与原因');
    return;
  }
  acting.value = true;
  try {
    const result = await createConversationAccess({
      orderId: Number(accessForm.orderId.trim()),
      reason: accessForm.reason.trim(),
      scope: accessForm.scope,
      ticketId: selected.value.ticketId,
      timeRange: accessForm.timeRange,
    });
    createdAccess.value = result;
    message.success(`调阅申请已提交：${result.requestNo}`);
  } catch (error_) {
    message.error(error_ instanceof Error ? error_.message : '提交失败');
  } finally {
    acting.value = false;
  }
}

function openAccessReview() {
  Object.assign(accessReviewForm, {
    decision: 'APPROVE',
    note: '',
    requestId: '',
  });
  accessReviewOpen.value = true;
}
async function submitAccessReview() {
  if (!accessReviewForm.requestId.trim()) {
    message.warning('请输入调阅申请 ID 或编号');
    return;
  }
  if (accessReviewForm.decision === 'REJECT' && !accessReviewForm.note.trim()) {
    message.warning('驳回须填写原因');
    return;
  }
  acting.value = true;
  try {
    await reviewConversationAccess(accessReviewForm.requestId.trim(), {
      decision: accessReviewForm.decision,
      note: accessReviewForm.note.trim() || undefined,
    });
    message.success(
      accessReviewForm.decision === 'APPROVE'
        ? '调阅申请已批准'
        : '调阅申请已驳回',
    );
    accessReviewOpen.value = false;
  } catch (error_) {
    message.error(error_ instanceof Error ? error_.message : '审批失败');
  } finally {
    acting.value = false;
  }
}

function openAccessView() {
  accessViewData.value = null;
  accessViewError.value = '';
  Object.assign(accessViewForm, { conversationId: '', requestId: '' });
  accessViewOpen.value = true;
}
async function loadMessages() {
  if (
    !accessViewForm.requestId.trim() ||
    !accessViewForm.conversationId.trim()
  ) {
    message.warning('请输入申请 ID 与会话 ID');
    return;
  }
  accessViewLoading.value = true;
  accessViewError.value = '';
  accessViewData.value = null;
  try {
    accessViewData.value = await getConversationMessages(
      accessViewForm.conversationId.trim(),
      accessViewForm.requestId.trim(),
    );
  } catch (error_) {
    accessViewError.value =
      error_ instanceof Error ? error_.message : '加载失败';
  } finally {
    accessViewLoading.value = false;
  }
}

onMounted(() => {
  load();
});
</script>

<template>
  <!-- eslint-disable vue/html-closing-bracket-newline -->
  <div class="admin-page">
    <div class="admin-toolbar">
      <Select
        v-model:value="filters.status"
        :options="statusOptions"
        allow-clear
        placeholder="工单状态"
        style="width: 130px"
      />
      <Select
        v-model:value="filters.type"
        :options="typeOptions"
        allow-clear
        placeholder="工单类型"
        style="width: 140px"
      />
      <Select
        v-model:value="filters.sourceType"
        :options="sourceOptions"
        allow-clear
        placeholder="来源"
        style="width: 140px"
      />
      <Input
        v-model:value="filters.orderId"
        allow-clear
        placeholder="订单 ID"
        style="width: 120px"
        @press-enter="search"
      />
      <Button type="primary" @click="search">查询</Button>
      <Button @click="resetFilters">重置</Button>
      <span style="flex: 1"></span>
      <Button @click="openAccessReview">调阅审批</Button>
      <Button @click="openAccessView">查看调阅会话</Button>
    </div>

    <div v-if="error" class="admin-error">{{ error }}</div>

    <div class="admin-card">
      <div class="admin-card-title">投诉举报与工单（共 {{ total }} 条）</div>
      <Table
        :columns="columns"
        :data-source="rows"
        :loading="loading"
        :pagination="false"
        :scroll="{ x: 1100 }"
        row-key="ticketId"
        size="small"
      >
        <template #bodyCell="{ column, record }">
          <template v-if="column.key === 'title'">
            <div style="font-weight: 500">{{ text(record.title) }}</div>
            <div class="admin-muted">
              {{ record.ticketNo }} ·
              {{ text(record.sourceLabel || record.sourceType) }}
            </div>
          </template>
          <template v-else-if="column.key === 'status'">
            <BaseStatusTag
              :semantic="tagByKey(record.status).semantic"
              :text="record.statusLabel || tagByKey(record.status).label"
            />
            <span
              v-if="record.firstResponseOverdue || record.resolveOverdue"
              class="admin-chip"
              style="margin-left: 4px; color: #b42318; background: #fef3f2"
              >SLA 超时</span
            >
          </template>
          <template v-else-if="column.key === 'handler'">
            {{ text(record.handlerName || record.handlerAdminId) }}
          </template>
          <template v-else-if="column.key === 'createdAt'">
            {{ formatTime(record.createdAt) }}
          </template>
          <template v-else-if="column.key === 'actions'">
            <button class="admin-link" @click="openDetail(record)">
              查看 / 处理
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
      :title="`工单详情 · ${selected?.ticketNo || ''}`"
      @close="detailOpen = false"
    >
      <template v-if="selected">
        <div class="admin-card">
          <div class="admin-card-title">工单信息</div>
          <div class="admin-detail-grid">
            <div class="admin-detail-key">工单号</div>
            <div class="admin-detail-val">{{ selected.ticketNo }}</div>
            <div class="admin-detail-key">标题</div>
            <div class="admin-detail-val">{{ text(selected.title) }}</div>
            <div class="admin-detail-key">类型 / 来源</div>
            <div class="admin-detail-val">
              {{ selected.typeLabel }} /
              {{ selected.sourceLabel || selected.sourceType }}
            </div>
            <div class="admin-detail-key">状态</div>
            <div class="admin-detail-val">
              <BaseStatusTag
                :semantic="tagByKey(selected.status).semantic"
                :text="selected.statusLabel || tagByKey(selected.status).label"
              />
            </div>
            <div class="admin-detail-key">提交用户</div>
            <div class="admin-detail-val">
              {{ text(selected.userNickname || selected.userId) }}
            </div>
            <div class="admin-detail-key">关联订单</div>
            <div class="admin-detail-val">
              {{ text(selected.orderId) }} · 会话 {{ text(selected.sessionId) }}
            </div>
            <div class="admin-detail-key">首次响应 SLA</div>
            <div class="admin-detail-val">
              {{ formatTime(selected.slaFirstResponseAt) }}
              <span
                v-if="selected.firstResponseOverdue"
                class="admin-chip"
                style="color: #b42318; background: #fef3f2"
                >已超时</span
              >
            </div>
            <div class="admin-detail-key">办结 SLA</div>
            <div class="admin-detail-val">
              {{ formatTime(selected.slaResolveAt) }}
              <span
                v-if="selected.resolveOverdue"
                class="admin-chip"
                style="color: #b42318; background: #fef3f2"
                >已超时</span
              >
            </div>
            <div class="admin-detail-key">处理人</div>
            <div class="admin-detail-val">
              {{ text(selected.handlerName || selected.handlerAdminId) }}
            </div>
            <div class="admin-detail-key">诉求内容</div>
            <div class="admin-detail-val">{{ text(selected.content) }}</div>
            <div class="admin-detail-key">处理结论</div>
            <div class="admin-detail-val">{{ text(selected.conclusion) }}</div>
            <div class="admin-detail-key">回复内容</div>
            <div class="admin-detail-val">{{ text(selected.reply) }}</div>
            <div class="admin-detail-key">创建时间</div>
            <div class="admin-detail-val">
              {{ formatTime(selected.createdAt) }}
            </div>
          </div>
          <div
            v-if="listOf(selected.attachments).length > 0"
            style="margin-top: 10px"
          >
            <div class="admin-muted" style="margin-bottom: 4px">附件</div>
            <div class="admin-list">
              <div
                v-for="(att, idx) in listOf(selected.attachments)"
                :key="idx"
                class="admin-list-item"
              >
                <div class="admin-list-main">
                  <div class="admin-list-sub">
                    {{ typeof att === 'string' ? att : JSON.stringify(att) }}
                  </div>
                </div>
              </div>
            </div>
          </div>
        </div>

        <div class="admin-card">
          <div class="admin-card-title">工单处理</div>
          <div v-if="selected.status === 'CLOSED'" class="admin-muted">
            工单已关闭，不可继续操作。
          </div>
          <div v-else class="admin-page">
            <div>
              <div class="admin-muted" style="margin-bottom: 4px">处理动作</div>
              <div class="admin-toolbar">
                <Button
                  v-if="selected.status === 'OPEN'"
                  type="primary"
                  :loading="acting"
                  @click="doTicketAction('ACCEPT')"
                >
                  接单
                </Button>
                <Button
                  v-if="selected.status === 'PROCESSING'"
                  type="primary"
                  :loading="acting"
                  @click="doTicketAction('RESOLVE')"
                >
                  办结（解决）
                </Button>
                <Button
                  v-if="selected.status === 'PROCESSING'"
                  danger
                  :loading="acting"
                  @click="doTicketAction('REJECT')"
                >
                  驳回
                </Button>
                <Button :loading="acting" @click="doTicketAction('REPLY')">
                  发送回复
                </Button>
                <Button :loading="acting" @click="doTicketAction('CLOSE')">
                  关闭工单
                </Button>
              </div>
            </div>
            <div
              style="display: grid; grid-template-columns: 1fr 1fr; gap: 10px"
            >
              <div>
                <div class="admin-muted" style="margin-bottom: 4px">
                  回复用户内容（接单附带回复 / 发送回复必填）
                </div>
                <Input.TextArea
                  v-model:value="actionInput.reply"
                  :rows="2"
                  placeholder="输入给用户的回复"
                />
              </div>
              <div>
                <div class="admin-muted" style="margin-bottom: 4px">
                  处理结论 / 关闭原因
                </div>
                <Input.TextArea
                  v-model:value="actionInput.conclusion"
                  :rows="2"
                  placeholder="办结/驳回必填结论；关闭必填原因"
                />
              </div>
              <div style="grid-column: span 2">
                <div class="admin-muted" style="margin-bottom: 4px">
                  处理记录（办结/驳回/关闭必填）
                </div>
                <Input.TextArea
                  v-model:value="actionInput.note"
                  :rows="2"
                  placeholder="记录本次处理经过"
                />
              </div>
            </div>
          </div>
        </div>

        <div class="admin-card">
          <div class="admin-card-title">会话调阅申请</div>
          <div
            v-if="!selected.sessionId || !selected.orderId"
            class="admin-muted"
          >
            该工单未关联订单会话，无需调阅。
          </div>
          <div v-else class="admin-page">
            <div class="admin-muted">
              涉及用户隐私，调阅需填写原因并经另一名具备「调阅审批」权限的管理员批准；批准后在有效期内可只读查看含水印的消息。
            </div>
            <div
              style="display: grid; grid-template-columns: 1fr 1fr; gap: 10px"
            >
              <div>
                <div class="admin-muted" style="margin-bottom: 4px">
                  订单 ID*
                </div>
                <Input
                  v-model:value="accessForm.orderId"
                  placeholder="订单 ID"
                />
              </div>
              <div>
                <div class="admin-muted" style="margin-bottom: 4px">
                  时间范围*
                </div>
                <Select
                  v-model:value="accessForm.timeRange"
                  :options="accessTimeOptions"
                  style="width: 100%"
                />
              </div>
              <div style="grid-column: span 2">
                <div class="admin-muted" style="margin-bottom: 4px">
                  调阅范围*
                </div>
                <div class="admin-toolbar">
                  <label
                    v-for="scope in scopeOptions"
                    :key="scope.value"
                    style="margin-right: 10px; font-size: 12px"
                  >
                    <input
                      v-model="accessForm.scope"
                      :value="scope.value"
                      type="checkbox"
                    />
                    {{ scope.label }}
                  </label>
                </div>
              </div>
              <div style="grid-column: span 2">
                <div class="admin-muted" style="margin-bottom: 4px">
                  调阅原因*（≤500 字）
                </div>
                <Input.TextArea
                  v-model:value="accessForm.reason"
                  :rows="2"
                  placeholder="请说明调阅必要性"
                />
              </div>
            </div>
            <div class="admin-toolbar">
              <Button :loading="acting" type="primary" @click="submitAccess">
                提交调阅申请
              </Button>
              <span v-if="createdAccess" class="admin-chip">
                已提交：{{ createdAccess.requestNo }}（ID
                {{ createdAccess.requestId }}），待审批
              </span>
            </div>
          </div>
        </div>

        <div class="admin-card">
          <div class="admin-card-title">
            处理记录（{{ listOf(selected.events).length }}）
          </div>
          <div v-if="listOf(selected.events).length === 0" class="admin-empty">
            暂无处理记录
          </div>
          <div v-else class="admin-list">
            <div
              v-for="(ev, idx) in listOf(selected.events)"
              :key="idx"
              class="admin-list-item"
            >
              <div class="admin-list-main">
                <div class="admin-list-title">
                  <span class="admin-chip">{{ ev.action }}</span>
                  {{ ev.content || '—' }}
                </div>
                <div class="admin-list-sub">
                  {{ ev.operatorType }} #{{ ev.operatorId }} ·
                  {{ formatTime(ev.createdAt) }}
                </div>
              </div>
            </div>
          </div>
        </div>
      </template>
    </AdminDetailModal>

    <AdminFormModal
      :loading="acting"
      :open="accessReviewOpen"
      title="会话调阅审批"
      @close="accessReviewOpen = false"
      @ok="submitAccessReview"
    >
      <div class="admin-muted" style="margin-bottom: 4px">
        调阅申请 ID 或申请编号*（如 1 / AR20261229000001）
      </div>
      <Input
        v-model:value="accessReviewForm.requestId"
        style="margin-bottom: 10px"
        placeholder="输入申请 ID / 申请编号"
      />
      <div class="admin-muted" style="margin-bottom: 4px">审批决定*</div>
      <Select
        v-model:value="accessReviewForm.decision"
        :options="accessDecisionOptions"
        style="width: 100%; margin-bottom: 10px"
      />
      <div class="admin-muted" style="margin-bottom: 4px">
        审批说明{{ accessReviewForm.decision === 'REJECT' ? '*' : '（选填）' }}
      </div>
      <Input.TextArea
        v-model:value="accessReviewForm.note"
        :rows="2"
        placeholder="驳回须填写原因"
      />
    </AdminFormModal>

    <AdminDetailModal
      :open="accessViewOpen"
      title="只读查看调阅会话"
      @close="accessViewOpen = false"
    >
      <div class="admin-toolbar">
        <Input
          v-model:value="accessViewForm.requestId"
          placeholder="申请 ID / 编号"
          style="width: 190px"
        />
        <Input
          v-model:value="accessViewForm.conversationId"
          placeholder="会话 ID"
          style="width: 160px"
        />
        <Button
          :loading="accessViewLoading"
          type="primary"
          @click="loadMessages"
        >
          加载消息
        </Button>
      </div>
      <div v-if="accessViewError" class="admin-error">
        {{ accessViewError }}
      </div>
      <template v-else-if="accessViewData">
        <div class="admin-card">
          <div class="admin-muted">
            只读水印：{{
              accessViewData.watermarkText || accessViewData.watermarkToken
            }}
            · 到期时间 {{ formatTime(accessViewData.expiresAt) }} · 申请范围
            {{ (accessViewData.scope || []).join(' / ') }}
          </div>
        </div>
        <div
          v-if="listOf(accessViewData.messages).length === 0"
          class="admin-empty"
        >
          会话暂无消息
        </div>
        <div v-else class="admin-list">
          <div
            v-for="(msg, idx) in listOf(accessViewData.messages)"
            :key="idx"
            class="admin-list-item"
          >
            <div class="admin-list-main">
              <div class="admin-list-title">
                {{ text(msg.senderRole || msg.senderType) }} #{{
                  text(msg.senderId)
                }}
                <span class="admin-chip">{{
                  text(msg.msgType || msg.type)
                }}</span>
              </div>
              <div class="admin-pre-line">
                {{ text(msg.content || msg.text || JSON.stringify(msg)) }}
              </div>
              <div class="admin-list-sub">
                {{ formatTime(msg.sentAt || msg.createdAt) }}
              </div>
            </div>
          </div>
        </div>
      </template>
    </AdminDetailModal>
  </div>
</template>
