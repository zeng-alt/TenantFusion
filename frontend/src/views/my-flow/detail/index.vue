<template>
  <FlowPage>
    <template #bar>
      <NButton quaternary :disabled="busy" @click="back">
        <i class="i-carbon:arrow-left mr-6" />返回
      </NButton>
      <h3 class="flow-grow">
        流程详情
      </h3>
      <NButton secondary type="primary" :disabled="busy" @click="router.push('/my-flow/start')">
        <i class="i-carbon:add mr-4" />发起流程
      </NButton>
    </template>
    <ProcessRuntimeViewer v-model:busy="busy" :process-instance-id="processId" />
  </FlowPage>
</template>

<script setup>
import { NButton } from 'naive-ui'
import { ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ProcessRuntimeViewer } from '../components'
import FlowPage from '../components/FlowPage.vue'

defineOptions({ name: 'MyFlowDetail' })
const router = useRouter()
const processId = useRoute().params.processInstanceId
const busy = ref(false)

function back() {
  if (window.history.state?.back)
    router.back()
  else
    router.push('/my-flow/initiated')
}
</script>
