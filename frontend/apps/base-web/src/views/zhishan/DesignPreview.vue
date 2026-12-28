<script setup lang="ts">
import { ref } from 'vue';

const screen = ref<'admin' | 'detail' | 'home' | 'work'>('home');
const tabs = [
  ['home', '用户端首页'],
  ['detail', '咨询师详情'],
  ['work', '咨询师工作台'],
  ['admin', '运营后台工作台'],
] as const;
const categories = ['恋爱情感', '婚姻家庭', '情绪压力', '人际关系', '个人成长'];
const services = ['心理咨询', '情绪自测', '倾诉热线', '心理百科'];
const todos = [
  { type: '认证审核', name: '张咨询师', due: '剩余 20 分钟', sla: false },
  {
    type: '退款复核',
    name: '订单 2026121801',
    due: '已超时 5 分钟',
    sla: true,
  },
];
</script>

<template>
  <main class="zs-page">
    <nav class="zs-tabs" aria-label="设计验收页面">
      <button
        v-for="[key, label] in tabs"
        :key="key"
        class="zs-tab"
        :class="{ active: screen === key }"
        :aria-current="screen === key ? 'page' : undefined"
        @click="screen = key"
      >
        {{ label }}
      </button>
    </nav>

    <section v-if="screen === 'home'" data-screen="user-home" class="zs-screen">
      <header class="zs-brand">
        <span class="zs-logo">善</span>
        <strong>智善心理</strong>
        <span class="zs-caption">让每一份情绪被看见</span>
      </header>
      <div class="zs-banner">
        <div>
          <span class="zs-kicker">推荐内容</span>
          <h1>此刻，试着照顾自己</h1>
          <p class="zs-caption">专业咨询师为你提供一对一支持</p>
        </div>
        <button class="zs-cta">立即预约</button>
      </div>
      <h2>你正在经历什么？</h2>
      <div class="zs-grid-5">
        <button v-for="c in categories" :key="c" class="zs-category">
          {{ c }}
        </button>
      </div>
      <h2>四大服务</h2>
      <div class="zs-grid-4">
        <div v-for="s in services" :key="s" class="zs-service">{{ s }}</div>
      </div>
      <h2>为你推荐</h2>
      <div class="zs-card">
        <strong>如何与焦虑相处</strong>
        <p class="zs-caption">心理百科 · 8 分钟阅读</p>
      </div>
    </section>

    <section
      v-else-if="screen === 'detail'"
      data-screen="counselor-detail"
      class="zs-screen"
    >
      <div class="zs-card">
        <div class="zs-avatar">林</div>
        <div>
          <h1>林咨询师</h1>
          <p class="zs-caption">国家二级心理咨询师 · 12 年经验</p>
          <span class="zs-tag">情绪压力</span>
          <span class="zs-tag">人际关系</span>
        </div>
      </div>
      <div class="zs-card">
        <h2>服务主题</h2>
        <p>情绪调节 · 50 分钟视频咨询</p>
        <p class="zs-price">¥200</p>
        <span class="zs-tag">可预约</span>
      </div>
      <div class="zs-card">
        <h2>可约时间</h2>
        <p>2026-12-20 10:00 · 视频咨询</p>
        <button class="zs-cta">去预约</button>
      </div>
    </section>

    <section
      v-else-if="screen === 'work'"
      data-screen="counselor-workbench"
      class="zs-screen"
    >
      <h1>咨询师工作台</h1>
      <div class="zs-grid-3">
        <div class="zs-metric"><span>今日咨询</span><strong>3</strong></div>
        <div class="zs-metric">
          <span>今日预计收益</span><strong>¥600</strong>
        </div>
        <div class="zs-metric"><span>待办</span><strong>2</strong></div>
      </div>
      <div class="zs-card">
        <h2>接单开关</h2>
        <div class="zs-switch-row">
          <span>倾听接单</span>
          <button class="zs-switch" aria-label="关闭倾听接单">已开启</button>
        </div>
      </div>
      <div class="zs-card">
        <h2>今日日程</h2>
        <p><span class="zs-tag">上午</span> 10:00 · 林女士 · 视频咨询</p>
        <p><span class="zs-tag">下午</span> 14:00 · 王女士 · 视频咨询</p>
      </div>
      <div class="zs-card">
        <h2>待办快捷入口</h2>
        <p>1 条认证待补 · 1 条评价待回复</p>
      </div>
    </section>

    <section v-else data-screen="admin-workbench" class="zs-screen">
      <h1>运营工作台</h1>
      <div class="zs-grid-4">
        <div class="zs-metric"><span>今日订单</span><strong>123</strong></div>
        <div class="zs-metric">
          <span>今日新增用户</span><strong>86</strong>
        </div>
        <div class="zs-metric"><span>待审核</span><strong>12</strong></div>
        <div class="zs-metric">
          <span>今日收入</span><strong>¥8,640</strong>
        </div>
      </div>
      <div class="zs-card">
        <h2>待办中心</h2>
        <div
          v-for="t in todos"
          :key="t.name"
          class="zs-todo"
          :class="{ sla: t.sla }"
        >
          <strong>{{ t.type }}</strong>
          <span>{{ t.name }}</span>
          <span class="zs-caption">{{ t.due }}</span>
          <span class="zs-tag">{{ t.sla ? '加急' : '处理中' }}</span>
        </div>
      </div>
    </section>
  </main>
</template>

<style>
@import '../../styles/zhishan-tokens.css';

.zs-page {
  min-height: 100vh;
  padding: var(--zs-space-lg);
  font-family:
    system-ui,
    -apple-system,
    'PingFang SC',
    sans-serif;
  font-size: var(--zs-font-body);
  color: var(--zs-color-text-primary);
  background: var(--zs-color-bg-page-muted);
}

.zs-tabs {
  display: flex;
  gap: var(--zs-space-sm);
  margin-bottom: var(--zs-space-lg);
}

.zs-tab {
  min-height: 44px;
  padding: var(--zs-space-sm) var(--zs-space-lg);
  font-size: var(--zs-font-body);
  background: var(--zs-color-bg-card);
  border: 1px solid var(--zs-color-border-card);
  border-radius: var(--zs-radius-pill);
}

.zs-tab.active {
  color: var(--zs-color-text-primary);
  background: var(--zs-color-brand-primary);
  border-color: var(--zs-color-brand-primary);
}

.zs-page h1 {
  font-size: var(--zs-font-title);
}

.zs-page h2 {
  font-size: var(--zs-font-h2);
}

.zs-screen {
  max-width: 1080px;
}

.zs-brand {
  display: flex;
  gap: var(--zs-space-sm);
  align-items: center;
  margin-bottom: var(--zs-space-lg);
}

.zs-logo {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 40px;
  height: 40px;
  color: var(--zs-color-text-primary);
  background: var(--zs-color-brand-primary);
  border-radius: var(--zs-radius-sm);
}

.zs-banner {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: var(--zs-space-xxl);
  margin-bottom: var(--zs-space-lg);
  background: var(--zs-color-brand-tint-bg);
  border: 1px solid var(--zs-color-brand-tint-border);
  border-radius: var(--zs-radius-lg);
}

.zs-banner h1 {
  margin: var(--zs-space-sm) 0;
  font-size: var(--zs-font-title);
}

.zs-kicker {
  font-size: var(--zs-font-caption);
  color: var(--zs-color-text-primary);
}

.zs-caption {
  font-size: var(--zs-font-caption);
  color: var(--zs-color-text-secondary);
}

.zs-cta {
  min-height: 44px;
  padding: var(--zs-space-sm) var(--zs-space-lg);
  color: var(--zs-color-text-primary);
  background: var(--zs-color-brand-primary);
  border: 0;
  border-radius: var(--zs-radius-sm);
}

.zs-category,
.zs-service {
  padding: var(--zs-space-md);
  text-align: center;
  background: var(--zs-color-bg-card);
  border: 1px solid var(--zs-color-border-card);
  border-radius: var(--zs-radius-md);
}

.zs-grid-5 {
  display: grid;
  grid-template-columns: repeat(5, 1fr);
  gap: var(--zs-space-sm);
}

.zs-grid-4 {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: var(--zs-space-sm);
}

.zs-grid-3 {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: var(--zs-space-sm);
}

.zs-card {
  padding: var(--zs-space-lg);
  margin: var(--zs-space-sm) 0;
  background: var(--zs-color-bg-card);
  border: 1px solid var(--zs-color-border-card);
  border-radius: var(--zs-radius-lg);
}

.zs-avatar {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 56px;
  height: 56px;
  color: var(--zs-color-brand-primary);
  background: var(--zs-color-brand-tint-bg);
  border-radius: var(--zs-radius-pill);
}

.zs-tag {
  display: inline-block;
  padding: 0 var(--zs-space-sm);
  font-size: var(--zs-font-caption);
  color: var(--zs-color-text-primary);
  background: var(--zs-color-brand-tint-bg);
  border-radius: var(--zs-radius-pill);
}

.zs-price {
  font-size: var(--zs-font-title);
  font-weight: 700;
  color: var(--zs-color-semantic-price-red);
}

.zs-metric span {
  display: block;
  font-size: var(--zs-font-caption);
  color: var(--zs-color-text-secondary);
}

.zs-metric strong {
  font-size: var(--zs-font-title);
}

.zs-metric {
  padding: var(--zs-space-md);
  background: var(--zs-color-bg-card);
  border: 1px solid var(--zs-color-border-card);
  border-radius: var(--zs-radius-md);
}

.zs-switch-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.zs-switch {
  min-height: 44px;
  padding: var(--zs-space-sm) var(--zs-space-lg);
  color: var(--zs-color-text-primary);
  background: var(--zs-color-brand-primary);
  border: 0;
  border-radius: var(--zs-radius-pill);
}

.zs-todo {
  display: flex;
  gap: var(--zs-space-sm);
  align-items: center;
  padding: var(--zs-space-sm) 0;
  border-bottom: 1px solid var(--zs-color-border-divider);
}

.zs-todo.sla {
  color: var(--zs-color-text-primary);
  background: var(--zs-color-brand-tint-bg);
}
</style>
