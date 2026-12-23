<template>
  <div class="relative h-full w-full flex flex-col">
    <DesignerHeader
      :title="workflow?.workflowName || '新建流程'" :code="workflow?.workflowKey" process
      :version="versionNumber" :status="status" :saving="saving" :ready="ready"
      @close="handleClose" @save="handleSave" @publish="handleSaveAndPublish"
    >
      <AssigneeHelp />
    </DesignerHeader>

    <div v-if="phase === 'loading'" class="flex flex-1 items-center justify-center">
      <NSpin />
    </div>
    <DesignerLoadError v-else-if="phase === 'error'" @retry="load" @close="handleClose" />
    <DesignerCanvas v-else process>
      <BpmnModelerProcess
        ref="$bpmnRef"
        :xml="xml"
        :theme="isDark ? 'dark' : 'light'"
        size="small"
        :on-search-users="onSearchUsers"
        :on-search-user-groups="onSearchUserGroups"
        :on-search-java-classes="onSearchJavaClasses"
        :on-search-delegate-expressions="onSearchDelegateExpressions"
        :on-search-external-topics="onSearchExternalTopics"
        :on-fetch-process-list="onFetchProcessList"
        :on-search-decision-refs="onSearchDecisionRefs"
        :on-search-form-refs="onSearchFormRefs"
        :on-search-form-keys="onSearchFormKeys"
      />
    </DesignerCanvas>
  </div>
</template>

<script setup>
import { useDark } from '@vueuse/core'
import { NSpin } from 'naive-ui'
import { onMounted, ref } from 'vue'
import { BpmnModelerProcess } from '@/components/workflow/camunda/modeler'
import flowApi from '@/views/my-flow/api'
import { splitOptions, versionOptions } from '@/views/my-flow/approval'
import DesignerCanvas from '../../components/DesignerCanvas.vue'
import DesignerHeader from '../../components/DesignerHeader.vue'
import DesignerLoadError from '../../components/DesignerLoadError.vue'
import { useDesignerDraft } from '../../useDesignerDraft'
import api, { defaultBpmnXml } from '../api'
import AssigneeHelp from './AssigneeHelp.vue'

defineOptions({ name: 'ProcessDesigner' })

const props = defineProps({
  template: {
    type: Object,
    default: null,
  },
})

const emit = defineEmits(['close', 'saved'])

const $bpmnRef = ref()
const isDark = useDark()
const saving = ref(null)
const workflow = ref(props.template)
const { draft: xml, versionNumber, status, phase, ready, load } = useDesignerDraft({
  versionId: props.template?.id,
  field: 'bpmnXml',
  readVersion: api.versionDetail,
  createDefault: () => defaultBpmnXml(workflow.value?.workflowKey, workflow.value?.workflowName, workflow.value?.version),
})

onMounted(load)

let catalog

async function options(type, name) {
  catalog ??= flowApi.catalog().catch((error) => {
    catalog = undefined
    throw error
  })
  const { data } = await catalog
  const rows = versionOptions(data[type] || [])
  return splitOptions(rows, name, 1, rows.length).data
}

async function onSearchUsers(name, pageNo = 1, pageSize = 20) {
  const { data } = await flowApi.directory()
  const dynamic = [
    { label: '发起人本人', value: `\${initiator}` },
    { label: '发起人直属领导', value: `\${__wfManager}` },
    { label: '发起人部门负责人', value: `\${__wfDepartmentLeader}` },
  ]
  return splitOptions([...dynamic, ...data], name, pageNo, pageSize)
}

async function onSearchUserGroups(name) {
  const [roles, departments] = await Promise.all([flowApi.directory('roles'), flowApi.directory('departments')])
  const groups = [
    ...roles.data.map(row => ({ ...row, label: `角色 · ${row.label}` })),
    ...departments.data.map(row => ({ ...row, label: `部门 · ${row.label}` })),
  ]
  return splitOptions(groups, name, 1, groups.length).data
}

const onSearchJavaClasses = name => options('classes', name)
async function onSearchDelegateExpressions(name) {
  return (await options('delegates', name)).map(row => ({ ...row, value: `\${${row.value}}` }))
}
const onSearchExternalTopics = name => options('topics', name)
const onFetchProcessList = () => options('processes')
const onSearchDecisionRefs = name => options('decisions', name)
const onSearchFormRefs = name => options('forms', name)
const onSearchFormKeys = name => options('keys', name)

function handleClose() {
  emit('close')
}

async function saveDraft() {
  const { xml } = await $bpmnRef.value?.getProcessInfo() || {}
  if (!xml)
    throw new Error('未能获取当前流程 XML')
  const { data } = await api.saveDraft(workflow.value?.workflowId, { bpmnXml: xml })
  return data
}

async function handleSave() {
  if (!ready.value || saving.value)
    return
  saving.value = 'draft'
  try {
    const draft = await saveDraft()
    versionNumber.value = draft.version
    status.value = draft.status
    $message.success('保存成功')
  }
  catch (error) {
    console.error(error)
    $message.error(`保存失败: ${error?.message || error}`)
  }
  finally {
    saving.value = null
  }
}

async function handleSaveAndPublish() {
  if (!ready.value || saving.value)
    return
  const result = await $bpmnRef.value?.validate()
  if (result?.errors > 0) {
    $message.error(`流程校验未通过：${result.errors} 个错误，${result.warnings} 个警告，请先修复后再发布`)
    return
  }
  saving.value = 'publish'
  try {
    const { xml } = await $bpmnRef.value?.getProcessInfo() || {}
    if (!xml)
      throw new Error('未能获取当前流程 XML')
    await api.saveAndPublish(workflow.value?.workflowId, { bpmnXml: xml })
    $message.success('保存并发布成功')
    emit('saved')
  }
  catch (error) {
    console.error(error)
    $message.error(`保存并发布失败: ${error?.message || error}`)
  }
  finally {
    saving.value = null
  }
}
</script>
