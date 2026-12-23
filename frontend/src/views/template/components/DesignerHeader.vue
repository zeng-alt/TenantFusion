<template>
  <header class="designer-header border-b border-light_border dark:border-dark_border">
    <div class="identity">
      <NButton quaternary :disabled="!!saving" @click="emit('close')">
        <i class="i-lucide:arrow-left mr-6" />返回
      </NButton>
      <div class="min-w-0">
        <h1 class="m-0 truncate text-16 font-semibold" :title="title">
          {{ title }}
        </h1>
        <div v-if="code" class="truncate text-12 opacity-65" :title="code">
          {{ code }}
        </div>
      </div>
      <NTag v-if="version" size="small" :bordered="false" :type="state.type">
        v{{ version }}{{ status ? ` · ${state.label}` : '' }}
      </NTag>
    </div>
    <div class="controls">
      <slot />
      <NButton type="primary" secondary :loading="saving === 'draft'" :disabled="!ready || !!saving" @click="emit('save')">
        保存草稿
      </NButton>
      <NPopconfirm positive-text="确认发布" negative-text="取消" @positive-click="emit('publish')">
        <template #trigger>
          <NButton type="primary" :loading="saving === 'publish'" :disabled="!ready || !!saving">
            保存并发布
          </NButton>
        </template>
        确认保存并发布“{{ title }}”？
      </NPopconfirm>
    </div>
  </header>
</template>

<script setup>
import { NButton, NPopconfirm, NTag } from 'naive-ui'
import { computed } from 'vue'
import { versionState } from '../template'

const props = defineProps({
  title: String,
  code: String,
  version: [String, Number],
  status: String,
  process: Boolean,
  saving: String,
  ready: Boolean,
})
const emit = defineEmits(['close', 'save', 'publish'])
const state = computed(() => versionState(props.status, props.process))
</script>

<style scoped>
.designer-header,
.identity,
.controls {
  display: flex;
  align-items: center;
  gap: 12px;
}
.designer-header {
  flex: none;
  flex-wrap: wrap;
  padding: 10px 16px;
}
.identity {
  flex: 1 1 300px;
  min-width: 0;
}
.controls {
  flex-wrap: wrap;
  gap: 8px;
  margin-left: auto;
}
@media (max-width: 620px) {
  .designer-header {
    gap: 8px;
    padding: 8px 10px;
  }
  .identity {
    flex-basis: 100%;
    gap: 6px;
  }
  .designer-header :deep(.n-button) {
    padding-inline: 9px;
  }
}
</style>
