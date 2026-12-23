<template>
  <section class="flow-card flow-stack">
    <h3>{{ editing ? '编辑业务' : row.parentId ? '新增下级业务' : '新增业务' }}</h3>
    <n-form
      ref="form"
      label-placement="top"
      require-mark-placement="right"
      :model="model"
      :disabled="saving" @submit.prevent="onSave"
    >
      <div class="grid gap-x-16 sm:grid-cols-2">
        <n-form-item label="业务名称" path="name" :rule="required">
          <NInput v-model:value="model.name" placeholder="请输入业务名称" />
        </n-form-item>
        <n-form-item label="业务编码" path="code" :rule="required">
          <NInputGroup>
            <NInput v-model:value="model.code" :disabled="editing" placeholder="如：leave" />
            <NButton :disabled="editing" secondary @click="generateCode">
              生成
            </NButton>
          </NInputGroup>
        </n-form-item>
        <n-form-item path="parentId" label="上级业务">
          <NTreeSelect
            v-model:value="model.parentId" :options="parentOptions"
            label-field="name" key-field="businessId" placeholder="根业务"
            :disabled="parentDisabled" clearable filterable default-expand-all
          />
        </n-form-item>
        <n-form-item
          path="sortOrder" label="排序"
          :rule="{ type: 'number', message: '此为必填项', trigger: ['blur', 'change'] }"
        >
          <NInputNumber v-model:value="model.sortOrder" class="w-full" placeholder="0" />
        </n-form-item>
        <n-form-item path="formConfigId" label="关联配置表单" class="sm:col-span-2">
          <NSelect
            v-model:value="model.formConfigId" :options="formConfigOptions"
            label-field="name" value-field="formConfigId" placeholder="选择关联的配置表单"
            clearable filterable
          >
            <template #option="{ option }">
              <div class="min-w-0 flex items-center justify-between gap-8">
                <span class="truncate">{{ option.name }}</span>
                <span class="text-12 font-mono opacity-60">{{ option.code }}</span>
              </div>
            </template>
          </NSelect>
        </n-form-item>
        <n-form-item path="description" label="描述" class="sm:col-span-2">
          <NInput v-model:value="model.description" type="textarea" :rows="2" />
        </n-form-item>
        <n-form-item path="remark" label="备注" class="sm:col-span-2">
          <NInput v-model:value="model.remark" type="textarea" :rows="2" />
        </n-form-item>
      </div>
      <div class="flow-footer">
        <NButton :disabled="saving" @click="emit('cancel')">
          取消
        </NButton>
        <NButton type="primary" attr-type="submit" :loading="saving">
          保存
        </NButton>
      </div>
    </n-form>
  </section>
</template>

<script setup>
import { NButton, NInput, NInputGroup, NInputNumber, NSelect, NTreeSelect } from 'naive-ui'
import { computed, onMounted, ref } from 'vue'
import { randomKey } from '@/utils'
import formConfigApi from '../../form-config/api'
import api from '../api'

const props = defineProps({
  row: { type: Object, required: true },
  tree: {
    type: Array,
    default: () => [],
  },
})
const emit = defineEmits(['cancel', 'saved'])

const required = {
  required: true,
  message: '此为必填项',
  trigger: ['blur', 'change'],
}

const form = ref(null)
const model = ref({ sortOrder: 0, parentId: null, formConfigId: null, description: '', remark: '', ...props.row })
const editing = !!props.row.businessId
const parentDisabled = editing && !!props.row.parentId
const saving = ref(false)
const formConfigOptions = ref([])
onMounted(loadFormConfigOptions)

/** 上级业务选择项：过滤掉自身及其后代，避免形成环 */
const parentOptions = computed(() => buildParentOptions(props.tree, model.value.businessId))

function buildParentOptions(list, excludeId) {
  return (list || []).filter(item => item.businessId !== excludeId).map(item => ({
    businessId: item.businessId,
    name: item.name,
    children: item.children?.length ? buildParentOptions(item.children, excludeId) : undefined,
  }))
}

function generateCode() {
  model.value.code = randomKey('biz')
  form.value?.restoreValidation()
}

async function loadFormConfigOptions() {
  try {
    const { data } = await formConfigApi.options()
    formConfigOptions.value = data || []
  }
  catch (error) {
    console.error(error)
    $message.error('加载配置表单失败')
  }
}

async function onSave() {
  if (saving.value || !await form.value.validate().then(() => true, () => false))
    return
  saving.value = true
  try {
    const payload = { ...model.value }
    delete payload.children
    delete payload.formConfigName
    const { data } = await (editing ? api.update(payload.businessId, payload) : api.create(payload))
    $message.success('保存成功')
    emit('saved', data?.businessId ?? payload.businessId)
  }
  catch (error) {
    $message.error(error.message || '保存业务失败')
  }
  finally {
    saving.value = false
  }
}
</script>
