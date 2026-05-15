<script setup lang="ts">
import { onMounted, ref } from 'vue';

import { Profile } from '@vben/common-ui';
import { useUserStore } from '@vben/stores';

import ProfileAiModelSetting from './ai-model-setting.vue';
import ProfileBase from './base-setting.vue';
import ProfileNotificationSetting from './notification-setting.vue';
import ProfilePasswordSetting from './password-setting.vue';
import ProfileSecuritySetting from './security-setting.vue';

const userStore = useUserStore();

const tabsValue = ref<string>('basic');

// 检查是否是飞书绑定回调，如果是则自动切换到安全设置 tab
onMounted(() => {
  const urlParams = new URLSearchParams(window.location.search);
  const code = urlParams.get('code');
  const state = urlParams.get('state');

  // 如果有 code 参数且 state 以 bind_ 开头，说明是绑定回调
  if (code && state?.startsWith('bind_')) {
    tabsValue.value = 'security';
    return;
  }
  if (urlParams.get('tab') === 'ai-model') {
    tabsValue.value = 'ai-model';
  }
});

const tabs = ref([
  {
    label: '基本设置',
    value: 'basic',
  },
  {
    label: '安全设置',
    value: 'security',
  },
  {
    label: '修改密码',
    value: 'password',
  },
  {
    label: '新消息提醒',
    value: 'notice',
  },
  {
    label: 'AI 模型',
    value: 'ai-model',
  },
]);
</script>
<template>
  <Profile
    v-model:model-value="tabsValue"
    title="个人中心"
    :user-info="userStore.userInfo"
    :tabs="tabs"
  >
    <template #content>
      <ProfileBase v-if="tabsValue === 'basic'" />
      <ProfileSecuritySetting v-if="tabsValue === 'security'" />
      <ProfilePasswordSetting v-if="tabsValue === 'password'" />
      <ProfileNotificationSetting v-if="tabsValue === 'notice'" />
      <ProfileAiModelSetting v-if="tabsValue === 'ai-model'" />
    </template>
  </Profile>
</template>
