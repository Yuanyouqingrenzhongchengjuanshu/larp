import { computed, ref } from 'vue';
import { useRouter } from 'vue-router';

import { preferences } from '@vben/preferences';

function useContentSpinner() {
  const spinning = ref(false);
  const startTime = ref(0);
  const endTimer = ref<null | ReturnType<typeof setTimeout>>(null);
  const router = useRouter();
  const minShowTime = 500; // 最小显示时间
  const enableLoading = computed(() => preferences.transition.loading);

  const clearEndTimer = () => {
    if (endTimer.value) {
      clearTimeout(endTimer.value);
      endTimer.value = null;
    }
  };

  const stopSpinning = (immediate = false) => {
    clearEndTimer();
    if (immediate) {
      spinning.value = false;
      return;
    }
    const processTime = performance.now() - startTime.value;
    if (processTime < minShowTime) {
      endTimer.value = setTimeout(() => {
        spinning.value = false;
        endTimer.value = null;
      }, minShowTime - processTime);
      return;
    }
    spinning.value = false;
  };

  // 结束加载动画
  const onEnd = () => {
    if (!enableLoading.value || !spinning.value) {
      return;
    }
    stopSpinning();
  };

  // 路由前置守卫
  router.beforeEach((to) => {
    clearEndTimer();
    if (!enableLoading.value || to.meta.iframeSrc || to.meta.loaded) {
      stopSpinning(true);
      return true;
    }
    startTime.value = performance.now();
    spinning.value = true;
    return true;
  });

  // 路由后置守卫
  router.afterEach((to) => {
    if (!enableLoading.value || to.meta.iframeSrc) {
      stopSpinning(true);
      return true;
    }
    onEnd();
    return true;
  });

  router.onError(() => {
    stopSpinning(true);
  });

  return { spinning };
}

export { useContentSpinner };
