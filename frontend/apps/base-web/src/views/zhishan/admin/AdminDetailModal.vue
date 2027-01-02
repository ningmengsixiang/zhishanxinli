<script lang="ts" setup>
import { Modal } from 'ant-design-vue';

defineProps<{ open: boolean; title: string }>();
const emit = defineEmits<{ close: [] }>();
</script>

<template>
  <!-- eslint-disable vue/html-closing-bracket-newline -->
  <Modal
    :footer="null"
    :open="open"
    :title="title"
    destroy-on-close
    wrap-class-name="base-modal-lg"
    @cancel="emit('close')"
  >
    <div class="admin-page">
      <slot></slot>
    </div>
  </Modal>
</template>
