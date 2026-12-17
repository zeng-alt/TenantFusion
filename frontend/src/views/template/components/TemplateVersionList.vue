<template>
  <NCard title="版本列表" size="small" bordered class="mt-16">
    <template #header-extra>
      <NButton size="small" type="primary" text aria-label="刷新版本列表" @click="emit('refresh')">
        <template #icon>
          <i class="i-material-symbols:refresh text-14" />
        </template>
      </NButton>
    </template>
    <MeCrud
      ref="table" row-key="versionId" size="small"
      :columns="columns" :get-data="getVersions" :scroll-x="1000"
      :remote="false" :is-pagination="false" :flex-height="false"
    />
  </NCard>
</template>

<script setup>
import { onMounted, ref, watch } from 'vue'
import { MeCrud } from '@/components'

const props = defineProps({
  columns: { type: Array, required: true },
  versions: { type: Array, required: true },
})
const emit = defineEmits(['refresh'])
const table = ref(null)

// 详情页已并行加载模板和版本，刷新表格时复用该次请求的结果。
function getVersions() {
  return { data: props.versions }
}

function showVersions() {
  return table.value.handleSearch()
}

onMounted(showVersions)
watch(() => props.versions, showVersions)
</script>
