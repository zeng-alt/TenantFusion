<template>
  <div v-if="loading" class="flow-card py-48 text-center">
    <NSpin />
  </div>
  <NAlert v-else-if="error" type="warning">
    {{ error }} <NButton text @click="load">
      重试
    </NButton>
  </NAlert>
  <article v-else-if="info" class="flow-stack runtime">
    <header class="flow-card flow-stack overview">
      <div class="flow-row">
        <div class="subject">
          <div class="flow-row">
            <h2>{{ title || info.processDefinitionName || info.processDefinitionKey }}</h2>
            <NTag size="small" :type="status?.type" :bordered="false">
              {{ status?.text || info.status }}
            </NTag>
          </div>
          <div class="flow-row flow-muted mt-8">
            <span v-if="title">{{ info.processDefinitionName }}</span>
            <span>{{ info.startUserName || info.initiator || '未知用户' }} 发起</span>
            <span>{{ info.startTime }}</span>
            <span v-if="info.businessKey">{{ info.businessKey }}</span>
          </div>
        </div>
        <div v-if="purchase && info.processForm?.amount != null">
          <div class="flow-muted">
            采购预算
          </div>
          <strong class="amount">¥{{ Number(info.processForm.amount).toLocaleString('zh-CN') }}</strong>
        </div>
      </div>
      <div class="flow-row progress-line">
        <i class="i-carbon:flow text-17 text-primary" />
        <div class="flow-grow">
          <template v-if="info.currentTaskName">
            {{ info.currentTaskName }}
            <span class="flow-muted ml-10">{{ info.currentAssignee || '待认领' }}</span>
          </template>
          <span v-else-if="info.endTime">{{ status?.text }} · {{ info.endTime }}</span>
          <span v-else>{{ info.processDefinitionName }}</span>
        </div>
        <NButton v-if="selected" text type="primary" class="jump" @click="handling.scrollIntoView({ block: 'start' })">
          去办理 <i class="i-carbon:arrow-down ml-4" />
        </NButton>
        <NButton v-if="!taskId && selected" text type="primary" :disabled="busy" @click="openQueue">
          连续办理 <i class="i-carbon:arrow-right ml-4" />
        </NButton>
        <NButton text @click="expanded = !expanded">
          {{ expanded ? '收起' : '流程信息' }} <i :class="expanded ? 'i-carbon:chevron-up' : 'i-carbon:chevron-down'" class="ml-4" />
        </NButton>
      </div>
      <div v-if="expanded" class="flow-row flow-muted">
        <span>流程编码 · {{ info.processDefinitionKey }}</span>
        <span>版本 · {{ info.processDefinitionVersion || '—' }}</span>
        <span>实例 ID · {{ info.id }}</span>
        <span v-if="info.deleteReason">终止原因 · {{ info.deleteReason }}</span>
      </div>
    </header>
    <NAlert v-if="taskError" type="warning">
      {{ taskError }} <NButton text @click="load">
        重试
      </NButton>
    </NAlert>
    <div class="panels" :class="{ actionable: selected }">
      <section class="flow-card reading">
        <NTabs v-model:value="tab" type="line">
          <NTabPane name="application" tab="申请单">
            <ApplicationFields v-if="info.configForm?.fields?.length" :fields="applicationFields" :values="info.processForm || {}" />
            <NEmpty v-else description="该流程没有关联申请表单" class="my-32" />
          </NTabPane>
          <NTabPane name="approvals" tab="审批记录">
            <ApprovalTimeline :process-id="info.id" :process-xml="info.processXml" :process-key="info.processDefinitionKey" @refresh="load" />
          </NTabPane>
          <NTabPane name="diagram" tab="流程图">
            <template v-if="info.processXml">
              <NButton size="small" secondary class="mb-12" :aria-pressed="showTimeline" @click="showTimeline = !showTimeline">
                {{ showTimeline ? '收起执行记录' : '展开执行记录' }}
              </NButton>
              <div class="diagram">
                <BpmnProcessViewer
                  :key="String(showTimeline)" :theme="isDark ? 'dark' : 'light'" :process-xml="info.processXml"
                  :show-timeline="showTimeline" :execution-state="info.executionState"
                />
              </div>
            </template>
            <NEmpty v-else description="暂无流程图" />
          </NTabPane>
          <NTabPane v-if="info.globalForm" name="shared" :tab="purchase ? '共享台账' : '全局表单'" display-directive="show:lazy">
            <SharedForm :process="info" />
          </NTabPane>
        </NTabs>
      </section>
      <div v-if="selected" ref="handling" class="flow-stack">
        <NSelect
          v-if="tasks.length > 1" v-model:value="selectedId" :disabled="busy" aria-label="选择我的办理节点"
          :options="tasks" label-field="name" value-field="id"
        />
        <ApprovalPanel
          :key="selected.id" v-model:busy="busy" :task="selected" :process="info"
          @success="afterAction"
        />
      </div>
    </div>
  </article>
</template>

<script setup>
import { NAlert, NButton, NEmpty, NSelect, NSpin, NTabPane, NTabs, NTag } from 'naive-ui'
import { computed, defineAsyncComponent, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { useAppStore } from '@/store'
import api from '../api'
import { PROCESS_STATUS_MAP } from '../renderers'
import ApplicationFields from './ApplicationFields.vue'
import ApprovalPanel from './ApprovalPanel.vue'
import ApprovalTimeline from './ApprovalTimeline.vue'
import SharedForm from './SharedForm.vue'

const props = defineProps({ processInstanceId: String, taskId: String })
const emit = defineEmits(['finished', 'changed'])
const busy = defineModel('busy', { type: Boolean, default: false })
const BpmnProcessViewer = defineAsyncComponent(() => import('@/components/workflow/camunda/viewer').then(m => m.BpmnProcessViewer))
const router = useRouter()
const isDark = computed(() => useAppStore().isDark)
const handling = ref(null)
const loading = ref(true)
const error = ref('')
const taskError = ref('')
const tab = ref('application')
const expanded = ref(false)
const showTimeline = ref(false)
const info = ref(null)
const tasks = ref([])
const selectedId = ref('')
const selected = computed(() => tasks.value.find(task => task.id === selectedId.value))
const status = computed(() => PROCESS_STATUS_MAP[info.value?.status])
const purchase = computed(() => info.value?.processDefinitionKey === 'demo_equipment_purchase')
const title = computed(() => purchase.value && info.value?.processForm?.title)
const applicationFields = computed(() => {
  const fields = info.value.configForm.fields
  return purchase.value ? fields.filter(field => !['title', 'amount'].includes(field.fieldKey)) : fields
})

onMounted(load)
async function load() {
  loading.value = true
  error.value = ''
  taskError.value = ''
  tasks.value = []
  info.value = null
  try {
    const task = props.taskId ? (await api.process(props.taskId)).data : null
    const id = task?.processInstanceId || props.processInstanceId
    const { data } = await api.detail(id)
    info.value = data
    if (data.status !== 'running')
      return
    // 从详情或站内信进入时，只从当前用户的待办中选任务，避免误办并行分支。
    if (task) {
      tasks.value = [task]
    }
    else {
      const response = await api.taskByProcessInstance(id)
      tasks.value = response.data.pageData.filter(row => row.processInstanceId === id && !row.suspended)
    }
    selectedId.value = tasks.value[0]?.id
  }
  catch (e) {
    if (info.value)
      taskError.value = e.message || '无法加载待办任务'
    else
      error.value = e.message || '无法加载流程'
  }
  finally {
    loading.value = false
  }
}

function openQueue() {
  router.push({ name: 'MyFlowProcess', params: { taskId: selectedId.value } })
}

function afterAction(action, label) {
  if (props.taskId && !['claim', 'copy'].includes(action)) {
    emit('finished', { id: info.value.id, title: title.value || info.value.processDefinitionName, label })
    return
  }
  emit('changed')
  load()
}
</script>

<style scoped>
.runtime {
  container: runtime / inline-size;
}
.subject {
  flex: 1 1 260px;
  min-width: 0;
}
.amount {
  font-size: 24px;
  letter-spacing: -0.5px;
  font-variant-numeric: tabular-nums;
}
.progress-line {
  border-top: 1px solid var(--flow-line);
  padding-top: 14px;
  overflow-wrap: anywhere;
}
.panels {
  display: grid;
  grid-template-columns: minmax(0, 1fr);
  gap: 16px;
  align-items: start;
}
.actionable {
  grid-template-columns: minmax(0, 1.55fr) minmax(328px, 1fr);
}
.reading {
  padding-top: 4px;
}
.reading :deep(.n-tab-pane) {
  padding-top: 20px;
}
.diagram {
  height: clamp(360px, 58vh, 720px);
  position: relative;
  overflow: hidden;
}
@container runtime (min-width:761px) {
  .jump {
    display: none;
  }
}
@container runtime (max-width:760px) {
  .actionable {
    grid-template-columns: minmax(0, 1fr);
  }
}
@container runtime (max-width:420px) {
  .reading :deep(.n-tabs-tab-pad) {
    width: 12px !important;
  }
  .reading :deep(.n-tabs-tab) {
    font-size: 13px;
  }
}
</style>
