<template>
  <aside class="min-h-0 min-w-0 flex-col lg:min-h-480 lg:border-r lg:border-light_border lg:pr-20 dark:lg:border-dark_border" aria-label="数据源目录">
    <div class="mb-16 flex shrink-0 items-center justify-between gap-12">
      <h3 class="m-0 text-15 font-semibold">
        数据源
        <NText depth="3" class="ml-4 text-12 font-normal">
          {{ sources.length }}
        </NText>
      </h3>
      <NButton quaternary size="small" :disabled="loading" aria-label="新增数据源" @click="emit('create')">
        <template #icon>
          <i class="i-fe:plus" />
        </template>
      </NButton>
    </div>
    <div class="flex items-center gap-8 lg:hidden">
      <NSelect :value="selectedId || 'all'" :options="options" filterable :disabled="loading" class="min-w-0 flex-1" @update:value="emit('select', $event === 'all' ? null : $event)" />
      <NButton v-if="selectedId" :disabled="loading" aria-label="编辑当前数据源" @click="emit('edit', sources.find(source => source.sourceId === selectedId))">
        <i class="i-fe:settings" />
      </NButton>
    </div>
    <div class="hidden min-h-0 flex-col flex-1 lg:flex">
      <NInput v-model:value="keyword" clearable placeholder="查找数据源" class="mb-12 shrink-0" />
      <button type="button" :disabled="loading" class="mb-12 flex shrink-0 cursor-pointer items-center justify-between border-0 rounded-8 px-12 py-12 text-left text-inherit" :class="!selectedId ? 'bg-primary/10 text-primary font-medium' : 'bg-transparent hover:bg-primary/5'" @click="emit('select', null)">
        <span>全部租户</span>
        <NText depth="3" class="text-12">
          {{ sources.reduce((total, source) => total + source.tenantCount, 0) }}
        </NText>
      </button>
      <div class="min-h-0 flex-1 overflow-y-auto">
        <NEmpty v-if="!filtered.length" size="small" description="暂无数据源" class="min-h-180 justify-center" />
        <div v-for="source in filtered" :key="source.sourceId" class="mb-8 flex items-start rounded-8" :class="source.sourceId === selectedId ? 'bg-primary/10 text-primary' : 'hover:bg-primary/5'">
          <button type="button" :disabled="loading" class="min-w-0 flex flex-1 cursor-pointer items-start gap-10 border-0 bg-transparent p-12 text-left text-inherit" @click="emit('select', source.sourceId)">
            <i class="i-lucide:database mt-3 shrink-0 text-17" />
            <div class="min-w-0 flex-1">
              <div class="truncate text-13 font-medium">
                {{ source.sourceName }}
              </div>
              <NText depth="3" class="mt-6 block truncate text-12">
                {{ source.dbType === 'PG' ? 'PostgreSQL' : 'H2' }} · {{ source.tenantCount }} 个租户
              </NText>
              <NText v-if="!source.enabled" depth="3" class="mt-4 block text-12">
                暂不提供选择
              </NText>
            </div>
          </button>
          <NDropdown trigger="click" :options="actions(source)" @select="emit($event, source)">
            <NButton text :disabled="loading" size="tiny" class="mr-8 mt-14 shrink-0" :aria-label="`管理数据源 ${source.sourceName}`">
              <i class="i-fe:more-horizontal" />
            </NButton>
          </NDropdown>
        </div>
      </div>
      <NText depth="3" class="mt-16 shrink-0 text-12 leading-relaxed">
        选择数据源查看关联租户。支持 PostgreSQL、H2，已有租户保留原连接位置。
      </NText>
    </div>
  </aside>
</template>

<script setup>
import { computed, ref } from 'vue'

const props = defineProps({ sources: { type: Array, default: () => [] }, selectedId: { type: String, default: null }, loading: Boolean })
const emit = defineEmits(['select', 'create', 'edit', 'test', 'remove'])
const keyword = ref('')
const filtered = computed(() => props.sources.filter(source => `${source.sourceName} ${source.dbType}`.toLowerCase().includes(keyword.value.toLowerCase())))
const options = computed(() => [{ label: '全部租户', value: 'all' }, ...props.sources.map(source => ({ label: `${source.sourceName} · ${source.dbType}`, value: source.sourceId }))])
function actions(source) {
  return [
    { label: '编辑数据源', key: 'edit' },
    { label: '测试连接', key: 'test' },
    { label: '删除数据源', key: 'remove', disabled: source.origin !== 'MANAGED' || source.tenantCount > 0 },
  ]
}
</script>
