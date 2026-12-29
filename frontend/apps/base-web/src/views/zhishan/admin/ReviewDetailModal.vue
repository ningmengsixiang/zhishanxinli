<script lang="ts" setup>
import { computed, ref, watch } from 'vue';

import { BaseStatusTag } from '@base/ui-kit';
import { Button, Input, message } from 'ant-design-vue';

import {
  forceOffShelf,
  getReviewDetail,
  reviewDecision,
} from '#/api/zhishan-admin';

import { formatTime, listOf, tagByKey, text } from './admin-utils';
import AdminDetailModal from './AdminDetailModal.vue';

const props = defineProps<{ open: boolean; reviewId: string }>();
const emit = defineEmits<{ close: []; refresh: [] }>();

const loading = ref(false);
const submitting = ref(false);
const error = ref('');
const detail = ref<any>(null);
const decision = ref('');
const reasonCode = ref('');
const note = ref('');
const offShelfMode = ref(false);
const offReasonCode = ref('');
const offNote = ref('');

const review = computed(() => detail.value?.review);
const isOverdue = computed(() => {
  if (!review.value?.slaDueAt || review.value.status !== 'PENDING')
    return false;
  return new Date(review.value.slaDueAt).getTime() < Date.now();
});

async function load() {
  if (!props.reviewId) return;
  loading.value = true;
  error.value = '';
  detail.value = null;
  decision.value = '';
  offShelfMode.value = false;
  try {
    detail.value = await getReviewDetail(props.reviewId);
  } catch (error_) {
    error.value = error_ instanceof Error ? error_.message : '加载失败';
  } finally {
    loading.value = false;
  }
}

function close() {
  emit('close');
}

function startDecision(next: 'APPROVE' | 'REJECT') {
  decision.value = next;
  reasonCode.value = '';
  note.value = '';
}

async function submitDecision() {
  if (decision.value === 'REJECT') {
    if (!reasonCode.value.trim() || !note.value.trim()) {
      message.warning('驳回需填写原因码与说明');
      return;
    }
    if (note.value.trim().length < 10) {
      message.warning('驳回说明不能少于 10 字');
      return;
    }
  }
  submitting.value = true;
  try {
    await reviewDecision(props.reviewId, {
      decision: decision.value,
      note: note.value.trim() || undefined,
      reasonCode:
        decision.value === 'REJECT' ? reasonCode.value.trim() : undefined,
    });
    message.success(decision.value === 'APPROVE' ? '已通过审核' : '已驳回审核');
    emit('refresh');
    await load();
  } catch (error_) {
    message.error(error_ instanceof Error ? error_.message : '操作失败');
  } finally {
    submitting.value = false;
  }
}

async function submitOffShelf() {
  if (!offReasonCode.value.trim()) {
    message.warning('请填写下架原因码');
    return;
  }
  submitting.value = true;
  try {
    await forceOffShelf(Number(review.value.targetId), {
      note: offNote.value.trim() || undefined,
      reasonCode: offReasonCode.value.trim(),
    });
    message.success('商品已强制下架');
    offShelfMode.value = false;
    emit('refresh');
    await load();
  } catch (error_) {
    message.error(error_ instanceof Error ? error_.message : '操作失败');
  } finally {
    submitting.value = false;
  }
}

watch(
  () => [props.open, props.reviewId],
  ([open]) => {
    if (open) load();
  },
);
</script>

<template>
  <!-- eslint-disable vue/html-closing-bracket-newline -->
  <AdminDetailModal
    :open="open"
    :title="`审核详情 · ${review?.title || reviewId || ''}`"
    @close="close"
  >
    <div v-if="loading" class="admin-empty">加载中…</div>
    <div v-else-if="error" class="admin-error">{{ error }}</div>
    <template v-else-if="review">
      <div class="admin-card">
        <div class="admin-card-title">审核信息</div>
        <div class="admin-detail-grid">
          <div class="admin-detail-key">审核单号</div>
          <div class="admin-detail-val">{{ review.id }}</div>
          <div class="admin-detail-key">审核类型</div>
          <div class="admin-detail-val">
            {{ review.targetTypeLabel }}（{{ review.targetType }}）
          </div>
          <div class="admin-detail-key">标题</div>
          <div class="admin-detail-val">{{ review.title }}</div>
          <div class="admin-detail-key">审核状态</div>
          <div class="admin-detail-val">
            <BaseStatusTag
              :semantic="tagByKey(review.status).semantic"
              :text="tagByKey(review.status).label"
            />
          </div>
          <div class="admin-detail-key">业务状态</div>
          <div class="admin-detail-val">{{ review.bizStatus || '—' }}</div>
          <div class="admin-detail-key">提交时间</div>
          <div class="admin-detail-val">
            {{ formatTime(review.submittedAt) }}
          </div>
          <div class="admin-detail-key">SLA 截止</div>
          <div class="admin-detail-val">
            {{ formatTime(review.slaDueAt) }}
            <span
              v-if="isOverdue"
              class="admin-chip"
              style="color: #b42318; background: #fef3f2"
              >已超时</span
            >
          </div>
          <div class="admin-detail-key">驳回原因</div>
          <div class="admin-detail-val">
            {{
              review.reasonCode
                ? `${review.reasonCode}：${review.reasonText || ''}`
                : '—'
            }}
          </div>
        </div>
      </div>

      <div v-if="review.status === 'PENDING'" class="admin-card">
        <div class="admin-card-title">审核操作</div>
        <div v-if="decision" class="admin-page">
          <div class="admin-muted">
            当前操作：{{ decision === 'APPROVE' ? '通过' : '驳回' }}
          </div>
          <div
            v-if="decision === 'REJECT'"
            style="display: grid; grid-template-columns: 1fr 2fr; gap: 10px"
          >
            <div>
              <div class="admin-muted" style="margin-bottom: 4px">
                驳回原因码*
              </div>
              <Input
                v-model:value="reasonCode"
                placeholder="如 MATERIAL_INCOMPLETE"
              />
            </div>
            <div>
              <div class="admin-muted" style="margin-bottom: 4px">
                驳回说明*（≥10 字）
              </div>
              <Input v-model:value="note" placeholder="请填写具体驳回说明" />
            </div>
          </div>
          <div v-else>
            <div class="admin-muted" style="margin-bottom: 4px">
              审核备注（选填）
            </div>
            <Input v-model:value="note" placeholder="可填写审核备注" />
          </div>
          <div class="admin-toolbar">
            <Button
              :loading="submitting"
              type="primary"
              @click="submitDecision"
            >
              确认{{ decision === 'APPROVE' ? '通过' : '驳回' }}
            </Button>
            <Button @click="decision = ''">取消</Button>
          </div>
        </div>
        <div v-else class="admin-toolbar">
          <Button type="primary" @click="startDecision('APPROVE')">通过</Button>
          <Button danger @click="startDecision('REJECT')">驳回</Button>
          <span v-if="review.targetType === 'PRODUCT'" class="admin-muted">
            （商品审核通过后上架；违规商品可强制下架）
          </span>
        </div>
      </div>

      <div
        v-if="
          review.targetType === 'PRODUCT' && review.bizStatus !== 'OFF_SHELF'
        "
        class="admin-card"
      >
        <div class="admin-card-title">商品强制下架</div>
        <div v-if="!offShelfMode" class="admin-toolbar">
          <Button danger @click="offShelfMode = true">强制下架该商品</Button>
          <span class="admin-muted">下架将立即停止售卖并写入审计日志</span>
        </div>
        <div v-else class="admin-page">
          <div class="admin-muted">
            确认为「{{ review.title }}」执行强制下架？请填写原因。
          </div>
          <Input
            v-model:value="offReasonCode"
            placeholder="原因码（如 VIOLATION / COMPLAINT）"
          />
          <Input v-model:value="offNote" placeholder="补充说明（选填）" />
          <div class="admin-toolbar">
            <Button
              :loading="submitting"
              danger
              type="primary"
              @click="submitOffShelf"
            >
              二次确认下架
            </Button>
            <Button @click="offShelfMode = false">取消</Button>
          </div>
        </div>
      </div>

      <div class="admin-card">
        <div class="admin-card-title">申请快照</div>
        <div class="admin-json">
          {{ JSON.stringify(detail?.snapshot ?? {}, null, 2) }}
        </div>
      </div>

      <div v-if="listOf(detail?.signedUrls).length > 0" class="admin-card">
        <div class="admin-card-title">附件签名地址</div>
        <div class="admin-list">
          <div
            v-for="(item, idx) in listOf(detail?.signedUrls)"
            :key="idx"
            class="admin-list-item"
          >
            <div class="admin-list-main">
              <div class="admin-list-title">
                {{ item.field || item.name || `附件 ${idx + 1}` }}
              </div>
              <div class="admin-list-sub">
                {{ text(item.url || item.signedUrl) }}
              </div>
            </div>
          </div>
        </div>
      </div>

      <div class="admin-card">
        <div class="admin-card-title">
          审核历史（{{ listOf(detail?.history).length }}）
        </div>
        <div v-if="listOf(detail?.history).length === 0" class="admin-empty">
          暂无审核历史
        </div>
        <div v-else class="admin-list">
          <div
            v-for="(h, idx) in listOf(detail?.history)"
            :key="idx"
            class="admin-list-item"
          >
            <div class="admin-list-main">
              <div class="admin-list-title">
                <span class="admin-chip">{{
                  h.action || h.status || '记录'
                }}</span>
                <span
                  >{{ h.reasonCode || '' }}
                  {{ h.reasonText || h.note || '' }}</span
                >
              </div>
              <div class="admin-list-sub">
                审核人 {{ h.adminId ?? h.adminName ?? '—' }} ·
                {{ formatTime(h.createdAt) }}
              </div>
            </div>
          </div>
        </div>
      </div>
    </template>
  </AdminDetailModal>
</template>
