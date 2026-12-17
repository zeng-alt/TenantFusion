<template>
  <aside class="min-w-0" aria-labelledby="business-directory-heading">
    <div class="mb-12 flex items-center justify-between gap-8">
      <h2 id="business-directory-heading" class="m-0 text-14 font-semibold">
        业务目录
      </h2>
      <NButton
        type="primary" text size="tiny" title="刷新业务目录" aria-label="刷新业务目录"
        :loading="loading" @click="emit('refresh')"
      >
        <template #icon>
          <i class="i-lucide:refresh-cw text-14" aria-hidden="true" />
        </template>
      </NButton>
    </div>

    <NInput
      v-model:value="pattern" size="small" placeholder="搜索名称或编码" clearable class="mb-12"
      :input-props="{ 'aria-label': '搜索业务名称或编码' }"
    >
      <template #prefix>
        <i class="i-lucide:search opacity-60" aria-hidden="true" />
      </template>
    </NInput>

    <NScrollbar class="business-directory-scroll">
      <NTree
        :data="tree" :pattern="pattern.trim()" :filter="matchBusiness" :selected-keys="selectedKeys"
        :show-irrelevant-nodes="false" :cancelable="false" :render-prefix="renderPrefix"
        :render-suffix="renderActions" key-field="businessId" label-field="name"
        default-expand-all block-line show-line @update:selected-keys="keys => emit('select', keys[0])"
      >
        <template #empty>
          <NEmpty description="未找到匹配的业务" size="small" class="py-24" />
        </template>
      </NTree>
    </NScrollbar>
  </aside>
</template>

<script setup>
import { NButton, NDropdown, NEmpty, NInput, NScrollbar, NTree } from 'naive-ui'
import { computed, h, ref } from 'vue'

defineOptions({ name: 'BusinessTree' })

const props = defineProps({
  tree: { type: Array, default: () => [] },
  selectedId: { type: [Number, String], default: null },
  loading: Boolean,
})
const emit = defineEmits(['select', 'refresh', 'create-child', 'edit', 'remove'])
const pattern = ref('')
const selectedKeys = computed(() => props.selectedId == null ? [] : [props.selectedId])

const actionOptions = [
  { key: 'create-child', label: '新增下级业务', icon: () => h('i', { class: 'i-lucide:folder-plus' }) },
  { key: 'edit', label: '编辑业务', icon: () => h('i', { class: 'i-lucide:pencil' }) },
  { key: 'remove', label: '删除业务', icon: () => h('i', { class: 'i-lucide:trash-2 text-error' }) },
]

function matchBusiness(keyword, node) {
  const text = keyword.toLowerCase()
  return [node.name, node.code].some(value => value?.toLowerCase().includes(text))
}

function renderPrefix({ option }) {
  return h('i', {
    'class': option.children?.length ? 'i-lucide:folder text-15 opacity-65' : 'i-lucide:briefcase-business text-15 opacity-65',
    'aria-hidden': 'true',
  })
}

function renderActions({ option }) {
  return h(NDropdown, {
    trigger: 'click',
    options: actionOptions,
    onSelect: action => emit(action, option),
  }, () => h(NButton, {
    'circle': true,
    'quaternary': true,
    'size': 'tiny',
    'disabled': props.loading,
    'aria-label': `${option.name}的操作`,
    'onClick': event => event.stopPropagation(),
  }, {
    icon: () => h('i', { 'class': 'i-lucide:ellipsis text-16', 'aria-hidden': 'true' }),
  }))
}
</script>

<style scoped>
.business-directory-scroll {
  max-height: 240px;
}

:deep(.n-tree-node-content) {
  min-height: 34px;
}

@media (min-width: 1024px) {
  .business-directory-scroll {
    max-height: max(240px, calc(100dvh - 310px));
  }
}
</style>
