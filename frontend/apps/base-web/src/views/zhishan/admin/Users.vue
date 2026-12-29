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
  getUserDetail,
  listUsers,
  updateUserStatus,
} from '#/api/zhishan-admin';

import { formatTime, listOf, statusTag, text, yuanText } from './admin-utils';
import AdminDetailModal from './AdminDetailModal.vue';
import AdminFormModal from './AdminFormModal.vue';

const loading = ref(false);
const error = ref('');
const rows = ref<any[]>([]);
const total = ref(0);
const pageSize = ref(20);
const filters = reactive({
  keyword: '',
  page: 1,
  phoneSuffix: '',
  status: undefined as string | undefined,
});
const statusOptions = [
  { label: '正常', value: 'ACTIVE' },
  { label: '已冻结', value: 'FROZEN' },
];

const columns = [
  { key: 'nickname', title: '用户' },
  { dataIndex: 'phoneMasked', key: 'phoneMasked', title: '手机号' },
  { dataIndex: 'city', key: 'city', title: '城市' },
  { key: 'status', title: '状态' },
  { key: 'registeredAt', title: '注册时间' },
  { key: 'lastLoginAt', title: '最近登录' },
  { key: 'actions', title: '操作', width: 150 },
];
const orderCols = [
  { dataIndex: 'orderNo', key: 'orderNo', title: '订单号' },
  { dataIndex: 'typeLabel', key: 'typeLabel', title: '类型' },
  { key: 'amount', title: '实付' },
  { key: 'status', title: '状态' },
  { key: 'createdAt', title: '下单时间' },
];
const loginCols = [
  { dataIndex: 'loginType', key: 'loginType', title: '登录方式' },
  { key: 'result', title: '结果' },
  { dataIndex: 'reason', key: 'reason', title: '原因' },
  { dataIndex: 'ip', key: 'ip', title: 'IP' },
  { key: 'createdAt', title: '时间' },
];

const detailOpen = ref(false);
const detailLoading = ref(false);
const detail = ref<any>(null);

const statusOpen = ref(false);
const saving = ref(false);
const statusForm = reactive({
  action: 'FREEZE',
  nickname: '',
  reasonCode: '',
  reasonNote: '',
  userId: 0,
});

async function load() {
  loading.value = true;
  error.value = '';
  try {
    const data = await listUsers({
      keyword: filters.keyword.trim(),
      page: filters.page,
      phoneSuffix: filters.phoneSuffix.trim(),
      status: filters.status,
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
  filters.phoneSuffix = '';
  filters.status = undefined;
  filters.page = 1;
  load();
}

async function openDetail(record: any) {
  detailOpen.value = true;
  detailLoading.value = true;
  detail.value = null;
  try {
    detail.value = await getUserDetail(record.userId);
  } catch (error_) {
    message.error(error_ instanceof Error ? error_.message : '加载详情失败');
  } finally {
    detailLoading.value = false;
  }
}

function openStatus(record: any) {
  Object.assign(statusForm, {
    action: record.status === 'ACTIVE' ? 'FREEZE' : 'UNFREEZE',
    nickname: record.nickname,
    reasonCode: '',
    reasonNote: '',
    userId: record.userId,
  });
  statusOpen.value = true;
}

async function submitStatus() {
  if (!statusForm.reasonCode.trim() || !statusForm.reasonNote.trim()) {
    message.warning('请填写原因码与原因说明');
    return;
  }
  saving.value = true;
  try {
    await updateUserStatus(statusForm.userId, {
      action: statusForm.action,
      reasonCode: statusForm.reasonCode.trim(),
      reasonNote: statusForm.reasonNote.trim(),
    });
    message.success(
      statusForm.action === 'FREEZE' ? '用户已冻结' : '用户已解冻',
    );
    statusOpen.value = false;
    await load();
  } catch (error_) {
    message.error(error_ instanceof Error ? error_.message : '操作失败');
  } finally {
    saving.value = false;
  }
}

onMounted(load);
</script>

<template>
  <!-- eslint-disable vue/html-closing-bracket-newline -->
  <div class="admin-page">
    <div class="admin-toolbar">
      <Input
        v-model:value="filters.keyword"
        allow-clear
        placeholder="昵称 / 用户ID / 城市"
        style="width: 220px"
        @press-enter="search"
      />
      <Input
        v-model:value="filters.phoneSuffix"
        allow-clear
        :maxlength="11"
        placeholder="手机号后 4-11 位"
        style="width: 160px"
        @press-enter="search"
      />
      <Select
        v-model:value="filters.status"
        :options="statusOptions"
        allow-clear
        placeholder="账号状态"
        style="width: 130px"
      />
      <Button type="primary" @click="search">查询</Button>
      <Button @click="resetFilters">重置</Button>
    </div>

    <div v-if="error" class="admin-error">{{ error }}</div>

    <div class="admin-card">
      <div class="admin-card-title">用户列表（共 {{ total }} 人）</div>
      <Table
        :columns="columns"
        :data-source="rows"
        :loading="loading"
        :pagination="false"
        :scroll="{ x: 960 }"
        row-key="userId"
        size="small"
      >
        <template #bodyCell="{ column, record }">
          <template v-if="column.key === 'nickname'">
            <div style="font-weight: 500">{{ text(record.nickname) }}</div>
            <div class="admin-muted">ID {{ record.userId }}</div>
          </template>
          <template v-else-if="column.key === 'status'">
            <BaseStatusTag
              :semantic="statusTag(record).semantic"
              :text="statusTag(record).label"
            />
          </template>
          <template v-else-if="column.key === 'lastLoginAt'">
            {{ formatTime(record.lastLoginAt) }}
          </template>
          <template v-else-if="column.key === 'registeredAt'">
            {{ formatTime(record.registeredAt) }}
          </template>
          <template v-else-if="column.key === 'actions'">
            <button class="admin-link" @click="openDetail(record)">
              查看详情
            </button>
            <span style="margin: 0 6px; color: #d9d9d9">|</span>
            <button
              class="admin-link"
              :class="[{ 'is-danger': record.status === 'ACTIVE' }]"
              @click="openStatus(record)"
            >
              {{ record.status === 'ACTIVE' ? '冻结' : '解冻' }}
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
      :title="`用户详情 · ${detail?.user?.nickname || ''}`"
      @close="detailOpen = false"
    >
      <div v-if="detailLoading" class="admin-empty">加载中…</div>
      <template v-else-if="detail">
        <div class="admin-card">
          <div class="admin-card-title">基础信息</div>
          <div class="admin-detail-grid">
            <div class="admin-detail-key">用户 ID</div>
            <div class="admin-detail-val">{{ detail.user?.userId }}</div>
            <div class="admin-detail-key">昵称</div>
            <div class="admin-detail-val">
              {{ text(detail.user?.nickname) }}
            </div>
            <div class="admin-detail-key">手机号</div>
            <div class="admin-detail-val">
              {{ text(detail.user?.phoneMasked) }}
            </div>
            <div class="admin-detail-key">性别 / 年龄段</div>
            <div class="admin-detail-val">
              {{ text(detail.user?.gender) }} /
              {{ text(detail.user?.ageRange) }}
            </div>
            <div class="admin-detail-key">城市</div>
            <div class="admin-detail-val">{{ text(detail.user?.city) }}</div>
            <div class="admin-detail-key">状态</div>
            <div class="admin-detail-val">
              <BaseStatusTag
                :semantic="statusTag(detail.user || {}).semantic"
                :text="statusTag(detail.user || {}).label"
              />
              <span v-if="detail.user?.frozenReason" class="admin-muted">
                原因：{{ detail.user.frozenReason }}</span
              >
            </div>
            <div class="admin-detail-key">注册时间</div>
            <div class="admin-detail-val">
              {{ formatTime(detail.user?.registeredAt) }}
            </div>
            <div class="admin-detail-key">最近登录</div>
            <div class="admin-detail-val">
              {{ formatTime(detail.user?.lastLoginAt) }}
            </div>
          </div>
        </div>

        <div class="admin-card">
          <div class="admin-card-title">
            订单记录（{{ detail.orders?.total ?? 0 }}）
          </div>
          <div
            v-if="listOf(detail.orders?.items).length === 0"
            class="admin-empty"
          >
            暂无订单
          </div>
          <Table
            v-else
            :columns="orderCols"
            :data-source="listOf(detail.orders?.items)"
            :pagination="false"
            row-key="orderId"
            size="small"
          >
            <template #bodyCell="{ column, record }">
              <template v-if="column.key === 'amount'">
                {{ yuanText(record, 'paidAmountCent', 'paidAmountYuan') }}
              </template>
              <template v-else-if="column.key === 'status'">
                <BaseStatusTag
                  :semantic="statusTag(record).semantic"
                  :text="statusTag(record).label"
                />
              </template>
              <template v-else-if="column.key === 'createdAt'">
                {{ formatTime(record.createdAt) }}
              </template>
            </template>
          </Table>
        </div>

        <div class="admin-grid-2">
          <div class="admin-card">
            <div class="admin-card-title">
              测评记录（{{ detail.assessments?.total ?? 0 }}）
            </div>
            <div
              v-if="listOf(detail.assessments?.items).length === 0"
              class="admin-empty"
            >
              暂无测评
            </div>
            <div v-else class="admin-list">
              <div
                v-for="(item, idx) in listOf(detail.assessments?.items)"
                :key="idx"
                class="admin-list-item"
              >
                <div class="admin-list-main">
                  <div class="admin-list-title">
                    {{
                      text(
                        item.title || item.assessmentTitle || item.assessmentId,
                      )
                    }}
                  </div>
                  <div class="admin-list-sub">
                    {{ formatTime(item.createdAt || item.submittedAt) }}
                  </div>
                </div>
                <span class="admin-chip">{{
                  text(item.statusLabel || item.status)
                }}</span>
              </div>
            </div>
          </div>
          <div class="admin-card">
            <div class="admin-card-title">
              评价记录（{{ detail.evaluations?.total ?? 0 }}）
            </div>
            <div
              v-if="listOf(detail.evaluations?.items).length === 0"
              class="admin-empty"
            >
              暂无评价
            </div>
            <div v-else class="admin-list">
              <div
                v-for="(item, idx) in listOf(detail.evaluations?.items)"
                :key="idx"
                class="admin-list-item"
              >
                <div class="admin-list-main">
                  <div class="admin-list-title">
                    {{ text(item.content || item.summary || '评价') }}
                  </div>
                  <div class="admin-list-sub">
                    {{ formatTime(item.createdAt) }}
                  </div>
                </div>
                <span class="admin-chip"
                  >{{ item.rating ?? item.star ?? '—' }} 星</span
                >
              </div>
            </div>
          </div>
        </div>

        <div class="admin-card">
          <div class="admin-card-title">
            登录日志（最近 {{ listOf(detail.loginLogs).length }} 条）
          </div>
          <div v-if="listOf(detail.loginLogs).length === 0" class="admin-empty">
            暂无登录日志
          </div>
          <Table
            v-else
            :columns="loginCols"
            :data-source="listOf(detail.loginLogs)"
            :pagination="false"
            row-key="logId"
            size="small"
          >
            <template #bodyCell="{ column, record }">
              <template v-if="column.key === 'result'">
                <BaseStatusTag
                  :semantic="record.result === 'SUCCESS' ? 'positive' : 'risk'"
                  :text="record.result === 'SUCCESS' ? '成功' : '失败'"
                />
              </template>
              <template v-else-if="column.key === 'createdAt'">
                {{ formatTime(record.createdAt) }}
              </template>
            </template>
          </Table>
        </div>
      </template>
    </AdminDetailModal>

    <AdminFormModal
      :loading="saving"
      :open="statusOpen"
      :title="statusForm.action === 'FREEZE' ? '冻结用户' : '解冻用户'"
      @close="statusOpen = false"
      @ok="submitStatus"
    >
      <div class="admin-muted" style="margin-bottom: 6px">
        用户：{{ statusForm.nickname }}
      </div>
      <div class="admin-muted" style="margin-bottom: 4px">
        原因码*（如 VIOLATION / RISK / USER_REQUEST）
      </div>
      <Input
        v-model:value="statusForm.reasonCode"
        placeholder="请输入原因码"
        style="margin-bottom: 10px"
      />
      <div class="admin-muted" style="margin-bottom: 4px">原因说明*</div>
      <Input.TextArea
        v-model:value="statusForm.reasonNote"
        :rows="3"
        placeholder="请填写具体原因说明"
      />
    </AdminFormModal>
  </div>
</template>
