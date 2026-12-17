<template>
  <div class="form-config-designer h-full w-full flex flex-col auto-bg">
    <header class="flex shrink-0 flex-wrap items-center justify-between gap-10 border-b border-light_border px-12 py-10 dark:border-dark_border md:px-18">
      <div class="min-w-0 flex flex-wrap items-center gap-8">
        <NButton
          type="primary" text size="small" title="返回" aria-label="返回"
          @click="emit('close')"
        >
          <template #icon>
            <i class="i-fe:arrow-left text-17" aria-hidden="true" />
          </template>
        </NButton>
        <h1 class="m-0 max-w-full break-words text-16 font-semibold">
          {{ formSettings.name }}
        </h1>
        <code v-if="formSettings.code" class="max-w-full break-all text-12 opacity-65">
          {{ formSettings.code }}
        </code>
        <NTag v-if="version" size="small" :bordered="false" :type="statusMeta.type">
          v{{ version.version }} · {{ statusMeta.text }}
        </NTag>
      </div>

      <div class="flex flex-wrap items-center gap-8">
        <NButton size="small" :disabled="loading || !fields.length" @click="showPreview = true">
          <template #icon>
            <i class="i-fe:eye" aria-hidden="true" />
          </template>
          预览
        </NButton>
        <NButton
          size="small" type="primary" secondary :loading="saving === 'draft'"
          :disabled="loading || !!loadError || saving === 'publish'" @click="save('draft')"
        >
          保存草稿
        </NButton>
        <NButton
          size="small" type="primary" :loading="saving === 'publish'"
          :disabled="loading || !!loadError || saving === 'draft'" @click="save('publish')"
        >
          保存并发布
        </NButton>
      </div>
    </header>

    <div v-if="compactLayout" class="shrink-0 px-12 pt-10">
      <NRadioGroup v-model:value="activePanel" size="small" aria-label="设计器面板">
        <NRadioButton value="library">
          字段库
        </NRadioButton>
        <NRadioButton value="canvas">
          表单字段
        </NRadioButton>
        <NRadioButton value="properties">
          {{ selectedField ? '字段属性' : '表单设置' }}
        </NRadioButton>
      </NRadioGroup>
    </div>

    <div class="grid grid-cols-1 min-h-0 flex-1 gap-12 p-12 lg:grid-cols-[224px_minmax(0,1fr)_minmax(280px,340px)]">
      <aside
        v-show="!compactLayout || activePanel === 'library'"
        class="min-h-0 min-w-0 flex flex-col overflow-hidden card-border rounded-8"
        aria-labelledby="form-field-library"
      >
        <div class="shrink-0 px-12 pb-10 pt-12">
          <h2 id="form-field-library" class="mb-10 mt-0 text-14 font-semibold">
            字段库
          </h2>
          <NInput
            v-model:value="typeSearch" size="small" clearable placeholder="搜索字段类型"
            :input-props="{ 'aria-label': '搜索字段类型' }"
          >
            <template #prefix>
              <i class="i-fe:search text-14" aria-hidden="true" />
            </template>
          </NInput>
        </div>

        <NScrollbar class="min-h-0 flex-1">
          <div class="px-12 pb-12">
            <div v-if="filteredTypeGroups.length" class="flex flex-col gap-14">
              <section v-for="[group, types] in filteredTypeGroups" :key="group">
                <h3 class="mb-6 mt-0 text-12 font-medium opacity-75">
                  {{ group }}
                </h3>
                <div class="grid grid-cols-2 gap-6">
                  <NButton
                    v-for="type in types" :key="type"
                    block size="small" class="min-h-32 min-w-0 !h-auto !justify-start !px-6 !py-4"
                    :disabled="loading || !!loadError" @click="addField(type)"
                  >
                    <template #icon>
                      <i :class="FIELD_TYPE_META[type].icon" class="text-15 text-primary" aria-hidden="true" />
                    </template>
                    <span class="min-w-0 whitespace-normal break-words text-left leading-snug">
                      {{ FIELD_TYPE_META[type].label }}
                    </span>
                  </NButton>
                </div>
              </section>
            </div>
            <NEmpty v-else size="small" description="未找到匹配的字段类型" class="py-24" />
          </div>
        </NScrollbar>
      </aside>

      <section
        v-show="!compactLayout || activePanel === 'canvas'" ref="canvasPanel"
        class="min-h-0 min-w-0 flex flex-col overflow-hidden card-border rounded-8"
        aria-labelledby="form-canvas-heading"
      >
        <div class="flex shrink-0 flex-wrap items-center justify-between gap-8 border-b border-light_border px-14 py-10 dark:border-dark_border">
          <div class="flex items-center gap-8">
            <h2 id="form-canvas-heading" class="m-0 text-14 font-semibold">
              表单字段
            </h2>
            <span class="text-12 opacity-70">{{ fieldCount }} 个</span>
          </div>
          <NButton v-if="structureErrors.size" size="small" text type="error" @click="focusFirstInvalid">
            {{ structureErrors.size }} 个字段待完善
          </NButton>
          <span v-else-if="insertionTarget" class="text-12 opacity-75">
            添加至 {{ insertionTarget }}
          </span>
        </div>

        <div class="min-h-0 flex-1">
          <NAlert v-if="loadError" type="error" class="m-12">
            表单加载失败。
            <NButton text type="primary" class="ml-8" @click="load">
              重试
            </NButton>
          </NAlert>
          <div v-else-if="loading" class="h-full f-c-c">
            <NSpin size="small" />
          </div>
          <FormCanvasRenderer
            v-else
            :fields="fields" :selected-field="selectedField" :values="designValues"
            :label-placement="formSettings.labelPlacement" :label-width="formSettings.labelWidth"
            :label-align="formSettings.labelAlign" :size="formSettings.formSize"
            :structure-errors="structureErrors"
            @select="selectField" @deselect="selectedField = null" @delete="handleDeleteField"
            @move="handleMoveField" @add="addField" @update:field-value="handleFieldValue"
          />
        </div>
      </section>

      <aside
        v-show="!compactLayout || activePanel === 'properties'"
        class="min-h-0 min-w-0 overflow-hidden card-border rounded-8"
        aria-label="表单设置与字段属性"
      >
        <FieldEditor
          v-if="selectedField" ref="fieldEditor" :key="selectedField.fieldId ?? selectedField._key"
          :field="selectedField"
          :siblings="siblingFields(selectedField)" :errors="structureErrors.get(selectedField)"
          @settings="selectedField = null"
        />
        <FormSettingsEditor v-else v-model="formSettings" />
      </aside>
    </div>

    <FormPreviewRenderer
      v-model:show="showPreview" :title="formSettings.name" :fields="fields"
      :label-placement="formSettings.labelPlacement" :label-width="formSettings.labelWidth"
      :label-align="formSettings.labelAlign" :size="formSettings.formSize"
    />
  </div>
</template>

<script setup>
import { useMediaQuery } from '@vueuse/core'
import {
  NAlert,
  NButton,
  NEmpty,
  NInput,
  NRadioButton,
  NRadioGroup,
  NScrollbar,
  NSpin,
  NTag,
} from 'naive-ui'
import { computed, nextTick, onMounted, reactive, ref } from 'vue'
import api from '../api'
import { createField, FIELD_TYPE_META, isComposite } from '../constants'
import FieldEditor from './FieldEditor.vue'
import FormSettingsEditor from './FormSettingsEditor.vue'
import FormCanvasRenderer from './renderer/FormCanvasRenderer.vue'
import FormPreviewRenderer from './renderer/FormPreviewRenderer.vue'
import { fieldValueKey } from './renderer/helpers'
import { collectStructureErrors } from './renderer/validation'

defineOptions({ name: 'FormConfigDesigner' })

const props = defineProps({
  /** 模板信息 { formConfigId, versionId, code, name } */
  template: {
    type: Object,
    default: () => ({}),
  },
})

const emit = defineEmits(['close', 'saved'])

/** 表单级设置（名称、编码、标签布局、尺寸） */
const formSettings = ref({
  name: props.template.name || '未命名表单',
  code: props.template.code || '',
  labelWidth: 90,
  labelPlacement: 'left',
  labelAlign: 'right',
  formSize: 'medium',
})
const version = ref(null)
const fields = ref([])
const selectedField = ref(null)
const saving = ref(null)
const loading = ref(Boolean(props.template.versionId))
const loadError = ref(false)
const showPreview = ref(false)
const formConfigId = ref(props.template.formConfigId)
const typeSearch = ref('')
const compactLayout = useMediaQuery('(max-width: 1023px)')
const activePanel = ref('canvas')
const canvasPanel = ref(null)
const fieldEditor = ref(null)

/** 设计态画布输入值（仅用于画布交互，不随保存提交） */
const designValues = reactive({})

/** 搜索过滤后的类型分组 */
const filteredTypeGroups = computed(() => {
  const keyword = typeSearch.value.trim().toLowerCase()
  const typesByGroup = {}
  for (const [type, meta] of Object.entries(FIELD_TYPE_META)) {
    if (!meta.label.toLowerCase().includes(keyword) && !type.toLowerCase().includes(keyword))
      continue
    const types = (typesByGroup[meta.group] ??= [])
    types.push(type)
  }
  return Object.entries(typesByGroup)
})

const fieldCount = computed(() => countFields(fields.value))
const insertionTarget = computed(() => {
  const field = selectedField.value
  return isComposite(field?.fieldType) ? field.fieldLabel || FIELD_TYPE_META[field.fieldType].label : ''
})

/** 字段结构校验错误映射：field -> 错误数组（用于画布红框 + 保存拦截） */
const structureErrors = computed(() => collectStructureErrors(fields.value))

const statusMeta = computed(() => {
  const s = version.value?.status
  if (s === 'PUBLISHED')
    return { type: 'success', text: '已发布' }
  if (s === 'OFFLINE')
    return { type: 'default', text: '已下线' }
  return { type: 'warning', text: '草稿' }
})

onMounted(load)

async function load() {
  if (!props.template.versionId) {
    version.value = null
    return
  }
  loading.value = true
  loadError.value = false
  try {
    const { data } = await api.versionDetail(props.template.versionId)
    version.value = data
    formSettings.value = {
      name: props.template.name || '未命名表单',
      code: props.template.code || '',
      labelWidth: data.labelWidth ?? 90,
      labelPlacement: data.labelPlacement || 'left',
      labelAlign: data.labelAlign || 'right',
      formSize: data.formSize || 'medium',
    }
    formConfigId.value = data.formConfigId
    fields.value = normalizeFields(data.fields || [])
  }
  catch (error) {
    console.error(error)
    loadError.value = true
  }
  finally {
    loading.value = false
  }
}

/** 将后端返回的字段规范化为可编辑结构 */
function normalizeFields(list) {
  return (list || []).map(f => ({
    fieldId: f.fieldId,
    parentFieldId: f.parentFieldId,
    fieldKey: f.fieldKey || '',
    fieldLabel: f.fieldLabel || '',
    fieldType: f.fieldType,
    defaultValue: f.defaultValue ?? null,
    placeholder: f.placeholder || '',
    helpText: f.helpText || '',
    sortOrder: f.sortOrder ?? 0,
    colSpan: f.colSpan ?? 24,
    required: !!f.required,
    readonly: !!f.readonly,
    hidden: !!f.hidden,
    validationRules: f.validationRules || null,
    visibilityCondition: f.visibilityCondition || null,
    fieldProps: f.fieldProps || null,
    options: f.options || null,
    children: f.children ? normalizeFields(f.children) : null,
  }))
}

function siblingFields(field) {
  if (!field)
    return []
  const map = new Map()
  function walk(list) {
    for (const f of list || []) {
      if (f.fieldKey)
        map.set(f.fieldKey, { fieldKey: f.fieldKey, fieldLabel: f.fieldLabel || f.fieldKey })
      if (f.children?.length)
        walk(f.children)
    }
  }
  walk(fields.value)
  return [...map.values()]
}

/** 点击字段库添加字段：若选中了复合字段则加入其内部，否则加入顶层 */
function addField(type) {
  const parent = isComposite(selectedField.value?.fieldType) ? selectedField.value : null
  if (parent?.fieldType === 'LIST' && parent.children?.length) {
    $message.warning('列表最多只能包含一个字段')
    return
  }
  const siblings = parent ? (parent.children ??= []) : fields.value
  const field = createField(type, siblings.length)
  field._key = `${type}_${Date.now()}_${Math.random().toString(36).slice(2, 6)}`
  field.parentFieldId = parent?.fieldId ?? null
  siblings.push(field)
  focusField(field)
}

function selectField(field) {
  selectedField.value = field
  activePanel.value = 'properties'
}

async function focusField(field) {
  selectField(field)
  await nextTick()
  if (!compactLayout.value)
    canvasPanel.value?.querySelector('[data-selected-field]')?.scrollIntoView({ block: 'nearest' })
  fieldEditor.value?.focusBasics()
}

function focusFirstInvalid() {
  const first = structureErrors.value.keys().next().value
  if (first)
    return focusField(first)
}

function handleDeleteField(field) {
  const remove = (list) => {
    const idx = list.findIndex(f => f === field || (field.fieldId && f.fieldId === field.fieldId))
    if (idx >= 0) {
      list.splice(idx, 1)
      if (selectedField.value === field)
        selectedField.value = null
      return true
    }
    for (const item of list) {
      if (item.children?.length && remove(item.children))
        return true
    }
    return false
  }
  remove(fields.value)
}

/** 在兄弟字段列表中上移/下移 */
function handleMoveField(field, direction) {
  const move = (list) => {
    const idx = list.findIndex(f => f === field || (field.fieldId && f.fieldId === field.fieldId))
    if (idx < 0) {
      for (const item of list) {
        if (item.children?.length && move(item.children))
          return true
      }
      return false
    }
    const target = idx + direction
    if (target < 0 || target >= list.length)
      return false
    const [item] = list.splice(idx, 1)
    list.splice(target, 0, item)
    list.forEach((f, i) => {
      f.sortOrder = i
    })
    return true
  }
  move(fields.value)
}

/** 画布输入值写入设计态容器 */
function handleFieldValue({ field, value }) {
  const key = fieldValueKey(field)
  if (key)
    designValues[key] = value
}

function countFields(list) {
  let count = 0
  for (const f of list || []) {
    count += 1
    if (f.children?.length)
      count += countFields(f.children)
  }
  return count
}

async function save(mode) {
  if (saving.value || loading.value || loadError.value)
    return
  if (!formSettings.value.name || !formSettings.value.code) {
    $message.warning('表单名称和编码不能为空')
    return
  }
  if (structureErrors.value.size > 0) {
    await focusFirstInvalid()
    $message.error(`请完善 ${structureErrors.value.size} 个字段后再保存`)
    return
  }
  const payload = {
    fields: sanitizeFields(fields.value),
    labelWidth: formSettings.value.labelWidth,
    labelPlacement: formSettings.value.labelPlacement,
    labelAlign: formSettings.value.labelAlign,
    formSize: formSettings.value.formSize,
  }
  saving.value = mode
  try {
    // 表单名称变更同步到主表
    if (formConfigId.value && formSettings.value.name !== props.template.name)
      await api.update({ formConfigId: formConfigId.value, name: formSettings.value.name })
    const fn = mode === 'publish' ? api.publishDraft : api.saveDraft
    const { data } = await fn(formConfigId.value, payload)
    formConfigId.value = data.formConfigId
    $message.success(mode === 'publish' ? '保存并发布成功' : '保存成功')
    emit('saved', { formConfigId: data.formConfigId, versionId: data.versionId })
  }
  catch (error) {
    console.error(error)
    $message.error(mode === 'publish' ? '保存并发布失败' : '保存失败')
  }
  finally {
    saving.value = null
  }
}

/** 提交前清理客户端临时 key */
function sanitizeFields(list) {
  return (list || []).map(({ _key, ...f }) => ({
    ...f,
    options: f.options || null,
    children: f.children?.length ? sanitizeFields(f.children) : null,
  }))
}
</script>
