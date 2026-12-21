<script lang="ts" setup>
import { VModal, VButton, VEmpty, VLoading, VTag } from "@halo-dev/components";
import type { LotteryActivity, LotteryParticipant } from "@/api/generated";
import { ref, watch } from "vue";
import { lotteryParticipantApi } from "@/api";
import { utils } from "@halo-dev/ui-shared";

const props = defineProps<{
  visible: boolean;
  lottery?: LotteryActivity;
}>();

const emit = defineEmits<{
  (event: "update:visible", value: boolean): void;
  (event: "close"): void;
}>();

const loading = ref(false);
const participants = ref<LotteryParticipant[]>([]);

const fetchParticipants = async () => {
  if (!props.lottery?.metadata?.name) return;
  
  loading.value = true;
  try {
    const { data } = await lotteryParticipantApi.listLotteryParticipant({
      fieldSelector: [`spec.activityName=${props.lottery.metadata.name}`],
    });
    participants.value = data.items || [];
  } catch (error) {
    console.error("Failed to fetch participants", error);
  } finally {
    loading.value = false;
  }
};

watch(
  () => props.visible,
  (val) => {
    if (val) {
      fetchParticipants();
    }
  }
);

const handleClose = () => {
  emit("update:visible", false);
  emit("close");
};
</script>

<template>
  <VModal
    :visible="visible"
    :width="650"
    title="参与人列表"
    @update:visible="emit('update:visible', $event)"
    @close="handleClose"
  >
    <div class="participants-modal">
      <div v-if="loading" class="flex justify-center py-8">
        <VLoading />
      </div>
      <VEmpty
        v-else-if="!participants.length"
        title="暂无参与记录"
        message="该活动还没有人参与"
      />
      <div v-else class="space-y-2">
        <div class="lottery-modal-summary mb-3 text-sm">
          共 {{ participants.length }} 人参与
        </div>
        <div
          v-for="participant in participants"
          :key="participant.metadata?.name"
          class="lottery-modal-row flex items-center justify-between p-3"
        >
          <div class="flex flex-col gap-1">
            <div class="flex items-center gap-2">
              <span class="lottery-modal-name font-medium">
                {{ participant.spec?.displayName || participant.spec?.email }}
              </span>
              <span
                v-if="participant.spec?.username"
                class="lottery-modal-subtle text-xs"
              >
                @{{ participant.spec?.username }}
              </span>
              <VTag
                v-if="participant.spec?.isWinner"
                color="warning"
                variant="soft"
                size="sm"
              >
                🎁 {{ participant.spec?.prizeName }}
              </VTag>
            </div>
            <span class="lottery-modal-muted text-xs">
              {{ participant.spec?.email }}
            </span>
          </div>
          <div class="text-right">
            <span class="lottery-modal-subtle text-xs">
              {{ utils.date.format(participant.spec?.participateTime) }}
            </span>
          </div>
        </div>
      </div>
    </div>
    <template #footer>
      <VButton @click="handleClose">关闭</VButton>
    </template>
  </VModal>
</template>

<style scoped>
@layer halo-plugins.lottery {
  .participants-modal {
    max-height: 400px;
    overflow-y: auto;
  }

  .lottery-modal-summary,
  .lottery-modal-muted {
    color: var(--ui-color-foreground-muted);
  }

  .lottery-modal-subtle {
    color: var(--ui-color-foreground-subtle);
  }

  .lottery-modal-name {
    color: var(--ui-color-foreground);
  }

  .lottery-modal-row {
    border: 1px solid var(--ui-color-border);
    border-radius: var(--ui-radius-lg);
    background-color: var(--ui-color-surface);
  }
}
</style>
