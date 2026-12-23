<template>
  <FlowList ref="$table" :columns="columns" :get-data="loadTasks" :scroll-x="980">
    <template #action>
      <div class="flex items-center gap-8">
        <AssignmentSettings />
        <NButton type="primary" @click="router.push('/my-flow/start')">
          <i class="i-carbon:add mr-4" />发起流程
        </NButton>
      </div>
    </template>
  </FlowList>
</template>

<script setup>
import { NButton } from 'naive-ui'
import { h, ref } from 'vue'
import { useRouter } from 'vue-router'
import { UserPopover } from '@/components'
import { useUserStore } from '@/store'
import { formatDateTime } from '@/utils'
import api from '../api'
import AssignmentSettings from '../components/AssignmentSettings.vue'
import FlowList from '../components/FlowList.vue'
import { renderFlowName } from '../renderers'

defineOptions({ name: 'MyFlowTodo' })

const router = useRouter()
const userStore = useUserStore()
const $table = ref(null)
let filters = {}

async function loadTasks(params) {
  const response = await api.todo(params)
  filters = params
  return response
}

function handleProcess(row) {
  router.push({ name: 'MyFlowProcess', params: { taskId: row.id }, query: filters })
}

async function handleClaim(row) {
  await api.claim(row.id, userStore.username)
  $message?.success('认领成功')
  $table.value?.refresh()
}

const columns = [
  {
    title: '流程名称',
    key: 'processDefinitionName',
    minWidth: 220,
    render: renderFlowName,
  },
  {
    title: '发起人',
    key: 'initiator',
    width: 120,
    render({ initiator }) {
      if (!initiator || initiator === userStore.username)
        return initiator || '—'
      return h(UserPopover, { username: initiator }, {
        default: () => h('span', { class: 'cursor-pointer text-13 text-primary' }, initiator),
      })
    },
  },
  {
    title: '当前节点',
    key: 'name',
    width: 140,
  },
  {
    title: '审核人',
    key: 'assignee',
    width: 160,
    align: 'center',
    render(row) {
      if (row.assignee)
        return row.assignee
      return h(
        NButton,
        {
          size: 'small',
          text: true,
          type: 'primary',
          onClick: () => handleClaim(row),
        },
        {
          default: () => '认领',
          icon: () => h('i', { class: 'i-carbon:checkmark-outline text-14' }),
        },
      )
    },
  },
  {
    title: '创建时间',
    key: 'createTime',
    width: 160,
    render: row => (row.createTime ? formatDateTime(row.createTime) : '—'),
  },
  {
    title: '截止时间',
    key: 'dueDate',
    width: 160,
    render: row => (row.dueDate ? formatDateTime(row.dueDate) : '—'),
  },
  {
    title: '操作',
    key: 'actions',
    width: 104,
    align: 'center',
    fixed: 'right',
    render(row) {
      return h(NButton, {
        size: 'small',
        type: 'primary',
        onClick: () => handleProcess(row),
      }, {
        default: () => '办理',
        icon: () => h('i', { class: 'i-carbon:task text-14' }),
      })
    },
  },
]
</script>
