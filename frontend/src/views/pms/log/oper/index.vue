<template>
  <CommonPage>
    <MeCrud
      ref="$table"
      v-model:query-items="queryItems"
      expand
      :scroll-x="1600"
      :columns="columns"
      :get-data="api.read"
    >
      <MeQueryItem label="操作模块" :label-width="80">
        <n-input
          v-model:value="queryItems.title"
          type="text"
          placeholder="请输入操作模块"
          clearable
        />
      </MeQueryItem>

      <MeQueryItem label="操作人员" :label-width="80">
        <n-input
          v-model:value="queryItems.operName"
          type="text"
          placeholder="请输入操作人员"
          clearable
        />
      </MeQueryItem>

      <MeQueryItem label="业务类型" :label-width="80">
        <n-select
          v-model:value="queryItems.businessType"
          clearable
          :options="businessTypeOptions"
        />
      </MeQueryItem>

      <MeQueryItem label="状态" :label-width="50">
        <n-select
          v-model:value="queryItems.status"
          clearable
          :options="statusOptions"
        />
      </MeQueryItem>
    </MeCrud>

    <MeModal ref="modalRef" width="min(860px, 96vw)" :show-footer="false">
      <n-descriptions :column="2" size="small" label-placement="left" bordered :content-style="{ overflowWrap: 'anywhere' }">
        <n-descriptions-item label="操作模块">
          {{ detail.title || '-' }}
        </n-descriptions-item>
        <n-descriptions-item label="业务类型">
          {{ businessTypeText(detail.businessType) }}
        </n-descriptions-item>
        <n-descriptions-item label="操作人员">
          {{ detail.operName || '-' }}
        </n-descriptions-item>
        <n-descriptions-item label="部门名称">
          {{ detail.deptName || '-' }}
        </n-descriptions-item>
        <n-descriptions-item label="操作IP">
          {{ detail.operIp || '-' }}
        </n-descriptions-item>
        <n-descriptions-item label="操作地点">
          {{ detail.operLocation || '-' }}
        </n-descriptions-item>
        <n-descriptions-item label="请求方式">
          {{ detail.requestMethod || '-' }}
        </n-descriptions-item>
        <n-descriptions-item>
          <template #label>
            <CopyableLabel label="请求URL" :content="detail.operUrl" />
          </template>
          {{ detail.operUrl || '-' }}
        </n-descriptions-item>
        <n-descriptions-item label="操作状态">
          <NTag :type="detail.status === 0 ? 'success' : 'error'" size="small">
            {{ detail.status === 0 ? '成功' : '失败' }}
          </NTag>
        </n-descriptions-item>
        <n-descriptions-item label="操作时间">
          {{ formatDateTime(detail.operTime) }}
        </n-descriptions-item>
        <n-descriptions-item label="消耗时间">
          {{ detail.costTime != null ? `${detail.costTime} ms` : '-' }}
        </n-descriptions-item>
        <n-descriptions-item>
          <template #label>
            <CopyableLabel label="请求方法" :content="detail.method" />
          </template>
          {{ detail.method || '-' }}
        </n-descriptions-item>
        <n-descriptions-item v-for="{ label, content } in parameters" :key="label" :span="2">
          <template #label>
            <CopyableLabel :label="label" :content="content" />
          </template>
          <n-log v-if="content" class="parameter-log" style="height: auto" :log="content" :font-size="13" :line-height="1.5" />
          <n-text v-else depth="3">
            未记录
          </n-text>
        </n-descriptions-item>
      </n-descriptions>

      <n-alert v-if="detail.errorMsg" class="mt-16" type="error">
        <template #header>
          <CopyableLabel label="错误消息" :content="detail.errorMsg" />
        </template>
        <n-scrollbar style="max-height: 200px">
          <div class="whitespace-pre-wrap break-all">
            {{ detail.errorMsg }}
          </div>
        </n-scrollbar>
      </n-alert>
    </MeModal>
  </CommonPage>
</template>

<script setup>
import { NButton, NTag } from 'naive-ui'
import { renderProCopyableText } from 'pro-naive-ui'
import { computed, h, onMounted, ref } from 'vue'
import { MeCrud, MeModal, MeQueryItem } from '@/components'
import { formatDateTime } from '@/utils'
import api from './api'

defineOptions({ name: 'OperLogMgt' })

const $table = ref(null)
const queryItems = ref({})

onMounted(() => {
  $table.value?.handleSearch()
})

const businessTypeOptions = [
  { label: '其它', value: 0 },
  { label: '新增', value: 1 },
  { label: '修改', value: 2 },
  { label: '删除', value: 3 },
  { label: '授权', value: 4 },
  { label: '导出', value: 5 },
  { label: '导入', value: 6 },
  { label: '强退', value: 7 },
  { label: '清空数据', value: 8 },
]

const statusOptions = [
  { label: '成功', value: 0 },
  { label: '失败', value: 1 },
]

const businessTypeMap = Object.fromEntries(businessTypeOptions.map(item => [item.value, item.label]))

function businessTypeText(value) {
  return businessTypeMap[value] || '其它'
}

function prettyJson(value) {
  if (value == null || value === '')
    return ''
  try {
    return JSON.stringify(JSON.parse(value), null, 2)
  }
  catch {
    return String(value)
  }
}

const modalRef = ref(null)
const detail = ref({})
const parameters = computed(() => [
  { label: '请求参数', content: prettyJson(detail.value.operParam) },
  { label: '返回参数', content: prettyJson(detail.value.jsonResult) },
])

function CopyableLabel(props) {
  if (!props.content)
    return props.label
  return renderProCopyableText(props.label, { source: () => props.content, legacy: true })
}

function handleDetail(row) {
  detail.value = row
  modalRef.value?.open({ title: '操作日志详情' })
}

const columns = [
  { title: '操作模块', key: 'title', width: 150, ellipsis: { tooltip: true }, render: row => row.title || '-' },
  {
    title: '业务类型',
    key: 'businessType',
    width: 110,
    render: row => h(NTag, { size: 'small' }, { default: () => businessTypeText(row.businessType) }),
  },
  { title: '操作人员', key: 'operName', width: 130, ellipsis: { tooltip: true }, render: row => row.operName || '-' },
  { title: '操作IP', key: 'operIp', width: 150, ellipsis: { tooltip: true }, render: row => row.operIp || '-' },
  {
    title: '请求方式/URL',
    key: 'operUrl',
    width: 320,
    ellipsis: { tooltip: true },
    render: row => `${row.requestMethod || ''} ${row.operUrl || ''}`,
  },
  {
    title: '状态',
    key: 'status',
    width: 100,
    render: row => h(NTag, {
      type: row.status === 0 ? 'success' : 'error',
      size: 'small',
    }, { default: () => (row.status === 0 ? '成功' : '失败') }),
  },
  {
    title: '消耗时间',
    key: 'costTime',
    width: 110,
    render: row => (row.costTime != null ? `${row.costTime} ms` : '-'),
  },
  {
    title: '操作时间',
    key: 'operTime',
    width: 180,
    render: row => h('span', formatDateTime(row.operTime)),
  },
  {
    title: '操作',
    key: 'actions',
    width: 100,
    align: 'right',
    fixed: 'right',
    hideInExcel: true,
    render: row => h(
      NButton,
      {
        size: 'small',
        type: 'primary',
        secondary: true,
        onClick: () => handleDetail(row),
      },
      {
        default: () => '详情',
        icon: () => h('i', { class: 'i-carbon:view text-14' }),
      },
    ),
  },
]
</script>

<style scoped>
.parameter-log :deep(.n-scrollbar) {
  max-height: min(300px, 32vh);
}
</style>
