<template>
  <FlowPage>
    <template #bar>
      <h3 class="flow-grow">
        全局表单
      </h3>
      <NButton quaternary aria-label="刷新提交记录" @click="table.handleSearch(true)">
        <template #icon>
          <i class="i-lucide:refresh-cw" />
        </template>
      </NButton>
    </template>
    <MeCrud
      ref="table" v-model:query-items="queryItems" row-key="globalFormDataId" expand
      :get-data="api.read" :columns="[]" :flex-height="false" :maximizable="false"
      :default-page="context?.page" @on-data-change="selectRecord"
    >
      <MeQueryItem label="流程编码" :label-width="70">
        <NInput v-model:value="queryItems.workflowCode" placeholder="请输入流程模板编码" clearable />
      </MeQueryItem>
      <MeQueryItem label="流程实例" :label-width="70">
        <NInput v-model:value="queryItems.processInstanceId" placeholder="请输入流程实例 ID" clearable />
      </MeQueryItem>

      <template #content="{ rows, loading, error, page, total, pageSize, changePage }">
        <div v-if="loading" class="min-h-220 f-c-c">
          <NSpin />
        </div>
        <NAlert v-else-if="error" type="error">
          提交记录加载失败 <NButton type="primary" text @click="table.handleSearch(true)">
            重试
          </NButton>
        </NAlert>
        <div v-else-if="selected" class="records">
          <aside class="flow-stack">
            <h3>提交记录 <span class="flow-muted">({{ total }})</span></h3>
            <div class="record-list cus-scroll">
              <button
                v-for="row in rows" :key="row.globalFormDataId" type="button" class="flow-card flow-tile"
                :aria-current="row.globalFormDataId === selected.globalFormDataId" @click="selected = row"
              >
                <strong>{{ row.workflowCode }}</strong>
                <span class="flow-muted my-6 block">{{ row.processInstanceId }}</span>
                <span class="flow-muted">{{ row.lastModifiedBy || row.createdBy || '—' }} · {{ formatDateTime(row.submittedDate) }}</span>
              </button>
            </div>
            <NPagination
              v-if="total > pageSize" size="small" :page="page" :page-size="pageSize" :item-count="total"
              :page-slot="5" @update:page="changePage"
            />
          </aside>
          <RecordPreview :key="selected.globalFormDataId" :record="selected" :page="page" :query="queryItems" />
        </div>
        <NEmpty v-else description="未找到提交记录" class="py-60" />
      </template>
    </MeCrud>
  </FlowPage>
</template>

<script setup>
import { NAlert, NButton, NEmpty, NInput, NPagination, NSpin } from 'naive-ui'
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { MeCrud, MeQueryItem } from '@/components'
import { formatDateTime } from '@/utils'
import FlowPage from '@/views/my-flow/components/FlowPage.vue'
import api from './api'
import RecordPreview from './RecordPreview.vue'

defineOptions({ name: 'GlobalFormMgt' })

const context = useRouter().options.history.state.templateContext
const table = ref(null)
const queryItems = ref({})
const selected = ref(null)

onMounted(() => {
  Object.assign(queryItems.value, context?.query)
  table.value.handleSearch(true)
})

function selectRecord(rows) {
  const preferred = selected.value?.globalFormDataId ?? context?.recordId
  selected.value = rows.find(row => row.globalFormDataId === preferred) || rows[0]
}
</script>

<style scoped>
.records {
  display: grid;
  grid-template-columns: clamp(280px, 28%, 360px) minmax(0, 1fr);
  gap: 18px;
  align-items: start;
}
.record-list {
  display: grid;
  gap: 10px;
  max-height: max(240px, calc(100dvh - 360px));
  overflow: auto;
}
.record-list .flow-tile {
  padding: 14px;
}
@container flow (max-width: 820px) {
  .records {
    grid-template-columns: minmax(0, 1fr);
  }
  .record-list {
    max-height: 218px;
  }
}
</style>
