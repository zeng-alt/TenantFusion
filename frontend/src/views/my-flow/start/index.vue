<template>
  <FlowPage ref="page">
    <template #bar>
      <NButton quaternary :disabled="busy" @click="back">
        <i class="i-carbon:arrow-left mr-6" />{{ editing ? '返回选择' : '我发起的' }}
      </NButton>
      <h3 class="flow-grow">
        {{ editing ? '填写申请' : '发起流程' }}
      </h3>
      <NButton v-if="!editing && selection && (mode !== 'drafts' || !selection.draft)" secondary type="primary" @click="editing = true">
        继续填写
      </NButton>
      <span v-if="editing" class="flow-muted">2 / 2</span>
    </template>
    <section v-show="!editing" class="catalog flow-stack">
      <NRadioGroup v-model:value="mode" :disabled="loadingDrafts" @update:value="load">
        <NRadioButton value="workflows">
          选择流程
        </NRadioButton>
        <NRadioButton value="drafts">
          我的草稿
        </NRadioButton>
      </NRadioGroup>
      <div v-show="mode === 'workflows'">
        <MeCrud
          ref="table" v-model:query-items="queryItems" :get-data="workflows.list" :columns="[]"
          row-key="workflowId" :default-page-size="12" :flex-height="false" :maximizable="false"
        >
          <MeQueryItem label="流程名称" :label-width="70">
            <NInput v-model:value="queryItems.workflowName" clearable placeholder="请输入流程名称" />
          </MeQueryItem>
          <template #content="{ rows, loading, error, page: currentPage, total, pageSize, changePage }">
            <NSpin :show="loading">
              <NAlert v-if="error" type="warning">
                流程加载失败 <NButton text @click="table.handleSearch(true)">
                  重试
                </NButton>
              </NAlert>
              <NEmpty v-else-if="!rows.length && !loading" class="flow-card" description="没有找到流程" />
              <div v-else class="templates">
                <button v-for="item in rows" :key="item.workflowId" type="button" class="flow-tile flow-card flow-stack" :disabled="loading" @click="open(item)">
                  <div class="flow-row">
                    <span class="flow-icon"><i class="i-carbon:flow" /></span>
                    <h3 class="flow-grow">
                      {{ item.workflowName }}
                    </h3>
                  </div>
                  <div class="flow-muted">
                    {{ item.description || item.workflowKey }}
                  </div>
                  <div class="flow-row mt-auto">
                    <span class="flow-muted flow-grow">{{ item.category || '未分类' }} · {{ item.currentVersion ? `V${item.currentVersion}` : '暂无生效版本' }}</span>
                    <span class="flex items-center gap-6 text-primary">填写申请 <i class="i-carbon:arrow-right" /></span>
                  </div>
                </button>
              </div>
            </NSpin>
            <NPagination
              v-if="total > pageSize" class="mt-16" :page="currentPage" :page-size="pageSize" :item-count="total"
              :page-slot="5" :disabled="loading" @update:page="changePage"
            />
          </template>
        </MeCrud>
      </div>
      <NSpin v-if="mode === 'drafts'" :show="loadingDrafts">
        <NAlert v-if="draftError" type="warning">
          {{ draftError }} <NButton text @click="load('drafts')">
            重试
          </NButton>
        </NAlert>
        <NEmpty v-else-if="!drafts.length && !loadingDrafts" class="flow-card" description="还没有草稿" />
        <div v-else class="flow-stack">
          <div v-for="row in drafts" :key="row.id" class="flow-row flow-card">
            <span class="flow-icon"><i class="i-carbon:document-blank" /></span>
            <div class="draft-title">
              <strong>{{ row.title }}</strong>
              <div class="flow-muted">
                {{ row.savedAt }}
              </div>
            </div>
            <NButton secondary type="primary" @click="resume(row)">
              继续填写
            </NButton>
            <NPopconfirm @positive-click="remove(row.id)">
              <template #trigger>
                <NButton quaternary type="error">
                  删除
                </NButton>
              </template>
              确认删除这份草稿？
            </NPopconfirm>
          </div>
        </div>
      </NSpin>
    </section>
    <StartForm
      v-if="selection" v-show="editing" :key="selection.key" v-model:busy="busy"
      :workflow="selection.workflow" :draft="selection.draft" @saved="saved" @started="started"
    />
  </FlowPage>
</template>

<script setup>
import { NAlert, NButton, NEmpty, NInput, NPagination, NPopconfirm, NRadioButton, NRadioGroup, NSpin } from 'naive-ui'
import { onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { MeCrud, MeQueryItem } from '@/components'
import workflows from '@/components/workflow/api'
import api from '../api'
import FlowPage from '../components/FlowPage.vue'
import StartForm from './StartForm.vue'

defineOptions({ name: 'MyFlowStart' })
const router = useRouter()
const mode = ref(useRoute().query.tab === 'drafts' ? 'drafts' : 'workflows')
const page = ref(null)
const table = ref(null)
const queryItems = ref({})
const drafts = ref([])
const loadingDrafts = ref(false)
const draftError = ref('')
const selection = ref(null)
const editing = ref(false)
const busy = ref(false)

onMounted(() => load(mode.value))

async function load(tab) {
  if (tab === 'workflows')
    return table.value.handleSearch()
  loadingDrafts.value = true
  draftError.value = ''
  try {
    const { data } = await api.drafts()
    drafts.value = data.pageData || data
  }
  catch (error) {
    draftError.value = error.message || '草稿加载失败'
  }
  finally {
    loadingDrafts.value = false
  }
}

function open(workflow, draft) {
  selection.value = { workflow, draft, key: draft ? `draft-${draft.id}` : workflow.workflowId }
  editing.value = true
  page.value.scrollTop()
}

function resume(row) {
  try {
    const saved = JSON.parse(row.payload)
    open(saved.form.workflow, { ...saved, id: row.id })
  }
  catch {
    $message.error('草稿内容无法读取，原稿已保留')
  }
}

function saved() {
  selection.value = null
  editing.value = false
  mode.value = 'drafts'
  load('drafts')
  page.value.scrollTop()
}

function started(id) {
  router.replace(id ? `/my-flow/detail/${id}` : '/my-flow/initiated')
}

async function remove(id) {
  await api.deleteDraft(id)
  drafts.value = drafts.value.filter(row => row.id !== id)
  if (selection.value?.draft?.id === id)
    selection.value = null
}

function back() {
  if (editing.value)
    editing.value = false
  else
    router.push('/my-flow/initiated')
}
</script>

<style scoped>
.catalog {
  max-width: 1160px;
  margin: 0 auto;
}
.templates {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(min(100%, 310px), 1fr));
  gap: 16px;
}
.draft-title {
  flex: 1 1 210px;
  overflow-wrap: anywhere;
}
</style>
