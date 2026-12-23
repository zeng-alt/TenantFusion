<template>
  <section class="flow-card flow-stack editor">
    <header class="flow-row">
      <span class="flow-icon"><i :class="fields.icon" /></span>
      <h3>{{ title || (editing ? '编辑' : '新建') + fields.label }}</h3>
    </header>
    <NForm ref="form" label-placement="top" :model="model" :disabled="saving" @submit.prevent="save">
      <div class="grid gap-x-16 sm:grid-cols-2">
        <NFormItem label="名称" :path="fields.name" :rule="required">
          <NInput v-model:value="model[fields.name]" :disabled="editing" :placeholder="`请输入${fields.label}名称`" />
        </NFormItem>
        <NFormItem :label="process ? '流程编码（Key）' : '编码'" :path="fields.code" :rule="required">
          <NInputGroup>
            <NInput v-model:value="model[fields.code]" :disabled="editing" placeholder="请输入唯一编码" />
            <NButton v-if="!editing" secondary @click="generateCode">
              生成
            </NButton>
          </NInputGroup>
        </NFormItem>
      </div>
      <NFormItem :label="process ? '业务分类' : '分类'" path="category">
        <NTreeSelect
          v-if="process" :value="category" :loading="loading" :options="categories" clearable filterable
          placeholder="选择业务分类" @update:value="(_, node) => model.category = node?.code || node?.name || ''"
        />
        <NInput v-else v-model:value="model.category" placeholder="如 人事、财务" />
      </NFormItem>
      <NFormItem label="描述" path="description">
        <NInput v-model:value="model.description" type="textarea" :rows="3" placeholder="简述用途或适用范围" />
      </NFormItem>
      <NFormItem label="备注" path="remark">
        <NInput v-model:value="model.remark" type="textarea" :rows="2" placeholder="选填" />
      </NFormItem>
      <footer class="flow-footer">
        <NButton :disabled="saving" @click="emit('cancel')">
          取消
        </NButton>
        <NButton type="primary" attr-type="submit" :loading="saving">
          {{ title ? '创建并关联' : '保存' }}
        </NButton>
      </footer>
    </NForm>
  </section>
</template>

<script setup>
import { NButton, NForm, NFormItem, NInput, NInputGroup, NTreeSelect } from 'naive-ui'
import { computed, onMounted, ref } from 'vue'
import { randomKey } from '@/utils'
import { templates } from '../template'

const props = defineProps({
  kind: { type: String, required: true },
  row: Object,
  title: String,
  persist: { type: Function, required: true },
  businessTree: Function,
})
const emit = defineEmits(['cancel', 'saved'])
const fields = templates[props.kind]
const process = props.kind === 'process'
const editing = !!props.row?.[fields.id]
const model = ref({ [fields.name]: '', [fields.code]: '', category: '', description: '', remark: '', ...props.row })
const form = ref(null)
const saving = ref(false)
const required = { required: true, message: '此为必填项', trigger: ['blur', 'change'] }
const categories = ref([])
const loading = ref(false)
const category = computed(() => {
  const value = model.value.category
  if (!value)
    return null
  const nodes = [...categories.value]
  while (nodes.length) {
    const node = nodes.shift()
    if ([node.code, node.name, node.label].includes(value))
      return node.key
    nodes.push(...node.children)
  }
  return value
})

function mapBusinessTree(nodes) {
  return (nodes || []).map(({ businessId, name, code, children }) => ({
    key: businessId,
    label: code ? `${name}（${code}）` : name,
    name,
    code,
    children: mapBusinessTree(children),
  }))
}

onMounted(async () => {
  if (!process)
    return
  loading.value = true
  try {
    const { data } = await props.businessTree()
    categories.value = mapBusinessTree(data)
  }
  catch {
    $message.error('加载业务分类失败')
  }
  finally {
    loading.value = false
  }
})

function generateCode() {
  model.value[fields.code] = randomKey(fields.prefix)
  form.value.restoreValidation()
}

async function save() {
  if (saving.value)
    return
  const valid = await form.value.validate().then(() => true, () => false)
  if (!valid)
    return
  saving.value = true
  try {
    await props.persist(model.value)
    $message.success(props.title ? '创建并关联成功' : '保存成功')
    emit('saved')
  }
  catch (error) {
    $message.error(error.message || '保存失败')
  }
  finally {
    saving.value = false
  }
}
</script>

<style scoped>
.editor {
  max-width: 860px;
  margin: auto;
}
</style>
