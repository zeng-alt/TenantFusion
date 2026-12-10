<template>
  <CommonPage title="事件管理">
    <template #action>
      <div v-if="allowed" class="flex items-center gap-12">
        <NSelect
          :value="selectedService" :options="serviceOptions" :disabled="loading" class="w-200"
          aria-label="事件来源服务" @update:value="selectService"
        />
        <NButton secondary :loading="loading" @click="serviceOptions.length ? refresh() : init()">
          <template #icon>
            <i class="i-fe:refresh-cw" />
          </template>
          刷新
        </NButton>
      </div>
    </template>
    <NResult v-if="!allowed" status="403" title="无权管理事件" description="仅平台管理员可操作。" class="py-64" />
    <div v-else>
      <NAlert v-if="error" type="error" closable class="mb-16" @close="error = ''">
        {{ error }}
      </NAlert>
      <div class="grid grid-cols-2 mb-20 shrink-0 gap-12 sm:grid-cols-5">
        <div v-for="item in statistics" :key="item.label" class="border border-light_border rounded-8 px-16 py-14 dark:border-dark_border">
          <NText depth="3" class="text-12">
            {{ item.label }}
          </NText>
          <div class="mt-6 text-24 font-semibold" :class="item.color">
            {{ item.value }}
          </div>
        </div>
      </div>
      <div class="mb-12 shrink-0">
        <NText depth="3" class="text-12">
          {{ source ? `${source.serviceId} · ${source.schema}` : '尚未连接事件服务' }}
        </NText>
      </div>
      <MeCrud
        ref="$table" v-model:query-items="queryItems" expand :flex-height="false"
        :columns="columns" :get-data="getData" :scroll-x="1180"
      >
        <MeQueryItem label="记录类型" :label-width="70" :content-width="150">
          <NSelect v-model:value="queryItems.kind" :options="kindOptions" clearable :disabled="loading" placeholder="全部类型" aria-label="记录类型" />
        </MeQueryItem>
        <MeQueryItem label="处理状态" :label-width="70" :content-width="150">
          <NSelect v-model:value="queryItems.status" :options="statusOptions" clearable :disabled="loading" placeholder="全部状态" aria-label="处理状态" />
        </MeQueryItem>
        <MeQueryItem label="关键词" :label-width="60">
          <NInput v-model:value="queryItems.keyword" clearable :maxlength="200" :disabled="loading" placeholder="类型、处理器、编号或业务键" aria-label="事件关键词" />
        </MeQueryItem>
        <MeQueryItem label="创建时间" :label-width="70" :content-width="360">
          <NDatePicker v-model:value="queryItems.range" type="datetimerange" clearable :disabled="loading" class="w-full" start-placeholder="开始时间" end-placeholder="结束时间" />
        </MeQueryItem>
      </MeCrud>
      <EventDetail v-model:show="detailOpen" :detail="detail" :loading="loading" @retry="retry" />
    </div>
  </CommonPage>
</template>

<script setup>
import dayjs from 'dayjs'
import { NButton, NTag } from 'naive-ui'
import { computed, h, onMounted, ref } from 'vue'
import { MeCrud, MeQueryItem } from '@/components'
import { useUserStore } from '@/store'
import { canManageTenants } from '@/utils/platform-tenant.js'
import EventDetail from './components/EventDetail.vue'
import { kindOptions, statusLabel, statusOptions, statusType } from './model.js'
import { useEventWorkbench } from './useEventWorkbench.js'

defineOptions({ name: 'EventMgt' })
const userStore = useUserStore()
const allowed = computed(() => canManageTenants(userStore.userInfo))
const $table = ref(null)
const { selectedService, source, loading, error, detail, detailOpen, queryItems, summary, serviceOptions, init, getData, refresh, selectService, showDetail, retry } = useEventWorkbench($table)
const statistics = computed(() => [
  { label: '全部记录', value: summary.value.total },
  { label: '待处理', value: summary.value.pending },
  { label: '处理中', value: summary.value.processing, color: 'text-info' },
  { label: '失败 / 已放弃', value: summary.value.failed, color: 'text-error' },
  { label: '已完成', value: summary.value.completed, color: 'text-success' },
])
const formatTime = value => value ? dayjs(value).format('YYYY-MM-DD HH:mm:ss') : '—'
const columns = [
  { title: '事件类型 / 编号', key: 'eventType', minWidth: 270, ellipsis: { tooltip: true }, render: row => h('div', [h('div', { class: 'font-medium' }, row.eventType), h('div', { class: 'mt-4 text-12 opacity-50 font-mono' }, row.id)]) },
  { title: '来源', key: 'kind', width: 120, render: row => row.kind === 'OUTBOX' ? 'Outbox 投递' : '应用内事件' },
  { title: '状态', key: 'status', width: 130, render: row => h(NTag, { type: statusType(row.status), size: 'small', bordered: false }, () => statusLabel(row.status)) },
  { title: '处理器', key: 'handlerId', minWidth: 220, ellipsis: { tooltip: true } },
  { title: '创建时间', key: 'createdAt', width: 180, render: row => formatTime(row.createdAt) },
  { title: '次数', key: 'attempts', width: 70 },
  { title: '操作', key: 'actions', width: 140, fixed: 'right', render: row => h('div', { class: 'flex gap-6' }, [
    h(NButton, { size: 'small', quaternary: true, type: 'primary', disabled: loading.value, onClick: () => showDetail(row) }, () => '详情'),
    row.status === 'FAILED' && h(NButton, { size: 'small', quaternary: true, type: 'warning', disabled: loading.value, onClick: () => retry(row) }, () => '重试'),
  ]) },
]
onMounted(() => allowed.value && init())
</script>
