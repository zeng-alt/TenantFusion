<template>
  <CommonPage title="ABAC 权限管理">
    <template #action>
      <NButton :disabled="!permission || loading" secondary @click="refresh">
        <template #icon>
          <i class="i-fe:refresh-cw" />
        </template>
        刷新缓存
      </NButton>
    </template>
    <div class="text-[var(--abac-text)]" :style="workbenchStyle">
      <NAlert v-if="error" class="mb-16" type="error" closable @close="error = ''">
        {{ error }}
      </NAlert>
      <section class="grid grid-cols-1 mb-24 items-center gap-x-24 gap-y-16 border-b border-[var(--abac-border)] pb-20 md:grid-cols-[minmax(0,1fr)_minmax(280px,420px)]" aria-labelledby="scope-title">
        <div>
          <h3 id="scope-title" class="m-0 text-18 font-semibold">
            授权范围
          </h3>
          <p class="mb-0 mt-6 text-13 text-[var(--abac-muted)] leading-relaxed">
            选择方法权限，配置授权策略并验证访问结果。
          </p>
        </div>
        <div>
          <label id="permission-label" class="mb-8 block text-13">方法权限</label>
          <NSelect
            :value="permission" :options="permissionOptions" filterable placeholder="搜索或选择方法权限"
            :disabled="loading" aria-labelledby="permission-label" @update:value="selectPermission"
          />
        </div>
        <div v-if="permission" class="col-span-full flex flex-wrap items-center gap-12 text-12 text-[var(--abac-muted)]">
          <NTag size="small" :bordered="false" type="primary">
            {{ permission }}
          </NTag>
          <span>{{ policies.length }} 条策略</span>
          <span>{{ methodOptions.length }} 个关联方法</span>
        </div>
      </section>
      <NSpin :show="loading">
        <NEmpty v-if="!permissions.length && !loading" class="px-16 py-64" description="当前租户没有绑定 ABAC 的方法权限" />
        <div v-else-if="permission" class="abac-layout grid grid-cols-1 items-start gap-20 lg:grid-cols-[232px_minmax(0,1fr)] xl:grid-cols-[264px_minmax(0,1fr)]">
          <aside class="min-w-0" aria-label="权限策略">
            <NCard size="small">
              <template #header>
                <div class="flex items-center gap-12">
                  <h3 class="m-0 text-16 font-semibold">
                    策略列表
                  </h3>
                  <NTag round size="small" :bordered="false">
                    {{ policies.length }}
                  </NTag>
                </div>
              </template>
              <NButton class="w-full" :disabled="loading" type="primary" secondary @click="create">
                <template #icon>
                  <i class="i-fe:plus" />
                </template>
                新建策略
              </NButton>
              <NEmpty v-if="!policies.length" class="pb-16 pt-32" description="尚未配置策略">
                <template #extra>
                  <NText depth="3">
                    在右侧编写第一条授权规则
                  </NText>
                </template>
              </NEmpty>
              <ul v-else class="grid m-0 mt-16 list-none gap-12 p-0 lt-lg:max-h-280 lt-lg:overflow-y-auto">
                <li
                  v-for="policy in policies" :key="policy.id" class="overflow-hidden border rounded-8 transition-colors hover:border-primary"
                  :class="id === policy.id ? 'border-primary bg-[var(--abac-accent)] shadow-[inset_3px_0_var(--abac-primary)]' : 'border-[var(--abac-border)]'"
                >
                  <button
                    class="block w-full cursor-pointer border-0 bg-transparent px-14 pb-8 pt-14 text-left text-inherit outline-offset--2 disabled:cursor-wait focus-visible:outline-2 focus-visible:outline-primary" type="button" :disabled="loading" :aria-pressed="id === policy.id"
                    :aria-label="`编辑${policy.preAuth ? '前置' : '后置'}策略 ${policy.id}`" @click="edit(policy)"
                  >
                    <span class="flex items-center justify-between gap-12 font-medium">
                      <span>{{ policy.preAuth ? '前置授权' : '后置授权' }}</span>
                      <i v-if="id === policy.id" class="i-fe:check text-primary" aria-label="当前策略" />
                    </span>
                    <span class="line-clamp-3 mt-10 break-anywhere text-12 text-[var(--abac-muted)] leading-[1.7] font-mono">{{ policy.condition }}</span>
                  </button>
                  <div class="flex items-center justify-between gap-12 pb-8 pl-14 pr-10">
                    <span class="break-anywhere text-12 text-[var(--abac-muted)] font-mono">#{{ policy.id }}</span>
                    <NPopconfirm @positive-click="remove(policy)">
                      <template #trigger>
                        <NButton quaternary size="tiny" type="error" :disabled="loading" :aria-label="`删除策略 ${policy.id}`">
                          删除
                        </NButton>
                      </template>
                      删除后将失效该权限的策略缓存，确认删除？
                    </NPopconfirm>
                  </div>
                </li>
              </ul>
            </NCard>
          </aside>
          <div class="grid min-w-0 gap-20">
            <NCard size="small">
              <template #header>
                <div class="flex items-center gap-12">
                  <h3 class="m-0 text-16 font-semibold">
                    {{ id ? '编辑策略' : '新建策略' }}
                  </h3>
                  <NText v-if="id" class="break-anywhere text-12 text-[var(--abac-muted)] font-mono" depth="3">
                    #{{ id }}
                  </NText>
                  <NTag v-else size="small" :bordered="false" type="info">
                    未保存
                  </NTag>
                </div>
              </template>
              <template #header-extra>
                <NButton :disabled="loading || !condition.trim()" type="primary" @click="save">
                  <template #icon>
                    <i class="i-fe:save" />
                  </template>
                  保存策略
                </NButton>
              </template>
              <NForm label-placement="top" :show-feedback="false">
                <div class="grid grid-cols-1 gap-20 2xl:grid-cols-[auto_minmax(0,1fr)]">
                  <NFormItem label="授权阶段">
                    <NRadioGroup
                      :value="preAuth ? 'PRE' : 'POST'" :disabled="loading" name="authorization-phase"
                      @update:value="changePhase($event === 'PRE')"
                    >
                      <NRadioButton value="PRE">
                        前置授权
                      </NRadioButton>
                      <NRadioButton value="POST" :disabled="!postSupported">
                        事务内后置授权
                      </NRadioButton>
                    </NRadioGroup>
                  </NFormItem>
                  <NFormItem v-if="methodOptions.length" label="关联方法">
                    <NSelect
                      v-model:value="method" :disabled="loading" :options="methodOptions"
                      aria-label="关联方法" @update:value="resetSample"
                    />
                  </NFormItem>
                </div>
                <p v-if="preAuth" class="mb-20 mt-12 text-12 text-[var(--abac-muted)]">
                  方法执行前检查规则，通过后才允许访问。
                </p>
                <NAlert v-else type="info" class="mb-16">
                  后置规则在方法返回后、事务提交前执行；拒绝会回滚写入。调用时需要活动事务。
                </NAlert>
                <NAlert v-if="schema && !schema.methods.length" type="warning" class="mb-16">
                  该权限尚未绑定授权方法，请在服务方法声明对应权限。
                </NAlert>
                <div class="mb-12 mt-20 flex flex-wrap items-center justify-between gap-12 border-t border-[var(--abac-border)] pt-18 text-12">
                  <h4 class="m-0 text-14 font-semibold">
                    授权表达式
                  </h4>
                  <NText depth="3">
                    表达式为 true 时允许访问
                  </NText>
                </div>
                <SpelEditor v-model="condition" :schema="schema" :pre-auth="preAuth" :method="method" @run="simulate" />
                <p class="mb-0 mt-12 text-12 text-[var(--abac-muted)] leading-[1.7]">
                  输入 principal.、resource. 或 # 查看字段补全；Ctrl / ⌘ + Enter 运行试算。
                </p>
              </NForm>
            </NCard>
            <PolicyTools
              v-model:context="context" :result="result" :suggestions="suggestions" :loading="loading"
              :can-run="!!condition.trim()" @run="simulate" @reset="resetSample"
            />
          </div>
        </div>
        <NEmpty v-else class="px-16 py-64" description="请先选择方法权限" />
      </NSpin>
    </div>
  </CommonPage>
</template>

<script setup>
import { useThemeVars } from 'naive-ui'
import { computed, onMounted } from 'vue'
import PolicyTools from './components/PolicyTools.vue'
import SpelEditor from './components/SpelEditor.vue'
import { useAbacWorkbench } from './useAbacWorkbench.js'

defineOptions({ name: 'AbacMgt' })
const {
  permissions,
  policies,
  permission,
  preAuth,
  id,
  condition,
  schema,
  method,
  context,
  result,
  loading,
  error,
  permissionOptions,
  methodOptions,
  postSupported,
  suggestions,
  init,
  selectPermission,
  changePhase,
  edit,
  create,
  simulate,
  save,
  remove,
  refresh,
  resetSample,
} = useAbacWorkbench()
const themeVars = useThemeVars()
const workbenchStyle = computed(() => ({
  '--abac-primary': themeVars.value.primaryColor,
  '--abac-accent': themeVars.value.buttonColor2,
  '--abac-border': themeVars.value.borderColor,
  '--abac-text': themeVars.value.textColor2,
  '--abac-muted': themeVars.value.textColor3,
  '--abac-surface': themeVars.value.tableHeaderColor,
}))
onMounted(init)
</script>
