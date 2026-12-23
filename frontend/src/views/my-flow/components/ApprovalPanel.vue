<template>
  <section class="flow-card flow-stack handling">
    <div class="flow-row">
      <span class="flow-icon"><i class="i-carbon:task" /></span>
      <div class="flow-grow">
        <h3>{{ task.name || task.taskDefinitionKey }}</h3>
        <div class="flow-muted">
          {{ task.assignee ? `${task.assignee} 办理` : '待认领' }}
          <span v-if="task.dueDate"> · 截止 {{ formatDateTime(task.dueDate, 'MM-DD HH:mm') }}</span>
        </div>
      </div>
      <NDropdown
        v-if="actions.length > 1" trigger="click"
        :options="actions.filter(item => item.key !== action)" @select="value => action = value"
      >
        <NButton text :disabled="busy" type="primary">
          {{ action === options[0] ? '更多操作' : '切换操作' }} <i class="i-carbon:chevron-down ml-4" />
        </NButton>
      </NDropdown>
    </div>
    <NAlert v-if="error" type="warning">
      {{ error }} <NButton text @click="load">
        重试
      </NButton>
    </NAlert>
    <NSpin v-else-if="loading" />
    <template v-else-if="action">
      <div v-if="form && task.assignee" v-show="submitsForm">
        <TaskFormPanel ref="panel" v-model="draft.values" :form="form" />
      </div>
      <div class="flow-stack decisions">
        <NSelect
          v-if="requiresUser" v-model:value="target" filterable placeholder="选择接收人"
          :options="users" :disabled="busy"
        />
        <NSelect v-if="action === 'return'" v-model:value="node" :options="nodes" placeholder="退回节点" />
        <NAlert v-if="hint" :type="required ? 'warning' : 'info'" :show-icon="false">
          {{ hint }}
        </NAlert>
        <NInput
          v-if="!['claim', 'unclaim'].includes(action)" v-model:value="comment" type="textarea"
          :autosize="{ minRows: 2, maxRows: 6 }" maxlength="2000" show-count
          :placeholder="required ? '请填写原因（必填）' : '办理意见（选填）'"
        />
        <div v-if="action === 'approve' && presentation.next" class="flow-row text-13 text-primary">
          <i class="i-carbon:arrow-right" />{{ presentation.next }}
        </div>
        <div class="flow-footer">
          <NButton v-if="submitsForm && !form?.formKey" :disabled="busy" secondary @click="save">
            <i class="i-carbon:save mr-6" />暂存
          </NButton>
          <NPopconfirm v-if="required" :positive-text="label" @positive-click="submit">
            <template #trigger>
              <NButton :type="action === 'reject' ? 'error' : 'warning'" :disabled="!valid" :loading="busy">
                {{ label }}
              </NButton>
            </template>
            {{ hint }}确认{{ label }}？
          </NPopconfirm>
          <NButton v-else type="primary" :disabled="!valid" :loading="busy" @click="submit">
            {{ label }}
          </NButton>
        </div>
      </div>
    </template>
  </section>
</template>

<script setup>
import { NAlert, NButton, NDropdown, NInput, NPopconfirm, NSelect, NSpin } from 'naive-ui'
import { computed, onMounted, ref, watch } from 'vue'
import { useUserStore } from '@/store'
import { formatDateTime } from '@/utils'
import api from '../api'
import { approvalPayload } from '../approval'
import { ACTION_MAP } from '../renderers'
import { useTaskNotes } from '../taskNotes'
import { taskPresentation } from '../workspace'
import TaskFormPanel from './TaskFormPanel.vue'

const props = defineProps({ task: { type: Object, required: true }, process: { type: Object, required: true } })

const emit = defineEmits(['success'])

const busy = defineModel('busy', { type: Boolean, default: false })
const panel = ref(null)
const form = computed(() => props.process.currentTaskForms?.find(row => row.taskId === props.task.id))
const user = useUserStore()
const notes = useTaskNotes()
const draft = ref(notes.read(props.task.id))
const presentation = computed(() => taskPresentation(
  props.process.processDefinitionKey,
  props.task.taskDefinitionKey,
  draft.value.values,
  props.process.processForm || {},
))
const options = ref([])
const actions = computed(() => options.value.map(value => ({
  key: value,
  label: value === 'approve' ? presentation.value.label : ACTION_MAP[value]?.text || value,
})))
const nodes = ref([])
const loading = ref(true)
const error = ref('')
const action = ref('')
const extraComments = ref({})
const comment = computed({
  get: () => action.value === options.value[0] ? draft.value.comment : extraComments.value[action.value] || '',
  set(value) {
    if (action.value === options.value[0])
      draft.value.comment = value
    else
      extraComments.value[action.value] = value
  },
})
const label = computed(() => actions.value.find(option => option.key === action.value)?.label)
const users = ref([])
const target = ref(null)
const node = ref(null)
const requiresUser = computed(() => ['copy', 'transfer', 'delegate', 'addSign'].includes(action.value))
const required = computed(() => ['reject', 'return'].includes(action.value))
const submitsForm = computed(() => ['approve', 'resolve', 'signed'].includes(action.value))
const valid = computed(() => (!requiresUser.value || !!target.value) && (action.value !== 'return' || !!node.value)
  && (!required.value || comment.value.trim().length > 0))
const hint = computed(() => ({
  reject: '驳回会终止整条申请，包括并行任务。',
  return: '当前任务结束，流程从所选节点重新办理。',
  addSign: '新增审批人先办理，完成后回到你名下。可在审批记录中撤回加签。',
  delegate: '对方办理后会归还给你。',
  transfer: '转办后由对方继续审批。',
  copy: '收件人可以查看本申请的详情和审批记录。',
  claim: '认领后即可填写当前节点表单。',
})[action.value])

onMounted(load)
async function load() {
  loading.value = true
  error.value = ''
  try {
    const { data } = await api.options(props.task.id)
    options.value = data.actions
    action.value = data.actions[0]
    nodes.value = Object.entries(data.nodes).map(([value, label]) => ({ value, label }))
  }
  catch (e) {
    error.value = e?.message || '任务已变更，请刷新'
  }
  finally {
    loading.value = false
  }
}

watch(action, async () => {
  target.value = null
  node.value = null
  if (requiresUser.value && !users.value.length) {
    try {
      const { data } = await api.directory()
      users.value = data.filter(row => row.value !== user.username)
    }
    catch {
      $message.error('人员目录读取失败，请重新选择操作')
    }
  }
})

function save() {
  notes.save(props.task.id, draft.value)
  $message.success('已暂存，可切换任务后继续填写。刷新页面后失效。')
}

async function submit() {
  if (busy.value || !valid.value)
    return false
  busy.value = true
  try {
    const command = approvalPayload(action.value, { target: target.value, node: node.value, comment: comment.value })
    if (command.variables && form.value)
      command.variables = await panel.value.getFormValues()
    await api.act(props.task.id, command)
    if (command.action === 'copy')
      notes.save(props.task.id, draft.value)
    else
      notes.remove(props.task.id)
    $message.success(`已提交 · ${label.value}`)
    emit('success', command.action, label.value)
  }
  catch (e) {
    $message.error(e?.message || '办理失败')
    return false
  }
  finally {
    busy.value = false
  }
}
</script>

<style scoped>
.handling {
  align-self: start;
}
.decisions {
  border-top: 1px solid var(--flow-line);
  padding-top: 16px;
}
.handling :deep(.n-form-item) {
  min-width: 0;
}
.handling :deep(.n-radio-group) {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}
</style>
