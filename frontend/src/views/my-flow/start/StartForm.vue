<template>
  <div class="application flow-stack">
    <div class="flow-row flow-card">
      <span class="flow-icon"><i class="i-carbon:document-add" /></span>
      <div class="flow-grow">
        <h2>{{ workflow.workflowName || workflow.workflowKey }}</h2>
        <div class="flow-muted">
          {{ business?.name || workflow.category }} · {{ businessKey || '自动生成业务编号' }}
        </div>
      </div>
      <NTag v-if="draft" type="info" :bordered="false">
        草稿
      </NTag>
    </div>
    <NAlert v-if="failure" type="warning">
      {{ failure }} <NButton text @click="load">
        重新加载
      </NButton>
    </NAlert>
    <NSpin v-else :show="busy">
      <div class="flow-stack">
        <section class="flow-card flow-stack">
          <h3>申请信息</h3>
          <NAlert v-if="Object.keys(errors).length" type="warning">
            {{ Object.values(errors).join('，') }}
          </NAlert>
          <FormRenderer
            v-if="config.fields?.length"
            :key="config.versionId" :fields="config.fields" mode="preview" :values="values" :errors="errors"
            :label-placement="config.labelPlacement || 'top'" :label-width="config.labelWidth || 90"
            :label-align="config.labelPlacement === 'left' ? config.labelAlign || 'right' : 'left'" :size="config.formSize || 'medium'"
            @update:field-value="({ field, value }) => values[fieldValueKey(field)] = value"
            @add-row="field => values[fieldValueKey(field)].push(defaults(field.children))"
            @remove-row="(field, index) => values[fieldValueKey(field)].splice(index, 1)"
          />
          <span v-else-if="!busy" class="flow-muted">该流程无需填写申请表，可直接提交。</span>
        </section>
        <details class="flow-card">
          <summary>高级选项 <span class="flow-muted ml-8">版本、业务编号与自定义属性</span></summary>
          <div class="flow-stack mt-18">
            <div class="versions">
              <label>流程版本<NSelect v-model:value="workflowVersion" :options="workflowOptions" :disabled="busy" /></label>
              <label v-if="forms.length">表单版本<NSelect :value="formVersion" :options="formOptions" :disabled="busy" @update:value="changeVersion" /></label>
            </div>
            <label>业务编号
              <NInputGroup>
                <NInput v-model:value="businessKey" placeholder="留空自动生成" clearable />
                <NButton @click="generate">重新生成</NButton>
              </NInputGroup>
            </label>
            <CustomAttrsBuilder v-model="attrs" />
          </div>
        </details>
        <div class="flow-card flow-footer submit-bar">
          <span class="flow-muted flow-grow">{{ version ? `流程版本 V${version.version}` : '请选择已发布的流程版本' }}</span>
          <NButton :disabled="busy" @click="save">
            保存草稿
          </NButton>
          <NButton type="primary" :disabled="busy || !version?.processDefinitionId" @click="submit">
            提交申请
          </NButton>
        </div>
      </div>
    </NSpin>
  </div>
</template>

<script setup>
import { NAlert, NButton, NInput, NInputGroup, NSelect, NSpin, NTag } from 'naive-ui'
import { computed, onMounted, ref, watch } from 'vue'
import { formatDate, formatDateTime, randomKey } from '@/utils'
import formConfigApi from '@/views/template/form-config/api'
import FormRenderer from '@/views/template/form-config/components/renderer/FormRenderer.vue'
import { fieldValueKey } from '@/views/template/form-config/components/renderer/helpers'
import { collectErrors } from '@/views/template/form-config/components/renderer/validation'
import api from '../api'
import CustomAttrsBuilder from '../components/CustomAttrsBuilder.vue'

const props = defineProps({ workflow: { type: Object, required: true }, draft: Object })
const emit = defineEmits(['saved', 'started'])
const busy = defineModel('busy', { type: Boolean, default: false })
const business = ref(null)
const businessKey = ref('')
const workflows = ref([])
const forms = ref([])
const workflowVersion = ref(null)
const formVersion = ref(null)
const config = ref({})
const values = ref({})
const valuesByVersion = new Map()
const errors = ref({})
const attrs = ref([])
const failure = ref('')
const version = computed(() => workflows.value.find(v => v.versionId === workflowVersion.value))
const workflowOptions = computed(() => workflows.value.map(option))
const formOptions = computed(() => forms.value.map(option))

function published(rows) {
  return rows.filter(v => v.status === 'PUBLISHED').sort((a, b) => b.version - a.version)
}

function option(v) {
  return { value: v.versionId, label: `V${v.version}${v.current ? '（当前）' : ''}` }
}

function generate() {
  businessKey.value = randomKey(business.value?.code || 'BIZ')
}

function defaults(fields) {
  const result = {}
  for (const field of fields || []) {
    if (field.hidden)
      continue
    const key = fieldValueKey(field)
    if (field.fieldType === 'LIST')
      result[key] = [defaults(field.children)]
    else if (field.children?.length)
      Object.assign(result, defaults(field.children))
    else if (key)
      result[key] = field.defaultValue ?? null
  }
  return result
}

onMounted(load)
async function load() {
  const { workflow, draft } = props
  failure.value = ''
  busy.value = true
  try {
    const [versions, businesses] = await Promise.all([api.versions(workflow.workflowId), api.businessList()])
    workflows.value = published(versions.data)
    workflowVersion.value = draft?.workflowVersion || (workflows.value.find(v => v.current) || workflows.value[0])?.versionId
    if (!version.value)
      throw new Error(draft ? '草稿引用的流程版本已不可用，原稿已保留' : '暂无已发布的流程版本')
    business.value = businesses.data.find(item => workflow.category && [item.code, item.name].includes(workflow.category))
    generate()
    if (draft?.form.businessKey)
      businessKey.value = draft.form.businessKey
    attrs.value = draft?.attrs || []
    const configId = business.value?.formConfigId
    forms.value = configId ? published((await formConfigApi.versions(configId)).data) : []
    const selected = draft?.formVersion || forms.value[0]?.versionId
    if (selected) {
      if (!forms.value.some(row => row.versionId === selected))
        throw new Error('草稿引用的表单版本已不可用，原稿已保留')
      await applyVersion(selected, draft?.values)
    }
  }
  catch (e) {
    failure.value = e.message || '加载流程失败'
  }
  finally {
    busy.value = false
  }
}

async function applyVersion(id, saved) {
  const { data } = await formConfigApi.versionDetail(id)
  const initial = defaults(data.fields)
  config.value = data
  formVersion.value = id
  values.value = { ...initial, ...saved }
  errors.value = {}
}

async function changeVersion(id) {
  busy.value = true
  try {
    valuesByVersion.set(formVersion.value, values.value)
    await applyVersion(id, valuesByVersion.get(id))
  }
  catch (e) {
    $message.error(e.message || '切换失败，已保留原表单')
  }
  finally {
    busy.value = false
  }
}

function customVariables() {
  const variables = {}
  for (const attr of attrs.value) {
    const key = attr.name?.trim()
    if (!key)
      continue
    let value = attr.value
    if (attr.type === 'date' && value != null)
      value = formatDate(value)
    if (attr.type === 'datetime' && value != null)
      value = formatDateTime(value)
    variables[key] = value
  }
  return variables
}

async function save() {
  if (busy.value)
    return
  busy.value = true
  try {
    const form = { workflow: props.workflow, businessKey: businessKey.value }
    const title = [props.workflow.workflowName || props.workflow.workflowKey, businessKey.value].filter(Boolean).join(' · ')
    const payload = JSON.stringify({
      form,
      attrs: attrs.value,
      values: values.value,
      workflowVersion: workflowVersion.value,
      formVersion: formVersion.value,
    })
    await api.saveDraft({ id: props.draft?.id, title, payload })
    $message.success('草稿已保存')
    emit('saved')
  }
  finally {
    busy.value = false
  }
}

watch(values, () => {
  if (Object.keys(errors.value).length)
    errors.value = collectErrors(config.value.fields, values.value)
}, { deep: true })

async function submit() {
  if (busy.value || !version.value?.processDefinitionId)
    return
  errors.value = collectErrors(config.value.fields, values.value)
  if (Object.keys(errors.value).length)
    return $message.warning(Object.values(errors.value)[0])
  busy.value = true
  try {
    if (!businessKey.value?.trim())
      generate()
    const variables = {
      ...customVariables(),
      businessId: business.value?.businessId,
      businessCode: business.value?.code,
      businessName: business.value?.name,
      formConfigVersion: forms.value.find(v => v.versionId === formVersion.value)?.version,
    }
    if (config.value.fields?.length)
      variables.processForm = values.value
    const { data } = await api.startProcess({
      processDefinitionKey: props.workflow.workflowKey,
      processDefinitionId: version.value.processDefinitionId,
      businessKey: businessKey.value.trim(),
      variables,
    })
    if (props.draft?.id)
      await api.deleteDraft(props.draft.id).catch(() => $message.warning('已发起，原草稿未能清理'))
    $message.success('流程发起成功')
    emit('started', data?.instanceId)
  }
  finally {
    busy.value = false
  }
}
</script>

<style scoped>
.application {
  max-width: 980px;
  margin: auto;
}
.application :deep(.n-grid) {
  row-gap: 14px !important;
  column-gap: 12px !important;
}
.versions {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(min(100%, 250px), 1fr));
  gap: 16px;
}
summary {
  cursor: pointer;
  font-weight: 600;
}
label {
  display: grid;
  gap: 6px;
}
.submit-bar {
  position: sticky;
  bottom: 0;
  z-index: 2;
}
@container flow (max-width:560px) {
  .application :deep(.n-grid) {
    display: flex !important;
    flex-direction: column;
  }
  .application :deep(.custom-attrs-builder .flex) {
    flex-wrap: wrap;
  }
  .submit-bar .flow-muted {
    display: none;
  }
}
</style>
