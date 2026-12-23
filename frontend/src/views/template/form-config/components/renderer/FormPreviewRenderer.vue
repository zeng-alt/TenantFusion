<template>
  <div>
    <div v-if="!disabled" class="mb-16 flex flex-wrap items-center gap-10">
      <span class="flex-1 text-13 opacity-70">{{ fieldCount }} 个字段 · 试填内容不会保存</span>
      <span v-if="hasErrors" class="text-error text-12">请检查标红字段</span>
      <NButton size="small" @click="reset">
        重置
      </NButton>
      <NButton size="small" type="primary" @click="handleValidate">
        校验
      </NButton>
    </div>
    <FormRenderer
      :fields="fields" mode="preview" :values="values" :errors="errors" :disabled="disabled" empty-centered
      :empty-description="fields.length ? '字段已隐藏或不满足显示条件' : '当前版本还没有字段，请在设计器中添加并保存'"
      :label-placement="labelPlacement" :label-width="labelWidth" :label-align="labelAlign" :size="size"
      @update:field-value="handleFieldValue" @add-row="handleAddRow" @remove-row="handleRemoveRow"
    />
  </div>
</template>

<script setup>
import { NButton } from 'naive-ui'
import { computed, reactive, ref, watch } from 'vue'
import FormRenderer from './FormRenderer.vue'
import { fieldValueKey } from './helpers'
import { collectErrors } from './validation'

defineOptions({ name: 'FormPreviewRenderer' })

const props = defineProps({
  disabled: Boolean,
  fields: { type: Array, default: () => [] },
  /** 表单级标签配置 */
  labelPlacement: { type: String, default: 'left' },
  labelWidth: { type: Number, default: 90 },
  labelAlign: { type: String, default: 'right' },
  /** 表单级控件尺寸 */
  size: { type: String, default: 'medium' },
})

/** 预览表单值 */
const values = reactive({})

const validating = ref(false)
const errors = computed(() => validating.value ? collectErrors(props.fields, values) : {})

const hasErrors = computed(() => Object.keys(errors.value).length > 0)

const fieldCount = computed(() => countFields(props.fields))

watch(() => props.fields, reset, { immediate: true })

/** 依据字段默认值填充预览值（LIST 创建行数组，OBJECT 子字段平铺） */
function initValues(list, target) {
  for (const field of list || []) {
    if (field.hidden)
      continue
    const key = fieldValueKey(field)
    if (field.fieldType === 'LIST') {
      if (key)
        target[key] = [buildRow(field)]
    }
    else if (field.children?.length) {
      initValues(field.children, target)
    }
    else if (key) {
      target[key] = field.defaultValue ?? null
    }
  }
  return target
}

/** 构建一条 LIST 行（子字段默认值，嵌套 LIST 再生成行数组） */
function buildRow(listField) {
  const row = {}
  for (const child of listField.children || []) {
    if (child.hidden)
      continue
    const key = fieldValueKey(child)
    if (child.fieldType === 'LIST') {
      if (key)
        row[key] = [buildRow(child)]
    }
    else if (key) {
      row[key] = child.defaultValue ?? null
    }
  }
  return row
}

function reset() {
  validating.value = false
  Object.keys(values).forEach((key) => {
    delete values[key]
  })
  initValues(props.fields, values)
}

/** 写入预览表单值 */
function handleFieldValue({ field, value }) {
  const key = fieldValueKey(field)
  if (key)
    values[key] = value
}

/** LIST 新增一行（向下追加） */
function handleAddRow(field) {
  const key = fieldValueKey(field)
  if (!key)
    return
  if (!Array.isArray(values[key]))
    values[key] = []
  values[key].push(buildRow(field))
}

/** LIST 删除一行 */
function handleRemoveRow(field, index) {
  const key = fieldValueKey(field)
  const rows = values[key]
  if (!Array.isArray(rows))
    return
  rows.splice(index, 1)
}

function handleValidate() {
  validating.value = true
  if (hasErrors.value)
    $message.error('校验未通过，请检查标红字段')
  else
    $message.success('校验通过')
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
</script>
