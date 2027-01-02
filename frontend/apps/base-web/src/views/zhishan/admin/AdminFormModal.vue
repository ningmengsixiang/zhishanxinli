<script lang="ts" setup>
import { Modal } from 'ant-design-vue';

defineProps<{ loading?: boolean; open: boolean; title: string }>();
const emit = defineEmits<{ close: []; ok: [] }>();
</script>

<template>
  <!-- eslint-disable vue/html-closing-bracket-newline -->
  <Modal
    cancel-text="取消"
    :confirm-loading="loading"
    ok-text="确认"
    :open="open"
    :title="title"
    destroy-on-close
    wrap-class-name="base-modal-md"
    @cancel="emit('close')"
    @ok="emit('ok')"
  >
    <div class="admin-page">
      <slot></slot>
    </div>
  </Modal>
</template>
