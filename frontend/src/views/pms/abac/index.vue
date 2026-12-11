<template>
  <CommonPage title="ABAC 权限管理">
    <div class="abac-layout" :style="{ '--abac-line': theme.dividerColor, '--abac-hover': theme.hoverColor, '--abac-active': theme.primaryColor }">
      <aside class="abac-directory min-w-0" aria-labelledby="abac-directory-heading">
        <h2 id="abac-directory-heading" class="mb-12 mt-0 text-16 font-600">
          方法权限
        </h2>
        <NInput
          v-model:value="keyword" clearable :maxlength="256" placeholder="搜索权限名称或编码"
          :input-props="{ 'aria-label': '搜索权限名称或编码' }"
        >
          <template #prefix>
            <i class="i-lucide:search" aria-hidden="true" />
          </template>
        </NInput>
        <NAlert v-if="servicesFailed" type="error" class="mt-10">
          服务列表加载失败。
          <NButton text type="primary" class="ml-8" @click="loadServices">
            重试
          </NButton>
        </NAlert>
        <div v-else-if="services.length > 1" class="mt-10 flex flex-wrap gap-6" role="group" aria-label="所属服务">
          <NButton
            v-for="service in ['', ...services]" :key="service" size="small"
            :type="service === serviceId ? 'primary' : 'default'" :secondary="service === serviceId"
            :aria-pressed="service === serviceId" @click="selectService(service)"
          >
            {{ service || '全部服务' }}
          </NButton>
        </div>

        <NSpin :show="directory.loading" class="mt-12">
          <NAlert v-if="directory.error" type="error">
            {{ directory.error }}
            <NButton text type="primary" class="ml-8" @click="loadDirectory(directory.page)">
              重试
            </NButton>
          </NAlert>
          <ul v-else-if="directory.items.length" class="grid m-0 list-none gap-4 p-0">
            <li v-for="permission in directory.items" :key="[permission.serviceId, permission.code].join('/')">
              <button
                type="button" class="abac-option w-full rounded-6 px-10 py-9 text-left"
                :aria-pressed="permission.serviceId === selected?.serviceId && permission.code === selected?.code"
                @click="selectPermission(permission)"
              >
                <span class="break-all font-600">{{ permission.name || permission.code }}</span>
                <span class="mt-3 flex flex-wrap gap-x-8 break-all text-12 opacity-75">
                  <span>{{ permission.serviceId }}</span>
                  <code>{{ permission.code }}</code>
                </span>
              </button>
            </li>
          </ul>
          <NEmpty v-else-if="!directory.loading" class="py-24" :description="keyword.trim() ? '未找到匹配权限' : '暂无方法权限'" />
        </NSpin>
        <div v-if="directory.total" class="mt-14 flex flex-wrap items-center justify-between gap-8">
          <span class="text-12 opacity-75" aria-live="polite">共 {{ directory.total }} 项</span>
          <NPagination
            size="small" :page="directory.page" :page-size="DIRECTORY_SIZE"
            :item-count="directory.total" :page-slot="3" :disabled="directory.loading" @update:page="loadDirectory"
          />
        </div>
      </aside>

      <section class="min-w-0 py-14" aria-label="授权策略">
        <template v-if="selected">
          <header class="abac-divider flex flex-wrap items-center justify-between gap-12 pb-14">
            <div class="min-w-0">
              <h2 class="m-0 break-all text-20 font-600">
                {{ selected.name || selected.code }}
              </h2>
              <div class="mt-4 flex flex-wrap gap-x-8 break-all text-12 opacity-75">
                <span>{{ selected.serviceId }}</span>
                <code>{{ selected.code }}</code>
              </div>
            </div>
            <div v-if="selected.editorAvailable" class="flex flex-wrap gap-8">
              <AbacRoleGrants v-if="isAdmin()" :permission="selected.code" />
              <NButton secondary :loading="refreshing" @click="refreshCache">
                刷新缓存
              </NButton>
              <NButton type="primary" tag="a" :href="editorUrl()" target="_blank" rel="noopener" aria-label="在新标签页新建策略">
                <template #icon>
                  <i class="i-lucide:plus" aria-hidden="true" />
                </template>
                新建策略
              </NButton>
            </div>
          </header>

          <div class="my-12 flex flex-wrap items-center justify-between gap-8">
            <h3 class="m-0 text-15 font-600">
              授权策略
            </h3>
            <NInput
              v-model:value="policyKeyword" clearable :maxlength="256" class="max-w-260"
              placeholder="搜索策略 ID 或表达式" :input-props="{ 'aria-label': '搜索策略 ID 或表达式' }"
            >
              <template #prefix>
                <i class="i-lucide:search" aria-hidden="true" />
              </template>
            </NInput>
          </div>
          <NRadioGroup :value="phase" size="small" aria-label="授权阶段筛选" @update:value="selectPhase">
            <NRadioButton value="all">
              全部阶段
            </NRadioButton>
            <NRadioButton value="pre">
              前置授权
            </NRadioButton>
            <NRadioButton value="post">
              后置授权
            </NRadioButton>
          </NRadioGroup>
          <NAlert v-if="!selected.editorAvailable" type="info" class="mt-12">
            当前工作台未加载该服务的方法元数据，可查看该服务已保存的策略。
          </NAlert>

          <MeCrud
            :key="JSON.stringify([selected.serviceId, selected.code])"
            ref="policyTable"
            class="mt-12"
            column-settings-key="abac-policies"
            :columns="policyColumns"
            :get-data="getPolicies"
            :batch-sort="canReorder ? reorderPolicy : null"
            :drag-sort="{ columnPath: 'dragSort', disabled: moving }"
            :flex-height="false"
            :scroll-x="740"
          >
            <template #empty="{ error, loading }">
              <NAlert v-if="error" type="error">
                {{ error.detail || error.message || '授权策略加载失败' }}
                <NButton text type="primary" class="ml-8" @click="policyTable?.handleSearch(true)">
                  重试
                </NButton>
              </NAlert>
              <NEmpty
                v-else-if="!loading" class="py-28"
                :description="phase !== 'all' || policyKeyword.trim() ? '未找到匹配策略' : '该权限尚未配置策略'"
              />
            </template>
          </MeCrud>
          <NModal
            v-model:show="positionDialogOpen"
            preset="dialog"
            title="移动策略"
            positive-text="保存"
            negative-text="取消"
            :loading="moving"
            :positive-button-props="{ disabled: !targetPosition }"
            @positive-click="moveToPosition"
          >
            <NInputNumber
              v-model:value="targetPosition"
              :min="1"
              :precision="0"
              placeholder="输入当前阶段的目标位置"
              aria-label="目标执行位置"
            />
          </NModal>
        </template>
        <NEmpty v-else class="py-48" description="选择一项方法权限查看策略" />
      </section>
    </div>
  </CommonPage>
</template>

<script setup>
import { useEventListener, watchDebounced } from '@vueuse/core'
import { NButton, NPopconfirm, NTag, useThemeVars } from 'naive-ui'
import { computed, h, onMounted, reactive, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { MeCrud } from '@/components'
import { useUserStore } from '@/store'
import { isAdmin } from '@/utils'
import { getActiveTenant } from '@/utils/active-tenant'
import api from './api.js'
import AbacRoleGrants from './components/AbacRoleGrants.vue'

defineOptions({ name: 'AbacMgt' })

const DIRECTORY_SIZE = 12
const theme = useThemeVars()
const router = useRouter()
const user = useUserStore()
const services = ref([])
const servicesFailed = ref(false)
const serviceId = ref('')
const keyword = ref('')
const selected = ref(null)
const phase = ref('all')
const policyKeyword = ref('')
const policyTable = ref(null)
const refreshing = ref(false)
const deleting = ref(null)
const moving = ref(false)
const positionDialogOpen = ref(false)
const policyToMove = ref(null)
const targetPosition = ref(null)

const canReorder = computed(() => selected.value?.editorAvailable
  && phase.value !== 'all'
  && !policyKeyword.value.trim())
const { state: directory, load: loadDirectory } = usePage(DIRECTORY_SIZE, pageNo => api.pagePermissions({
  pageNo,
  pageSize: DIRECTORY_SIZE,
  serviceId: serviceId.value,
  keyword: keyword.value.trim(),
}), '权限目录加载失败')

const policyColumns = computed(() => {
  const columns = [
    {
      title: '执行顺序',
      key: 'executionOrder',
      width: 112,
      defaultVisible: false,
      render: policy => canReorder.value && policy.executionOrder != null
        ? h(NButton, {
            'text': true,
            'type': 'primary',
            'aria-label': `移动策略 ${policy.id}，当前第 ${policy.executionOrder} 位`,
            'onClick': () => openPositionDialog(policy),
          }, { default: () => policy.executionOrder })
        : policy.executionOrder ?? '—',
    },
    {
      title: '策略 ID',
      key: 'id',
      width: 212,
      render: policy => h('code', { class: 'whitespace-nowrap text-12' }, `#${policy.id}`),
    },
    {
      title: '授权阶段',
      key: 'preAuth',
      width: 112,
      render: policy => h(NTag, {
        size: 'small',
        type: policy.preAuth ? 'success' : 'info',
        bordered: false,
      }, { default: () => policy.preAuth ? '前置授权' : '后置授权' }),
    },
    {
      title: '授权表达式',
      key: 'condition',
      render: policy => h('code', { class: 'whitespace-pre-wrap break-anywhere' }, policy.condition),
    },
  ]
  if (canReorder.value)
    columns.unshift({ key: 'dragOrder', path: 'dragSort' })
  if (selected.value?.editorAvailable) {
    columns.push({
      title: '操作',
      key: 'actions',
      width: 100,
      fixed: 'right',
      render: policy => h('div', { class: 'flex gap-12' }, [
        h(NButton, {
          'text': true,
          'type': 'primary',
          'tag': 'a',
          'href': editorUrl(policy.id),
          'target': '_blank',
          'rel': 'noopener',
          'aria-label': `在新标签页编辑策略 ${policy.id}`,
        }, { default: () => '编辑' }),
        h(NPopconfirm, { onPositiveClick: () => removePolicy(policy) }, {
          trigger: () => h(NButton, {
            text: true,
            type: 'error',
            disabled: deleting.value !== null,
            loading: deleting.value === policy.id,
          }, { default: () => '删除' }),
          default: () => '确认删除这条授权策略？',
        }),
      ]),
    })
  }
  return columns
})

async function getPolicies(pagination) {
  const { serviceId, code: permission } = selected.value
  const response = await api.pagePolicies({
    ...pagination,
    serviceId,
    permission,
    preAuth: phase.value === 'all' ? undefined : phase.value === 'pre',
    keyword: policyKeyword.value.trim(),
    sort: 'executionOrder',
    order: 'asc',
  })
  if (!Array.isArray(response.data?.pageData))
    throw new Error('授权策略加载失败')
  return response
}

function usePage(pageSize, request, errorText) {
  const state = reactive({ page: 1, total: 0, items: [], loading: false, error: '' })
  let latestRequest = 0
  async function load(pageNo = 1) {
    const requestId = ++latestRequest
    Object.assign(state, { page: pageNo, items: [], loading: true, error: '' })
    try {
      const response = await request(pageNo)
      if (requestId !== latestRequest)
        return
      if (response && !Array.isArray(response.data?.pageData))
        throw new Error(errorText)
      const { total = 0, pageData = [] } = response?.data ?? {}
      const lastPage = Math.max(1, Math.ceil(total / pageSize))
      if (pageNo > lastPage) {
        await load(lastPage)
        return
      }
      Object.assign(state, { total, items: pageData ?? [] })
    }
    catch (error) {
      if (requestId === latestRequest) {
        state.total = 0
        state.error = error.detail || error.message || errorText
      }
    }
    finally {
      if (requestId === latestRequest)
        state.loading = false
    }
  }
  return { state, load }
}

async function loadServices() {
  servicesFailed.value = false
  try {
    const { data } = await api.permissionServices()
    if (!Array.isArray(data) || data.some(service => typeof service !== 'string'))
      throw new Error('服务列表格式错误')
    services.value = data
  }
  catch {
    servicesFailed.value = true
  }
}

function selectService(service) {
  if (serviceId.value === service)
    return
  serviceId.value = service
  if (service && selected.value?.serviceId !== service)
    selectPermission(null)
  loadDirectory()
}

function selectPermission(permission) {
  if (permission && selected.value?.code === permission.code && selected.value.serviceId === permission.serviceId)
    return
  selected.value = permission
  phase.value = 'all'
  policyKeyword.value = ''
}

function selectPhase(value) {
  phase.value = value
  policyTable.value?.handleSearch()
}

async function movePolicy(policy, position) {
  if (moving.value)
    return false
  const { serviceId, code: permission } = selected.value
  moving.value = true
  try {
    const { data: changed } = await api.move(policy.id, { serviceId, permission, preAuth: policy.preAuth, position })
    if (changed)
      window.$message.success('执行顺序已保存')
    return true
  }
  catch {
    // 请求拦截器显示错误。
    return false
  }
  finally {
    moving.value = false
  }
}

function reorderPolicy({ data, newIndex, pageNo, pageSize }) {
  return movePolicy(data[newIndex], (pageNo - 1) * pageSize + newIndex + 1)
}

function openPositionDialog(policy) {
  policyToMove.value = policy
  targetPosition.value = policy.executionOrder
  positionDialogOpen.value = true
}

async function moveToPosition() {
  if (!targetPosition.value || !await movePolicy(policyToMove.value, targetPosition.value))
    return false
  await policyTable.value?.handleSearch(true)
  return true
}

function editorUrl(id) {
  return router.resolve({
    name: 'AbacPolicyEditor',
    query: {
      serviceId: selected.value.serviceId,
      permission: selected.value.code,
      tenant: getActiveTenant() || user.tenant,
      id,
    },
  }).href
}

async function refreshCache() {
  refreshing.value = true
  try {
    await api.refresh(selected.value.code)
    window.$message.success('当前实例缓存已刷新')
  }
  catch {
    // 请求拦截器显示错误。
  }
  finally {
    refreshing.value = false
  }
}

async function removePolicy(policy) {
  const permission = selected.value
  deleting.value = policy.id
  try {
    await api.delete(policy.id)
    if (selected.value === permission)
      await policyTable.value?.handleSearch(true)
    window.$message.success('策略已删除')
  }
  catch {
    // 请求拦截器显示错误。
  }
  finally {
    deleting.value = null
  }
}

watchDebounced(keyword, () => loadDirectory(), { debounce: 250 })
watch(selected, () => policyTable.value?.handleSearch(), { flush: 'post' })
watchDebounced(policyKeyword, () => policyTable.value?.handleSearch(), { debounce: 250 })
useEventListener(window, 'focus', () => policyTable.value?.handleSearch(true))
onMounted(async () => {
  await Promise.all([loadServices(), loadDirectory()])
  if (!selected.value && directory.items.length)
    selectPermission(directory.items.find(permission => permission.code === 'user:update') ?? directory.items[0])
})
</script>

<style scoped>
.abac-layout {
  display: grid;
  grid-template-columns: minmax(236px, 30%) minmax(0, 1fr);
  gap: 20px;
}

.abac-directory {
  border-right: 1px solid var(--abac-line);
  padding: 14px 16px 14px 0;
}

.abac-divider {
  border-bottom: 1px solid var(--abac-line);
}

.abac-option {
  border: 1px solid transparent;
  background: transparent;
  color: inherit;
}

.abac-option:hover {
  background: var(--abac-hover);
}

.abac-option[aria-pressed='true'] {
  border-color: var(--abac-line);
  border-left: 3px solid var(--abac-active);
  background: var(--abac-hover);
}

@media (max-width: 760px) {
  .abac-layout {
    grid-template-columns: minmax(0, 1fr);
    gap: 8px;
  }

  .abac-directory {
    padding-right: 0;
    border-right: 0;
    border-bottom: 1px solid var(--abac-line);
  }
}
</style>
