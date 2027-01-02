<script lang="ts" setup>
import { computed, onMounted, reactive, ref } from 'vue';

import { BaseStatusTag } from '@base/ui-kit';
import { Button, Input, message, Select, Table } from 'ant-design-vue';

import {
  getConfigs,
  publishConfig,
  rollbackConfig,
  saveConfigDraft,
} from '#/api/zhishan-admin';

import { formatTime, listOf, tagByKey, text } from './admin-utils';
import AdminDetailModal from './AdminDetailModal.vue';
import AdminFormModal from './AdminFormModal.vue';

const loading = ref(false);
const saving = ref(false);
const error = ref('');
const items = ref<any[]>([]);
const total = ref(0);
const groupFilter = ref('');
const keyword = ref('');

const groupOptions = computed(() => {
  const groups: Record<string, string> = {};
  for (const item of items.value || []) {
    if (item.group) groups[item.group] = item.groupLabel || item.group;
  }
  return [
    { label: '全部分组', value: '' },
    ...Object.entries(groups).map(([value, label]) => ({ label, value })),
  ];
});

const filteredItems = computed(() => {
  const k = keyword.value.trim().toLowerCase();
  return items.value.filter((item) => {
    if (groupFilter.value && item.group !== groupFilter.value) return false;
    if (k && !`${item.configKey} ${item.configName}`.toLowerCase().includes(k))
      return false;
    return true;
  });
});

const columns = [
  { key: 'name', title: '配置项' },
  { dataIndex: 'groupLabel', key: 'groupLabel', title: '分组' },
  { key: 'value', title: '当前值' },
  { dataIndex: 'valueType', key: 'valueType', title: '类型' },
  { key: 'needReview', title: '复核' },
  {
    dataIndex: 'currentVersion',
    key: 'currentVersion',
    title: '版本',
    width: 70,
  },
  { key: 'publishedAt', title: '发布时间' },
  { key: 'actions', title: '操作', width: 200 },
];
const boolOptions = [
  { label: 'true（开启）', value: 'true' },
  { label: 'false（关闭）', value: 'false' },
];
const decisionOptions = [
  { label: '提交发布 / 提交复核 (SUBMIT)', value: 'SUBMIT' },
  { label: '复核通过 (APPROVE)', value: 'APPROVE' },
  { label: '复核驳回 (REJECT)', value: 'REJECT' },
];

const editOpen = ref(false);
const editForm = reactive({
  configId: '',
  configKey: '',
  configName: '',
  reason: '',
  value: '',
  valueType: 'STRING',
});
const publishOpen = ref(false);
const publishForm = reactive({
  configKey: '',
  decision: 'SUBMIT',
  pending: false,
  reason: '',
  value: '',
  versionId: '',
  versionNo: 0,
});
const historyOpen = ref(false);
const historyItem = ref<any>(null);
const sortedVersions = computed(() =>
  listOf(historyItem.value?.versions).toSorted(
    (a, b) => Number(b.versionNo) - Number(a.versionNo),
  ),
);
const rollbackOpen = ref(false);
const rollbackForm = reactive({
  configKey: '',
  configId: '',
  reason: '',
  versionId: '',
  versionNo: 0,
});

const publishTitle = computed(() => `提交/复核配置 · ${publishForm.configKey}`);

function latestDraft(item: any) {
  const drafts = listOf(item.versions).filter((v) => v.status === 'DRAFT');
  if (drafts.length === 0) return null;
  return drafts.toSorted(
    (a, b) => Number(b.versionNo) - Number(a.versionNo),
  )[0];
}

async function load() {
  loading.value = true;
  error.value = '';
  try {
    const data = await getConfigs();
    items.value = data.items || [];
    total.value = data.total || items.value.length;
    if (historyItem.value) {
      historyItem.value =
        items.value.find((i) => i.configId === historyItem.value.configId) ||
        null;
    }
  } catch (error_) {
    error.value = error_ instanceof Error ? error_.message : '加载失败';
  } finally {
    loading.value = false;
  }
}

function openEdit(record: any) {
  Object.assign(editForm, {
    configId: String(record.configId || record.configKey),
    configKey: record.configKey,
    configName: record.configName,
    reason: '',
    value: String(record.value ?? ''),
    valueType: record.valueType || 'STRING',
  });
  editOpen.value = true;
}
async function submitDraft() {
  if (
    editForm.value === '' ||
    editForm.value === undefined ||
    editForm.value === null
  ) {
    message.warning('请输入新值');
    return;
  }
  if (!editForm.reason.trim()) {
    message.warning('请填写修改原因');
    return;
  }
  saving.value = true;
  try {
    await saveConfigDraft(editForm.configId, {
      reason: editForm.reason.trim(),
      value: editForm.value,
    });
    message.success('草稿已保存，尚未影响线上值');
    editOpen.value = false;
    await load();
  } catch (error_) {
    message.error(error_ instanceof Error ? error_.message : '保存失败');
  } finally {
    saving.value = false;
  }
}

function openPublish(record: any) {
  const draft = latestDraft(record);
  if (!draft) return;
  Object.assign(publishForm, {
    configKey: record.configKey,
    decision: draft.approvalStatus === 'PENDING_REVIEW' ? 'APPROVE' : 'SUBMIT',
    pending: draft.approvalStatus === 'PENDING_REVIEW',
    reason: '',
    value: draft.value,
    versionId: String(draft.versionId),
    versionNo: draft.versionNo,
  });
  publishOpen.value = true;
}
async function submitPublish() {
  if (!publishForm.reason.trim()) {
    message.warning('请填写原因');
    return;
  }
  saving.value = true;
  try {
    await publishConfig(publishForm.configKey, {
      decision: publishForm.decision,
      reason: publishForm.reason.trim(),
      versionId: publishForm.versionId,
    });
    message.success('配置操作成功');
    publishOpen.value = false;
    await load();
  } catch (error_) {
    const msg = error_ instanceof Error ? error_.message : '操作失败';
    // 涉敏配置提交后进入待复核（HTTP 202），刷新展示待复核状态
    if (msg.includes('复核') || msg.includes('待复核')) {
      message.info(msg);
      publishOpen.value = false;
      await load();
    } else {
      message.error(msg);
    }
  } finally {
    saving.value = false;
  }
}

function openHistory(record: any) {
  historyItem.value = record;
  historyOpen.value = true;
}
function openRollback(v: any) {
  Object.assign(rollbackForm, {
    configKey: historyItem.value.configKey,
    configId: String(historyItem.value.configId || historyItem.value.configKey),
    reason: '',
    versionId: String(v.versionId),
    versionNo: v.versionNo,
  });
  rollbackOpen.value = true;
}
async function submitRollback() {
  if (!rollbackForm.reason.trim()) {
    message.warning('请填写回滚原因');
    return;
  }
  saving.value = true;
  try {
    await rollbackConfig(rollbackForm.configId, {
      decision: 'ROLLBACK',
      reason: rollbackForm.reason.trim(),
      versionId: rollbackForm.versionId,
    });
    message.success('配置已回滚为新版本');
    rollbackOpen.value = false;
    await load();
  } catch (error_) {
    message.error(error_ instanceof Error ? error_.message : '回滚失败');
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
        v-model:value="groupFilter"
        :options="groupOptions"
        style="width: 180px"
      />
      <Input
        v-model:value="keyword"
        allow-clear
        placeholder="搜索配置键 / 名称"
        style="width: 220px"
      />
      <Button :loading="loading" type="primary" @click="load">刷新</Button>
      <span class="admin-muted"
        >共 {{ total }} 项配置 ·
        草稿不改变线上值，涉资金/计时/审核开关需风控合规复核</span
      >
    </div>

    <div v-if="error" class="admin-error">{{ error }}</div>

    <div class="admin-card">
      <div class="admin-card-title">
        系统配置项（{{ filteredItems.length }}）
      </div>
      <Table
        :columns="columns"
        :data-source="filteredItems"
        :loading="loading"
        :pagination="false"
        :scroll="{ x: 1200 }"
        row-key="configId"
        size="small"
      >
        <template #bodyCell="{ column, record }">
          <template v-if="column.key === 'name'">
            <div style="font-weight: 500">{{ text(record.configName) }}</div>
            <div class="admin-muted">{{ record.configKey }}</div>
          </template>
          <template v-else-if="column.key === 'value'">
            <span class="admin-chip">{{ text(record.value) }}</span>
          </template>
          <template v-else-if="column.key === 'needReview'">
            <BaseStatusTag
              :semantic="record.needReview ? 'attention' : 'neutral'"
              :text="record.needReview ? '需复核' : '免复核'"
            />
          </template>
          <template v-else-if="column.key === 'publishedAt'">
            {{ formatTime(record.publishedAt || record.updatedAt) }}
          </template>
          <template v-else-if="column.key === 'actions'">
            <div class="admin-toolbar" style="gap: 6px">
              <button class="admin-link" @click="openEdit(record)">
                改草稿
              </button>
              <button
                v-if="latestDraft(record)"
                class="admin-link"
                @click="openPublish(record)"
              >
                {{
                  latestDraft(record)?.approvalStatus === 'PENDING_REVIEW'
                    ? '复核'
                    : '提交发布'
                }}
              </button>
              <button class="admin-link" @click="openHistory(record)">
                版本
              </button>
            </div>
          </template>
        </template>
      </Table>
    </div>

    <AdminFormModal
      :loading="saving"
      :open="editOpen"
      :title="`修改草稿 · ${editForm.configName}`"
      @close="editOpen = false"
      @ok="submitDraft"
    >
      <div class="admin-muted" style="margin-bottom: 4px">
        配置键：{{ editForm.configKey }}（{{ editForm.valueType }}）
      </div>
      <div v-if="editForm.valueType === 'BOOL'" style="margin-bottom: 10px">
        <Select
          v-model:value="editForm.value"
          :options="boolOptions"
          style="width: 100%"
        />
      </div>
      <Input.TextArea
        v-else
        v-model:value="editForm.value"
        :rows="editForm.valueType === 'JSON' ? 4 : 2"
        placeholder="请输入新值"
        style="margin-bottom: 10px"
      />
      <div class="admin-muted" style="margin-bottom: 4px">
        修改原因*（≤500 字）
      </div>
      <Input.TextArea
        v-model:value="editForm.reason"
        :rows="2"
        placeholder="请填写修改原因"
      />
    </AdminFormModal>

    <AdminFormModal
      :loading="saving"
      :open="publishOpen"
      :title="publishTitle"
      @close="publishOpen = false"
      @ok="submitPublish"
    >
      <div class="admin-muted" style="margin-bottom: 8px">
        配置：{{ publishForm.configKey }} · 草稿版本 V{{
          publishForm.versionNo
        }}（{{ publishForm.value }}）
      </div>
      <div
        v-if="publishForm.pending"
        class="admin-error"
        style="margin-bottom: 10px"
      >
        该版本已提交待复核，须由具备复核权限且非提交人的管理员通过或驳回。
      </div>
      <div style="margin-bottom: 10px">
        <div class="admin-muted" style="margin-bottom: 4px">操作*</div>
        <Select
          v-model:value="publishForm.decision"
          :options="decisionOptions"
          style="width: 100%"
        />
      </div>
      <div class="admin-muted" style="margin-bottom: 4px">原因*（≤500 字）</div>
      <Input.TextArea
        v-model:value="publishForm.reason"
        :rows="2"
        placeholder="请填写提交/复核原因"
      />
    </AdminFormModal>

    <AdminDetailModal
      :open="historyOpen"
      :title="`版本历史 · ${historyItem?.configName || ''}`"
      @close="historyOpen = false"
    >
      <div v-if="historyItem" class="admin-card">
        <div class="admin-detail-grid">
          <div class="admin-detail-key">配置键</div>
          <div class="admin-detail-val">{{ historyItem.configKey }}</div>
          <div class="admin-detail-key">当前线上值</div>
          <div class="admin-detail-val">{{ historyItem.value }}</div>
          <div class="admin-detail-key">当前版本</div>
          <div class="admin-detail-val">V{{ historyItem.currentVersion }}</div>
          <div class="admin-detail-key">复核要求</div>
          <div class="admin-detail-val">
            {{ historyItem.needReview ? '需复核' : '免复核' }}
          </div>
        </div>
      </div>
      <div class="admin-card">
        <div class="admin-card-title">
          版本记录（{{ listOf(historyItem?.versions).length }}）
        </div>
        <div class="admin-list">
          <div
            v-for="v in sortedVersions"
            :key="v.versionId"
            class="admin-list-item"
          >
            <div class="admin-list-main">
              <div class="admin-list-title">
                <span>V{{ v.versionNo }}</span>
                <BaseStatusTag
                  :semantic="tagByKey(v.status).semantic"
                  :text="v.statusLabel || tagByKey(v.status).label"
                />
                <span class="admin-chip">{{
                  v.approvalStatusLabel || v.approvalStatus
                }}</span>
                <span
                  v-if="v.versionNo === historyItem?.currentVersion"
                  class="admin-chip"
                  >当前生效</span
                >
              </div>
              <div class="admin-list-sub">
                值：{{ v.value }} · 原因：{{ text(v.changeReason) }} · 提交
                {{ text(v.submittedByName) }} {{ formatTime(v.submittedAt) }}
                <span v-if="v.reviewedByName">
                  · 复核 {{ v.reviewedByName }}</span
                >
                <span v-if="v.reviewNote"> · 复核意见 {{ v.reviewNote }}</span>
                <span v-if="v.rollbackFromVersion">
                  · 回滚自 V{{ v.rollbackFromVersion }}</span
                >
              </div>
            </div>
            <Button
              v-if="
                v.status === 'PUBLISHED' &&
                v.versionNo !== historyItem?.currentVersion
              "
              size="small"
              @click="openRollback(v)"
            >
              回滚到此版本
            </Button>
          </div>
        </div>
      </div>
    </AdminDetailModal>

    <AdminFormModal
      :loading="saving"
      :open="rollbackOpen"
      :title="`回滚确认 · ${rollbackForm.configKey} → V${rollbackForm.versionNo}`"
      @close="rollbackOpen = false"
      @ok="submitRollback"
    >
      <div class="admin-muted" style="margin-bottom: 8px">
        将基于 V{{ rollbackForm.versionNo }}
        生成新的生效版本，当前版本标记为已回滚，历史记录保留。
      </div>
      <div class="admin-muted" style="margin-bottom: 4px">
        回滚原因*（≤500 字）
      </div>
      <Input.TextArea
        v-model:value="rollbackForm.reason"
        :rows="2"
        placeholder="请填写回滚原因"
      />
    </AdminFormModal>
  </div>
</template>
