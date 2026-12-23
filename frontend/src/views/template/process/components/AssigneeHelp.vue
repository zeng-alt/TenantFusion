<template>
  <NPopover trigger="click" placement="bottom-end" width="min(360px, calc(100vw - 36px))">
    <template #trigger>
      <NButton secondary>
        动态审批人
      </NButton>
    </template>
    <div class="flex flex-col gap-12 p-6">
      <strong>生成办理人表达式</strong>
      <NSelect v-model:value="kind" :options="kinds" />
      <NInput v-if="kind" v-model:value="name" placeholder="字段名或变量名，例如 reviewer" />
      <NInput :value="expression" readonly placeholder="请选择有效的字段名" />
      <span class="text-12 opacity-70">将表达式粘贴到用户任务的办理人字段，解析结果须为当前租户的用户名。直属领导和部门负责人由管理员在审批关系中设置。</span>
      <NButton type="primary" :disabled="!expression" @click="copy">
        复制表达式
      </NButton>
    </div>
  </NPopover>
</template>

<script setup>
import { NButton, NInput, NPopover, NSelect } from 'naive-ui'
import { computed, ref } from 'vue'

const kinds = [
  { label: '表单字段', value: 'processForm.' },
  { label: '流程变量', value: 'variable' },
  { label: '自定义审批人解析器', value: '__wf_' },
]
const name = ref('')
const kind = ref('processForm.')
const expression = computed(() => /^[a-z_]\w*$/i.test(name.value)
  ? `\${${kind.value === 'variable' ? '' : kind.value}${name.value}}`
  : '')

async function copy() {
  await navigator.clipboard.writeText(expression.value)
  $message.success('已复制')
}
</script>
