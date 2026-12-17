<template>
  <MeCrud
    ref="table" v-model:view-mode="viewMode" class="min-h-0 flex-1"
    row-key="tenantId" column-settings-key="tenant-list"
    :default-page-size="20" :scroll-x="840" :columns="columns" :get-data="getData"
  >
    <template #card="{ row: tenant }">
      <article class="min-w-0 border border-light_border rounded-8 p-16 dark:border-dark_border">
        <div class="flex items-start justify-between gap-12">
          <div class="min-w-0">
            <strong class="break-anywhere text-14 font-medium">{{ tenant.tenantName }}</strong>
            <NText depth="3" class="mt-6 block break-anywhere text-12 font-mono">
              <CopyableId :value="tenant.tenantId" />
            </NText>
          </div>
          <NTag :type="tenant.enabled ? 'success' : 'default'" size="small" :bordered="false">
            {{ tenant.enabled ? '启用' : '停用' }}
          </NTag>
        </div>
        <div class="mt-16 flex flex-wrap items-center gap-8">
          <NTag size="small" :bordered="false">
            {{ isolationLabels[tenant.isolationMode] || '默认隔离' }}
          </NTag>
          <NTag v-if="tenant.tenantId === 'master'" size="small" type="primary" :bordered="false">
            内置租户
          </NTag>
        </div>
        <NText depth="3" class="mt-12 block break-anywhere text-12 leading-relaxed">
          {{ isolationDetails(tenant) }}
        </NText>
        <NText depth="3" class="mt-12 block text-12">
          更新于 {{ formatDate(tenant.lastModifiedDate || tenant.createdDate) }}
        </NText>
        <div class="mt-16 flex justify-end gap-16 border-t border-light_border pt-12 dark:border-dark_border">
          <NButton text type="primary" :disabled="loading" @click="emit('edit', tenant)">
            编辑
          </NButton>
          <template v-if="tenant.tenantId !== 'master'">
            <NButton text :type="tenant.enabled ? 'warning' : 'success'" :disabled="loading" @click="emit('toggle', tenant)">
              {{ tenant.enabled ? '停用' : '启用' }}
            </NButton>
            <NButton text type="error" :disabled="loading || tenant.enabled" @click="emit('remove', tenant)">
              删除
            </NButton>
          </template>
        </div>
      </article>
    </template>
  </MeCrud>
</template>

<script setup>
import { useMediaQuery } from '@vueuse/core'
import dayjs from 'dayjs'
import { NButton, NSpace, NTag, NText } from 'naive-ui'
import { renderProCopyableText } from 'pro-naive-ui'
import { h, ref, watch } from 'vue'
import { MeCrud } from '@/components'
import { isolationDetails, isolationLabels } from '../model.js'

const props = defineProps({
  getData: { type: Function, required: true },
  loading: Boolean,
})
const emit = defineEmits(['edit', 'toggle', 'remove'])
const table = ref(null)
const narrowScreen = useMediaQuery('(max-width: 767px)')
const viewMode = ref(narrowScreen.value ? 'card' : 'table')
watch(narrowScreen, narrow => viewMode.value = narrow ? 'card' : 'table')

defineExpose({
  handleSearch: keepCurrentPage => table.value?.handleSearch(keepCurrentPage),
})

const CopyableId = props => renderProCopyableText(props.value, { legacy: true })
const formatDate = value => value ? dayjs(value).format('YYYY-MM-DD HH:mm') : '—'
const columns = [
  {
    title: '租户名称 / 标识',
    key: 'tenantName',
    width: 210,
    render: row => h('div', { class: 'py-8' }, [
      h('div', { class: 'flex items-center gap-8 text-14 font-medium' }, [
        h('span', { class: 'break-anywhere' }, row.tenantName),
        row.tenantId === 'master' && h(NTag, { size: 'small', type: 'primary', bordered: false }, { default: () => '内置' }),
      ]),
      h(NText, { depth: 3, class: 'mt-6 block text-12 font-mono' }, { default: () => h(CopyableId, { value: row.tenantId }) }),
    ]),
  },
  {
    title: '数据隔离',
    key: 'isolationMode',
    width: 230,
    render: row => h('div', [
      h('div', isolationLabels[row.isolationMode] || '默认隔离'),
      h(NText, { depth: 3, class: 'mt-6 block break-anywhere text-12 leading-relaxed' }, { default: () => isolationDetails(row) }),
    ]),
  },
  { title: '状态', key: 'enabled', width: 80, render: row => h(NTag, { size: 'small', type: row.enabled ? 'success' : 'default', bordered: false }, { default: () => row.enabled ? '启用' : '停用' }) },
  { title: '更新时间', key: 'lastModifiedDate', width: 155, render: row => formatDate(row.lastModifiedDate || row.createdDate) },
  {
    title: '操作',
    key: 'actions',
    width: 165,
    fixed: 'right',
    render: row => h(NSpace, { size: 16 }, { default: () => [
      h(NButton, { text: true, type: 'primary', disabled: props.loading, onClick: () => emit('edit', row) }, { default: () => '编辑' }),
      ...(row.tenantId === 'master'
        ? []
        : [
            h(NButton, { text: true, type: row.enabled ? 'warning' : 'success', disabled: props.loading, onClick: () => emit('toggle', row) }, { default: () => row.enabled ? '停用' : '启用' }),
            h(NButton, { text: true, type: 'error', disabled: props.loading || row.enabled, onClick: () => emit('remove', row) }, { default: () => '删除' }),
          ]),
    ] }),
  },
]
</script>
