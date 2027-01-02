<script setup lang="ts">
import { ref } from 'vue';

import { BaseStatusTag, toneAt } from '@base/ui-kit';
import {
  Button,
  Card,
  Form,
  FormItem,
  Input,
  Modal,
  Select,
  Space,
} from 'ant-design-vue';

const swatches = [
  ['50', 'var(--base-primary-50)'],
  ['100', 'var(--base-primary-100)'],
  ['200', 'var(--base-primary-200)'],
  ['300', 'var(--base-primary-300)'],
  ['400', 'var(--base-primary-400)'],
  ['500', 'var(--base-primary-500)'],
  ['600', 'var(--base-primary-600)'],
  ['700', 'var(--base-primary-700)'],
  ['800', 'var(--base-primary-800)'],
  ['900', 'var(--base-primary-900)'],
  ['950', 'var(--base-primary-950)'],
];
const semantics = [
  { semantic: 'positive' as const, text: '正常' },
  { semantic: 'info' as const, text: '信息' },
  { semantic: 'attention' as const, text: '注意' },
  { semantic: 'risk' as const, text: '风险' },
  { semantic: 'neutral' as const, text: '中性' },
  { semantic: 'special' as const, text: '特殊' },
];
const smOpen = ref(false);
const mdOpen = ref(false);
const lgOpen = ref(false);
</script>

<template>
  <main class="zt-page" data-page="admin-theme-preview">
    <header class="zt-hero">
      <div>
        <p class="zt-eyebrow">智善心理在线 · 运营后台</p>
        <h1>品牌主题与 UI Kit 验收</h1>
        <p class="zt-sub">
          --base-* 智善橙 · BaseStatusTag · 弹窗分档 · 表单网格
        </p>
      </div>
      <Space>
        <Button>次按钮</Button>
        <Button type="primary">主操作</Button>
      </Space>
    </header>

    <section class="zt-grid">
      <Card title="智善橙主色阶（--base-primary-50…950）" data-card="palette">
        <div class="zt-swatches">
          <div v-for="[step, color] in swatches" :key="step" class="zt-swatch">
            <span class="zt-swatch-chip" :style="{ background: color }"></span>
            <span class="zt-swatch-label">{{ step }}</span>
          </div>
        </div>
      </Card>

      <Card title="BaseStatusTag 六语义 + 分类色" data-card="status-tag">
        <div class="zt-tags">
          <BaseStatusTag
            v-for="item in semantics"
            :key="item.semantic"
            :semantic="item.semantic"
            :text="item.text"
          />
        </div>
        <div class="zt-tags">
          <BaseStatusTag
            v-for="index in 5"
            :key="index"
            :text="`分类色 ${index}`"
            :tone="toneAt(index - 1)"
          />
        </div>
      </Card>

      <Card title="弹窗分档（base-modal-sm / md / lg）" data-card="modals">
        <p class="zt-sub">
          sm：≤6 字段 1 列 · md：7–14 字段 2 列 · lg：15–27 字段 3 列
        </p>
        <Space wrap>
          <Button data-open="sm" @click="smOpen = true">打开 sm 弹窗</Button>
          <Button data-open="md" @click="mdOpen = true">打开 md 弹窗</Button>
          <Button type="primary" data-open="lg" @click="lgOpen = true">
            打开 lg 弹窗
          </Button>
        </Space>
      </Card>
    </section>

    <Card title="表单网格 base-form-grid-4（独立详情页）" data-card="form-grid">
      <Form layout="vertical">
        <div class="base-form-grid-4">
          <FormItem label="用户姓名">
            <Input placeholder="请输入" />
          </FormItem>
          <FormItem label="手机号">
            <Input placeholder="请输入" />
          </FormItem>
          <FormItem label="用户状态">
            <Select
              placeholder="请选择"
              :options="[
                { label: '正常', value: 'ACTIVE' },
                { label: '冻结', value: 'FROZEN' },
              ]"
            />
          </FormItem>
          <FormItem label="注册渠道">
            <Input placeholder="请输入" />
          </FormItem>
          <FormItem class="base-col-span-full" label="备注">
            <Input.TextArea
              :rows="2"
              placeholder="整行字段 base-col-span-full"
            />
          </FormItem>
        </div>
      </Form>
    </Card>

    <Modal
      v-model:open="smOpen"
      wrap-class-name="base-modal-sm"
      title="sm 弹窗（1 列）"
    >
      <div class="base-form-grid-1">
        <FormItem label="标题">
          <Input placeholder="≤6 字段" />
        </FormItem>
      </div>
    </Modal>
    <Modal
      v-model:open="mdOpen"
      wrap-class-name="base-modal-md"
      title="md 弹窗（2 列）"
    >
      <div class="base-form-grid-2">
        <FormItem label="名称">
          <Input placeholder="md 档" />
        </FormItem>
        <FormItem label="编码">
          <Input placeholder="md 档" />
        </FormItem>
      </div>
    </Modal>
    <Modal
      v-model:open="lgOpen"
      wrap-class-name="base-modal-lg"
      title="lg 弹窗（3 列）"
    >
      <div class="base-form-grid-3">
        <FormItem label="字段一"><Input /></FormItem>
        <FormItem label="字段二"><Input /></FormItem>
        <FormItem label="字段三"><Input /></FormItem>
      </div>
    </Modal>
  </main>
</template>

<style scoped>
.zt-page {
  box-sizing: border-box;
  min-height: 100vh;
  padding: 32px;
  color: var(--base-ink);
  background: var(--base-portal-bg-start);
}

.zt-hero {
  display: flex;
  gap: 16px;
  align-items: center;
  justify-content: space-between;
  padding: 24px 28px;
  margin-bottom: 16px;
  background: #fff;
  border: 1px solid var(--base-line);
  border-radius: var(--base-radius-xl);
}

.zt-eyebrow {
  margin: 0 0 4px;
  font-size: 12px;
  font-weight: 600;
  color: var(--base-primary-700);
}

.zt-hero h1 {
  margin: 0;
  font-size: 24px;
  color: var(--base-ink);
}

.zt-sub {
  margin: 6px 0 0;
  font-size: 13px;
  color: var(--base-muted);
}

.zt-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 16px;
  margin-bottom: 16px;
}

.zt-swatches {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

.zt-swatch {
  display: flex;
  flex-direction: column;
  gap: 4px;
  align-items: center;
  width: 44px;
}

.zt-swatch-chip {
  width: 36px;
  height: 36px;
  border: 1px solid var(--base-line);
  border-radius: var(--base-radius-md);
}

.zt-swatch-label {
  font-size: 11px;
  color: var(--base-muted);
}

.zt-tags {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  margin-bottom: 10px;
}
</style>
