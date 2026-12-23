<template>
  <div class="min-h-0 flex flex-col flex-1">
    <div v-if="compact" class="shrink-0 px-12 py-8">
      <NRadioGroup v-model:value="panel" size="small" aria-label="设计器面板">
        <NRadioButton v-if="!process" value="library">
          元素与结构
        </NRadioButton>
        <NRadioButton value="canvas">
          {{ process ? '流程图' : '表单画布' }}
        </NRadioButton>
        <NRadioButton value="properties">
          {{ process ? '节点属性' : '属性设置' }}
        </NRadioButton>
      </NRadioGroup>
    </div>
    <div class="canvas-host relative min-h-0 flex-1 overflow-hidden" :class="compact ? panel : ''">
      <slot />
    </div>
  </div>
</template>

<script setup>
import { useMediaQuery } from '@vueuse/core'
import { NRadioButton, NRadioGroup } from 'naive-ui'
import { ref } from 'vue'

defineProps({ process: Boolean })
const compact = useMediaQuery('(max-width: 1023px)')
const panel = ref('canvas')
</script>

<style scoped>
.canvas-host {
  container-type: size;
}
.canvas-host :deep(.n-layout.h-screen) {
  height: 100cqh;
}

/* 两个编辑器都使用固定宽度的 Naive UI 侧栏，窄屏切换面板时保持画布和编辑状态。 */
@media (max-width: 1023px) {
  .canvas-host :deep(.n-layout-scroll-container:has(> .n-layout-sider) > .n-layout) {
    isolation: isolate;
  }
  .canvas-host :deep(.n-layout-sider) {
    position: absolute;
    inset: 0;
    width: 100% !important;
    max-width: none !important;
    min-width: 0 !important;
    z-index: 20;
    visibility: hidden;
    transition: none;
  }
  .canvas-host.library :deep(.n-layout-sider--left-placement),
  .canvas-host.properties :deep(.n-layout-sider--right-placement) {
    visibility: visible;
    background: var(--n-color);
  }
  .canvas-host :deep(.n-layout-toggle-button),
  .canvas-host :deep(.n-layout-toggle-bar) {
    display: none;
  }
}
</style>
