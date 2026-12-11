<template>
  <CommonPage title="数据权限管理">
    <template #action>
      <NButton type="primary" :disabled="!optionsReady || saving" @click="edit()">
        <template #icon>
          <i class="i-lucide:plus" />
        </template>
        新增规则
      </NButton>
    </template>

    <NAlert v-if="optionsError" type="error" class="mb-16">
      角色或部门加载失败。
      <NButton text type="primary" class="ml-8" @click="loadOptions">
        重试
      </NButton>
    </NAlert>

    <div class="permission-workbench">
      <aside class="directory-pane min-w-0" aria-labelledby="permission-directory-heading">
        <h3 id="permission-directory-heading" class="mb-12 mt-0 text-15 font-600">
          权限目录
        </h3>
        <NAlert v-if="servicesError" type="error" class="mb-10">
          服务列表加载失败。
          <NButton text type="primary" class="ml-8" @click="loadServices">
            重试
          </NButton>
        </NAlert>
        <PermissionDirectory :model-value="selectedPermission" :services="services" @update:model-value="selectPermission" @service-change="changeService" />
      </aside>

      <section class="min-w-0 py-16" aria-label="数据权限规则">
        <template v-if="selectedPermission">
          <header class="border-b pb-14" :style="{ borderColor: theme.dividerColor }">
            <div class="flex flex-wrap items-center gap-8">
              <h3 class="m-0 break-all text-20 font-600">
                {{ selectedPermission.name || selectedPermission.code }}
              </h3>
              <NTag v-if="!selectedPermission.enabled" size="small" type="warning" :bordered="false">
                权限已停用
              </NTag>
            </div>
            <div class="mt-6 flex flex-wrap gap-x-8 break-all text-12 opacity-75">
              <span>{{ selectedPermission.serviceId }}</span>
              <code class="font-mono">{{ selectedPermission.code }}</code>
              <span v-if="selectedPermission.resource">{{ selectedPermission.resource }}</span>
            </div>
          </header>
          <div class="mb-8 mt-14 flex items-center justify-between gap-8">
            <h4 class="m-0 text-14 font-600">
              已配置规则
            </h4>
            <span v-if="!rulesLoading && !rulesError" class="text-12 opacity-75" aria-live="polite">{{ ruleTotal }} 条</span>
          </div>
          <NInput
            v-model:value="roleKeyword" clearable :maxlength="128" placeholder="搜索角色名称或编码"
            :input-props="{ 'aria-label': '搜索角色名称或编码' }"
          >
            <template #prefix>
              <i class="i-lucide:search" aria-hidden="true" />
            </template>
          </NInput>
          <NAlert v-if="rulesError" type="error" class="mt-12">
            规则加载失败。
            <NButton text type="primary" class="ml-8" @click="loadRules(rulePage)">
              重试
            </NButton>
          </NAlert>
          <NDataTable
            v-else class="mt-12" :bordered="false" size="small" :data="rules" :columns="columns"
            :loading="rulesLoading" :row-key="row => row.id" :pagination="false"
          >
            <template #empty>
              <NEmpty v-if="!rulesLoading" :description="roleKeyword.trim() ? '没有匹配的角色规则' : '该权限暂无规则'" />
            </template>
          </NDataTable>
          <PermissionPagination
            v-if="!rulesError" class="mt-12 justify-end" :page="rulePage"
            :page-size="RULE_PAGE_SIZE" :total="ruleTotal" :disabled="rulesLoading"
            @update:page="loadRules"
          />
        </template>
        <NEmpty v-else class="py-40" description="选择一项权限查看规则" />
      </section>
    </div>

    <NModal
      v-model:show="editorOpen" preset="card" :title="form.id ? '编辑规则' : '新增规则'"
      :mask-closable="!saving" :close-on-esc="!saving" :closable="!saving" style="width: min(520px, 92vw)"
    >
      <NForm label-placement="top" :disabled="saving">
        <NFormItem label="查询权限" required>
          <div class="w-full">
            <div v-if="formPermission" class="mb-8 flex flex-wrap items-center justify-between gap-8">
              <div class="min-w-0 break-all">
                <div>{{ formPermission.name || formPermission.code }}</div>
                <div class="text-12 opacity-75">
                  {{ formPermission.serviceId }} · {{ formPermission.code }}
                </div>
              </div>
              <NButton size="small" secondary :disabled="saving" @click="choosingPermission = !choosingPermission">
                {{ choosingPermission ? '收起目录' : '更换权限' }}
              </NButton>
            </div>
            <PermissionDirectory
              v-if="choosingPermission || !formPermission" :model-value="formPermission" :services="services"
              enabled-only :inert="saving" @update:model-value="setFormPermission"
            />
          </div>
        </NFormItem>
        <NFormItem label="角色" required>
          <NSelect
            v-model:value="form.roleCode" :options="editorRoleOptions" filterable placeholder="搜索角色名称或编码"
          />
        </NFormItem>
        <NFormItem label="数据范围" required>
          <NSelect v-model:value="form.scope" :options="scopeOptions" :loading="scopeLoading" placeholder="选择数据范围" />
        </NFormItem>
        <NFormItem v-if="form.scope === 'DEPT_SET'" label="指定部门" required>
          <div class="w-full">
            <NInput v-model:value="departmentKeyword" size="small" clearable placeholder="搜索部门" />
            <NTree
              v-model:checked-keys="form.departmentIds" class="mt-6 max-h-160 overflow-y-auto"
              :data="departmentOptions" :pattern="departmentKeyword" :disabled="saving"
              :show-irrelevant-nodes="false" block-line checkable
            />
          </div>
        </NFormItem>
        <NFormItem label="状态">
          <NSwitch v-model:value="form.enabled">
            <template #checked>
              启用
            </template>
            <template #unchecked>
              停用
            </template>
          </NSwitch>
        </NFormItem>
      </NForm>
      <template #footer>
        <div class="flex justify-end gap-12">
          <NButton :disabled="saving" @click="editorOpen = false">
            取消
          </NButton>
          <NButton type="primary" :disabled="!canSave" :loading="saving" @click="save">
            保存
          </NButton>
        </div>
      </template>
    </NModal>
  </CommonPage>
</template>

<script setup>
import { watchDebounced } from '@vueuse/core'
import { NButton, NPopconfirm, NTag, useThemeVars } from 'naive-ui'
import { computed, h, onMounted, ref } from 'vue'
import { useDict } from '@/composables'
import userApi from '../user/api.js'
import api from './api.js'
import PermissionDirectory from './components/PermissionDirectory.vue'
import PermissionPagination from './components/PermissionPagination.vue'

defineOptions({ name: 'DataPermissionMgt' })

const { options: scopeOptions, loading: scopeLoading, getLabel: scopeLabel } = useDict('data_permission_scope')
const RULE_PAGE_SIZE = 10
const theme = useThemeVars()
const services = ref([])
const servicesError = ref(false)
const selectedPermission = ref(null)
const roleKeyword = ref('')
const rules = ref([])
const rulePage = ref(1)
const ruleTotal = ref(0)
const rulesLoading = ref(false)
const rulesError = ref(false)
let latestRuleRequest = 0

const roleOptions = ref([])
const administratorName = ref(null)
const departmentOptions = ref([])
const departmentNames = ref(new Map())
const optionsReady = ref(false)
const optionsError = ref(false)
const editorOpen = ref(false)
const formPermission = ref(null)
const choosingPermission = ref(false)
const departmentKeyword = ref('')
const saving = ref(false)
const deleting = ref(null)
const form = ref({ departmentIds: [] })
const roleNames = computed(() => new Map(roleOptions.value.map(role => [role.value, role.label])))
const editorRoleOptions = computed(() => roleOptions.value.map(({ label, value }) => ({
  label: label && label !== value ? `${label} · ${value}` : value,
  value,
})))
const canSave = computed(() => formPermission.value?.enabled && roleNames.value.has(form.value.roleCode)
  && scopeOptions.value.some(option => option.value === form.value.scope && !option.disabled)
  && (form.value.scope !== 'DEPT_SET' || form.value.departmentIds.length > 0))

async function loadRules(pageNo = 1) {
  const permission = selectedPermission.value
  if (!permission)
    return
  const requestId = ++latestRuleRequest
  rulePage.value = pageNo
  rulesLoading.value = true
  rulesError.value = false
  try {
    const { data } = await api.page({
      permission: permission.code,
      serviceId: permission.serviceId,
      roleKeyword: roleKeyword.value.trim(),
      pageNo,
      pageSize: RULE_PAGE_SIZE,
    })
    if (requestId !== latestRuleRequest)
      return
    const lastPage = Math.max(1, Math.ceil(data.total / RULE_PAGE_SIZE))
    if (pageNo > lastPage) {
      await loadRules(lastPage)
      return
    }
    rules.value = data.pageData ?? []
    ruleTotal.value = data.total
  }
  catch {
    if (requestId === latestRuleRequest)
      rulesError.value = true
  }
  finally {
    if (requestId === latestRuleRequest)
      rulesLoading.value = false
  }
}

function selectPermission(permission) {
  selectedPermission.value = permission
  roleKeyword.value = ''
  rules.value = []
  ruleTotal.value = 0
  loadRules()
}

function changeService(serviceId) {
  if (serviceId && selectedPermission.value?.serviceId !== serviceId) {
    latestRuleRequest += 1
    selectPermission(null)
  }
}

const columns = [
  { title: '角色', key: 'roleCode', render: (row) => {
    const name = row.systemAuthorized ? administratorName.value : roleNames.value.get(row.roleCode)
    return h('div', { class: 'break-all' }, [
      h('div', name ?? row.roleCode),
      name && h('code', { class: 'text-12 opacity-75 font-mono' }, row.roleCode),
    ])
  } },
  { title: '数据范围', key: 'scope', render: (row) => {
    if (row.systemAuthorized)
      return scopeLabel('ALL')
    return [
      h('div', scopeLabel(row.scope)),
      row.scope === 'DEPT_SET' && h('div', { class: 'text-12 opacity-60' }, row.departmentIds.map(id => departmentNames.value.get(String(id)) ?? id).join('、')),
    ]
  } },
  { title: '状态', key: 'enabled', width: 82, render: (row) => {
    if (row.systemAuthorized)
      return h(NTag, { type: 'info', size: 'small', bordered: false }, () => '系统授权')
    return h(NTag, { type: row.enabled ? 'success' : 'default', size: 'small', bordered: false }, () => row.enabled ? '启用' : '停用')
  } },
  { title: '操作', key: 'actions', width: 86, render: row => h('div', { class: 'flex flex-wrap gap-4' }, [
    h(NButton, {
      size: 'small',
      text: true,
      type: 'primary',
      disabled: row.systemAuthorized || !optionsReady.value || saving.value,
      onClick: () => edit(row),
    }, () => '编辑'),
    h(NPopconfirm, { onPositiveClick: () => remove(row.id) }, {
      trigger: () => h(NButton, { size: 'small', text: true, type: 'error', loading: deleting.value === row.id, disabled: deleting.value !== null }, () => '删除'),
      default: () => '删除这条数据权限规则？',
    }),
  ]) },
]

async function loadServices() {
  servicesError.value = false
  try {
    const { data } = await api.permissionServices()
    services.value = data
  }
  catch {
    servicesError.value = true
  }
}

async function loadOptions() {
  optionsError.value = false
  try {
    const [{ data: roleConfig }, departments] = await Promise.all([
      api.roleOptions(),
      userApi.getAllDepts(),
    ])
    roleOptions.value = roleConfig.roles.map(({ code, name }) => ({ value: code, label: name }))
    administratorName.value = roleConfig.administratorAll ? roleConfig.administratorName : null
    departmentNames.value = new Map()
    departmentOptions.value = (departments.data ?? []).map(departmentOption)
    optionsReady.value = true
  }
  catch {
    optionsError.value = true
  }
}

function departmentOption(department) {
  const key = String(department.deptId)
  departmentNames.value.set(key, department.deptName)
  return {
    key,
    label: department.deptName,
    disabled: !department.enabled,
    children: department.children?.length ? department.children.map(departmentOption) : undefined,
  }
}

function edit(row) {
  form.value = row
    ? { ...row, departmentIds: row.departmentIds.map(String) }
    : { roleCode: null, scope: 'SELF', departmentIds: [], enabled: true }
  const currentPermission = selectedPermission.value
  formPermission.value = row || currentPermission?.enabled ? currentPermission : null
  choosingPermission.value = Boolean(formPermission.value && !formPermission.value.enabled)
  departmentKeyword.value = ''
  editorOpen.value = true
}

function setFormPermission(permission) {
  formPermission.value = permission
  choosingPermission.value = false
}

async function save() {
  if (!canSave.value || saving.value)
    return
  saving.value = true
  try {
    const { id, roleCode, scope, departmentIds, enabled } = form.value
    const { code, serviceId } = formPermission.value
    const command = { permission: code, serviceId, roleCode, scope, departmentIds: scope === 'DEPT_SET' ? departmentIds : [], enabled }
    await (id ? api.update(id, command) : api.create(command))
    editorOpen.value = false
    window.$message.success('规则已保存')
    if (selectedPermission.value?.code === code && selectedPermission.value.serviceId === serviceId) {
      loadRules(id ? rulePage.value : 1)
    }
    else {
      selectPermission(formPermission.value)
    }
  }
  catch {
    // 接口拦截器展示错误，保留表单便于修正。
  }
  finally {
    saving.value = false
  }
}

async function remove(id) {
  deleting.value = id
  try {
    await api.delete(id)
    window.$message.success('规则已删除')
    loadRules(rulePage.value)
  }
  catch {
    return false
  }
  finally {
    deleting.value = null
  }
  return true
}

onMounted(() => {
  loadServices()
  loadOptions()
})
watchDebounced(roleKeyword, () => loadRules(), { debounce: 250 })
</script>

<style scoped>
.permission-workbench {
  display: grid;
  grid-template-columns: minmax(240px, 36%) minmax(0, 1fr);
  gap: 18px;
}

.directory-pane {
  padding: 16px;
  border: 1px solid v-bind('theme.dividerColor');
  border-radius: 8px;
  background: color-mix(in srgb, v-bind('theme.textColor3') 4%, transparent);
}

@media (max-width: 960px) {
  .permission-workbench {
    grid-template-columns: 1fr;
  }
}
</style>
