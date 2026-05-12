<script lang="ts" setup>
import type { VbenFormSchema } from "@vben/common-ui";

import { computed, markRaw, onMounted, ref } from "vue";
import { useRoute, useRouter } from "vue-router";

import { AuthenticationLogin, SliderCaptcha, z } from "@vben/common-ui";
import { $t } from "@vben/locales";
import { useAccessStore, useUserStore } from "@vben/stores";

import { ElMessage } from "element-plus";

import { getSwitchStatus, SwitchKey } from "#/api/base";
import { feishuLoginApi, getAccessCodesApi } from "#/api/core/auth";
import { getUserInfoApi } from "#/api/core/user";
import {
  LARP_LOGIN_SUBTITLE,
  LARP_LOGIN_TITLE,
  resolveLarpHomePath,
} from "#/larp/branding";
import { enableLarpDefaultContentFullscreen } from "#/larp/layout-preferences";
import { useAuthStore } from "#/store";

defineOptions({ name: "Login" });

const authStore = useAuthStore();
const accessStore = useAccessStore();
const userStore = useUserStore();
const router = useRouter();
const route = useRoute();

/** 飞书登录加载状态 */
const feishuLoading = ref(false);

/** 验证码开关状态 */
const captchaEnabled = ref(false);

/** 获取登录相关开关状态 */
async function fetchLoginSwitches() {
  captchaEnabled.value = await getSwitchStatus(SwitchKey.SECURITY_CAPTCHA);
}

onMounted(() => {
  fetchLoginSwitches();
  // 检查是否是飞书登录回调
  handleFeishuCallback();
});

/**
 * 处理飞书登录回调
 */
async function handleFeishuCallback() {
  const code = route.query.code as string;
  const state = route.query.state as string;

  if (!code) {
    return;
  }

  // 检查是否是绑定请求（state 以 bind_ 开头）
  // 如果是绑定请求，转发到 profile 页面处理
  if (state?.startsWith("bind_")) {
    router.replace({
      path: "/profile",
      query: { code, state },
    });
    return;
  }

  // 验证 state
  const savedState = sessionStorage.getItem("feishu_oauth_state");
  if (savedState && state !== savedState) {
    ElMessage.error("登录状态验证失败，请重试");
    // 清除 URL 参数
    router.replace({ path: route.path });
    return;
  }

  sessionStorage.removeItem("feishu_oauth_state");

  try {
    feishuLoading.value = true;

    // 调用飞书登录 API
    const { accessToken } = await feishuLoginApi(code);

    if (accessToken) {
      // 存储 accessToken
      accessStore.setAccessToken(accessToken);

      // 获取用户信息和权限码
      const [userInfo, accessCodes] = await Promise.all([
        getUserInfoApi(),
        getAccessCodesApi(),
      ]);

      userStore.setUserInfo(userInfo);
      accessStore.setAccessCodes(accessCodes);
      enableLarpDefaultContentFullscreen();

      ElMessage.success("飞书登录成功");

      // 跳转到首页
      await router.push(resolveLarpHomePath(userInfo.homePath));
    }
  } catch (error: any) {
    ElMessage.error(error.message || "飞书登录失败");
  } finally {
    feishuLoading.value = false;
    // 清除 URL 参数
    router.replace({ path: route.path });
  }
}

const formSchema = computed((): VbenFormSchema[] => {
  const baseSchema: VbenFormSchema[] = [
    {
      component: "VbenInput",
      componentProps: {
        placeholder: $t("authentication.usernameTip"),
      },
      defaultValue: "root",
      fieldName: "username",
      label: $t("authentication.username"),
      rules: z.string().min(1, { message: $t("authentication.usernameTip") }),
    },
    {
      component: "VbenInputPassword",
      componentProps: {
        placeholder: $t("authentication.password"),
      },
      defaultValue: "root",
      fieldName: "password",
      label: $t("authentication.password"),
      rules: z.string().min(1, { message: $t("authentication.passwordTip") }),
    },
  ];

  // 根据开关状态决定是否显示验证码
  if (captchaEnabled.value) {
    baseSchema.push({
      component: markRaw(SliderCaptcha),
      fieldName: "captcha",
      rules: z.boolean().refine((value) => value, {
        message: $t("authentication.verifyRequiredTip"),
      }),
    });
  }

  return baseSchema;
});
</script>

<template>
  <AuthenticationLogin
    :form-schema="formSchema"
    :loading="authStore.loginLoading || feishuLoading"
    :show-code-login="false"
    :show-qrcode-login="false"
    :show-third-party-login="false"
    :sub-title="LARP_LOGIN_SUBTITLE"
    :title="LARP_LOGIN_TITLE"
    @submit="authStore.authLogin"
  />
</template>
