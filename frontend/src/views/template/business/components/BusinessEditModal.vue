<template>
  <MeModal ref="modalRef" width="min(640px, calc(100vw - 32px))">
    <n-form
      ref="modalFormRef"
      label-placement="top"
      require-mark-placement="right"
      :model="modalForm"
      :disabled="okLoading"
    >
      <div class="grid gap-x-16 sm:grid-cols-2">
        <n-form-item label="业务名称" path="name" :rule="required">
          <NInput v-model:value="modalForm.name" placeholder="请输入业务名称" />
        </n-form-item>
        <n-form-item label="业务编码" path="code" :rule="required">
          <NInputGroup>
            <NInput v-model:value="modalForm.code" :disabled="modalAction === 'edit'" placeholder="如：leave" />
            <NButton :disabled="modalAction === 'edit'" secondary @click="generateCode">
              生成
            </NButton>
          </NInputGroup>
        </n-form-item>
        <n-form-item path="parentId" label="上级业务">
          <NTreeSelect
            v-model:value="modalForm.parentId" :options="parentOptions"
            label-field="name" key-field="businessId" placeholder="根业务"
            :disabled="parentDisabled" clearable filterable default-expand-all
          />
        </n-form-item>
        <n-form-item
          path="sortOrder" label="排序"
          :rule="{ type: 'number', message: '此为必填项', trigger: ['blur', 'change'] }"
        >
          <NInputNumber v-model:value="modalForm.sortOrder" class="w-full" placeholder="0" />
        </n-form-item>
        <n-form-item path="formConfigId" label="关联配置表单" class="sm:col-span-2">
          <NSelect
            v-model:value="modalForm.formConfigId" :options="formConfigOptions"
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
          <NInput v-model:value="modalForm.description" type="textarea" :rows="2" />
        </n-form-item>
        <n-form-item path="remark" label="备注" class="sm:col-span-2">
          <NInput v-model:value="modalForm.remark" type="textarea" :rows="2" />
        </n-form-item>
      </div>
    </n-form>
  </MeModal>
</template>

<script setup>
import { NButton, NInput, NInputGroup, NInputNumber, NSelect, NTreeSelect } from 'naive-ui'
import { MeModal } from '@/components'
import { useForm, useModal } from '@/composables'
import { randomKey } from '@/utils'
import formConfigApi from '../../form-config/api'
import api from '../api'

const props = defineProps({
  /** 业务树数据（用于上级选择） */
  tree: {
    type: Array,
    default: () => [],
  },
})
const emit = defineEmits(['refresh'])

const required = {
  required: true,
  message: '此为必填项',
  trigger: ['blur', 'change'],
}

const [modalFormRef, modalForm, validation] = useForm()
const [modalRef, okLoading] = useModal()

const modalAction = ref('')
const parentDisabled = ref(false)
const formConfigOptions = ref([])

/** 上级业务选择项：过滤掉自身及其后代，避免形成环 */
const parentOptions = computed(() => buildParentOptions(props.tree, modalForm.value.businessId))

function buildParentOptions(list, excludeId) {
  return (list || []).filter(item => item.businessId !== excludeId).map(item => ({
    businessId: item.businessId,
    name: item.name,
    children: item.children?.length ? buildParentOptions(item.children, excludeId) : undefined,
  }))
}

function generateCode() {
  modalForm.value.code = randomKey('biz')
  modalFormRef.value?.restoreValidation()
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

function handleOpen(options = {}) {
  const { action, row = {}, title, ...rest } = options
  modalAction.value = action
  const defaults = {
    sortOrder: 0,
    parentId: null,
    formConfigId: null,
    description: '',
    remark: '',
  }
  modalForm.value = { ...defaults, ...row }
  parentDisabled.value = action === 'edit' && !!row.parentId
  loadFormConfigOptions()
  modalRef.value.open({ title: title ?? `${action === 'add' ? '新增' : '编辑'}业务`, ...rest, onOk: onSave })
}

async function onSave() {
  await validation()
  okLoading.value = true
  try {
    const payload = { ...modalForm.value }
    delete payload.children
    delete payload.formConfigName
    const { data } = await (modalAction.value === 'add'
      ? api.create(payload)
      : api.update(payload.businessId, payload))
    okLoading.value = false
    $message.success('保存成功')
    emit('refresh', data?.businessId ?? payload.businessId)
  }
  catch (error) {
    console.error(error)
    okLoading.value = false
    return false
  }
}

defineExpose({
  handleOpen,
})
</script>
