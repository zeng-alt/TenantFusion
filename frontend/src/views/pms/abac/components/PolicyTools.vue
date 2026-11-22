<template>
  <NCard size="small">
    <NTabs type="line" animated>
      <NTabPane name="simulation" tab="模拟试算">
        <div class="mb-16 flex flex-wrap items-start justify-between gap-12 md:flex-nowrap md:items-center">
          <p class="m-0 text-12 text-[var(--abac-muted)] leading-[1.7]">
            使用模拟上下文验证当前表达式，试算不会保存策略。
          </p>
          <NButton class="shrink-0" :disabled="loading || !canRun" type="primary" secondary @click="emit('run')">
            <template #icon>
              <i class="i-fe:play" />
            </template>
            运行试算
          </NButton>
        </div>
        <div class="grid grid-cols-1 gap-16 xl:grid-cols-[minmax(0,1.2fr)_minmax(0,1fr)]">
          <div class="min-w-0">
            <div class="mb-8 min-h-28 flex items-center justify-between gap-12">
              <h4 class="m-0 text-14 font-semibold">
                模拟上下文 <span class="ml-6 text-12 text-[var(--abac-muted)] font-mono">JSON</span>
              </h4>
              <NButton text size="small" :disabled="loading" @click="emit('reset')">
                重建样本
              </NButton>
            </div>
            <NInput
              :value="context" class="[&_textarea]:text-12 [&_textarea]:leading-[1.7] [&_textarea]:font-mono" type="textarea" :autosize="{ minRows: 10, maxRows: 18 }"
              aria-label="模拟上下文 JSON" @update:value="emit('update:context', $event)"
            />
          </div>
          <section class="min-w-0 border border-[var(--abac-border)] rounded-8 bg-[var(--abac-surface)] p-16" aria-labelledby="result-title" aria-live="polite">
            <h4 id="result-title" class="m-0 text-14 font-semibold">
              试算结果
            </h4>
            <template v-if="result">
              <NAlert :type="result.allowed ? 'success' : result.code === 'POLICY_DENIED' ? 'warning' : 'error'" class="mt-16">
                <template #header>
                  {{ result.allowed ? '允许访问' : result.code === 'POLICY_DENIED' ? '拒绝访问' : '试算失败' }}
                </template>
                {{ result.message }}
              </NAlert>
              <code class="mt-12 block break-anywhere text-12 text-[var(--abac-muted)]">{{ result.code }}</code>
            </template>
            <NEmpty v-else class="my-24 text-center xl:mb-24 xl:mt-48" description="尚未运行试算">
              <template #extra>
                <NText depth="3">
                  填写上下文后，运行试算查看授权结果
                </NText>
              </template>
            </NEmpty>
          </section>
        </div>
        <p class="mb-0 mt-12 text-12 text-[var(--abac-muted)] leading-[1.7]">
          模拟 JSON 仅用于试算。真实请求的主体、资源与环境由服务端生成，方法参数来自本次调用。
        </p>
      </NTabPane>
      <NTabPane name="reference" :tab="`字段与函数参考 (${suggestions.length})`">
        <NInput v-model:value="fieldSearch" clearable placeholder="搜索字段或函数" aria-label="搜索字段或函数" class="mb-12" />
        <NScrollbar class="max-h-340">
          <div class="grid grid-cols-1 gap-x-16 md:grid-cols-2">
            <div v-for="suggestion in filteredSuggestions" :key="suggestion.label" class="grid gap-4 break-anywhere border-b border-[var(--abac-border)] py-10 text-12">
              <code>{{ suggestion.label }}</code>
              <NText depth="3">
                {{ suggestion.detail }}
              </NText>
            </div>
          </div>
          <NEmpty v-if="!filteredSuggestions.length" class="my-24" description="没有匹配的字段或函数" />
        </NScrollbar>
      </NTabPane>
    </NTabs>
  </NCard>
</template>

<script setup>
import { computed, ref } from 'vue'

const props = defineProps({
  context: { type: String, required: true },
  result: { type: Object, default: null },
  suggestions: { type: Array, default: () => [] },
  loading: { type: Boolean, default: false },
  canRun: { type: Boolean, default: false },
})
const emit = defineEmits(['update:context', 'run', 'reset'])
const fieldSearch = ref('')
const filteredSuggestions = computed(() => props.suggestions.filter(item =>
  `${item.label} ${item.detail}`.toLowerCase().includes(fieldSearch.value.trim().toLowerCase()),
))
</script>
