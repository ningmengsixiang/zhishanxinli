<script lang="ts" setup>
import { reactive, ref } from 'vue';
import { useRouter } from 'vue-router';

import { Button, Input } from 'ant-design-vue';
import { InputPassword } from 'ant-design-vue/es/input';

import { adminLogin, saveAdminSession } from '#/api/zhishan-admin';

import './admin-ui.css';

const router = useRouter();
const loading = ref(false);
const error = ref('');
const captchaText = '8888';
const form = reactive({ loginName: '', password: '', captcha: '' });

async function submit() {
  error.value = '';
  if (!form.loginName.trim() || !form.password) {
    error.value = '请输入登录账号与密码';
    return;
  }
  loading.value = true;
  try {
    const result = await adminLogin({
      captcha: form.captcha.trim(),
      loginName: form.loginName.trim(),
      password: form.password,
    });
    saveAdminSession(result.adminToken, result.admin);
    await router.replace('/zhishan-admin/dashboard');
  } catch (error_) {
    error.value = error_ instanceof Error ? error_.message : '登录失败';
  } finally {
    loading.value = false;
  }
}
</script>

<template>
  <!-- eslint-disable vue/html-closing-bracket-newline -->
  <div class="admin-login">
    <section class="admin-login-hero">
      <div>
        <div class="admin-brand" style="padding: 0">
          <img class="admin-brand-mark admin-brand-mark--light" alt="智善心理在线" src="/brand/zhishan-logo-white.svg" />
          <div>
            <div class="admin-brand-title" style="color: #fff">
              智善心理在线
            </div>
            <div class="admin-brand-sub" style="color: rgb(255 255 255 / 78%)">
              运营管理平台
            </div>
          </div>
        </div>
        <h1 class="admin-login-hero-title">用专业与温度，守护每一次心理服务</h1>
        <p class="admin-login-hero-desc">
          覆盖用户、咨询师、审核、订单、工单、钱包与系统配置的全链路运营后台，
          全流程留痕审计，让平台运营清晰、可控、可回溯。
        </p>
        <div class="admin-login-features">
          <div class="admin-login-feature">待办与 SLA 一屏总览</div>
          <div class="admin-login-feature">审核全链路留痕</div>
          <div class="admin-login-feature">资金双人复核</div>
          <div class="admin-login-feature">最小权限与审计日志</div>
        </div>
      </div>
      <div class="admin-login-feature">智善心理在线 · 运营管理平台</div>
    </section>

    <section class="admin-login-panel">
      <form class="admin-login-card" @submit.prevent="submit">
        <h2 class="admin-login-title">运营人员登录</h2>
        <p class="admin-login-sub">请使用运营管理账号登录</p>

        <div v-if="error" class="admin-error" style="margin-bottom: 14px">
          {{ error }}
        </div>

        <div class="admin-login-row">
          <label for="admin-login-name">登录账号</label>
          <Input
            id="admin-login-name"
            v-model:value="form.loginName"
            autocomplete="username"
            placeholder="请输入登录账号"
            size="large"
          />
        </div>
        <div class="admin-login-row">
          <label for="admin-password">密码</label>
          <InputPassword
            id="admin-password"
            v-model:value="form.password"
            autocomplete="current-password"
            placeholder="请输入密码"
            size="large"
          />
        </div>
        <div class="admin-login-row">
          <label for="admin-captcha">验证码</label>
          <div class="admin-captcha-box">
            <Input
              id="admin-captcha"
              v-model:value="form.captcha"
              :maxlength="4"
              placeholder="请输入右侧验证码"
              size="large"
            />
            <div class="admin-captcha-img" aria-label="验证码">
              {{ captchaText }}
            </div>
          </div>
        </div>

        <Button
          :loading="loading"
          block
          html-type="submit"
          size="large"
          style="margin-top: 8px"
          type="primary"
        >
          登 录
        </Button>
      </form>
    </section>
  </div>
</template>
