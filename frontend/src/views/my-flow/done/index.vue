<template>
  <FlowList :columns="columns" :get-data="api.done" :scroll-x="1100" :action-options="actionOptions" />
</template>

<script setup>
import { NButton } from 'naive-ui'
import { h } from 'vue'
import { useRouter } from 'vue-router'
import api from '../api'
import FlowList from '../components/FlowList.vue'
import { ACTION_MAP, renderActionTag, renderFlowName } from '../renderers'

defineOptions({ name: 'MyFlowDone' })

const router = useRouter()

const actionOptions = Object.entries(ACTION_MAP).filter(([key]) => ['approve', 'reject', 'return', 'delegate', 'addSign', 'removeSign', 'resolve', 'signed', 'transfer', 'completed'].includes(key)).map(([value, cfg]) => ({
  label: cfg.text,
  value,
}))

function handleDetail(processInstanceId) {
  router.push({ path: `/my-flow/detail/${processInstanceId}` })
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
    width: 100,
  },
  {
    title: '处理节点',
    key: 'taskName',
    width: 140,
  },
  {
    title: '处理结果',
    key: 'action',
    width: 100,
    render: ({ action }) => renderActionTag(action),
  },
  {
    title: '处理意见',
    key: 'comment',
    minWidth: 140,
    ellipsis: { tooltip: true },
  },
  {
    title: '办理时间',
    key: 'occurredAt',
    width: 200,
  },
  {
    title: '操作',
    key: 'actions',
    width: 100,
    align: 'center',
    fixed: 'right',
    render({ processInstanceId }) {
      return [
        h(
          NButton,
          {
            size: 'small',
            type: 'info',
            onClick: () => handleDetail(processInstanceId),
          },
          {
            default: () => '详情',
            icon: () => h('i', { class: 'i-carbon:overflow-menu-vertical text-14' }),
          },
        ),
      ]
    },
  },
]
</script>
