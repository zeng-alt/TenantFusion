<template>
  <FlowList ref="$table" :columns="columns" :get-data="api.initiated" :scroll-x="1200" initiated :status-options="statusOptions">
    <template #action>
      <NButton secondary class="mr-10" @click="router.push('/my-flow/start?tab=drafts')">
        <i class="i-carbon:document-blank mr-4" />
        我的草稿
      </NButton>
      <NButton type="primary" @click="router.push('/my-flow/start')">
        <i class="i-material-symbols:add mr-4 text-14" />
        发起流程
      </NButton>
    </template>
  </FlowList>
</template>

<script setup>
import { NButton } from 'naive-ui'
import { h, ref } from 'vue'
import { useRouter } from 'vue-router'
import api from '../api'
import FlowList from '../components/FlowList.vue'
import { PROCESS_STATUS_MAP, renderFlowName, renderStatusTag } from '../renderers'

defineOptions({ name: 'MyFlowInitiated' })

const router = useRouter()
const $table = ref(null)

const statusOptions = Object.entries(PROCESS_STATUS_MAP).map(([value, cfg]) => ({
  label: cfg.text,
  value,
}))

function handleDetail(processInstanceId) {
  router.push({ path: `/my-flow/detail/${processInstanceId}` })
}

async function remind(id) {
  await api.remind(id)
  $message.success('已向当前办理人发送提醒')
}

function handleCancel(processInstanceId) {
  const dialog = $dialog.warning({
    title: '撤回流程',
    content: '确认撤回该流程实例？撤回后流程将被终止，不可恢复。',
    positiveText: '确认撤回',
    negativeText: '再想想',
    async onPositiveClick() {
      try {
        dialog.loading = true
        await api.cancel(processInstanceId)
        $message.success('撤回成功')
        dialog.loading = false
        $table.value?.refresh()
      }
      catch (error) {
        console.error(error)
        $message.error(error?.message || '撤回失败')
        dialog.loading = false
      }
    },
  })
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
    key: 'startUserId',
    width: 100,
    render: row => row.startUserName || row.startUserId || '—',
  },
  {
    title: '流程状态',
    key: 'status',
    width: 120,
    render: ({ status }) => renderStatusTag(status),
  },
  {
    title: '当前节点',
    key: 'currentTaskName',
    width: 140,
  },
  {
    title: '当前处理人',
    key: 'currentAssignee',
    width: 120,
  },
  {
    title: '发起时间',
    key: 'startTime',
    width: 160,
  },
  {
    title: '结束时间',
    key: 'endTime',
    width: 160,
  },
  {
    title: '操作',
    key: 'actions',
    width: 250,
    align: 'left',
    fixed: 'right',
    render({ id, processInstanceId, status }) {
      const instanceId = processInstanceId || id
      return [
        h(
          NButton,
          {
            size: 'small',
            type: 'info',
            onClick: () => handleDetail(instanceId),
          },
          {
            default: () => '详情',
            icon: () => h('i', { class: 'i-carbon:overflow-menu-vertical text-14' }),
          },
        ),
        status === 'running'
          ? h(NButton, { size: 'small', style: 'margin-left: 8px', onClick: () => remind(instanceId) }, { default: () => '催办' })
          : null,
        status === 'running'
          ? h(
              NButton,
              {
                size: 'small',
                type: 'warning',
                style: 'margin-left: 8px;',
                onClick: () => handleCancel(instanceId),
              },
              {
                default: () => '撤回',
                icon: () => h('i', { class: 'i-carbon:close text-14' }),
              },
            )
          : null,
      ]
    },
  },
]
</script>
