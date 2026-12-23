<template>
  <div class="flex flex-1 items-center justify-center p-24">
    <NResult status="error" title="无法加载版本内容" description="为保护已有草稿，已暂停编辑和发布。请重试或返回版本列表。">
      <template #footer>
        <NSpace justify="center">
          <NButton @click="emit('close')">
            返回
          </NButton>
          <NButton type="primary" @click="emit('retry')">
            重新加载
          </NButton>
        </NSpace>
      </template>
    </NResult>
  </div>
</template>

<script setup>
import { NButton, NResult, NSpace } from 'naive-ui'

const emit = defineEmits(['close', 'retry'])
</script>
