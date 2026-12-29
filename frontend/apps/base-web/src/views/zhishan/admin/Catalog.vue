<script lang="ts" setup>
import { computed, onMounted, reactive, ref } from 'vue';

import { BaseStatusTag } from '@base/ui-kit';
import { Button, Input, message, Select, Table } from 'ant-design-vue';

import {
  listAssessments,
  listContents,
  listHomeSlots,
  updateAssessmentStatus,
  updateContentStatus,
  updateHomeSlot,
} from '#/api/zhishan-admin';

import { formatTime, tagByKey, text, yuanText } from './admin-utils';
import AdminFormModal from './AdminFormModal.vue';

const tab = ref<'assessments' | 'contents' | 'slots'>('slots');
const loading = ref(false);
const saving = ref(false);
const error = ref('');

const slots = ref<any[]>([]);
const contents = ref<any[]>([]);
const contentTotal = ref(0);
const contentCursor = ref<string | undefined>();
const assessments = ref<any[]>([]);
const assessmentTotal = ref(0);
const assessmentCursor = ref<string | undefined>();
const assessmentStatus = ref('ALL');

const contentFilters = reactive({
  status: undefined as string | undefined,
  type: undefined as string | undefined,
});
const contentTypeOptions = [
  { label: '文章', value: 'ARTICLE' },
  { label: '视频', value: 'VIDEO' },
  { label: '课程', value: 'COURSE' },
  { label: '冥想', value: 'MEDITATION' },
];
const contentStatusOptions = [
  { label: '草稿', value: 'DRAFT' },
  { label: '已发布', value: 'PUBLISHED' },
  { label: '已下架', value: 'OFFLINE' },
];
const assessmentStatusOptions = [
  { label: '全部', value: 'ALL' },
  { label: '草稿', value: 'DRAFT' },
  { label: '已发布', value: 'PUBLISHED' },
  { label: '已下架', value: 'OFFLINE' },
];
const slotStatusOptions = [
  { label: '草稿', value: 'DRAFT' },
  { label: '已发布', value: 'PUBLISHED' },
  { label: '已下架', value: 'OFFLINE' },
];

const slotCols = [
  { key: 'title', title: '运营位' },
  { dataIndex: 'sort', key: 'sort', title: '排序' },
  { key: 'link', title: '跳转' },
  { key: 'period', title: '生效时段' },
  { key: 'status', title: '状态' },
  { key: 'actions', title: '操作', width: 80 },
];
const contentCols = [
  { key: 'title', title: '内容' },
  { dataIndex: 'typeLabel', key: 'typeLabel', title: '类型' },
  { key: 'status', title: '状态' },
  { dataIndex: 'sort', key: 'sort', title: '排序' },
  { key: 'publishedAt', title: '发布时间' },
  { key: 'actions', title: '操作', width: 100 },
];
const assessmentCols = [
  { key: 'title', title: '测评' },
  { key: 'price', title: '价格' },
  { key: 'disclaimer', title: '免责声明' },
  { dataIndex: 'sort', key: 'sort', title: '排序' },
  { key: 'status', title: '状态' },
  { key: 'actions', title: '操作', width: 100 },
];

const slotOpen = ref(false);
const slotForm = reactive({
  endAt: '',
  imageUrl: '',
  linkType: '',
  linkValue: '',
  slotId: 0,
  sort: '0',
  startAt: '',
  status: 'DRAFT',
  title: '',
});

const actionOpen = ref(false);
const actionForm = reactive({
  action: 'PUBLISH',
  id: 0,
  kind: 'content' as 'assessment' | 'content',
  reason: '',
  requireReason: false,
  targetLabel: '',
});
const actionTitle = computed(
  () =>
    `${actionForm.action === 'PUBLISH' ? '发布' : '下架'}${actionForm.kind === 'content' ? '内容' : '测评'}`,
);
const actionTargetLabel = computed(() => actionForm.targetLabel);

async function loadSlots() {
  loading.value = true;
  error.value = '';
  try {
    const data = await listHomeSlots();
    slots.value = data.items || [];
  } catch (error_) {
    error.value = error_ instanceof Error ? error_.message : '加载失败';
  } finally {
    loading.value = false;
  }
}

async function loadContents(append = false) {
  loading.value = true;
  error.value = '';
  try {
    const data = await listContents({
      cursor: append ? contentCursor.value : undefined,
      status: contentFilters.status,
      type: contentFilters.type,
    });
    contents.value = append
      ? [...contents.value, ...(data.items || [])]
      : data.items || [];
    contentTotal.value = data.total || 0;
    contentCursor.value = data.nextCursor || undefined;
  } catch (error_) {
    error.value = error_ instanceof Error ? error_.message : '加载失败';
  } finally {
    loading.value = false;
  }
}

async function loadAssessments(append = false) {
  loading.value = true;
  error.value = '';
  try {
    const data = await listAssessments({
      cursor: append ? assessmentCursor.value : undefined,
      status: assessmentStatus.value,
    });
    assessments.value = append
      ? [...assessments.value, ...(data.items || [])]
      : data.items || [];
    assessmentTotal.value = data.total || 0;
    assessmentCursor.value = data.nextCursor || undefined;
  } catch (error_) {
    error.value = error_ instanceof Error ? error_.message : '加载失败';
  } finally {
    loading.value = false;
  }
}

async function switchTab(next: 'assessments' | 'contents' | 'slots') {
  tab.value = next;
  if (next === 'slots' && slots.value.length === 0) await loadSlots();
  if (next === 'contents' && contents.value.length === 0) await loadContents();
  if (next === 'assessments' && assessments.value.length === 0)
    await loadAssessments();
}
function searchContents() {
  contentCursor.value = undefined;
  loadContents();
}

function openSlot(record: any) {
  Object.assign(slotForm, {
    endAt: toInputTime(record.endAt),
    imageUrl: record.imageUrl || '',
    linkType: record.linkType || '',
    linkValue: record.linkValue || '',
    slotId: record.slotId,
    sort: String(record.sort ?? 0),
    startAt: toInputTime(record.startAt),
    status: record.status || 'DRAFT',
    title: record.title || '',
  });
  slotOpen.value = true;
}
function toInputTime(value: unknown) {
  if (!value) return '';
  return String(value)
    .replace(' ', 'T')
    .replace(/\.\d+.*$/, '')
    .replace(/\+08:00$/, '')
    .slice(0, 19);
}

async function submitSlot() {
  if (!slotForm.title.trim()) {
    message.warning('标题不能为空');
    return;
  }
  saving.value = true;
  try {
    await updateHomeSlot(slotForm.slotId, {
      endAt: slotForm.endAt.trim() || null,
      imageUrl: slotForm.imageUrl.trim(),
      linkType: slotForm.linkType.trim(),
      linkValue: slotForm.linkValue.trim(),
      sort: Number(slotForm.sort || 0),
      startAt: slotForm.startAt.trim() || null,
      status: slotForm.status,
      title: slotForm.title.trim(),
    });
    message.success('运营位已更新');
    slotOpen.value = false;
    await loadSlots();
  } catch (error_) {
    message.error(error_ instanceof Error ? error_.message : '更新失败');
  } finally {
    saving.value = false;
  }
}

function openContentAction(record: any, action: 'OFFLINE' | 'PUBLISH') {
  Object.assign(actionForm, {
    action,
    id: record.contentId,
    kind: 'content',
    reason: '',
    requireReason: action === 'OFFLINE',
    targetLabel: record.title,
  });
  actionOpen.value = true;
}
function openAssessmentAction(record: any, action: 'OFFLINE' | 'PUBLISH') {
  Object.assign(actionForm, {
    action,
    id: record.assessmentId,
    kind: 'assessment',
    reason: '',
    requireReason: action === 'OFFLINE',
    targetLabel: record.title,
  });
  actionOpen.value = true;
}
async function submitCatalogAction() {
  if (actionForm.requireReason && !actionForm.reason.trim()) {
    message.warning('请填写下架原因');
    return;
  }
  saving.value = true;
  try {
    const body = {
      action: actionForm.action,
      reason: actionForm.reason.trim() || undefined,
    };
    if (actionForm.kind === 'content') {
      await updateContentStatus(actionForm.id, body);
      await loadContents();
    } else {
      await updateAssessmentStatus(actionForm.id, body);
      await loadAssessments();
    }
    message.success('操作成功');
    actionOpen.value = false;
  } catch (error_) {
    message.error(error_ instanceof Error ? error_.message : '操作失败');
  } finally {
    saving.value = false;
  }
}

onMounted(loadSlots);
</script>

<template>
  <!-- eslint-disable vue/html-closing-bracket-newline -->
  <div class="admin-page">
    <div class="admin-tabs">
      <button
        class="admin-tab"
        :class="[{ 'is-active': tab === 'slots' }]"
        @click="switchTab('slots')"
      >
        运营位
      </button>
      <button
        class="admin-tab"
        :class="[{ 'is-active': tab === 'contents' }]"
        @click="switchTab('contents')"
      >
        百科内容
      </button>
      <button
        class="admin-tab"
        :class="[{ 'is-active': tab === 'assessments' }]"
        @click="switchTab('assessments')"
      >
        测评管理
      </button>
    </div>

    <div v-if="error" class="admin-error">{{ error }}</div>

    <template v-if="tab === 'slots'">
      <div class="admin-toolbar">
        <span class="admin-muted"
          >首页运营位配置（图片、跳转、生效时段、排序、状态）</span
        >
        <Button :loading="loading" type="primary" @click="loadSlots">
          刷新
        </Button>
      </div>
      <div class="admin-card">
        <div class="admin-card-title">运营位（共 {{ slots.length }} 个）</div>
        <Table
          :columns="slotCols"
          :data-source="slots"
          :loading="loading"
          :pagination="false"
          :scroll="{ x: 950 }"
          row-key="slotId"
          size="small"
        >
          <template #bodyCell="{ column, record }">
            <template v-if="column.key === 'title'">
              <div style="font-weight: 500">{{ text(record.title) }}</div>
              <div class="admin-muted">{{ record.slotCode }}</div>
            </template>
            <template v-else-if="column.key === 'link'">
              {{ text(record.linkType) }} / {{ text(record.linkValue) }}
            </template>
            <template v-else-if="column.key === 'period'">
              {{ formatTime(record.startAt) }} ~ {{ formatTime(record.endAt) }}
            </template>
            <template v-else-if="column.key === 'status'">
              <BaseStatusTag
                :semantic="tagByKey(record.status).semantic"
                :text="tagByKey(record.status).label"
              />
            </template>
            <template v-else-if="column.key === 'actions'">
              <button class="admin-link" @click="openSlot(record)">编辑</button>
            </template>
          </template>
        </Table>
      </div>
    </template>

    <template v-else-if="tab === 'contents'">
      <div class="admin-toolbar">
        <Select
          v-model:value="contentFilters.type"
          :options="contentTypeOptions"
          allow-clear
          placeholder="内容类型"
          style="width: 150px"
          @change="searchContents"
        />
        <Select
          v-model:value="contentFilters.status"
          :options="contentStatusOptions"
          allow-clear
          placeholder="内容状态"
          style="width: 140px"
          @change="searchContents"
        />
        <Button :loading="loading" type="primary" @click="loadContents()">
          刷新
        </Button>
      </div>
      <div class="admin-card">
        <div class="admin-card-title">百科内容（共 {{ contentTotal }} 条）</div>
        <Table
          :columns="contentCols"
          :data-source="contents"
          :loading="loading"
          :pagination="false"
          :scroll="{ x: 1000 }"
          row-key="contentId"
          size="small"
        >
          <template #bodyCell="{ column, record }">
            <template v-if="column.key === 'title'">
              <div style="font-weight: 500">{{ text(record.title) }}</div>
              <div class="admin-muted">
                {{ record.contentId }} · {{ text(record.category) }}
              </div>
            </template>
            <template v-else-if="column.key === 'status'">
              <BaseStatusTag
                :semantic="tagByKey(record.status).semantic"
                :text="tagByKey(record.status).label"
              />
            </template>
            <template v-else-if="column.key === 'publishedAt'">
              {{ formatTime(record.publishedAt || record.createdAt) }}
            </template>
            <template v-else-if="column.key === 'actions'">
              <button
                v-if="record.status !== 'PUBLISHED'"
                class="admin-link"
                @click="openContentAction(record, 'PUBLISH')"
              >
                发布
              </button>
              <button
                v-if="record.status === 'PUBLISHED'"
                class="admin-link is-danger"
                @click="openContentAction(record, 'OFFLINE')"
              >
                下架
              </button>
            </template>
          </template>
        </Table>
        <div
          v-if="contentCursor"
          class="admin-toolbar"
          style="justify-content: center; margin-top: 12px"
        >
          <Button :loading="loading" @click="loadContents(true)">
            加载更多
          </Button>
        </div>
      </div>
    </template>

    <template v-else>
      <div class="admin-toolbar">
        <Select
          v-model:value="assessmentStatus"
          :options="assessmentStatusOptions"
          style="width: 140px"
          @change="loadAssessments()"
        />
        <Button :loading="loading" type="primary" @click="loadAssessments()">
          刷新
        </Button>
      </div>
      <div class="admin-card">
        <div class="admin-card-title">
          测评管理（共 {{ assessmentTotal }} 个）
        </div>
        <Table
          :columns="assessmentCols"
          :data-source="assessments"
          :loading="loading"
          :pagination="false"
          :scroll="{ x: 1000 }"
          row-key="assessmentId"
          size="small"
        >
          <template #bodyCell="{ column, record }">
            <template v-if="column.key === 'title'">
              <div style="font-weight: 500">{{ text(record.title) }}</div>
              <div class="admin-muted">
                {{ record.assessmentId }} · {{ record.questionCount }} 题 / 约
                {{ record.estimatedMinutes }} 分钟
              </div>
            </template>
            <template v-else-if="column.key === 'price'">
              {{ yuanText(record, 'priceCent', 'priceYuan') }}
            </template>
            <template v-else-if="column.key === 'disclaimer'">
              <BaseStatusTag
                :semantic="record.hasDisclaimer ? 'positive' : 'risk'"
                :text="record.hasDisclaimer ? '已配置' : '缺失'"
              />
            </template>
            <template v-else-if="column.key === 'status'">
              <BaseStatusTag
                :semantic="tagByKey(record.status).semantic"
                :text="tagByKey(record.status).label"
              />
            </template>
            <template v-else-if="column.key === 'actions'">
              <button
                v-if="record.status !== 'PUBLISHED'"
                class="admin-link"
                @click="openAssessmentAction(record, 'PUBLISH')"
              >
                发布
              </button>
              <button
                v-if="record.status === 'PUBLISHED'"
                class="admin-link is-danger"
                @click="openAssessmentAction(record, 'OFFLINE')"
              >
                下架
              </button>
            </template>
          </template>
        </Table>
        <div
          v-if="assessmentCursor"
          class="admin-toolbar"
          style="justify-content: center; margin-top: 12px"
        >
          <Button :loading="loading" @click="loadAssessments(true)">
            加载更多
          </Button>
        </div>
      </div>
    </template>

    <AdminFormModal
      :loading="saving"
      :open="slotOpen"
      :title="`编辑运营位 · ${slotForm.title}`"
      @close="slotOpen = false"
      @ok="submitSlot"
    >
      <div style="display: grid; grid-template-columns: 1fr 1fr; gap: 10px">
        <div>
          <div class="admin-muted" style="margin-bottom: 4px">标题*</div>
          <Input v-model:value="slotForm.title" />
        </div>
        <div>
          <div class="admin-muted" style="margin-bottom: 4px">状态*</div>
          <Select
            v-model:value="slotForm.status"
            :options="slotStatusOptions"
            style="width: 100%"
          />
        </div>
        <div>
          <div class="admin-muted" style="margin-bottom: 4px">跳转类型</div>
          <Input
            v-model:value="slotForm.linkType"
            placeholder="如 ARTICLE / ASSESSMENT"
          />
        </div>
        <div>
          <div class="admin-muted" style="margin-bottom: 4px">跳转值</div>
          <Input v-model:value="slotForm.linkValue" />
        </div>
        <div style="grid-column: span 2">
          <div class="admin-muted" style="margin-bottom: 4px">图片地址</div>
          <Input v-model:value="slotForm.imageUrl" />
        </div>
        <div>
          <div class="admin-muted" style="margin-bottom: 4px">生效时间</div>
          <Input
            v-model:value="slotForm.startAt"
            placeholder="YYYY-MM-DDTHH:mm:ss"
          />
        </div>
        <div>
          <div class="admin-muted" style="margin-bottom: 4px">结束时间</div>
          <Input
            v-model:value="slotForm.endAt"
            placeholder="YYYY-MM-DDTHH:mm:ss"
          />
        </div>
        <div>
          <div class="admin-muted" style="margin-bottom: 4px">
            排序（越小越靠前）
          </div>
          <Input v-model:value="slotForm.sort" type="number" />
        </div>
      </div>
    </AdminFormModal>

    <AdminFormModal
      :loading="saving"
      :open="actionOpen"
      :title="actionTitle"
      @close="actionOpen = false"
      @ok="submitCatalogAction"
    >
      <div class="admin-muted" style="margin-bottom: 6px">
        {{ actionTargetLabel }}
      </div>
      <div class="admin-muted" style="margin-bottom: 4px">
        操作原因{{ actionForm.requireReason ? '（必填）' : '（选填）' }}
      </div>
      <Input.TextArea
        v-model:value="actionForm.reason"
        :rows="3"
        placeholder="请填写操作原因"
      />
    </AdminFormModal>
  </div>
</template>
