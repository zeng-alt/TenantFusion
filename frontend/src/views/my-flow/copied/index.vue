<template>
  <FlowList :columns="columns" :get-data="api.copied" :scroll-x="980" />
</template>

<script setup>
import { NButton } from 'naive-ui'
import { h } from 'vue'
import { useRouter } from 'vue-router'
import api from '../api'
import FlowList from '../components/FlowList.vue'
import { renderFlowName } from '../renderers'

defineOptions({ name: 'MyFlowCopied' })

const router = useRouter()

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
    title: '知会节点',
    key: 'taskName',
    width: 140,
  },
  {
    title: '抄送人',
    key: 'actor',
    width: 120,
  },
  {
    title: '抄送说明',
    key: 'comment',
    minWidth: 150,
  },
  {
    title: '抄送时间',
    key: 'occurredAt',
    width: 160,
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
