<template>
  <div class="flow-stack">
    <TaskFormPanel ref="panel" v-model="values" :form="process.globalForm" :disabled="readonly || saving" />
    <div class="flow-footer">
      <span v-if="record" class="flow-muted flow-grow">
        {{ record.lastModifiedBy || record.createdBy }} · {{ record.lastModifiedDate || record.submittedDate }}
      </span>
      <NButton v-if="!readonly" type="primary" :loading="saving" @click="save">
        保存共享表单
      </NButton>
    </div>
  </div>
</template>

<script setup>
import { NButton } from 'naive-ui'
import { computed, ref } from 'vue'
import api from '../api'
import TaskFormPanel from './TaskFormPanel.vue'

const props = defineProps({ process: { type: Object, required: true } })
const record = ref(props.process.globalFormData)
const readonly = computed(() => props.process.status !== 'running')
const values = ref({ ...record.value?.data })
const panel = ref(null)
const saving = ref(false)

async function save() {
  if (saving.value)
    return
  saving.value = true
  try {
    const data = await panel.value.getFormValues()
    const response = await api.submitGlobalForm({
      processInstanceId: props.process.id,
      workflowCode: props.process.processDefinitionKey,
      data: JSON.stringify(data),
    })
    record.value = response.data
    $message.success('共享表单已保存')
  }
  catch (e) {
    $message.error(e.message || '保存失败')
  }
  finally {
    saving.value = false
  }
}
</script>
