<script setup lang="ts">
import { ref, computed } from "vue";
import { useQuery } from "@tanstack/vue-query";
import {
  VPageHeader,
  VCard,
  VLoading,
  VEmpty,
  VPagination,
  IconRefreshLine,
  VEntityContainer,
  VEntity,
  VEntityField,
  VTag,
} from "@halo-dev/components";
import { lotteryUcApi, lotteryActivityApi } from "@/api";
import type { LotteryParticipant } from "@/api/generated";
import { utils } from "@halo-dev/ui-shared";
import RiGiftLine from "~icons/ri/gift-line";

const page = ref(1);
const size = ref(20);
const total = ref(0);

// 活动标题缓存
const activityTitleMap = ref<Record<string, string>>({});

interface WinningsListResult {
  page: number;
  size: number;
  total: number;
  items: LotteryParticipant[];
}

const {
  data: winnings,
  isLoading,
  isFetching,
  refetch,
} = useQuery({
  queryKey: ["my-winnings", page, size],
  queryFn: async (): Promise<WinningsListResult> => {
    const { data } = await lotteryUcApi.listMyWinnings({
      page: String(page.value),
      size: String(size.value),
    });
    total.value = data.total || 0;
    
    const items = (data.items || []) as LotteryParticipant[];
    
    // 获取缺少 activityTitle 的活动名称
    const missingActivityNames = items
      .filter(item => !item.spec?.activityTitle && item.spec?.activityName)
      .map(item => item.spec?.activityName as string)
      .filter(name => !activityTitleMap.value[name]);
    
    // 批量查询活动标题
    for (const name of new Set(missingActivityNames)) {
      try {
        const { data: activity } = await lotteryActivityApi.getLotteryActivity({ name });
        if (activity?.spec?.title) {
          activityTitleMap.value[name] = activity.spec.title;
        }
      } catch {
        // 活动可能已删除
      }
    }
    
    return data as WinningsListResult;
  },
});

const winningItems = computed(() => winnings.value?.items || []);

// 获取活动标题（优先用 activityTitle，否则查缓存，最后用 activityName）
const getActivityTitle = (item: LotteryParticipant) => {
  return item.spec?.activityTitle 
    || activityTitleMap.value[item.spec?.activityName || ''] 
    || item.spec?.activityName;
};
</script>

<template>
  <VPageHeader title="我的中奖记录">
    <template #icon>
      <RiGiftLine class="mr-2 self-center" />
    </template>
  </VPageHeader>
  <div class="m-0 md:m-4">
    <VCard :body-class="['!p-0']">
      <template #header>
        <div class="lottery-winnings-header block w-full px-4 py-3">
          <div class="flex items-center justify-between">
            <span class="lottery-winnings-summary text-sm">共 {{ total }} 条中奖记录</span>
            <div
              class="lottery-winnings-refresh group cursor-pointer p-1"
              @click="refetch()"
            >
              <IconRefreshLine
                v-tooltip="'刷新'"
                :class="{ 'animate-spin lottery-winnings-refresh-icon--active': isFetching }"
                class="lottery-winnings-refresh-icon h-4 w-4"
              />
            </div>
          </div>
        </div>
      </template>
      <VLoading v-if="isLoading" />
      <Transition v-else-if="!winningItems.length" appear name="fade">
        <VEmpty message="参与更多抽奖活动，好运就在前方！" title="暂无中奖记录" />
      </Transition>
      <Transition v-else appear name="fade">
        <VEntityContainer>
          <VEntity v-for="item in winningItems" :key="item.metadata?.name">
            <template #start>
              <VEntityField>
                <template #description>
                  <div class="flex items-center gap-2">
                    <VTag color="warning" variant="soft" size="sm">
                      🎁 {{ item.spec?.prizeName }}
                    </VTag>
                  </div>
                </template>
              </VEntityField>
            </template>
            <template #end>
              <VEntityField>
                <template #description>
                  <span class="lottery-winnings-meta text-xs">
                    活动: {{ getActivityTitle(item) }}
                  </span>
                </template>
              </VEntityField>
              <VEntityField>
                <template #description>
                  <span class="lottery-winnings-meta truncate text-xs tabular-nums">
                    {{ utils.date.format(item.spec?.winTime) }}
                  </span>
                </template>
              </VEntityField>
            </template>
          </VEntity>
        </VEntityContainer>
      </Transition>
      <template #footer>
        <VPagination
          v-model:page="page"
          v-model:size="size"
          page-label="页"
          size-label="条 / 页"
          :total-label="`共 ${total} 项数据`"
          :total="total"
          :size-options="[20, 30, 50]"
        />
      </template>
    </VCard>
  </div>
</template>

<style scoped>
@layer halo-plugins.lottery {
  .lottery-winnings-header {
    background-color: var(--ui-color-surface-subtle);
  }

  .lottery-winnings-summary {
    color: var(--ui-color-foreground-secondary);
  }

  .lottery-winnings-meta {
    color: var(--ui-color-foreground-muted);
  }

  .lottery-winnings-refresh {
    border-radius: var(--ui-radius-sm);
  }

  .lottery-winnings-refresh:hover {
    background-color: var(--ui-color-surface-hover);
  }

  .lottery-winnings-refresh-icon {
    color: var(--ui-color-foreground-secondary);
  }

  .lottery-winnings-refresh:hover .lottery-winnings-refresh-icon,
  .lottery-winnings-refresh-icon--active {
    color: var(--ui-color-foreground);
  }
}
</style>
