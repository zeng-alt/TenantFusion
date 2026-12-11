<template>
  <section aria-labelledby="abac-simulation-title" class="grid min-w-0 gap-12">
    <div class="flex flex-wrap items-center justify-between gap-8">
      <h2 id="abac-simulation-title" class="m-0 text-16 font-600">
        模拟试算
      </h2>
      <NButton size="small" type="primary" :loading="running" :disabled="!canRun" @click="emit('run')">
        <template #icon>
          <i class="i-lucide:play" aria-hidden="true" />
        </template>
        运行试算
      </NButton>
    </div>
    <div class="grid grid-cols-1 min-w-0 items-start gap-12 lg:grid-cols-[minmax(0,3fr)_minmax(0,2fr)]">
      <div class="grid min-w-0 gap-8">
        <div class="flex flex-wrap items-center justify-between gap-8">
          <label id="abac-context-label" class="font-600">模拟上下文 <span class="ml-4 text-12 font-mono opacity-70">JSON</span></label>
          <NButton text type="primary" :disabled="disabled" @click="emit('reset')">
            重建样本
          </NButton>
        </div>
        <NInput
          :value="context" type="textarea" :rows="12" :disabled="disabled"
          class="[&_textarea]:text-13 [&_textarea]:font-mono"
          :input-props="{ 'aria-labelledby': 'abac-context-label', 'spellcheck': false }"
          @update:value="emit('update:context', $event)"
        />
      </div>
      <NCard size="small" role="status" aria-live="polite">
        <h3 class="m-0 mb-10 text-14 font-600">
          试算结果
        </h3>
        <NAlert v-if="result" :type="result.allowed ? 'success' : result.code === 'POLICY_DENIED' ? 'warning' : 'error'">
          <template #header>
            {{ result.allowed ? '允许访问' : result.code === 'POLICY_DENIED' ? '拒绝访问' : '试算失败' }}
          </template>
          {{ result.message }}
        </NAlert>
        <NText v-else depth="3">
          {{ running ? '正在试算' : '尚未运行试算' }}
        </NText>
      </NCard>
    </div>
  </section>
</template>

<script setup>
defineProps({
  context: { type: String, required: true },
  result: { type: Object, default: null },
  canRun: Boolean,
  disabled: Boolean,
  running: Boolean,
})
const emit = defineEmits(['update:context', 'run', 'reset'])
</script>
