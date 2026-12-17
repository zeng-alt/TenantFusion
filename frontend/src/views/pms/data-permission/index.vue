<template>
  <CommonPage title="数据权限管理">
    <template #action>
      <NText depth="3" class="text-13">
        点击单元格设置数据范围
      </NText>
    </template>

    <section class="h-full min-h-360 flex-col gap-12" aria-label="角色数据权限矩阵">
      <NAlert v-if="roleError || !scopeLoading && !scopes.length" type="error">
        {{ roleError ? '角色加载失败' : '数据范围加载失败' }}
        <NButton text type="primary" class="ml-8" @click="roleError ? loadRoles() : fetchDict()">
          重试
        </NButton>
      </NAlert>
      <NAlert v-else-if="!rolesLoading && !roles.length" type="info">
        暂无可用角色，请先在角色管理中启用角色。
      </NAlert>
      <MeCrud
        ref="table" v-model:query-items="query" class="data-permission-matrix min-h-240 flex-1"
        row-key="id" column-settings-key="data-permission-matrix"
        :columns="columns" :scroll-x="tableWidth" :get-data="loadMatrix"
        :column-settings-enabled="!query.roleCodes?.length"
      >
        <MeQueryItem label="所属服务" :label-width="72" :content-width="192">
          <NSelect
            v-model:value="query.serviceId" :options="serviceOptions" clearable filterable
            :loading="servicesLoading" placeholder="全部服务" @update:show="loadServices"
          />
        </MeQueryItem>
        <MeQueryItem label="业务资源" :label-width="72" :content-width="188">
          <NInput v-model:value="query.keyword" clearable :maxlength="256" placeholder="资源名称或编码" />
        </MeQueryItem>
        <MeQueryItem label="角色" :label-width="narrowScreen ? 72 : 44">
          <NSelect
            v-model:value="query.roleCodes" :options="roleOptions" multiple clearable filterable
            max-tag-count="responsive" :loading="rolesLoading" placeholder="全部角色"
          />
        </MeQueryItem>
        <template #empty="{ error, loading }">
          <NEmpty v-if="!loading" :description="error ? '权限矩阵加载失败' : '暂无匹配的业务资源'">
            <template #extra>
              <NButton v-if="error" type="primary" text @click="table.handleSearch(true)">
                重新加载
              </NButton>
              <NButton v-else-if="query.keyword || query.serviceId" type="primary" text @click="table.handleReset()">
                清空筛选
              </NButton>
            </template>
          </NEmpty>
        </template>
      </MeCrud>
    </section>

    <NModal
      :show="!!editor" preset="card" :title="revoking ? '取消授权' : getLabel(editor?.scope)"
      :mask-closable="!saving" :close-on-esc="!saving" :closable="!saving"
      style="width: min(460px, 92vw)" @update:show="editor = null"
    >
      <template v-if="editor">
        <div v-if="revoking">
          确认取消「{{ editor.role.name }}」对「{{ editor.row.resourceName }}」的数据授权？
        </div>
        <div v-else>
          <strong>{{ editor.role.name }} · {{ editor.row.resourceName }}</strong>
          <NInput v-model:value="departmentKeyword" class="my-12" clearable placeholder="搜索部门" />
          <NSpin :show="departmentsLoading">
            <NTree
              v-model:checked-keys="departmentIds" class="max-h-320 min-h-80 overflow-y-auto"
              :data="departmentOptions" :pattern="departmentKeyword" :disabled="!!saving"
              :show-irrelevant-nodes="false" block-line checkable
            />
          </NSpin>
        </div>
        <NText depth="3" class="mt-10 block text-12">
          {{ editor.row.serviceId }} · {{ editor.row.resource }}
        </NText>
      </template>
      <template #footer>
        <div class="flex justify-end gap-12">
          <NButton :disabled="!!saving" @click="editor = null">
            取消
          </NButton>
          <NButton
            :type="revoking ? 'error' : 'primary'" :loading="!!saving"
            :disabled="!revoking && (departmentsLoading || !departmentIds.length)"
            @click="save(editor, departmentIds)"
          >
            {{ revoking ? '确认取消授权' : '保存' }}
          </NButton>
        </div>
      </template>
    </NModal>
  </CommonPage>
</template>

<script setup>
import { useMediaQuery } from '@vueuse/core'
import { NEllipsis, NTag, NText } from 'naive-ui'
import { computed, h, onMounted, ref } from 'vue'
import { MeCrud, MeQueryItem } from '@/components'
import { useDict } from '@/composables'
import userApi from '../user/api.js'
import api from './api.js'
import PermissionCell from './components/PermissionCell.vue'

defineOptions({ name: 'DataPermissionMgt' })

const { options: scopes, loading: scopeLoading, fetchDict, getLabel } = useDict('data_permission_scope')
const table = ref(null)
const query = ref({ serviceId: null, keyword: '', roleCodes: [] })
const roles = ref([])
const rolesLoading = ref(true)
const roleError = ref(false)
const serviceOptions = ref([])
const servicesLoading = ref(false)
const saving = ref(null)
const editor = ref(null)
const revoking = computed(() => editor.value?.scope === '')
const departmentKeyword = ref('')
const departmentIds = ref([])
const departmentOptions = ref([])
const departmentsLoading = ref(false)
const narrowScreen = useMediaQuery('(max-width: 640px)')

const roleOptions = computed(() => roles.value.map(role => ({ value: role.code, label: role.name })))
const scopeOptions = computed(() => [
  { label: '无权限', key: '' },
  ...scopes.value.map(({ value, ...option }) => ({ ...option, key: value })),
])

const columns = computed(() => {
  const selected = query.value.roleCodes
  const displayed = selected?.length ? roles.value.filter(role => selected.includes(role.code)) : roles.value
  return [
    {
      title: '业务资源',
      key: 'resourceName',
      fixed: 'left',
      width: narrowScreen.value ? 136 : 235,
      render: row => h('div', { class: 'min-w-0' }, [
        h('div', { class: 'flex items-center gap-6 font-medium' }, [
          h(NEllipsis, null, () => row.resourceName || row.resource),
          !row.enabled && h(NTag, { size: 'small', type: 'warning', bordered: false }, () => '已停用'),
        ]),
        h(NText, { depth: 3, class: 'mt-2 block text-12' }, () =>
          h(NEllipsis, null, () => `${row.serviceId} · ${row.resource}`)),
      ]),
    },
    ...displayed.map(role => ({
      title: role.name,
      key: `role:${role.code}`,
      width: narrowScreen.value ? 160 : 184,
      align: 'center',
      ellipsis: { tooltip: true },
      render: row => h(PermissionCell, {
        rule: row.rules[role.code],
        label: `${row.resourceName} · ${row.serviceId} · ${role.name}`,
        options: scopeOptions.value,
        administrator: role.systemAuthorized,
        retired: !row.enabled,
        disabled: !!saving.value || scopeLoading.value || !scopes.value.length,
        saving: saving.value?.row.id === row.id && saving.value?.role.code === role.code,
        onSelect: scope => selectScope(row, role, scope),
      }),
    })),
  ]
})
const tableWidth = computed(() => columns.value.reduce((width, column) => width + column.width, 0))

async function loadRoles() {
  rolesLoading.value = true
  roleError.value = false
  try {
    const { data } = await api.roleOptions()
    roles.value = data.administratorAll
      ? [...data.roles, { code: data.administratorCode, name: data.administratorName, systemAuthorized: true }]
      : data.roles
  }
  catch {
    roleError.value = true
  }
  finally {
    rolesLoading.value = false
  }
}

async function loadServices(open) {
  if (!open || servicesLoading.value || serviceOptions.value.length)
    return
  servicesLoading.value = true
  try {
    const { data } = await api.services()
    serviceOptions.value = data.map(value => ({ value, label: value }))
  }
  finally {
    servicesLoading.value = false
  }
}

function loadMatrix({ serviceId, keyword, pageNo, pageSize }) {
  return api.matrix({ serviceId, keyword: keyword?.trim(), pageNo, pageSize })
}

function departmentOption(department) {
  return {
    key: String(department.deptId),
    label: department.deptName,
    disabled: !department.enabled,
    children: department.children?.map(departmentOption),
  }
}

async function selectScope(row, role, scope) {
  const rule = row.rules[role.code]
  if (saving.value || role.systemAuthorized || !row.enabled)
    return
  const cell = { row, role, scope, id: rule?.id }
  if (scope === '') {
    if (rule)
      editor.value = cell
    return
  }
  if (scope !== 'DEPT_SET') {
    if (!rule?.enabled || rule.scope !== scope)
      await save(cell)
    return
  }
  editor.value = cell
  departmentKeyword.value = ''
  departmentIds.value = rule?.departmentIds.map(String) ?? []
  departmentsLoading.value = true
  try {
    const { data } = await userApi.getAllDepts()
    departmentOptions.value = (data ?? []).map(departmentOption)
  }
  catch {
    editor.value = null
  }
  finally {
    departmentsLoading.value = false
  }
}

async function save(cell, departmentIds = []) {
  if (saving.value)
    return
  saving.value = cell
  try {
    const { row, role, scope, id } = cell
    if (scope === '') {
      await api.delete(id)
    }
    else {
      const command = { serviceId: row.serviceId, resource: row.resource, roleCode: role.code, scope, departmentIds, enabled: true }
      await (id ? api.update(id, command) : api.create(command))
    }
    editor.value = null
    window.$message.success(scope ? '数据范围已保存' : '已取消授权')
    await table.value.handleSearch(true)
  }
  catch {
    // 请求拦截器展示错误，保存成功前保留原单元格内容。
  }
  finally {
    saving.value = null
  }
}

onMounted(() => {
  loadRoles()
  table.value.handleSearch()
})
</script>

<style>
.data-permission-matrix .n-data-table-td {
  padding-block: 10px;
}

@media (max-width: 640px) {
  .data-permission-matrix form {
    flex-direction: column;
    padding: 12px;
  }
  .data-permission-matrix form .n-scrollbar-content {
    width: 100% !important;
  }
  .data-permission-matrix form .n-space {
    padding: 0;
    gap: 10px !important;
  }
  .data-permission-matrix form .n-space > div {
    width: 100%;
  }
  .data-permission-matrix form label + div {
    min-width: 0;
    flex: 1;
  }
  .data-permission-matrix form > div:last-child {
    padding: 12px 0 0;
    text-align: right;
  }
}
</style>
