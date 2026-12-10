<!--------------------------------
 - @Author: Ronnie Zhang
 - @LastEditor: Ronnie Zhang
 - @LastEditTime: 2023/12/05 21:29:56
 - @Email: zclzone@outlook.com
 - Copyright © 2023 Ronnie Zhang(大脸怪) | https://isme.top
 --------------------------------->

<template>
  <CommonPage>
    <template #action>
      <NButton type="primary" @click="handleAdd()">
        <i class="i-material-symbols:add mr-4 text-18" />
        创建新用户
      </NButton>
    </template>

    <MeCrud
      ref="$table"
      v-model:query-items="queryItems"
      row-key="userId"
      column-settings-key="user-management"
      :scroll-x="1600"
      expand
      :columns="columns"
      :get-data="api.read"
    >
      <MeQueryItem label="用户名" :label-width="50">
        <n-input
          v-model:value="queryItems.username"
          type="text"
          placeholder="请输入用户名"
          clearable
        />
      </MeQueryItem>

      <MeQueryItem label="性别" :label-width="50">
        <n-select v-model:value="queryItems.gender" clearable :options="genders" />
      </MeQueryItem>

      <MeQueryItem label="部门" :label-width="50">
        <NTreeSelect
          v-model:value="queryItems.deptId"
          :options="deptTree"
          key-field="deptId"
          label-field="deptName"
          clearable
          filterable
          placeholder="请选择部门"
        />
      </MeQueryItem>

      <MeQueryItem label="状态" :label-width="50">
        <n-select
          v-model:value="queryItems.enable"
          clearable
          :options="[
            { label: '启用', value: 1 },
            { label: '停用', value: 0 },
          ]"
        />
      </MeQueryItem>

      <template #card="{ row }">
        <article class="h-full min-w-0 flex flex-col gap-14 card-border rounded-8 auto-bg p-14 text-gray-800 sm:p-16 dark:text-gray-100">
          <header class="flex items-start justify-between gap-12">
            <div class="min-w-0 flex items-center gap-10">
              <NAvatar :size="40" :src="row.avatar" round class="shrink-0">
                {{ row.username?.slice(0, 2).toUpperCase() }}
              </NAvatar>
              <div class="min-w-0">
                <h3 class="m-0 truncate text-15 font-semibold" :title="row.nickName || row.username">
                  {{ row.nickName || row.username }}
                </h3>
                <p v-if="row.nickName && row.nickName !== row.username" class="m-0 truncate text-12 opacity-65" :title="row.username">
                  {{ row.username }}
                </p>
              </div>
            </div>
            <UserStatus :row="row" />
          </header>

          <dl class="grid grid-cols-[auto_minmax(0,1fr)] m-0 items-baseline gap-x-12 gap-y-8 text-13">
            <dt class="opacity-65">
              部门
            </dt>
            <dd class="m-0 min-w-0">
              <UserDepartment :row="row" />
            </dd>

            <dt class="opacity-65">
              角色
            </dt>
            <dd class="m-0 min-w-0">
              <UserRoleTags :row="row" />
            </dd>

            <dt class="opacity-65">
              邮箱
            </dt>
            <dd class="m-0 break-all">
              {{ row.email || '—' }}
            </dd>

            <template v-if="row.gender">
              <dt class="opacity-65">
                性别
              </dt>
              <dd class="m-0">
                <DictTag code="sys_gender" :value="row.gender" />
              </dd>
            </template>

            <template v-if="row.createTime">
              <dt class="opacity-65">
                创建时间
              </dt>
              <dd class="m-0 break-words">
                {{ formatDateTime(row.createTime) }}
              </dd>
            </template>
          </dl>

          <footer class="mt-auto border-t border-light_border pt-12 dark:border-dark_border">
            <UserActions :row="row" />
          </footer>
        </article>
      </template>
    </MeCrud>

    <MeModal ref="modalRef" width="520px">
      <n-form
        ref="modalFormRef"
        label-placement="left"
        label-align="left"
        :label-width="80"
        :model="modalForm"
        :disabled="modalAction === 'view'"
      >
        <n-form-item
          label="用户名"
          path="username"
          :rule="{
            required: true,
            message: '请输入用户名',
            trigger: ['input', 'blur'],
          }"
        >
          <n-input v-model:value="modalForm.username" :disabled="modalAction !== 'add'" />
        </n-form-item>
        <n-form-item
          v-if="['add', 'reset'].includes(modalAction)"
          :label="modalAction === 'reset' ? '重置密码' : '初始密码'"
          path="password"
          :rule="{
            required: true,
            message: '请输入密码',
            trigger: ['input', 'blur'],
          }"
        >
          <n-input v-model:value="modalForm.password" type="password" show-password-on="mousedown" />
        </n-form-item>

        <n-form-item v-if="['add', 'setRole'].includes(modalAction)" label="角色" path="roleIds">
          <n-select
            v-model:value="modalForm.roleIds"
            :options="roles"
            label-field="name"
            value-field="roleId"
            clearable
            filterable
            multiple
          />
        </n-form-item>
        <n-form-item v-if="['add', 'edit'].includes(modalAction)" label="部门" path="deptId">
          <NTreeSelect
            v-model:value="modalForm.deptId"
            :options="deptTree"
            key-field="deptId"
            label-field="deptName"
            clearable
            filterable
            placeholder="请选择部门"
          />
        </n-form-item>
        <n-form-item v-if="modalAction === 'add'" label="状态" path="enabled">
          <NSwitch v-model:value="modalForm.enabled">
            <template #checked>
              启用
            </template>
            <template #unchecked>
              停用
            </template>
          </NSwitch>
        </n-form-item>
      </n-form>
      <n-alert v-if="modalAction === 'add'" type="warning" closable>
        详细信息需由用户本人补充修改
      </n-alert>
    </MeModal>
  </CommonPage>
</template>

<script setup>
import { NAvatar, NButton, NSwitch, NTag, NTreeSelect } from 'naive-ui'
import { h, onMounted, ref } from 'vue'
import { DictTag, EnableSwitch, MeCrud, MeModal, MeQueryItem } from '@/components'
import { useCrud } from '@/composables'
import { formatDateTime, isSuperAdmin } from '@/utils'
import api from './api'

defineOptions({ name: 'UserMgt' })

const $table = ref(null)
/** QueryBar筛选参数（可选） */
const queryItems = ref({})

onMounted(() => {
  $table.value?.handleSearch()
})

const genders = [
  { label: '男', value: 1 },
  { label: '女', value: 2 },
]
const roles = ref([])
api.getAllRoles().then(({ data = [] }) => (roles.value = data))

const deptTree = ref([])
// eslint-disable-next-line style/max-statements-per-line
api.getAllDepts().then(({ data = [] }) => { deptTree.value = data || [] })

const editingDeptIds = ref(new Set())

function findDeptName(nodes, deptId) {
  if (!nodes)
    return null
  for (const node of nodes) {
    if (node.deptId === deptId)
      return node.deptName
    const found = findDeptName(node.children, deptId)
    if (found)
      return found
  }
  return null
}

function startEditDept(row) {
  if (isSuperAdmin(row.userId))
    return
  editingDeptIds.value.add(row.userId)
}

async function onDeptChange(row, val) {
  await api.update({ userId: row.userId, deptId: val })
  editingDeptIds.value.delete(row.userId)
  $message.success('更新成功')
  $table.value?.handleSearch()
}

const {
  modalRef,
  modalFormRef,
  modalForm,
  modalAction,
  handleAdd,
  handleDelete,
  handleOpen,
  handleSave,
  handleEnable,
} = useCrud({
  name: '用户',
  initForm: { enabled: true },
  doCreate: api.create,
  doDelete: api.delete,
  doUpdate: api.update,
  refresh: () => $table.value?.handleSearch(),
})

function UserDepartment({ row }) {
  if (editingDeptIds.value.has(row.userId)) {
    return h(NTreeSelect, {
      'value': row.deptId,
      'options': deptTree.value,
      'keyField': 'deptId',
      'labelField': 'deptName',
      'filterable': true,
      'placeholder': '请选择部门',
      'class': 'w-full',
      'aria-label': '部门',
      'onBlur': () => editingDeptIds.value.delete(row.userId),
      'onUpdateValue': value => onDeptChange(row, value),
    })
  }
  const name = findDeptName(deptTree.value, row.deptId) || '—'
  if (isSuperAdmin(row.userId))
    return h('span', { class: 'block truncate', title: name }, name)

  return h('button', {
    type: 'button',
    title: name,
    class: 'block max-w-full cursor-pointer truncate bg-transparent p-0 text-left text-primary',
    onClick: () => startEditDept(row),
  }, name)
}

function UserRoleTags({ row }) {
  if (!row.userRoles?.length)
    return '暂无角色'

  return h('div', { class: 'flex flex-wrap gap-6' }, row.userRoles.map(item =>
    h(NTag, { key: item.userRoleId ?? item.role?.roleId, type: 'success', size: 'small' }, () => item.role?.name),
  ))
}

function UserStatus({ row }) {
  return h(EnableSwitch, {
    'class': 'shrink-0',
    'aria-label': `${row.username}的账户状态`,
    'value': row.enabled,
    'loading': !!row.enabledLoading,
    'disabled': isSuperAdmin(row.userId),
    'onUpdateValue': () => handleEnable(row, 'userId'),
  })
}

function UserActions({ row, justifyEnd }) {
  const protectedUser = isSuperAdmin(row.userId)
  const actions = [
    {
      label: '分配角色',
      icon: 'i-carbon:user-role',
      type: 'primary',
      secondary: true,
      disabled: protectedUser,
      onClick: () => handleOpenRolesSet(row),
    },
    {
      label: '重置密码',
      icon: 'i-radix-icons:reset',
      type: 'primary',
      disabled: protectedUser,
      onClick: () => handleOpen({ action: 'reset', title: '重置密码', row, onOk: onSave }),
    },
    {
      label: '强制下线',
      icon: 'i-mdi:account-remove',
      type: 'warning',
      disabled: protectedUser && !isSuperAdmin(),
      onClick: () => handleLogoff(row),
    },
    {
      label: '删除',
      icon: 'i-material-symbols:delete-outline',
      type: 'error',
      disabled: protectedUser,
      onClick: () => handleDelete(row.userId),
    },
  ]
  return h('div', { class: ['flex flex-wrap gap-8', { 'justify-end': justifyEnd }] }, actions.map(action =>
    h(NButton, {
      key: action.label,
      size: 'small',
      type: action.type,
      secondary: action.secondary,
      disabled: action.disabled,
      onClick: action.onClick,
    }, {
      default: () => action.label,
      icon: () => h('i', { class: [action.icon, 'text-14'] }),
    }),
  ))
}

const columns = [
  {
    title: '头像',
    key: 'avatar',
    width: 80,
    render: ({ avatar }) =>
      h(NAvatar, {
        size: 'medium',
        src: avatar,
      }),
  },
  { title: '用户名', key: 'username', width: 150, ellipsis: { tooltip: true } },
  {
    title: '部门',
    key: 'deptId',
    width: 220,
    render: row => h(UserDepartment, { row }),
  },
  {
    title: '角色',
    key: 'roles',
    width: 200,
    ellipsis: { tooltip: true },
    render: row => h(UserRoleTags, { row }),
  },
  {
    title: '性别',
    key: 'gender',
    width: 80,
    render: ({ gender }) => h(DictTag, {
      code: 'sys_gender',
      value: gender,
    }),
  },
  {
    title: '状态',
    key: 'enable',
    width: 120,
    render: row => h(UserStatus, { row }),
  },
  { title: '邮箱', key: 'email', width: 150, ellipsis: { tooltip: true } },
  {
    title: '创建时间',
    key: 'createDate',
    width: 180,
    render(row) {
      return h('span', formatDateTime(row.createTime))
    },
  },
  {
    title: '操作',
    key: 'actions',
    width: 450,
    align: 'right',
    fixed: 'right',
    hideInExcel: true,
    render: row => h(UserActions, { row, justifyEnd: true }),
  },
]

async function handleLogoff(row) {
  row.enableLoading = true
  try {
    await api.logoff(row.userId)
    row.enableLoading = false
    $message.success('操作成功')
  }
  catch (error) {
    console.error(error)
    row.enableLoading = false
  }
}

function handleOpenRolesSet(row) {
  const roleIds = row.userRoles.map(item => item.role?.roleId)
  handleOpen({
    action: 'setRole',
    title: '分配角色',
    row: { userId: row.userId, username: row.username, roleIds },
    onOk: onSave,
  })
}

function onSave() {
  if (modalAction.value === 'setRole') {
    return handleSave({
      api: () => api.update(modalForm.value),
      cb: () => $message.success('分配成功'),
    })
  }
  else if (modalAction.value === 'reset') {
    return handleSave({
      api: () => api.resetPwd(modalForm.value.userId, modalForm.value),
      cb: () => $message.success('密码重置成功'),
    })
  }
  handleSave()
}
</script>
