<template>
  <main class="abac-editor" :style="{ '--abac-surface': theme.bodyColor }">
    <NScrollbar class="h-full" trigger="none">
      <div class="mx-auto max-w-1320 p-14 md:p-24">
        <header class="mb-14 flex flex-wrap items-end justify-between gap-12">
          <div class="min-w-0">
            <RouterLink to="/pms/abac" class="mb-10 inline-flex items-center gap-6 text-primary">
              <i class="i-lucide:arrow-left" aria-hidden="true" />
              ABAC 权限管理
            </RouterLink>
            <h1 class="m-0 break-all text-22 font-600">
              {{ id ? `编辑策略 #${id}` : '新建策略' }}
            </h1>
            <div class="mt-5 flex flex-wrap gap-x-10 break-all text-13 opacity-75">
              <span>{{ target.serviceId }}</span>
              <code>{{ target.permission }}</code>
              <span v-if="target.tenant">租户 {{ target.tenant }}</span>
            </div>
          </div>
          <NButton v-if="schema" type="primary" :disabled="!canRun" :loading="saving" @click="savePolicy">
            保存策略
          </NButton>
        </header>

        <NAlert v-if="loadError" type="error">
          {{ loadError }}
          <NButton text type="primary" class="ml-8" @click="load">
            重试
          </NButton>
        </NAlert>
        <NAlert v-if="actionError" type="error" class="mb-14">
          {{ actionError }}
        </NAlert>
        <NSpin :show="loading" class="min-h-180">
          <div v-if="schema" class="abac-editor-layout">
            <aside class="min-w-0" aria-labelledby="abac-field-tree-heading">
              <NCard size="small">
                <template #header>
                  <h2 id="abac-field-tree-heading" class="m-0 text-16 font-600">
                    字段树
                  </h2>
                </template>
                <AbacFieldTree
                  :schema="schema" :method="method" :pre-auth="preAuth" :disabled="busy"
                  @insert="expressionEditor?.insert($event)"
                />
              </NCard>
            </aside>

            <div class="grid min-w-0 gap-14">
              <NCard size="small">
                <div class="mb-14 flex flex-wrap gap-x-18 gap-y-12">
                  <label class="grid gap-5">
                    <span class="font-600">授权阶段</span>
                    <NSelect
                      class="min-w-154" :value="preAuth ? 'pre' : 'post'" :options="phaseOptions"
                      :disabled="busy" aria-label="授权阶段" @update:value="changePhase($event === 'pre')"
                    />
                  </label>
                  <label v-if="methodOptions.length" class="grid min-w-0 flex-1 gap-5">
                    <span class="font-600">关联方法</span>
                    <NSelect
                      v-if="methodOptions.length > 1" class="min-w-0" :value="method" :options="methodOptions"
                      :disabled="busy" aria-label="关联方法" @update:value="changeMethod"
                    />
                    <NText v-else class="break-all" depth="3">
                      {{ method }}
                    </NText>
                  </label>
                </div>
                <NAlert v-if="!schema.methods.length" type="warning" class="mb-12">
                  该权限尚未绑定授权方法。
                </NAlert>
                <h2 class="mb-8 mt-0 text-16 font-600">
                  授权表达式 <span class="ml-4 text-12 font-normal font-mono opacity-70">SpEL</span>
                </h2>
                <SpelEditor
                  ref="expressionEditor" v-model="condition" :schema="schema" :pre-auth="preAuth" :method="method"
                  :disabled="busy" @run="simulate"
                />
              </NCard>

              <NCard size="small">
                <PolicyTools
                  v-model:context="context" :result="result" :can-run="canRun" :disabled="busy" :running="simulating"
                  @run="simulate" @reset="resetSample"
                />
              </NCard>
            </div>
          </div>
        </NSpin>
      </div>
    </NScrollbar>
  </main>
</template>

<script setup>
import { useThemeVars } from 'naive-ui'
import { computed, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import AbacFieldTree from './components/AbacFieldTree.vue'
import PolicyTools from './components/PolicyTools.vue'
import SpelEditor from './components/SpelEditor.vue'
import { useAbacWorkbench } from './useAbacWorkbench.js'

defineOptions({ name: 'AbacPolicyEditor' })

const route = useRoute()
const router = useRouter()
const theme = useThemeVars()
const expressionEditor = ref(null)
const phaseOptions = [
  { label: '前置授权', value: 'pre' },
  { label: '事务内后置授权', value: 'post' },
]
const target = computed(() => ({
  id: queryString('id'),
  permission: queryString('permission'),
  serviceId: queryString('serviceId'),
  tenant: queryString('tenant'),
}))
const {
  id,
  preAuth,
  condition,
  schema,
  method,
  context,
  result,
  loading,
  saving,
  simulating,
  loadError,
  actionError,
  methodOptions,
  busy,
  canRun,
  load,
  resetSample,
  changeMethod,
  changePhase,
  simulate,
  save,
} = useAbacWorkbench(target)

function queryString(key) {
  const value = route.query[key]
  return typeof value === 'string' ? value : ''
}

async function savePolicy() {
  const savedId = await save()
  if (savedId && !target.value.id)
    await router.replace({ name: 'AbacPolicyEditor', query: { ...route.query, id: savedId } })
}
</script>

<style scoped>
.abac-editor {
  height: 100vh;
  height: 100dvh;
  background: var(--abac-surface);
}

.abac-editor-layout {
  display: grid;
  grid-template-columns: minmax(218px, 25%) minmax(0, 1fr);
  gap: 14px;
}

@media (max-width: 760px) {
  .abac-editor-layout {
    grid-template-columns: minmax(0, 1fr);
  }
}
</style>
