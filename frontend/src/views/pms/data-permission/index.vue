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
      角色、部门或查询权限加载失败。
      <NButton text type="primary" class="ml-8" @click="loadOptions">
        重试
      </NButton>
    </NAlert>

    <MeCrud
      ref="table" v-model:query-items="filters" :columns="columns" :get-data="pageRules"
      :flex-height="false" :scroll-x="900"
    >
      <MeQueryItem label="查询权限" :label-width="70" :content-width="220">
        <NSelect v-model:value="filters.permission" :options="permissionOptions" filterable clearable placeholder="全部查询权限" />
      </MeQueryItem>
      <MeQueryItem label="角色" :label-width="50" :content-width="200">
        <NSelect v-model:value="filters.roleCode" :options="roleOptions" filterable clearable placeholder="全部角色" />
      </MeQueryItem>
    </MeCrud>

    <NModal
      v-model:show="editorOpen" preset="card" :title="form.id ? '编辑规则' : '新增规则'"
      :mask-closable="!saving" :close-on-esc="!saving" :closable="!saving" style="width: min(520px, 92vw)"
    >
      <NForm label-placement="top" :disabled="saving">
        <NFormItem label="查询权限" required>
          <NSelect v-model:value="form.permission" :options="permissionOptions" filterable placeholder="选择业务查询权限" />
        </NFormItem>
        <NFormItem label="角色" required>
          <NSelect v-model:value="form.roleCode" :options="roleOptions" filterable placeholder="选择角色" />
        </NFormItem>
        <NFormItem label="数据范围" required>
          <NSelect v-model:value="form.scope" :options="scopeOptions" />
        </NFormItem>
        <NFormItem v-if="form.scope === 'DEPT_SET'" label="指定部门" required>
          <NTreeSelect
            v-model:value="form.departmentIds" :options="departmentOptions" multiple checkable filterable clearable
            placeholder="选择可访问的部门"
          />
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
import { NButton, NPopconfirm, NTag } from 'naive-ui'
import { computed, h, onMounted, ref } from 'vue'
import { MeCrud, MeQueryItem } from '@/components'
import userApi from '../user/api.js'
import api from './api.js'

defineOptions({ name: 'DataPermissionMgt' })

const scopeOptions = [
  { label: '仅本人', value: 'SELF' },
  { label: '本部门', value: 'DEPT' },
  { label: '本部门及下级部门', value: 'DEPT_TREE' },
  { label: '指定部门', value: 'DEPT_SET' },
  { label: '当前租户全部数据', value: 'ALL' },
]
const table = ref(null)
const filters = ref({ permission: null, roleCode: null })
const permissionOptions = ref([])
const roleOptions = ref([])
const departmentOptions = ref([])
const departmentNames = ref(new Map())
const optionsReady = ref(false)
const optionsError = ref(false)
const editorOpen = ref(false)
const saving = ref(false)
const deleting = ref(null)
const form = ref({ departmentIds: [] })
const canSave = computed(() => permissionOptions.value.some(item => item.value === form.value.permission)
  && roleOptions.value.some(item => item.value === form.value.roleCode)
  && (form.value.scope !== 'DEPT_SET' || form.value.departmentIds.length > 0))
const labelOf = (choices, value) => choices.find(choice => choice.value === value)?.label ?? value
const operationKey = (serviceId, code) => `${serviceId}/${code}`
const operationOption = key => permissionOptions.value.find(item => item.value === key)

function pageRules({ permission, ...query }) {
  const option = operationOption(permission)
  return api.page({ ...query, permission: option?.code, serviceId: option?.serviceId })
}

const columns = [
  { title: '查询权限', key: 'permission', minWidth: 250, render: row => h('div', [
    h('div', operationOption(operationKey(row.serviceId, row.permission))?.label ?? row.serviceId),
    h('div', { class: 'text-12 opacity-60 font-mono' }, row.permission),
  ]) },
  { title: '角色', key: 'roleCode', width: 140, ellipsis: { tooltip: true }, render: row => labelOf(roleOptions.value, row.roleCode) },
  { title: '数据范围', key: 'scope', minWidth: 200, ellipsis: { tooltip: true }, render: row => [
    h('div', labelOf(scopeOptions, row.scope)),
    row.scope === 'DEPT_SET' && h('div', { class: 'text-12 opacity-60' }, row.departmentIds.map(id => departmentNames.value.get(String(id)) ?? id).join('、')),
  ] },
  { title: '状态', key: 'enabled', width: 100, render: (row) => {
    if (optionsReady.value && !operationOption(operationKey(row.serviceId, row.permission)))
      return h(NTag, { type: 'warning', size: 'small', bordered: false }, () => '权限未登记')
    return h(NTag, { type: row.enabled ? 'success' : 'default', size: 'small', bordered: false }, () => row.enabled ? '启用' : '停用')
  } },
  { title: '操作', key: 'actions', width: 132, fixed: 'right', render: row => h('div', { class: 'flex gap-4' }, [
    h(NButton, { size: 'small', text: true, type: 'primary', disabled: !optionsReady.value || saving.value, onClick: () => edit(row) }, () => '编辑'),
    h(NPopconfirm, { onPositiveClick: () => remove(row.id) }, {
      trigger: () => h(NButton, { size: 'small', text: true, type: 'error', loading: deleting.value === row.id, disabled: deleting.value !== null }, () => '删除'),
      default: () => '删除这条数据权限规则？',
    }),
  ]) },
]

async function loadOptions() {
  optionsError.value = false
  try {
    const [permissions, roles, departments] = await Promise.all([
      api.permissions(),
      userApi.getAllRoles(),
      userApi.getAllDepts(),
    ])
    permissionOptions.value = permissions.data.map(({ code, name, serviceId }) => ({
      code,
      serviceId,
      value: operationKey(serviceId, code),
      label: `${serviceId} · ${name}`,
    }))
    roleOptions.value = roles.data.map(({ code, name }) => ({ value: code, label: name }))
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
    ? { ...row, permission: operationKey(row.serviceId, row.permission), departmentIds: row.departmentIds.map(String) }
    : { permission: filters.value.permission, roleCode: filters.value.roleCode, scope: 'SELF', departmentIds: [], enabled: true }
  editorOpen.value = true
}

async function save() {
  if (!canSave.value || saving.value)
    return
  saving.value = true
  try {
    const { id, permission, roleCode, scope, departmentIds, enabled } = form.value
    const { code, serviceId } = operationOption(permission)
    const command = { permission: code, serviceId, roleCode, scope, departmentIds: scope === 'DEPT_SET' ? departmentIds : [], enabled }
    await (id ? api.update(id, command) : api.create(command))
    editorOpen.value = false
    window.$message.success('规则已保存')
    table.value?.handleSearch(Boolean(id))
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
    table.value?.handleSearch(true)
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
  loadOptions()
  table.value?.handleSearch()
})
</script>
