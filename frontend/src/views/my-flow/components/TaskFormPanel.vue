<template>
  <FormRenderer
    v-if="form.definition"
    ref="renderer" v-bind="theme" v-model="values" :config="config" :disabled="disabled"
    :definition="form.definition" :http="request" :actions="false" label-position="top"
  />
  <component
    :is="external" v-else-if="external" ref="renderer"
    v-model="values" :task-id="form.taskId" :disabled="disabled"
  />
  <div v-else-if="fields.length" class="flow-stack">
    <label v-for="field in fields" :key="field.id" class="flow-stack">
      {{ field.label || field.id }}
      <NSelect
        v-if="field.type === 'enum'" v-model:value="values[field.id]" :disabled="disabled || field.readOnly"
        :options="field.values || field.enumValues" label-field="name" value-field="id" clearable
      />
      <NInputNumber v-else-if="field.type === 'long'" v-model:value="values[field.id]" :precision="0" :disabled="disabled || field.readOnly" />
      <NSwitch v-else-if="field.type === 'boolean'" v-model:value="values[field.id]" :disabled="disabled || field.readOnly" />
      <NDatePicker
        v-else-if="field.type === 'date'" v-model:formatted-value="values[field.id]" clearable
        :value-format="field.datePattern || 'yyyy-MM-dd'" :disabled="disabled || field.readOnly"
      />
      <NInput v-else v-model:value="values[field.id]" :disabled="disabled || field.readOnly" />
    </label>
  </div>
  <NAlert v-else type="warning">
    无法加载表单，请检查表单配置。
  </NAlert>
</template>

<script setup>
import { FormRenderer } from '@zeng-alt/formkit-form-builder/renderer'
import { NAlert, NDatePicker, NInput, NInputNumber, NSelect, NSwitch } from 'naive-ui'
import { defineAsyncComponent, ref } from 'vue'
import { useFormBuilderTheme } from '@/composables/useFormBuilderTheme'
import { request } from '@/utils'
import { createFormBuilderConfig } from '@/views/template/form/formBuilderConfig'

const props = defineProps({ form: { type: Object, required: true }, disabled: Boolean })
const values = defineModel({ type: Object, required: true })
const config = createFormBuilderConfig()
const theme = useFormBuilderTheme()
const renderer = ref(null)
const modules = import.meta.glob('/src/views/**/*.vue')
const key = props.form.formKey
const loader = key && modules[key.startsWith('/') ? key : `/src/views/${key}`]
const external = loader && defineAsyncComponent(loader)
const fields = Array.isArray(props.form.fields) ? props.form.fields : []

for (const field of fields) {
  if (values.value[field.id] != null)
    continue
  const initial = field.defaultValue
  if (field.type === 'boolean')
    values.value[field.id] = String(initial) === 'true'
  else if (initial != null && initial !== '')
    values.value[field.id] = field.type === 'long' ? Number(initial) : initial
}

async function getFormValues() {
  if (!renderer.value && !fields.length)
    throw new Error('表单尚未加载完成')
  if (await renderer.value?.validate?.() === false)
    throw new Error('请完善当前表单的必填项')
  for (const field of fields) {
    const value = values.value[field.id]
    if (field.required && (value == null || value === ''))
      throw new Error(`请填写${field.label || field.id}`)
  }
  return renderer.value?.getData?.() ?? values.value
}

defineExpose({ getFormValues })
</script>
