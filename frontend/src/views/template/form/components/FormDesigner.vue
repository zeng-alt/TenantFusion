<template>
  <div class="h-full w-full flex flex-col">
    <DesignerHeader
      :title="form?.name || '未命名表单'" :code="form?.code"
      :version="versionNumber" :status="status" :saving="saving" :ready="ready"
      @close="handleClose" @save="handleSave" @publish="handleSaveAndPublish"
    />

    <div v-if="phase === 'loading'" class="flex flex-1 items-center justify-center">
      <NSpin />
    </div>
    <DesignerLoadError v-else-if="phase === 'error'" @retry="load" @close="handleClose" />
    <DesignerCanvas v-else>
      <BuilderProvider v-bind="formBuilderTheme" :config="formBuilderConfig">
        <FormBuilder v-model="definition" />
      </BuilderProvider>
    </DesignerCanvas>
  </div>
</template>

<script setup>
import { BuilderProvider, FormBuilder } from '@zeng-alt/formkit-form-builder'
import { NSpin } from 'naive-ui'
import { onMounted, ref } from 'vue'
import { useFormBuilderTheme } from '@/composables/useFormBuilderTheme'
import { randomInt } from '@/utils'
import DesignerCanvas from '../../components/DesignerCanvas.vue'
import DesignerHeader from '../../components/DesignerHeader.vue'
import DesignerLoadError from '../../components/DesignerLoadError.vue'
import { useDesignerDraft } from '../../useDesignerDraft'
import api from '../api'
import { createFormBuilderConfig } from '../formBuilderConfig'

defineOptions({ name: 'FormDesigner' })

const props = defineProps({
  template: {
    type: Object,
    default: null,
  },
})

const emit = defineEmits(['close', 'saved'])

const DEFAULT_DEFINITION = {
  version: 1,
  id: `form_${randomInt()}`,
  name: '未命名表单',
  settings: { labelAlign: 'top', labelWidth: 80 },
  root: {
    id: 'root',
    type: 'group',
    category: 'container',
    renderAs: 'cmp',
    name: 'form',
    children: [
      {
        id: 'f-name',
        type: 'text',
        category: 'field',
        renderAs: 'cmp',
        name: 'name',
        label: '名称',
        layout: { colspan: 12 },
        validation: [{ rule: 'required', message: '名称为必填项' }],
      },
    ],
  },
}

function deepClone(value) {
  return value ? JSON.parse(JSON.stringify(value)) : value
}

const saving = ref(null)

const form = ref(props.template)

/** 无版本数据时，用表单模板自身的 name/code/版本号 填充默认定义 */
function createDefaultDefinition() {
  const f = form.value || {}
  return {
    ...deepClone(DEFAULT_DEFINITION),
    id: f.code || DEFAULT_DEFINITION.id,
    name: f.name || DEFAULT_DEFINITION.name,
    version: f.latestVersion || DEFAULT_DEFINITION.version,
  }
}

const { draft: definition, versionNumber, status, phase, ready, load } = useDesignerDraft({
  versionId: props.template?.versionId,
  field: 'definition',
  readVersion: api.versionDetail,
  createDefault: createDefaultDefinition,
})

const formBuilderConfig = createFormBuilderConfig()
const formBuilderTheme = useFormBuilderTheme()

onMounted(load)

function handleClose() {
  emit('close')
}

async function doSave(publish) {
  if (!ready.value || saving.value)
    return
  saving.value = publish ? 'publish' : 'draft'
  try {
    const version = await persist(form.value?.formTemplateId, publish)
    versionNumber.value = version.version
    status.value = version.status
    onPersisted(publish)
  }
  catch (error) {
    console.error(error)
    $message.error(`${publish ? '保存并发布' : '保存'}失败: ${error?.message || error}`)
  }
  finally {
    saving.value = null
  }
}

/** 统一入口：单个接口原子完成「保存」或「保存并发布」，新建 (id=0) 与编辑共用 */
async function persist(id, publish) {
  const action = publish ? api.publishDraft : api.saveDraft
  const { data } = await action(id, { definition: definition.value })
  return data
}

function onPersisted(publish) {
  if (publish) {
    emit('saved')
    $message.success('保存并发布成功')
  }
  else {
    $message.success('保存成功')
  }
}

function handleSave() {
  doSave(false)
}

function handleSaveAndPublish() {
  doSave(true)
}
</script>
