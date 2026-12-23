<template>
  <div v-if="loading" class="min-h-180 f-c-c">
    <NSpin />
  </div>
  <NAlert v-else-if="failed" type="error">
    预览加载失败 <NButton type="primary" text @click="load">
      重试
    </NButton>
  </NAlert>
  <div v-else-if="kind === 'process' && version?.bpmnXml">
    <div class="diagram cus-scroll">
      <div :key="enlarged" class="canvas" :class="{ enlarged }">
        <BpmnProcessViewer :theme="app.isDark ? 'dark' : 'light'" :process-xml="version.bpmnXml" :show-timeline="false" />
      </div>
    </div>
    <div class="mt-8 flex justify-end">
      <NButton size="small" quaternary :aria-pressed="enlarged" @click="enlarged = !enlarged">
        <i class="mr-6" :class="enlarged ? 'i-lucide:shrink' : 'i-lucide:zoom-in'" />
        {{ enlarged ? '适应画布' : '放大查看' }}
      </NButton>
    </div>
  </div>
  <FormPreviewRenderer
    v-else-if="kind === 'form-config' && version?.fields?.length" :fields="version.fields"
    :label-placement="version.labelPlacement || 'left'" :label-width="version.labelWidth ?? 90"
    :label-align="version.labelAlign || 'right'" :size="version.formSize || 'medium'"
  />
  <template v-else-if="kind === 'form' && version?.definition">
    <TaskFormPanel :key="revision" ref="panel" v-model="values" :form="version" />
    <footer class="flow-footer">
      <span class="flow-muted flow-grow">试填内容不会保存</span>
      <NButton size="small" @click="reset">
        重置
      </NButton>
      <NButton type="primary" size="small" @click="validate">
        校验
      </NButton>
    </footer>
  </template>
  <NEmpty v-else description="当前版本还没有内容，可进入设计器编辑" class="py-40" />
</template>

<script setup>
import { NAlert, NButton, NEmpty, NSpin } from 'naive-ui'
import { defineAsyncComponent, onMounted, ref } from 'vue'
import { useAppStore } from '@/store'

const props = defineProps({
  kind: String,
  versionId: [String, Number],
  read: { type: Function, required: true },
})
const BpmnProcessViewer = defineAsyncComponent(() => import('@/components/workflow/camunda/viewer').then(m => m.BpmnProcessViewer))
const TaskFormPanel = defineAsyncComponent(() => import('@/views/my-flow/components/TaskFormPanel.vue'))
const FormPreviewRenderer = defineAsyncComponent(() => import('../form-config/components/renderer/FormPreviewRenderer.vue'))
const app = useAppStore()
const enlarged = ref(false)
const version = ref(null)
const failed = ref(false)
const loading = ref(true)
const panel = ref(null)
const values = ref({})
const revision = ref(0)

onMounted(load)

async function load() {
  failed.value = false
  loading.value = true
  try {
    version.value = (await props.read(props.versionId)).data
  }
  catch {
    failed.value = true
  }
  finally {
    loading.value = false
  }
}

function reset() {
  values.value = {}
  revision.value++
}

async function validate() {
  try {
    await panel.value.getFormValues()
    $message.success('校验通过')
  }
  catch (error) {
    $message.error(error.message)
  }
}
</script>

<style scoped>
.diagram {
  position: relative;
  height: max(345px, calc(100dvh - 392px));
  border: 1px solid var(--flow-line);
  border-radius: 8px;
  overflow: auto;
}
.canvas {
  height: 100%;
  position: relative;
  min-height: 320px;
}
.canvas.enlarged {
  width: max(1550px, 150%);
  height: 150%;
}
/* BPMN 默认连线为深色，预览画布单独使用纸张底色。 */
.canvas :deep(.bpmn-viewer) {
  --bpmn-viewer-bg: #f6f8fa;
}
</style>
