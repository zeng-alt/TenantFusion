<template>
  <article class="flow-card flow-stack">
    <header class="flow-row">
      <span class="flow-icon"><i class="i-lucide:clipboard-list" /></span>
      <div class="flow-grow">
        <h3 class="code">
          {{ record.workflowCode }}
        </h3>
        <h3 class="compact-title">
          表单内容
        </h3>
        <div class="code flow-muted">
          {{ record.processInstanceId }}
        </div>
      </div>
      <NButton v-if="canViewProcess" secondary type="primary" @click="openFromTemplate(router, processPath, { page, query: { ...query }, recordId: record.globalFormDataId })">
        查看流程
      </NButton>
    </header>
    <div class="flow-row flow-muted">
      <span>提交人 {{ record.lastModifiedBy || record.createdBy || '—' }}</span>
      <span>提交于 {{ formatDateTime(record.submittedDate) }}</span>
      <span>更新于 {{ formatDateTime(record.lastModifiedDate) }}</span>
    </div>
    <div class="preview">
      <div v-if="loading" class="min-h-160 f-c-c">
        <NSpin />
      </div>
      <NAlert v-else-if="failed" type="warning">
        表单定义加载失败，可展开下方原始数据查看。
        <NButton type="primary" text @click="load">
          重试
        </NButton>
      </NAlert>
      <TaskFormPanel v-else-if="form" v-model="values" :form="form" disabled />
      <div v-else-if="snapshot.type === 'EXTERNAL'" class="flow-muted">
        外部表单 {{ snapshot.formKey }}
      </div>
      <NEmpty v-else description="暂无可用的表单定义" />
    </div>
    <details v-if="snapshot.type === 'GENERATED'">
      <summary>字段定义</summary>
      <pre>{{ JSON.stringify(snapshot.fields, null, 2) }}</pre>
    </details>
    <details :open="!form && !loading">
      <summary>原始表单数据</summary>
      <pre>{{ JSON.stringify(record.data, null, 2) }}</pre>
    </details>
  </article>
</template>

<script setup>
import { NAlert, NButton, NEmpty, NSpin } from 'naive-ui'
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { formatDateTime } from '@/utils'
import TaskFormPanel from '@/views/my-flow/components/TaskFormPanel.vue'
import { openFromTemplate } from '../template'
import api from './api'

const props = defineProps({ record: { type: Object, required: true }, page: Number, query: Object })
const router = useRouter()
const processPath = `/my-flow/detail/${props.record.processInstanceId}`
const canViewProcess = props.record.processInstanceId && router.resolve(processPath).name === 'MyFlowDetail'
const snapshot = props.record.definition || {}
const values = ref({ ...props.record.data })
const form = ref(null)
const loading = ref(true)
const failed = ref(false)

onMounted(load)

async function load() {
  loading.value = true
  failed.value = false
  try {
    if (snapshot.type === 'EXTERNAL')
      return
    if (snapshot.type === 'GENERATED') {
      if (snapshot.fields?.length)
        form.value = { fields: snapshot.fields }
      return
    }
    const { data } = await api.definition(props.record.workflowCode)
    if (data?.definition)
      form.value = { definition: data.definition }
  }
  catch {
    failed.value = true
  }
  finally {
    loading.value = false
  }
}
</script>

<style scoped>
.preview,
details {
  border-top: 1px solid var(--flow-line);
  padding-top: 16px;
  overflow-wrap: anywhere;
}
summary {
  cursor: pointer;
  color: var(--flow-muted);
}
pre {
  margin: 12px 0 0;
  white-space: pre-wrap;
  padding: 14px;
  background: var(--flow-light);
  border-radius: 8px;
}
.compact-title {
  display: none;
}
@container flow (max-width: 540px) {
  .code {
    display: none;
  }
  .compact-title {
    display: block;
  }
}
</style>
