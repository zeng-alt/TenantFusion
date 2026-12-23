<template>
  <FlowPage ref="page">
    <template #bar>
      <NButton quaternary :disabled="busy" @click="router.replace('/my-flow/todo')">
        <i class="i-carbon:arrow-left mr-6" />返回待办
      </NButton>
      <NButton secondary :aria-expanded="showQueue" @click="showQueue = !showQueue">
        <i class="i-carbon:side-panel-open mr-6" />{{ showQueue ? '收起列表' : '待办列表' }}
      </NButton>
      <div class="flow-grow" />
      <span v-if="total" class="flow-muted counter">
        {{ index >= 0 ? `${(number - 1) * size + index + 1} / ${total}` : `剩余 ${total} 笔` }}
      </span>
      <NButton :disabled="!next || busy || loading" @click="go(next)">
        下一笔 <i class="i-carbon:arrow-right ml-6" />
      </NButton>
    </template>
    <div class="workspace" :class="{ split: showQueue }">
      <aside v-if="showQueue" class="flow-card queue">
        <div class="flow-row queue-heading">
          <h3 class="flow-grow">
            {{ filtered ? '筛选结果' : '待办任务' }}
          </h3>
          <NButton text aria-label="刷新待办" :disabled="busy || loading" @click="reload">
            <i class="i-carbon:renew text-16" />
          </NButton>
        </div>
        <NSpin :show="loading">
          <NAlert v-if="error" type="warning">
            {{ error }}
          </NAlert>
          <NEmpty v-else-if="!rows.length && !loading" description="没有待办任务" class="py-20" />
          <div v-else ref="queue" class="queue-list">
            <button
              v-for="row in rows" :key="row.id" class="flow-tile queue-task" type="button"
              :aria-current="row.id === taskId" :disabled="busy || loading"
              @click="open(row, number)"
            >
              <span class="flow-row">
                <NTag size="small" type="primary" :bordered="false">{{ row.name || '待办' }}</NTag>
                <span class="flow-muted">{{ row.initiator }}</span>
              </span>
              <strong>{{ row.processDefinitionName || row.processDefinitionKey }}</strong>
              <span class="flow-muted">{{ row.businessKey || row.processInstanceId }}</span>
              <span v-if="row.dueDate" class="flow-muted">截止 {{ formatDateTime(row.dueDate, 'MM-DD HH:mm') }}</span>
            </button>
          </div>
        </NSpin>
        <div v-if="total > size" class="queue-heading">
          <NPagination simple :page="number" :item-count="total" :page-size="size" :disabled="busy || loading" @update:page="changePage" />
        </div>
      </aside>
      <section v-if="receipt" class="flow-card flow-stack receipt" role="status">
        <span class="flow-icon"><i class="i-carbon:checkmark" /></span>
        <h2>已提交 · {{ receipt.label }}</h2>
        <span class="flow-muted">{{ receipt.title }}</span>
        <div class="flow-row">
          <NButton @click="router.replace(`/my-flow/detail/${receipt.id}`)">
            查看流程详情
          </NButton>
          <NButton v-if="next" type="primary" :disabled="loading" @click="go(next)">
            继续办理下一笔
          </NButton>
          <NButton v-else type="primary" @click="router.replace('/my-flow/todo')">
            返回待办
          </NButton>
        </div>
      </section>
      <ProcessRuntimeViewer v-else v-model:busy="busy" :task-id="taskId" @finished="finish" @changed="reload" />
    </div>
  </FlowPage>
</template>

<script setup>
import { useMediaQuery, useSessionStorage } from '@vueuse/core'
import { NAlert, NButton, NEmpty, NPagination, NSpin, NTag } from 'naive-ui'
import { computed, nextTick, onMounted, onUnmounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useTabStore } from '@/store'
import { formatDateTime } from '@/utils'
import api from '../api'
import { ProcessRuntimeViewer } from '../components'
import FlowPage from '../components/FlowPage.vue'
import { nextPosition } from '../workspace'

defineOptions({ name: 'MyFlowProcess' })
const router = useRouter()
const { params, query, fullPath } = useRoute()
const tabs = useTabStore()
const taskId = params.taskId
const filtered = query.name || query.businessKey || query.initiator
const size = Number(query.pageSize) || 10
const number = ref(Number(query.pageNo) || 1)
const rows = ref([])
const total = ref(0)
const page = ref(null)
const queue = ref(null)
const busy = ref(false)
const loading = ref(false)
const error = ref('')
const receipt = ref(null)
const wideQueue = useSessionStorage('my-flow:show-queue', true)
const narrowQueue = ref(false)
const narrow = useMediaQuery('(max-width: 1300px)')
const showQueue = computed({
  get: () => narrow.value ? narrowQueue.value : wideQueue.value,
  set(value) {
    if (narrow.value)
      narrowQueue.value = value
    else
      wideQueue.value = value
  },
})
const index = computed(() => receipt.value ? -1 : rows.value.findIndex(row => row.id === taskId))
const next = computed(() => nextPosition(rows.value, taskId, number.value, size, total.value, receipt.value?.index))

onMounted(reload)
onUnmounted(() => {
  if (receipt.value)
    tabs.setTabs(tabs.tabs.filter(tab => tab.path !== fullPath))
})

async function fetchPage(pageNo) {
  const { data } = await api.todo({ ...query, pageNo, pageSize: size })
  return data
}

async function reload() {
  loading.value = true
  error.value = ''
  try {
    let data = await fetchPage(number.value)
    const lastPage = Math.max(1, Math.ceil(data.total / size))
    if (number.value > lastPage) {
      number.value = receipt.value ? 1 : lastPage
      if (receipt.value)
        receipt.value.index = 0
      data = await fetchPage(number.value)
    }
    rows.value = data.pageData
    total.value = Number(data.total)
    await nextTick()
    const active = queue.value?.querySelector('[aria-current=true]')
    if (active)
      queue.value.scrollTop = active.offsetTop - queue.value.offsetTop
  }
  catch (e) {
    rows.value = []
    total.value = 0
    error.value = e.message || '待办列表加载失败'
    showQueue.value = true
  }
  finally {
    loading.value = false
  }
}

function open(row, pageNo) {
  if (!row || row.id === taskId || busy.value)
    return
  router.replace({ name: 'MyFlowProcess', params: { taskId: row.id }, query: { ...query, pageNo, pageSize: size } })
}

function changePage(pageNo) {
  go({ page: pageNo, index: 0 })
}

async function go(position) {
  if (!position || loading.value || busy.value)
    return
  loading.value = true
  try {
    const items = position.page === number.value ? rows.value : (await fetchPage(position.page)).pageData
    if (items[position.index])
      open(items[position.index], position.page)
    else
      await reload()
  }
  catch (e) {
    $message.error(e.message || '无法切换待办')
  }
  finally {
    loading.value = false
  }
}

function finish(result) {
  receipt.value = { ...result, index: index.value }
  page.value.scrollTop()
  reload()
}
</script>

<style scoped>
.workspace {
  display: grid;
  grid-template-columns: minmax(0, 1fr);
  gap: 16px;
  align-items: start;
}
.split {
  grid-template-columns: 240px minmax(0, 1fr);
}
.queue.flow-card {
  padding: 0;
  overflow: hidden;
  position: sticky;
  top: 0;
}
.queue-heading {
  padding: 14px 16px;
}
.queue-list {
  max-height: calc(100dvh - 330px);
  min-height: 100px;
  overflow: auto;
}
.queue-task {
  display: flex;
  flex-direction: column;
  gap: 5px;
  width: 100%;
  padding: 14px 16px;
  background: var(--flow-paper);
  border: 0;
  border-top: 1px solid var(--flow-line);
  border-left: 3px solid transparent;
}
.queue-task[aria-current='true'] {
  border-left: 3px solid var(--flow-brand);
}
.queue-task .flow-row {
  justify-content: space-between;
  width: 100%;
}
.queue-task :deep(.n-tag) {
  max-width: 100%;
  white-space: normal;
  height: auto;
}
.receipt {
  padding: 64px 16px;
  align-items: center;
  text-align: center;
}
.receipt .flow-icon {
  height: 52px;
  width: 52px;
  font-size: 30px;
  border-radius: 50%;
}
@container flow (max-width:1080px) {
  .split {
    grid-template-columns: minmax(0, 1fr);
  }
  .queue.flow-card {
    position: static;
  }
  .queue-heading {
    padding: 8px 14px;
  }
  .queue-list {
    display: flex;
    overflow: auto;
    max-height: none;
  }
  .queue-task {
    flex: 1 0 200px;
    max-width: 300px;
    padding: 10px;
  }
}
@container flow (max-width:400px) {
  .counter {
    display: none;
  }
}
</style>
