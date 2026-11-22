<template>
  <aside class="min-h-0 min-w-0 flex-col lg:min-h-480" aria-label="配置分类">
    <div class="mb-16 flex shrink-0 items-center justify-between gap-8">
      <h3 class="m-0 text-14 font-semibold">
        配置分类
      </h3>
      <NButton quaternary size="small" :disabled="loading" aria-label="新增顶级分类" @click="emit('create', null)">
        <template #icon>
          <i class="i-fe:folder-plus" />
        </template>
      </NButton>
    </div>
    <NTreeSelect
      :value="selectedKey" :options="mobileOptions" :disabled="loading" class="lg:hidden"
      placeholder="选择配置分类" check-strategy="all" @update:value="emit('select', $event)"
    />
    <div class="hidden min-h-0 flex-col flex-1 lg:flex">
      <button type="button" :disabled="loading" class="mb-12 w-full flex cursor-pointer items-center justify-between border-0 rounded-6 px-12 py-10 text-left text-inherit" :class="selectedKey === 'all' ? 'bg-primary/10 text-primary font-medium' : 'bg-transparent hover:bg-primary/5'" @click="emit('select', 'all')">
        <span>全部参数</span><NText depth="3" class="text-12">
          {{ total }}
        </NText>
      </button>
      <div class="min-h-0 flex-1 overflow-y-auto">
        <NTree
          v-if="nodes.length" :key="categories.length" class="min-h-full" :data="nodes" :selected-keys="[selectedKey]" :disabled="loading"
          :render-label="renderLabel" :render-suffix="renderActions" block-line show-line default-expand-all
          @update:selected-keys="emit('select', $event[0] || 'all')"
        />
        <NEmpty v-else size="small" description="暂无分类" class="h-full min-h-200 justify-center py-24">
          <template #extra>
            <NButton text type="primary" @click="emit('create', null)">
              新建配置分类
            </NButton>
          </template>
        </NEmpty>
      </div>
      <button v-if="uncategorizedCount" type="button" :disabled="loading" class="mt-12 w-full flex cursor-pointer items-center justify-between border-0 rounded-6 px-12 py-10 text-left text-inherit" :class="selectedKey === 'uncategorized' ? 'bg-primary/10 text-primary' : 'bg-transparent hover:bg-primary/5'" @click="emit('select', 'uncategorized')">
        <span>未分类</span><NText depth="3" class="text-12">
          {{ uncategorizedCount }}
        </NText>
      </button>
    </div>
    <NText depth="3" class="mt-16 hidden shrink-0 text-12 leading-relaxed lg:block">
      父分类包含所有子分类参数。分类菜单可新增子分类、编辑或删除。
    </NText>
  </aside>
</template>

<script setup>
import { NButton, NDropdown, NText } from 'naive-ui'
import { computed, h } from 'vue'
import { categoryTree } from '../model.js'

const props = defineProps({
  categories: { type: Array, default: () => [] },
  counts: { type: Object, default: () => ({}) },
  selectedKey: { type: String, default: 'all' },
  loading: Boolean,
})
const emit = defineEmits(['select', 'create', 'edit', 'remove'])
const nodes = computed(() => categoryTree(props.categories, props.counts))
const total = computed(() => Object.values(props.counts).reduce((sum, count) => sum + count, 0))
const uncategorizedCount = computed(() => props.counts[0] || 0)
const mobileOptions = computed(() => [
  { label: '全部参数', key: 'all' },
  ...nodes.value,
  ...(uncategorizedCount.value ? [{ label: '未分类', key: 'uncategorized' }] : []),
])
function renderLabel({ option }) {
  return h('span', { class: 'flex min-w-0 items-center gap-8 py-4' }, [
    h('span', { class: 'truncate text-13' }, option.label),
    h(NText, { depth: 3, class: 'text-12' }, { default: () => option.count }),
  ])
}
function renderActions({ option }) {
  return h(NDropdown, {
    trigger: 'click',
    options: [{ label: '新增子分类', key: 'create' }, { label: '编辑分类', key: 'edit' }, { label: '删除分类', key: 'remove' }],
    onSelect: action => action === 'create' ? emit('create', option.category.categoryId) : emit(action, option.category),
  }, {
    default: () => h(NButton, {
      'text': true,
      'size': 'tiny',
      'disabled': props.loading,
      'aria-label': `管理分类 ${option.label}`,
      'onClick': event => event.stopPropagation(),
    }, { default: () => h('i', { class: 'i-fe:more-horizontal' }) }),
  })
}
</script>
