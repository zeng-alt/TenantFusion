<script setup lang="js">
import { BpmnProcessViewer } from '@/components/workflow/camunda/viewer'
import bpmnXml from './example.bpmn?raw'

const mockUsers = [
  { label: '张三', value: 'zhangsan' },
  { label: '李四', value: 'lisi' },
  { label: '王五', value: 'wangwu' },
]

const mockGroups = [
  { label: '管理层', value: 'management' },
  { label: '工程部', value: 'engineering' },
]

async function onSearchUsers(name) {
  if (!name)
    return mockUsers
  return mockUsers.filter(
    u => u.label.includes(name) || u.value.includes(name.toLowerCase()),
  )
}

async function onSearchUserGroups(name) {
  if (!name)
    return mockGroups
  return mockGroups.filter(
    g => g.label.includes(name) || g.value.includes(name.toLowerCase()),
  )
}

const executionState = {
  processInstanceId: '4f7e2be5-96e2-11f1-a88a-0a002700000f',
  elements: {
    StartEvent_1: {
      status: 'completed',
      visitCount: 1,
      rejectCount: 0,
      assignee: null,
      candidateUsers: null,
      candidateGroups: null,
    },
    Activity_0awh700: {
      status: 'completed',
      visitCount: 1,
      rejectCount: 0,
      assignee: null,
      candidateUsers: null,
      candidateGroups: null,
    },
    Activity_08ftj2s: {
      status: 'active',
      visitCount: 1,
      rejectCount: 0,
      assignee: null,
      candidateUsers: null,
      candidateGroups: null,
    },
  },
  executionOrder: [
    'StartEvent_1',
    'Activity_0awh700',
    'Activity_08ftj2s',
  ],
  timestamps: [
    '2026-08-13 14:43:36',
    '2026-08-13 15:01:46',
    '2026-08-13 15:01:46',
  ],
  results: null,
}
</script>

<template>
  <CommonPage show-footer>
    <div class="h-screen w-screen bg-#f5f5f5">
      <BpmnProcessViewer
        :process-xml="bpmnXml"
        :execution-state="executionState"
        :on-search-users="onSearchUsers"
        :on-search-user-groups="onSearchUserGroups"
        show-timeline
      />
    </div>
  </CommonPage>
</template>
