<template>
  <FlowPage>
    <template #bar>
      <NButton quaternary @click="back">
        <i class="i-lucide:arrow-left mr-6" />返回
      </NButton>
      <h3 class="flow-grow">
        {{ fields.label }}版本
      </h3>
      <NButton quaternary :loading="loading" aria-label="刷新版本列表" @click="load">
        <template #icon>
          <i class="i-lucide:refresh-cw" />
        </template>
      </NButton>
    </template>
    <div v-if="loading" class="min-h-220 f-c-c">
      <NSpin />
    </div>
    <NAlert v-else-if="error" type="error">
      {{ error }} <NButton text type="primary" @click="load">
        重试
      </NButton>
    </NAlert>
    <div v-else-if="record" class="flow-stack">
      <section class="flow-card summary">
        <div class="flow-row">
          <span class="flow-icon"><i :class="fields.icon" /></span>
          <div class="flow-grow">
            <h2>{{ record[fields.name] }}</h2>
            <div class="flow-muted">
              {{ record[fields.code] }}
            </div>
          </div>
          <div class="flow-row">
            <NTag size="small" :bordered="false" :type="record.currentVersion ? 'success' : 'default'">
              {{ record.currentVersion ? `当前 v${record.currentVersion}` : '未发布' }}
            </NTag>
            <span v-if="record.latestVersion && record.latestVersion !== record.currentVersion" class="flow-muted">最新 v{{ record.latestVersion }}</span>
            <NButton size="small" quaternary :aria-expanded="expanded" @click="expanded = !expanded">
              基本信息 <i class="ml-4" :class="expanded ? 'i-lucide:chevron-up' : 'i-lucide:chevron-down'" />
            </NButton>
          </div>
        </div>
        <div v-if="expanded" class="flow-muted mt-14">
          <div class="flow-row">
            <span>分类 {{ record.category || '未分类' }}</span>
            <span>更新时间 {{ formatDateTime(record.lastModifiedDate) }}</span>
          </div>
          <div v-if="record.description" class="mt-6">
            描述 {{ record.description }}
          </div>
          <div v-if="record.remark" class="mt-6">
            备注 {{ record.remark }}
          </div>
        </div>
      </section>
      <div v-if="selected" class="workspace">
        <aside class="flow-stack">
          <h3>版本记录 <span class="flow-muted">({{ versions.length }})</span></h3>
          <div class="choices cus-scroll">
            <button
              v-for="version in versions" :key="version.versionId" type="button" class="flow-card flow-tile"
              :aria-current="version.versionId === selected.versionId" @click="selected = version"
            >
              <span class="flow-row">
                <strong class="flow-grow">v{{ version.version }}</strong>
                <span v-if="version.current" class="text-12 text-primary">当前</span>
                <NTag size="small" :bordered="false" :type="versionState(version.status, process).type">
                  {{ versionState(version.status, process).label }}
                </NTag>
              </span>
              <span v-if="version.publishedDate" class="flow-muted mt-8 block">
                {{ formatDateTime(version.publishedDate) }}
              </span>
            </button>
          </div>
        </aside>
        <section class="flow-card flow-stack">
          <div class="flow-row">
            <h3 class="flow-grow">
              v{{ selected.version }} · {{ process ? '流程图' : '表单预览' }}
            </h3>
            <NButton v-if="state.action" :type="selected.status === 'PUBLISHED' ? 'warning' : 'primary'" secondary @click="confirmChange">
              {{ state.action }}
            </NButton>
            <NButton type="primary" @click="design">
              <i class="i-lucide:pencil-ruler mr-6" />设计
            </NButton>
          </div>
          <div v-if="selected.publishedBy || selected.remark" class="flow-muted">
            <span v-if="selected.publishedBy" class="mr-16">发布人 {{ selected.publishedBy }}</span>
            <span v-if="selected.remark">备注 {{ selected.remark }}</span>
          </div>
          <TemplatePreview :key="selected.versionId" :kind="kind" :version-id="selected.versionId" :read="api.versionDetail" />
        </section>
      </div>
      <NEmpty v-else description="暂无版本记录" class="py-40" />
    </div>
    <NEmpty v-else description="模板不存在或已被删除" class="py-40" />
  </FlowPage>
</template>

<script setup>
import { NAlert, NButton, NEmpty, NSpin, NTag } from 'naive-ui'
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { formatDateTime } from '@/utils'
import FlowPage from '@/views/my-flow/components/FlowPage.vue'
import { designerRoute, latestFirst, openFromTemplate, templates, versionState } from '../template'
import TemplatePreview from './TemplatePreview.vue'

const props = defineProps({ kind: { type: String, required: true }, api: { type: Object, required: true } })
const { kind, api } = props
const router = useRouter()
const id = useRoute().query.id
const fields = templates[kind]
const process = kind === 'process'
const loading = ref(false)
const error = ref('')
const expanded = ref(false)
const record = ref(null)
const versions = ref([])
const selected = ref(null)
const state = computed(() => versionState(selected.value?.status, process))

onMounted(load)

function design() {
  openFromTemplate(router, designerRoute(kind, record.value, selected.value), { versionId: selected.value.versionId })
}

function back() {
  if (router.options.history.state.back === fields.path)
    router.back()
  else
    router.replace(fields.path)
}

async function load() {
  if (!id)
    return
  loading.value = true
  error.value = ''
  try {
    const [detail, history] = await Promise.all([api.detail(id), api.versions(id)])
    record.value = detail.data
    versions.value = latestFirst(history.data || [])
    const preferred = selected.value?.versionId ?? router.options.history.state.templateContext?.versionId
    selected.value = versions.value.find(v => v.versionId === preferred) || versions.value[0]
  }
  catch {
    error.value = '版本记录加载失败'
  }
  finally {
    loading.value = false
  }
}

function confirmChange() {
  const version = selected.value
  const action = state.value.action
  const change = version.status === 'PUBLISHED' ? api.offline : api.publish
  $dialog.warning({
    title: action + fields.label,
    content: `确认${action}“${record.value[fields.name]}”的 v${version.version} 版本？`,
    positiveText: action,
    negativeText: '取消',
    async onPositiveClick() {
      try {
        await change(version.versionId)
        $message.success(`${action}成功`)
        await load()
      }
      catch {
        return false
      }
    },
  })
}
</script>

<style scoped>
.summary {
  padding-block: 14px;
}
.workspace {
  display: grid;
  align-items: start;
  gap: 20px;
  grid-template-columns: 220px minmax(0, 1fr);
}
.choices {
  display: flex;
  flex-direction: column;
  gap: 10px;
  max-height: max(240px, calc(100dvh - 340px));
  overflow: auto;
}
.choices .flow-tile {
  padding: 14px;
  flex: none;
}
@container flow (max-width: 840px) {
  .workspace {
    grid-template-columns: minmax(0, 1fr);
    gap: 12px;
  }
  .choices {
    flex-direction: row;
  }
  .choices .flow-tile {
    width: 192px;
    padding: 10px;
  }
}
@container flow (max-width: 620px) {
  .summary .flow-grow {
    flex-basis: calc(100% - 54px);
  }
  .summary .flow-row .flow-row {
    width: 100%;
  }
  .summary .n-button {
    margin-left: auto;
  }
}
</style>
