<template>
  <FlowPage>
    <template #bar>
      <h3 class="flow-grow">
        业务管理
      </h3>
      <NButton v-if="!editor && !binding" type="primary" :disabled="loading || treeError" @click="createBusiness()">
        <i class="i-lucide:plus mr-6" />新增业务
      </NButton>
    </template>
    <NAlert v-if="treeError" type="error" class="mb-16">
      业务目录加载失败
      <NButton text type="primary" class="ml-8" :disabled="loading" @click="loadTree()">
        重试
      </NButton>
    </NAlert>
    <BusinessEditor
      v-if="editor" class="mx-auto max-w-860" :tree="treeData" :row="editor"
      @saved="afterSave" @cancel="editor = null"
    />
    <TemplateEditor
      v-else-if="binding" kind="form-config" :title="`新建配置表单并关联到「${current.name}」`"
      :persist="row => api.createAndBindFormConfig(current.businessId, row)" @cancel="binding = false" @saved="afterSave"
    />
    <div v-show="!editor && !binding">
      <div v-if="treeData.length" class="business-workspace">
        <BusinessTree
          class="flow-card" :tree="treeData" :selected-id="selectedId" :loading="loading"
          @select="selectedId = $event" @refresh="refreshBusiness" @create-child="createBusiness"
          @edit="editor = $event" @remove="removeBusiness"
        />
        <BusinessFormPanel ref="formPanel" :business="current" @edit="editor = current" @bind="binding = true" />
      </div>
      <div v-else-if="loading" class="min-h-320 f-c-c">
        <NSpin />
      </div>
      <NEmpty v-else-if="!treeError" class="flow-card py-40" description="暂无业务，点击「新增业务」创建目录" />
    </div>
  </FlowPage>
</template>

<script setup>
import { NAlert, NButton, NEmpty, NSpin } from 'naive-ui'
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import FlowPage from '@/views/my-flow/components/FlowPage.vue'
import TemplateEditor from '../components/TemplateEditor.vue'
import api from './api'
import BusinessEditor from './components/BusinessEditor.vue'
import BusinessFormPanel from './components/BusinessFormPanel.vue'
import BusinessTree from './components/BusinessTree.vue'

defineOptions({ name: 'BusinessMgt' })

const treeData = ref([])
const selectedId = ref(useRouter().options.history.state.templateContext?.businessId ?? null)
const loading = ref(false)
const treeError = ref(false)
const editor = ref(null)
const binding = ref(false)
const formPanel = ref(null)
const current = computed(() => findById(treeData.value, selectedId.value))

onMounted(() => loadTree())

async function loadTree(preferredId = selectedId.value) {
  if (loading.value)
    return
  loading.value = true
  treeError.value = false
  try {
    const { data } = await api.tree()
    treeData.value = data ?? []
    selectedId.value = findById(treeData.value, preferredId)?.businessId ?? treeData.value[0]?.businessId ?? null
  }
  catch {
    treeError.value = true
  }
  finally {
    loading.value = false
  }
}

async function refreshBusiness() {
  const formConfigId = current.value?.formConfigId
  await loadTree()
  if (formConfigId && current.value?.formConfigId === formConfigId)
    await formPanel.value?.refresh()
}

function findById(list, id) {
  if (id == null)
    return null
  for (const item of list ?? []) {
    if (String(item.businessId) === String(id))
      return item
    const found = findById(item.children, id)
    if (found)
      return found
  }
  return null
}

function createBusiness(parent) {
  editor.value = { parentId: parent?.businessId ?? null }
}

function afterSave(id) {
  editor.value = null
  binding.value = false
  loadTree(id)
}

function removeBusiness(row) {
  $dialog.warning({
    title: '删除业务',
    content: `确认删除“${row.name}”？`,
    positiveText: '删除',
    negativeText: '取消',
    async onPositiveClick() {
      try {
        await api.delete(row.businessId)
        $message.success('业务已删除')
        await loadTree()
      }
      catch {
        return false
      }
    },
  })
}
</script>

<style scoped>
.business-workspace {
  display: grid;
  grid-template-columns: clamp(260px, 24%, 340px) minmax(0, 1fr);
  gap: 16px;
  align-items: start;
}
@container flow (max-width: 840px) {
  .business-workspace {
    grid-template-columns: minmax(0, 1fr);
  }
}
</style>
