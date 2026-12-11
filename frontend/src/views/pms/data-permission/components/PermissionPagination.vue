<template>
  <div v-if="pageCount > 1" class="flex items-center gap-6">
    <NButton size="small" secondary aria-label="上一页" :disabled="disabled || page <= 1" @click="emit('update:page', page - 1)">
      <i class="i-lucide:chevron-left" aria-hidden="true" />
    </NButton>
    <span class="text-12 tabular-nums" aria-live="polite">{{ page }} / {{ pageCount }}</span>
    <NButton size="small" secondary aria-label="下一页" :disabled="disabled || page >= pageCount" @click="emit('update:page', page + 1)">
      <i class="i-lucide:chevron-right" aria-hidden="true" />
    </NButton>
  </div>
</template>

<script setup>
import { computed } from 'vue'

const props = defineProps({
  page: { type: Number, required: true },
  pageSize: { type: Number, required: true },
  total: { type: Number, required: true },
  disabled: Boolean,
})
const emit = defineEmits(['update:page'])
const pageCount = computed(() => Math.ceil(props.total / props.pageSize))
</script>
