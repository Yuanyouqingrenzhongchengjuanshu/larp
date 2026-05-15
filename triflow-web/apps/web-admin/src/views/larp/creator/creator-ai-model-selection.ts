import { computed } from 'vue';

import { useLarpStore } from '#/store/larp';

export function useCreatorAiModelSelection() {
  const larpStore = useLarpStore();

  const selectedAiModelConfigId = computed({
    get: () => larpStore.creatorAiModelPreference.modelConfigId,
    set: (modelConfigId: string) => {
      larpStore.setCreatorAiModelPreference({ modelConfigId });
    },
  });

  function getSelectedAiModelConfigId() {
    return selectedAiModelConfigId.value || undefined;
  }

  return {
    getSelectedAiModelConfigId,
    selectedAiModelConfigId,
  };
}
