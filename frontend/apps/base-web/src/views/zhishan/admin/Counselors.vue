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
  getCounselorDetail,
  listCounselors,
  restrictCounselor,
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
  accountStatus: undefined as string | undefined,
  certType: undefined as string | undefined,
  page: 1,
});

const certOptions = [
  { label: '实名认证', value: 'REAL_NAME' },
  { label: '公益咨询师', value: 'PUBLIC_WELFARE' },
  { label: '倾听师', value: 'LISTENER' },
  { label: '心理咨询师', value: 'COUNSELOR' },
  { label: '督导师', value: 'SUPERVISOR' },
  { label: '精神科医师', value: 'PSYCHIATRIST' },
];
const accountOptions = [
  { label: '正常', value: 'ACTIVE' },
  { label: '限制接单', value: 'RESTRICTED' },
  { label: '已冻结', value: 'FROZEN' },
];
const actionOptions = [
  { label: '限制接单 (RESTRICT)', value: 'RESTRICT' },
  { label: '解除限制 (UNRESTRICT)', value: 'UNRESTRICT' },
  { label: '冻结账号 (FREEZE)', value: 'FREEZE' },
  { label: '解冻账号 (UNFREEZE)', value: 'UNFREEZE' },
];

const columns = [
  { key: 'name', title: '咨询师' },
  { dataIndex: 'city', key: 'city', title: '城市' },
  { dataIndex: 'yearsExp', key: 'yearsExp', title: '年限' },
  { dataIndex: 'rating', key: 'rating', title: '评分' },
  { key: 'certs', title: '认证摘要' },
  { key: 'accountStatus', title: '账号状态' },
  { key: 'actions', title: '操作', width: 150 },
];
const productCols = [
  { dataIndex: 'title', key: 'title', title: '商品名称' },
  { dataIndex: 'serviceModeLabel', key: 'serviceModeLabel', title: '服务方式' },
  { key: 'price', title: '价格' },
  { key: 'status', title: '状态' },
];
const orderCols = [
  { dataIndex: 'orderNo', key: 'orderNo', title: '订单号' },
  { dataIndex: 'typeLabel', key: 'typeLabel', title: '类型' },
  { key: 'amount', title: '实付' },
  { key: 'status', title: '状态' },
  { key: 'createdAt', title: '下单时间' },
];

const tabs = [
  { key: 'BASIC', label: '基础信息' },
  { key: 'CERT', label: '认证记录' },
  { key: 'PROFILE', label: '资料项' },
  { key: 'PRODUCT', label: '商品' },
  { key: 'ORDER', label: '订单' },
  { key: 'EVALUATION', label: '评价' },
  { key: 'WALLET', label: '钱包' },
];
const activeTab = ref('BASIC');
const detailOpen = ref(false);
const detailLoading = ref(false);
const detail = ref<any>(null);

const restrictOpen = ref(false);
const saving = ref(false);
const restrictForm = reactive({
  action: 'RESTRICT',
  counselorId: 0,
  name: '',
  reasonCode: '',
  reasonNote: '',
});

async function load() {
  loading.value = true;
  error.value = '';
  try {
    const data = await listCounselors({
      accountStatus: filters.accountStatus,
      certType: filters.certType,
      page: filters.page,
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
  filters.certType = undefined;
  filters.accountStatus = undefined;
  filters.page = 1;
  load();
}

async function openDetail(record: any) {
  detailOpen.value = true;
  detailLoading.value = true;
  activeTab.value = 'BASIC';
  detail.value = null;
  try {
    detail.value = await getCounselorDetail(record.counselorId);
  } catch (error_) {
    message.error(error_ instanceof Error ? error_.message : '加载详情失败');
  } finally {
    detailLoading.value = false;
  }
}

function openRestrict(record: any) {
  Object.assign(restrictForm, {
    action: 'RESTRICT',
    counselorId: record.counselorId,
    name: record.name,
    reasonCode: '',
    reasonNote: '',
  });
  restrictOpen.value = true;
}

async function submitRestrict() {
  if (!restrictForm.reasonCode.trim() || !restrictForm.reasonNote.trim()) {
    message.warning('请填写原因码与原因说明');
    return;
  }
  saving.value = true;
  try {
    await restrictCounselor(restrictForm.counselorId, {
      action: restrictForm.action,
      reasonCode: restrictForm.reasonCode.trim(),
      reasonNote: restrictForm.reasonNote.trim(),
    });
    message.success('账号状态已更新');
    restrictOpen.value = false;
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
      <Select
        v-model:value="filters.certType"
        :options="certOptions"
        allow-clear
        placeholder="认证类型（已通过）"
        style="width: 180px"
      />
      <Select
        v-model:value="filters.accountStatus"
        :options="accountOptions"
        allow-clear
        placeholder="账号状态"
        style="width: 150px"
      />
      <Button type="primary" @click="search">查询</Button>
      <Button @click="resetFilters">重置</Button>
    </div>

    <div v-if="error" class="admin-error">{{ error }}</div>

    <div class="admin-card">
      <div class="admin-card-title">咨询师列表（共 {{ total }} 人）</div>
      <Table
        :columns="columns"
        :data-source="rows"
        :loading="loading"
        :pagination="false"
        :scroll="{ x: 1050 }"
        row-key="counselorId"
        size="small"
      >
        <template #bodyCell="{ column, record }">
          <template v-if="column.key === 'name'">
            <div style="font-weight: 500">{{ text(record.name) }}</div>
            <div class="admin-muted">ID {{ record.counselorId }}</div>
          </template>
          <template v-else-if="column.key === 'certs'">
            <span
              v-for="cert in record.certs || []"
              :key="cert.type"
              class="admin-chip"
              style="margin-right: 4px"
            >
              {{ cert.type }} · {{ cert.status }}
            </span>
            <span v-if="(record.certs || []).length === 0" class="admin-muted"
              >—</span
            >
          </template>
          <template v-else-if="column.key === 'accountStatus'">
            <BaseStatusTag
              :semantic="statusTag(record, 'accountStatus').semantic"
              :text="statusTag(record, 'accountStatus').label"
            />
          </template>
          <template v-else-if="column.key === 'actions'">
            <button class="admin-link" @click="openDetail(record)">
              查看详情
            </button>
            <span style="margin: 0 6px; color: #d9d9d9">|</span>
            <button class="admin-link" @click="openRestrict(record)">
              账号管控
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
      :title="`咨询师详情 · ${detail?.counselor?.name || ''}`"
      @close="detailOpen = false"
    >
      <div v-if="detailLoading" class="admin-empty">加载中…</div>
      <template v-else-if="detail">
        <div class="admin-tabs">
          <button
            v-for="tab in tabs"
            :key="tab.key"
            class="admin-tab"
            :class="[{ 'is-active': activeTab === tab.key }]"
            @click="activeTab = tab.key"
          >
            {{ tab.label }}
          </button>
        </div>

        <div v-if="activeTab === 'BASIC'" class="admin-card">
          <div class="admin-detail-grid">
            <div class="admin-detail-key">咨询师 ID</div>
            <div class="admin-detail-val">
              {{ detail.counselor?.counselorId }}
            </div>
            <div class="admin-detail-key">姓名</div>
            <div class="admin-detail-val">
              {{ text(detail.counselor?.name) }}
            </div>
            <div class="admin-detail-key">性别 / 年龄段</div>
            <div class="admin-detail-val">
              {{ text(detail.counselor?.gender) }} /
              {{ text(detail.counselor?.ageRange) }}
            </div>
            <div class="admin-detail-key">城市 / 从业年限</div>
            <div class="admin-detail-val">
              {{ text(detail.counselor?.city) }} /
              {{ text(detail.counselor?.yearsExp) }} 年
            </div>
            <div class="admin-detail-key">学历</div>
            <div class="admin-detail-val">
              {{ text(detail.counselor?.education) }}
            </div>
            <div class="admin-detail-key">评分 / 服务次数</div>
            <div class="admin-detail-val">
              {{ text(detail.counselor?.rating) }} /
              {{ text(detail.counselor?.serviceCount) }}
            </div>
            <div class="admin-detail-key">工作状态</div>
            <div class="admin-detail-val">
              {{ text(detail.counselor?.workStatus) }}
            </div>
            <div class="admin-detail-key">账号状态</div>
            <div class="admin-detail-val">
              <BaseStatusTag
                :semantic="
                  statusTag(detail.counselor || {}, 'accountStatus').semantic
                "
                :text="statusTag(detail.counselor || {}, 'accountStatus').label"
              />
            </div>
            <div class="admin-detail-key">个人简介</div>
            <div class="admin-detail-val">
              {{ text(detail.counselor?.bio) }}
            </div>
          </div>
        </div>

        <div v-else-if="activeTab === 'CERT'" class="admin-card">
          <div v-if="listOf(detail.certs).length === 0" class="admin-empty">
            暂无认证记录
          </div>
          <div v-else class="admin-list">
            <div
              v-for="(cert, idx) in listOf(detail.certs)"
              :key="idx"
              class="admin-list-item"
            >
              <div class="admin-list-main">
                <div class="admin-list-title">
                  {{ cert.type }}
                  <span class="admin-chip">{{ cert.status }}</span>
                </div>
                <div class="admin-list-sub">
                  提交/更新：{{
                    formatTime(
                      cert.updatedAt || cert.submittedAt || cert.createdAt,
                    )
                  }}
                </div>
              </div>
            </div>
          </div>
        </div>

        <div v-else-if="activeTab === 'PROFILE'" class="admin-card">
          <div
            v-if="listOf(detail.profileItems).length === 0"
            class="admin-empty"
          >
            暂无资料项
          </div>
          <div v-else class="admin-list">
            <div
              v-for="(item, idx) in listOf(detail.profileItems)"
              :key="idx"
              class="admin-list-item"
            >
              <div class="admin-list-main">
                <div class="admin-list-title">
                  {{
                    item.itemType ||
                    item.type ||
                    item.title ||
                    `资料项 ${idx + 1}`
                  }}
                </div>
                <div class="admin-list-sub">
                  审核状态：{{ item.auditStatus || item.status || '—' }} ·
                  {{ formatTime(item.updatedAt || item.createdAt) }}
                </div>
              </div>
            </div>
          </div>
        </div>

        <div v-else-if="activeTab === 'PRODUCT'" class="admin-card">
          <div v-if="listOf(detail.products).length === 0" class="admin-empty">
            暂无商品
          </div>
          <Table
            v-else
            :columns="productCols"
            :data-source="listOf(detail.products)"
            :pagination="false"
            row-key="productId"
            size="small"
          >
            <template #bodyCell="{ column, record }">
              <template v-if="column.key === 'price'">
                {{ yuanText(record, 'priceCent', 'priceYuan') }}
              </template>
              <template v-else-if="column.key === 'status'">
                <BaseStatusTag
                  :semantic="statusTag(record).semantic"
                  :text="statusTag(record).label"
                />
              </template>
            </template>
          </Table>
        </div>

        <div v-else-if="activeTab === 'ORDER'" class="admin-card">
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

        <div v-else-if="activeTab === 'EVALUATION'" class="admin-card">
          <div class="admin-muted" style="margin-bottom: 8px">
            共 {{ detail.evaluations?.total ?? 0 }} 条评价，平均
            {{ text(detail.evaluations?.averageRating) }} 分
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

        <div v-else-if="activeTab === 'WALLET'" class="admin-card">
          <div class="admin-grid-3">
            <div class="admin-kpi">
              <div class="admin-kpi-label">平台余额</div>
              <div class="admin-kpi-value is-brand">
                {{ yuanText(detail.wallet || {}, 'platformBalanceCent') }}
              </div>
            </div>
            <div class="admin-kpi">
              <div class="admin-kpi-label">微信余额</div>
              <div class="admin-kpi-value is-brand">
                {{ yuanText(detail.wallet || {}, 'wechatBalanceCent') }}
              </div>
            </div>
            <div class="admin-kpi">
              <div class="admin-kpi-label">冻结金额</div>
              <div class="admin-kpi-value">
                {{ yuanText(detail.wallet || {}, 'frozenCent') }}
              </div>
            </div>
          </div>
        </div>
      </template>
    </AdminDetailModal>

    <AdminFormModal
      :loading="saving"
      :open="restrictOpen"
      :title="`账号管控 · ${restrictForm.name}`"
      @close="restrictOpen = false"
      @ok="submitRestrict"
    >
      <div class="admin-muted" style="margin-bottom: 4px">动作*</div>
      <Select
        v-model:value="restrictForm.action"
        :options="actionOptions"
        style="width: 100%; margin-bottom: 10px"
      />
      <div class="admin-muted" style="margin-bottom: 4px">原因码*</div>
      <Input
        v-model:value="restrictForm.reasonCode"
        placeholder="如 VIOLATION / RISK"
        style="margin-bottom: 10px"
      />
      <div class="admin-muted" style="margin-bottom: 4px">原因说明*</div>
      <Input.TextArea
        v-model:value="restrictForm.reasonNote"
        :rows="3"
        placeholder="请填写具体原因说明"
      />
    </AdminFormModal>
  </div>
</template>
