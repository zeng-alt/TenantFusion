<template>
  <FlowPage class="catalog">
    <template #bar>
      <h3 class="flow-grow">
        {{ fields.label }}
      </h3>
      <NButton v-if="!editor" type="primary" @click="editor = {}">
        <i class="i-lucide:plus mr-6" />新建{{ fields.label }}
      </NButton>
    </template>
    <TemplateEditor
      v-if="editor" :kind="kind" :row="editor" :business-tree="api.businessTree" :persist="persist"
      @cancel="editor = null" @saved="afterSave"
    />
    <section v-show="!editor" class="flow-card listing">
      <MeCrud
        ref="table" v-model:query-items="queryItems" v-model:view-mode="view" expand
        :columns="columns" :get-data="api.list || api.read" :row-key="fields.id" :scroll-x="995"
      >
        <MeQueryItem :label="kind === 'process' ? '流程名称' : '表单名称'" :label-width="70">
          <NInput v-model:value="queryItems[fields.name]" clearable :placeholder="`请输入${fields.label}名称`" />
        </MeQueryItem>
        <MeQueryItem :label="kind === 'process' ? '流程编码' : '表单编码'" :label-width="70">
          <NInput v-model:value="queryItems[fields.code]" clearable :placeholder="kind === 'process' ? '请输入流程 Key' : '请输入表单编码'" />
        </MeQueryItem>
        <template #card="{ row }">
          <article class="flow-card flow-stack h-full">
            <Identity :row="row" />
            <div class="flow-row">
              <Versions :row="row" />
              <span class="flow-muted">{{ row.category }}</span>
            </div>
            <div v-if="row.description" class="break-words">
              {{ row.description }}
            </div>
            <span class="flow-muted">更新于 {{ formatDateTime(row.lastModifiedDate) }}</span>
            <div class="flow-footer mt-auto">
              <Actions :row="row" />
            </div>
          </article>
        </template>
      </MeCrud>
    </section>
  </FlowPage>
</template>

<script setup>
import { useMediaQuery } from '@vueuse/core'
import { NButton, NDropdown, NInput, NTag } from 'naive-ui'
import { h, nextTick, onMounted, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { MeCrud, MeQueryItem } from '@/components'
import { formatDateTime } from '@/utils'
import FlowPage from '@/views/my-flow/components/FlowPage.vue'
import { designerRoute, latestFirst, openFromTemplate, templates } from '../template'
import TemplateEditor from './TemplateEditor.vue'

const props = defineProps({ kind: { type: String, required: true }, api: { type: Object, required: true } })
const { kind, api } = props
const fields = templates[kind]
const router = useRouter()
const table = ref(null)
const queryItems = ref({})
const editor = ref(null)
const opening = ref(null)
const view = ref('table')
watch(useMediaQuery('(max-width: 1050px)'), (compact) => {
  view.value = compact ? 'card' : 'table'
}, { immediate: true })

onMounted(() => {
  // 在 MeCrud 记录重置初值后回填返回列表时的筛选条件。
  Object.assign(queryItems.value, router.options.history.state.templateContext?.query)
  table.value.handleSearch()
})

function persist(row) {
  if (!row[fields.id])
    return api.create(row)
  return kind === 'process' ? api.update(row.workflowId, row) : api.update(row)
}

async function afterSave() {
  const keepPage = !!editor.value[fields.id]
  editor.value = null
  await nextTick()
  table.value.handleSearch(keepPage)
}

function remove(row) {
  $dialog.warning({
    title: `删除${fields.label}`,
    content: `确认删除“${row[fields.name]}”？`,
    positiveText: '删除',
    negativeText: '取消',
    async onPositiveClick() {
      try {
        await api.delete(row[fields.id])
        $message.success('删除成功')
        table.value.handleSearch()
      }
      catch {
        return false
      }
    },
  })
}

function detail(row) {
  openFromTemplate(router, { path: `/template/${kind}/detail`, query: { id: row[fields.id] } }, { query: { ...queryItems.value } })
}

async function design(row) {
  const id = row[fields.id]
  opening.value = id
  try {
    const version = api.versionDetailByVersion && row.latestVersion
      ? (await api.versionDetailByVersion(id, row.latestVersion)).data
      : latestFirst((await api.versions(id)).data || [])[0]
    if (!version?.versionId)
      return $message.warning('当前模板暂无可设计的版本')
    await openFromTemplate(router, designerRoute(kind, row, version), { query: { ...queryItems.value } })
  }
  catch {
    $message.error('未能打开设计器，请重试')
  }
  finally {
    opening.value = null
  }
}

function Identity({ row }) {
  return h('div', { class: 'flow-row' }, [
    h('span', { class: 'flow-icon' }, h('i', { class: fields.icon })),
    h('div', { class: 'flow-grow' }, [
      h('button', {
        type: 'button',
        class: 'block w-full cursor-pointer truncate bg-transparent p-0 text-left font-600 hover:text-primary',
        title: row[fields.name],
        onClick: () => detail(row),
      }, row[fields.name]),
      h('div', { class: 'flow-muted truncate', title: row[fields.code] }, row[fields.code]),
    ]),
  ])
}

function Versions({ row }) {
  return h('div', [
    h(NTag, { size: 'small', bordered: false, type: row.currentVersion ? 'success' : 'default' }, () => row.currentVersion ? `当前 v${row.currentVersion}` : '未发布'),
    row.latestVersion && row.currentVersion !== row.latestVersion
      ? h('div', { class: 'flow-muted' }, `最新 v${row.latestVersion}`)
      : null,
  ])
}

function Actions({ row }) {
  return h('div', { class: 'flex items-center gap-8 justify-end' }, [
    h(NButton, {
      size: 'small',
      type: 'primary',
      secondary: true,
      loading: opening.value === row[fields.id],
      disabled: !!opening.value,
      onClick: () => design(row),
    }, () => '设计'),
    h(NButton, { size: 'small', onClick: () => detail(row) }, () => '版本'),
    h(NDropdown, {
      trigger: 'click',
      options: [{ label: '编辑信息', key: 'edit' }, { label: '删除', key: 'delete' }],
      onSelect: (key) => {
        if (key === 'edit')
          editor.value = row
        else
          remove(row)
      },
    }, () => h(NButton, {
      'aria-label': `${row[fields.name]}的更多操作`,
      'size': 'small',
      'quaternary': true,
    }, { icon: () => h('i', { class: 'i-lucide:ellipsis' }) })),
  ])
}

const columns = [
  { title: '名称 / 编码', key: fields.name, minWidth: 220, render: row => h(Identity, { row }) },
  { title: '分类', key: 'category', width: 164, ellipsis: { tooltip: true }, render: row => row.category || '—' },
  { title: '版本', key: 'currentVersion', width: 108, render: row => h(Versions, { row }) },
  { title: '描述', key: 'description', minWidth: 140, ellipsis: { tooltip: true }, render: row => row.description || '—' },
  { title: '更新时间', key: 'lastModifiedDate', width: 175, render: row => formatDateTime(row.lastModifiedDate) },
  { title: '操作', key: 'actions', width: 184, align: 'right', fixed: 'right', render: row => h(Actions, { row }) },
]
</script>

<style scoped>
.catalog :deep(.flow-body),
.listing {
  height: 100%;
}
.listing {
  min-height: 370px;
}
</style>
