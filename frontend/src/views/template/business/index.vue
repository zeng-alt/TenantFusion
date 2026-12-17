<template>
  <CommonPage title="业务管理">
    <template v-if="treeData.length" #action>
      <NButton type="primary" @click="createBusiness()">
        <template #icon>
          <i class="i-lucide:plus" aria-hidden="true" />
        </template>
        新增业务
      </NButton>
    </template>

    <NAlert v-if="treeError" type="error" class="mb-16">
      业务目录加载失败。
      <NButton text type="primary" class="ml-8" :disabled="loading" @click="loadTree()">
        重试
      </NButton>
    </NAlert>

    <div v-if="treeData.length" class="grid min-w-0 items-start gap-24 lg:grid-cols-[264px_minmax(0,1fr)] lg:gap-28">
      <BusinessTree
        :tree="treeData" :selected-id="selectedId" :loading="loading"
        @select="selectedId = $event" @refresh="refreshBusiness" @create-child="createBusiness"
        @edit="editBusiness" @remove="removeBusiness"
      />
      <BusinessFormPanel ref="formPanel" :business="current" @edit="editBusiness(current)" @refresh="loadTree()" />
    </div>

    <div v-else-if="loading" class="min-h-320 f-c-c">
      <NSpin />
    </div>

    <div v-else-if="!treeError" class="min-h-360 f-c-c">
      <NEmpty size="large" description="还没有业务">
        <template #icon>
          <i class="i-lucide:briefcase-business text-primary" aria-hidden="true" />
        </template>
        <template #extra>
          <NButton type="primary" @click="createBusiness()">
            <template #icon>
              <i class="i-lucide:plus" aria-hidden="true" />
            </template>
            新增业务
          </NButton>
        </template>
      </NEmpty>
    </div>

    <BusinessEditModal ref="editor" :tree="treeData" @refresh="loadTree" />
  </CommonPage>
</template>

<script setup>
import { NAlert, NButton, NEmpty, NSpin } from 'naive-ui'
import { computed, onMounted, ref } from 'vue'
import { CommonPage } from '@/components'
import api from './api'
import BusinessEditModal from './components/BusinessEditModal.vue'
import BusinessFormPanel from './components/BusinessFormPanel.vue'
import BusinessTree from './components/BusinessTree.vue'

defineOptions({ name: 'BusinessMgt' })

const treeData = ref([])
const selectedId = ref(null)
const loading = ref(false)
const treeError = ref(false)
const editor = ref(null)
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
  editor.value?.handleOpen({
    action: 'add',
    title: parent ? '新增下级业务' : '新增业务',
    row: { parentId: parent?.businessId ?? null },
  })
}

function editBusiness(row) {
  editor.value?.handleOpen({
    action: 'edit',
    title: '编辑业务',
    row,
  })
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
