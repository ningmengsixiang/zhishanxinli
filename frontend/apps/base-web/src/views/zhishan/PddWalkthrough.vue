<script setup lang="ts">
import { computed } from 'vue';
import { useRoute, useRouter } from 'vue-router';

import { BaseStatusTag } from '@base/ui-kit';
import { Button } from 'ant-design-vue';

const route = useRoute();
const router = useRouter();
const ends = [
  { key: 'user', label: '用户端' },
  { key: 'counselor', label: '咨询师端' },
  { key: 'admin', label: '运营后台' },
  { key: 'miniprogram', label: '小程序端' },
] as const;

const currentEnd = computed(() => {
  const raw = String(route.query.end || 'user');
  return ends.some((item) => item.key === raw) ? raw : 'user';
});

function switchEnd(key: string) {
  router.replace({ query: { ...route.query, end: key } });
}

const states = [
  { key: 'loading', label: '加载中', semantic: 'info' as const },
  { key: 'empty', label: '空状态', semantic: 'neutral' as const },
  { key: 'error', label: '错误', semantic: 'risk' as const },
  { key: 'forbidden', label: '无权限', semantic: 'attention' as const },
  { key: 'submitting', label: '提交中', semantic: 'info' as const },
  { key: 'success', label: '成功', semantic: 'positive' as const },
  { key: 'readonly', label: '只读', semantic: 'special' as const },
];

const pageTitles: Record<string, { subtitle: string; title: string }> = {
  user: {
    title: '用户端 · 首页 / 咨询师详情 / 在线测评',
    subtitle: 'PD-U-01 / 02 / 03 / 05 / 07',
  },
  counselor: {
    title: '咨询师端 · 工作台 / 日程 / 钱包与提现',
    subtitle: 'PD-C-03 / 05 / 07 / 08 / 09',
  },
  admin: {
    title: '运营后台 · 工作台 / 列表 / 工单 / 配置',
    subtitle: 'PRD 6.1–6.14',
  },
  miniprogram: {
    title: '微信小程序 · 原生导航与安全区适配',
    subtitle: 'TC-085 / 小程序布局基线',
  },
};
const header = computed(
  () => pageTitles[currentEnd.value] ?? { title: '', subtitle: '' },
);
</script>

<template>
  <!-- eslint-disable vue/html-closing-bracket-newline -->
  <main class="pdd-page" data-page="pdd-walkthrough" :data-end="currentEnd">
    <header class="pdd-header">
      <div>
        <p class="pdd-eyebrow">智善心理在线 v2.0 · PDD 页面走查</p>
        <h1>四端页面与七状态补齐</h1>
        <p class="pdd-sub">{{ header.title }} · {{ header.subtitle }}</p>
      </div>
      <nav class="pdd-tabs" aria-label="端切换">
        <button
          v-for="item in ends"
          :key="item.key"
          class="pdd-tab"
          :class="{ active: currentEnd === item.key }"
          :data-end-tab="item.key"
          type="button"
          @click="switchEnd(item.key)"
        >
          {{ item.label }}
        </button>
      </nav>
    </header>

    <section class="pdd-stage" :class="`pdd-stage--${currentEnd}`">
      <div
        v-if="currentEnd === 'user' || currentEnd === 'miniprogram'"
        class="pdd-phone"
      >
        <div class="pdd-phone-bar">
          <span>{{ currentEnd === 'miniprogram' ? '9:41' : '9:41' }}</span>
          <span class="pdd-capsule" aria-label="小程序胶囊">••• ⊙</span>
        </div>
        <div class="pdd-phone-head">
          <span class="pdd-logo">善</span>
          <div>
            <strong>智善心理</strong>
            <p>让每一份情绪被看见</p>
          </div>
        </div>
        <div class="pdd-search">搜索咨询师、测评或文章</div>
        <div class="pdd-banners">
          <div class="pdd-banner pdd-banner--consult">
            <strong>心理咨询</strong><span>一对一在线支持</span>
          </div>
          <div class="pdd-banner pdd-banner--test">
            <strong>情绪自测</strong><span>了解此刻状态</span>
          </div>
          <div class="pdd-banner pdd-banner--hotline">
            <strong>倾诉热线</strong><span>即时温暖陪伴</span>
          </div>
          <div class="pdd-banner pdd-banner--wiki">
            <strong>心理百科</strong><span>专业科普内容</span>
          </div>
        </div>
        <div class="pdd-phone-card">
          <strong>推荐咨询师</strong>
          <div class="pdd-row">
            <span class="pdd-avatar">林</span>
            <div class="pdd-grow">
              <p class="pdd-name">林咨询师 · 国家二级心理咨询师</p>
              <p class="pdd-meta">情绪压力 · 人际关系 · 12 年经验</p>
            </div>
            <span class="pdd-price">¥200</span>
          </div>
        </div>
        <div class="pdd-phone-card">
          <strong>可约时间</strong>
          <p class="pdd-meta">2026-12-20 10:00 · 视频咨询</p>
          <Button type="primary" block>立即预约</Button>
        </div>
      </div>

      <div
        v-else-if="currentEnd === 'counselor'"
        class="pdd-phone pdd-phone--counselor"
      >
        <div class="pdd-phone-bar"><span>9:41</span><span>100%</span></div>
        <div class="pdd-phone-head">
          <div>
            <p class="pdd-meta">下午好，林咨询师</p>
            <strong>今日工作台</strong>
          </div>
          <BaseStatusTag semantic="positive" text="接单中" />
        </div>
        <div class="pdd-metrics">
          <div><span>今日咨询</span><strong>3</strong></div>
          <div><span>预计收益</span><strong>¥600</strong></div>
          <div><span>待办</span><strong>2</strong></div>
        </div>
        <div class="pdd-phone-card">
          <strong>今日日程</strong>
          <p class="pdd-meta">10:00 · 林女士 · 视频咨询</p>
          <p class="pdd-meta">14:00 · 王女士 · 视频咨询</p>
        </div>
        <div class="pdd-phone-card">
          <strong>钱包与提现</strong>
          <p class="pdd-meta">可提现余额 ¥2,400.00 · 审核中 ¥600.00</p>
          <Button block>申请提现</Button>
        </div>
      </div>

      <div v-else class="pdd-admin">
        <aside class="pdd-side">
          <div class="pdd-side-brand">
            <span class="pdd-logo">善</span><strong>智善心理在线</strong>
          </div>
          <p class="pdd-side-group">运营管理</p>
          <div class="pdd-side-item active">工作台</div>
          <div class="pdd-side-item">用户与咨询师</div>
          <div class="pdd-side-item">审核队列</div>
          <div class="pdd-side-item">订单与退款</div>
          <div class="pdd-side-item">工单与调阅</div>
          <div class="pdd-side-item">财务对账</div>
          <div class="pdd-side-item">系统配置</div>
        </aside>
        <div class="pdd-admin-main">
          <div class="pdd-admin-top">
            <strong>工作台</strong>
            <div class="pdd-admin-actions">
              <Button>导出</Button>
              <Button type="primary">处理待办</Button>
            </div>
          </div>
          <div class="pdd-admin-metrics">
            <div><span>今日订单</span><strong>123</strong></div>
            <div><span>今日新增用户</span><strong>86</strong></div>
            <div><span>待审核</span><strong>12</strong></div>
            <div><span>今日收入</span><strong>¥8,640</strong></div>
          </div>
          <div class="pdd-admin-card">
            <div class="pdd-admin-toolbar">
              <div class="pdd-filter">输入关键词</div>
              <div class="pdd-filter">全部状态</div>
              <Button type="primary">查询</Button>
            </div>
            <div class="pdd-table">
              <div class="pdd-tr pdd-tr--head">
                <span>待办事项</span><span>类型</span><span>状态</span
                ><span>操作</span>
              </div>
              <div class="pdd-tr">
                <span>认证审核 · 张咨询师</span><span>认证审核</span
                ><span
                  ><BaseStatusTag semantic="attention" text="待处理" /></span
                ><span class="pdd-link">处理</span>
              </div>
              <div class="pdd-tr">
                <span>退款复核 · 订单 2026121801</span><span>退款复核</span
                ><span><BaseStatusTag semantic="risk" text="已超时" /></span
                ><span class="pdd-link">处理</span>
              </div>
              <div class="pdd-tr">
                <span>工单 · FB202612280001</span><span>意见反馈</span
                ><span><BaseStatusTag semantic="info" text="处理中" /></span
                ><span class="pdd-link">查看</span>
              </div>
            </div>
          </div>
        </div>
      </div>
    </section>

    <section class="pdd-states" aria-label="页面通用七状态">
      <div class="pdd-states-head">
        <h2>
          页面通用七状态（加载 / 空 / 错误 / 无权限 / 提交中 / 成功 / 只读）
        </h2>
        <span class="pdd-meta">对应 PDD 6.2 页面通用状态</span>
      </div>
      <div class="pdd-state-grid">
        <article
          v-for="state in states"
          :key="state.key"
          class="pdd-state-card"
          :data-state="state.key"
        >
          <div class="pdd-state-title">
            <BaseStatusTag :semantic="state.semantic" :text="state.label" />
            <span class="pdd-state-key">{{ state.key }}</span>
          </div>
          <div
            v-if="state.key === 'loading'"
            class="pdd-skeleton"
            aria-label="加载中"
          >
            <span></span><span></span><span></span>
            <p class="pdd-meta">正在加载内容…</p>
          </div>
          <div v-else-if="state.key === 'empty'" class="pdd-state-body">
            <div class="pdd-empty-icon">○</div>
            <p>暂无内容</p>
            <Button size="small">刷新试试</Button>
          </div>
          <div v-else-if="state.key === 'error'" class="pdd-state-body">
            <div class="pdd-error-icon">!</div>
            <p>加载失败，请检查网络后重试</p>
            <Button size="small" danger>重新加载</Button>
          </div>
          <div v-else-if="state.key === 'forbidden'" class="pdd-state-body">
            <div class="pdd-lock-icon">🔒</div>
            <p>暂无权限查看该内容</p>
            <Button size="small">返回首页</Button>
          </div>
          <div v-else-if="state.key === 'submitting'" class="pdd-state-body">
            <Button type="primary" loading disabled>提交中…</Button>
            <p class="pdd-meta">请勿重复操作，完成后自动跳转</p>
          </div>
          <div v-else-if="state.key === 'success'" class="pdd-state-body">
            <div class="pdd-success-icon">✓</div>
            <p>操作成功</p>
            <Button size="small" type="primary">查看结果</Button>
          </div>
          <div v-else class="pdd-state-body">
            <div class="pdd-readonly-field">姓名：林女士（只读）</div>
            <div class="pdd-readonly-field">状态：已完成（只读）</div>
            <p class="pdd-meta">只读态不展示编辑与提交入口</p>
          </div>
        </article>
      </div>
    </section>
  </main>
</template>

<style scoped>
.pdd-page {
  box-sizing: border-box;
  min-height: 100vh;
  padding: 28px;
  color: var(--zs-color-text-primary);
  background: var(--zs-color-bg-page-muted);
}

.pdd-header {
  display: flex;
  gap: 16px;
  align-items: center;
  justify-content: space-between;
  max-width: 1160px;
  margin: 0 auto 18px;
}

.pdd-eyebrow {
  margin: 0 0 4px;
  font-size: 12px;
  color: var(--zs-color-brand-primary-deep);
}

.pdd-header h1 {
  margin: 0;
  font-size: 24px;
}

.pdd-sub {
  margin: 6px 0 0;
  font-size: 12px;
  color: var(--zs-color-text-secondary);
}

.pdd-tabs {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

.pdd-tab {
  min-height: 36px;
  padding: 0 14px;
  font-size: 13px;
  color: var(--zs-color-text-body);
  background: var(--zs-color-bg-card);
  border: 1px solid var(--zs-color-border-card);
  border-radius: var(--zs-radius-pill);
}

.pdd-tab.active {
  font-weight: 600;
  color: var(--zs-color-bg-page);
  background: var(--zs-color-brand-primary);
  border-color: var(--zs-color-brand-primary);
}

.pdd-stage {
  display: flex;
  justify-content: center;
  max-width: 1160px;
  margin: 0 auto 20px;
}

.pdd-phone {
  box-sizing: border-box;
  width: 390px;
  padding: 14px 16px 20px;
  background: var(--zs-color-bg-page);
  border: 1px solid var(--zs-color-border-card);
  border-radius: 28px;
  box-shadow: 0 12px 32px rgb(0 0 0 / 8%);
}

.pdd-phone--counselor {
  background: linear-gradient(180deg, #ffe3ce 0%, #fff 38%);
}

.pdd-phone-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 12px;
  font-size: 12px;
  color: var(--zs-color-text-secondary);
}

.pdd-capsule {
  padding: 2px 8px;
  color: var(--zs-color-text-primary);
  background: rgb(0 0 0 / 6%);
  border-radius: 999px;
}

.pdd-phone-head {
  display: flex;
  gap: 10px;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 12px;
}

.pdd-phone:not(.pdd-phone--counselor) .pdd-phone-head {
  justify-content: flex-start;
}

.pdd-phone-head p {
  margin: 2px 0 0;
}

.pdd-logo {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 34px;
  height: 34px;
  font-weight: 700;
  color: var(--zs-color-bg-page);
  background: var(--zs-color-brand-primary);
  border-radius: var(--zs-radius-sm);
}

.pdd-search {
  padding: 9px 12px;
  margin-bottom: 12px;
  font-size: 12px;
  color: var(--zs-color-text-tertiary);
  background: var(--zs-color-bg-input);
  border-radius: var(--zs-radius-pill);
}

.pdd-banners {
  display: grid;
  grid-template-columns: repeat(2, 1fr);
  gap: 8px;
  margin-bottom: 12px;
}

.pdd-banner {
  display: flex;
  flex-direction: column;
  gap: 4px;
  padding: 12px;
  color: var(--zs-color-bg-page);
  border-radius: var(--zs-radius-md);
}

.pdd-banner span {
  font-size: 11px;
  opacity: 0.9;
}

.pdd-banner--consult {
  background: linear-gradient(135deg, #ff6eb4, #ff9ad0);
}

.pdd-banner--test {
  background: linear-gradient(135deg, #7c6dff, #a79bff);
}

.pdd-banner--hotline {
  background: linear-gradient(135deg, #ffa238, #ffc36b);
}

.pdd-banner--wiki {
  background: linear-gradient(135deg, #52a6ff, #8ac5ff);
}

.pdd-phone-card {
  padding: 12px;
  margin-bottom: 10px;
  background: var(--zs-color-bg-card);
  border: 1px solid var(--zs-color-border-card);
  border-radius: var(--zs-radius-md);
}

.pdd-row {
  display: flex;
  gap: 10px;
  align-items: center;
  margin-top: 8px;
}

.pdd-grow {
  flex: 1;
  min-width: 0;
}

.pdd-avatar {
  display: inline-flex;
  flex: none;
  align-items: center;
  justify-content: center;
  width: 36px;
  height: 36px;
  color: var(--zs-color-brand-primary-deep);
  background: var(--zs-color-brand-tint-bg);
  border-radius: 50%;
}

.pdd-name {
  margin: 0;
  font-size: 13px;
  font-weight: 600;
}

.pdd-meta {
  margin: 3px 0 0;
  font-size: 11px;
  color: var(--zs-color-text-secondary);
}

.pdd-price {
  font-weight: 700;
  color: var(--zs-color-semantic-price-red);
}

.pdd-metrics {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 8px;
  margin-bottom: 10px;
}

.pdd-metrics div {
  padding: 10px;
  background: var(--zs-color-bg-card);
  border: 1px solid var(--zs-color-border-card);
  border-radius: var(--zs-radius-md);
}

.pdd-metrics span {
  display: block;
  font-size: 11px;
  color: var(--zs-color-text-secondary);
}

.pdd-metrics strong {
  font-size: 20px;
}

.pdd-admin {
  display: flex;
  width: 100%;
  min-height: 360px;
  overflow: hidden;
  background: #fff;
  border: 1px solid var(--base-line);
  border-radius: var(--base-radius-xl);
  box-shadow: 0 8px 24px rgb(230 115 43 / 8%);
}

.pdd-side {
  width: 196px;
  padding: 18px 12px;
  background: var(--base-primary-50);
}

.pdd-side-brand {
  display: flex;
  gap: 8px;
  align-items: center;
  margin-bottom: 18px;
  font-size: 14px;
}

.pdd-side-group {
  margin: 0 0 6px;
  font-size: 11px;
  color: var(--base-muted);
}

.pdd-side-item {
  padding: 8px 10px;
  margin-bottom: 4px;
  font-size: 13px;
  color: var(--base-ink-2);
  border-radius: 10px;
}

.pdd-side-item.active {
  font-weight: 600;
  color: #fff;
  background: linear-gradient(
    135deg,
    var(--base-primary-500),
    var(--base-primary-600)
  );
}

.pdd-admin-main {
  flex: 1;
  padding: 18px;
}

.pdd-admin-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 14px;
}

.pdd-admin-actions {
  display: flex;
  gap: 8px;
}

.pdd-admin-metrics {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 10px;
  margin-bottom: 14px;
}

.pdd-admin-metrics div {
  padding: 12px;
  background: var(--base-primary-50);
  border: 1px solid var(--base-primary-100);
  border-radius: var(--base-radius-lg);
}

.pdd-admin-metrics span {
  display: block;
  font-size: 11px;
  color: var(--base-muted);
}

.pdd-admin-metrics strong {
  font-size: 20px;
  color: var(--base-ink);
}

.pdd-admin-card {
  padding: 12px;
  border: 1px solid var(--base-line);
  border-radius: var(--base-radius-lg);
}

.pdd-admin-toolbar {
  display: flex;
  gap: 8px;
  margin-bottom: 12px;
}

.pdd-filter {
  width: 140px;
  padding: 6px 10px;
  font-size: 12px;
  color: var(--base-muted);
  border: 1px solid var(--base-line);
  border-radius: var(--base-radius-sm);
}

.pdd-table {
  font-size: 12px;
}

.pdd-tr {
  display: grid;
  grid-template-columns: 2fr 1fr 1fr 64px;
  gap: 8px;
  align-items: center;
  padding: 8px 6px;
  border-bottom: 1px solid var(--base-line);
}

.pdd-tr--head {
  font-weight: 600;
  color: var(--base-ink-2);
  background: var(--base-primary-50);
}

.pdd-link {
  color: var(--base-primary-600);
}

.pdd-states {
  box-sizing: border-box;
  max-width: 1160px;
  padding: 18px;
  margin: 0 auto;
  background: #fff;
  border: 1px solid var(--zs-color-border-card);
  border-radius: var(--zs-radius-lg);
}

.pdd-states-head {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  margin-bottom: 12px;
}

.pdd-states-head h2 {
  margin: 0;
  font-size: 15px;
}

.pdd-state-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 10px;
}

.pdd-state-card {
  min-height: 138px;
  padding: 12px;
  background: var(--zs-color-bg-page);
  border: 1px solid var(--zs-color-border-card);
  border-radius: var(--zs-radius-md);
}

.pdd-state-title {
  display: flex;
  gap: 6px;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 10px;
}

.pdd-state-title :deep(.base-status-tag) {
  flex: none;
  white-space: nowrap;
}

.pdd-state-key {
  font-size: 10px;
  color: var(--zs-color-text-tertiary);
}

.pdd-state-body {
  display: flex;
  flex-direction: column;
  gap: 6px;
  align-items: center;
  justify-content: center;
  min-height: 76px;
  text-align: center;
}

.pdd-state-body p {
  margin: 0;
  font-size: 12px;
}

.pdd-skeleton {
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.pdd-skeleton span {
  display: block;
  height: 10px;
  background: linear-gradient(90deg, #f1f1f1, #e7e7e7, #f1f1f1);
  border-radius: 6px;
}

.pdd-skeleton span:nth-child(2) {
  width: 78%;
}

.pdd-skeleton span:nth-child(3) {
  width: 55%;
}

.pdd-empty-icon,
.pdd-error-icon,
.pdd-lock-icon,
.pdd-success-icon {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 28px;
  height: 28px;
  font-weight: 700;
  border-radius: 50%;
}

.pdd-empty-icon {
  color: var(--zs-color-text-tertiary);
  border: 1px dotted var(--zs-color-text-tertiary);
}

.pdd-error-icon {
  color: var(--zs-color-bg-page);
  background: var(--zs-color-semantic-price-red);
}

.pdd-lock-icon {
  font-size: 13px;
  background: var(--zs-color-brand-tint-bg);
}

.pdd-success-icon {
  color: var(--zs-color-bg-page);
  background: var(--zs-color-semantic-success);
}

.pdd-readonly-field {
  width: 100%;
  padding: 6px 8px;
  font-size: 11px;
  color: var(--zs-color-text-secondary);
  text-align: left;
  background: var(--zs-color-bg-input);
  border-radius: var(--zs-radius-sm);
}

@media (max-width: 760px) {
  .pdd-page {
    padding: 16px;
  }

  .pdd-header {
    flex-direction: column;
    align-items: flex-start;
    max-width: 390px;
  }

  .pdd-header h1 {
    font-size: 21px;
  }

  .pdd-tabs {
    width: 100%;
  }

  .pdd-tab {
    flex: 1;
    padding: 0 10px;
    font-size: 12px;
  }

  .pdd-stage {
    max-width: 390px;
  }

  .pdd-phone {
    width: 100%;
    padding: 12px;
    border-radius: 22px;
  }

  .pdd-states {
    max-width: 390px;
    padding: 14px;
  }

  .pdd-states-head {
    flex-direction: column;
    gap: 4px;
  }

  .pdd-state-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
    gap: 8px;
  }

  .pdd-state-card {
    min-height: 128px;
    padding: 10px;
  }

  .pdd-state-key {
    display: none;
  }

  .pdd-state-body p {
    font-size: 11px;
  }
}
</style>
