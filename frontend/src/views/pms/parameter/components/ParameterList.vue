<template>
  <div class="hidden min-h-320 flex-col flex-1 md:flex">
    <NDataTable :columns="columns" :data="rows" :row-key="row => row.config.configId" :scroll-x="760" :loading="loading" size="small" :bordered="false" flex-height class="h-0 flex-1" />
  </div>
  <div class="grid min-h-320 flex-1 content-start gap-12 overflow-y-auto md:hidden">
    <NEmpty v-if="!rows.length" description="暂无参数" class="py-32" />
    <article v-for="row in rows" :key="row.config.configId" class="min-w-0 border border-light_border rounded-8 p-14 dark:border-dark_border">
      <div class="flex items-start justify-between gap-8">
        <div class="min-w-0">
          <strong class="break-anywhere text-14 font-medium">{{ row.config.displayName || row.config.dataId }}</strong>
          <NText depth="3" class="mt-4 block break-anywhere text-12 font-mono">
            <CopyableKey :value="row.config.dataId" />
          </NText>
        </div>
        <NTag size="small" :bordered="false">
          {{ typeLabel(row.config.valueType) }}
        </NTag>
      </div>
      <code class="mt-16 block max-h-140 overflow-auto whitespace-pre-wrap break-anywhere text-12">{{ row.config.content || '(空字符串)' }}</code>
      <NText v-if="row.config.description" depth="3" class="mt-12 block text-12">
        {{ row.config.description }}
      </NText>
      <div class="mt-16 flex justify-end gap-16 border-t border-light_border pt-12 dark:border-dark_border">
        <NButton text type="primary" :disabled="loading" @click="emit('edit', row)">
          编辑
        </NButton>
        <NPopconfirm @positive-click="emit('remove', row)">
          <template #trigger>
            <NButton text type="error" :disabled="loading">
              删除
            </NButton>
          </template>
          删除后立即生效，确认删除该参数？
        </NPopconfirm>
      </div>
    </article>
  </div>
</template>

<script setup>
import { NButton, NPopconfirm, NSpace, NText } from 'naive-ui'
import { renderProCopyableText } from 'pro-naive-ui'
import { h } from 'vue'
import { valueTypes } from '../model.js'

const props = defineProps({ rows: { type: Array, default: () => [] }, loading: Boolean })
const emit = defineEmits(['edit', 'remove'])
const CopyableKey = props => renderProCopyableText(props.value, { legacy: true })
const typeLabel = value => valueTypes.find(item => item.value === value)?.label || '字符串'
const columns = [
  {
    title: '参数名称 / 配置键',
    key: 'name',
    width: 220,
    render: row => h('div', { class: 'py-6' }, [
      h('div', { class: 'break-anywhere text-13 font-medium' }, row.config.displayName || row.config.dataId),
      h(NText, { depth: 3, class: 'mt-4 block break-anywhere text-12 font-mono' }, { default: () => h(CopyableKey, { value: row.config.dataId }) }),
    ]),
  },
  { title: '类型', key: 'type', width: 80, render: row => typeLabel(row.config.valueType) },
  { title: '参数值', key: 'content', width: 200, ellipsis: { tooltip: true }, render: row => row.config.content || '(空字符串)' },
  { title: '说明', key: 'description', width: 150, ellipsis: { tooltip: true }, render: row => row.config.description || '—' },
  {
    title: '操作',
    key: 'actions',
    width: 110,
    fixed: 'right',
    render: row => h(NSpace, { size: 16 }, { default: () => [
      h(NButton, { text: true, type: 'primary', disabled: props.loading, onClick: () => emit('edit', row) }, { default: () => '编辑' }),
      h(NPopconfirm, { onPositiveClick: () => emit('remove', row) }, {
        trigger: () => h(NButton, { text: true, type: 'error', disabled: props.loading }, { default: () => '删除' }),
        default: () => '删除后立即生效，确认删除该参数？',
      }),
    ] }),
  },
]
</script>
