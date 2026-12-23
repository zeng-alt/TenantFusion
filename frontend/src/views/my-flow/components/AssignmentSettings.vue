<template>
  <NButton secondary @click="open">
    <i class="i-carbon:user-multiple mr-6" />
    我的代理
  </NButton>
  <NDrawer v-model:show="visible" width="min(490px, 100vw)">
    <NDrawerContent title="审批关系" closable>
      <NTabs v-model:value="kind" type="line" @update:value="load">
        <NTab name="proxy">
          我的代理
        </NTab>
        <NTab v-if="admin" name="manager">
          直属领导
        </NTab>
        <NTab v-if="admin" name="department">
          部门负责人
        </NTab>
      </NTabs>
      <NSpin :show="busy">
        <div class="mt-16 flex flex-col gap-14">
          <NAlert v-if="kind === 'proxy'" type="info" :show-icon="false">
            代理期间，系统自动转交分配给你的普通待办。取消或到期后，尚未办理的代理任务将自动归还。每人可设置一段代理时间。
          </NAlert>
          <NSelect v-else v-model:value="principal" filterable :options="kind === 'manager' ? users : departments" :placeholder="kind === 'manager' ? '选择员工' : '选择部门'" />
          <NSelect v-model:value="substitute" filterable :options="users" :placeholder="kind === 'proxy' ? '选择代理人' : '选择负责人'" />
          <NDatePicker v-if="kind === 'proxy'" v-model:formatted-value="period" value-format="yyyy-MM-dd HH:mm:ss" type="datetimerange" clearable />
          <NButton type="primary" :disabled="disabled" @click="save">
            保存设置
          </NButton>
          <NEmpty v-if="!rules.length" class="mt-24" description="尚未设置" />
          <div v-for="row in rules" :key="row.id" class="border-b border-gray-200 py-12">
            <div class="flex items-center justify-between">
              <span>{{ label(row.principal) }} → {{ label(row.substitute) }}</span>
              <NPopconfirm @positive-click="clear(row)">
                <template #trigger>
                  <NButton text type="error">
                    移除
                  </NButton>
                </template>
                确认移除这条审批关系？
              </NPopconfirm>
            </div>
            <div v-if="row.startsAt" class="mt-6 text-12 opacity-65">
              {{ row.startsAt }} — {{ row.endsAt }}
            </div>
          </div>
        </div>
      </NSpin>
    </NDrawerContent>
  </NDrawer>
</template>

<script setup>
import { NAlert, NButton, NDatePicker, NDrawer, NDrawerContent, NEmpty, NPopconfirm, NSelect, NSpin, NTab, NTabs } from 'naive-ui'
import { computed, ref } from 'vue'
import { isAdmin, isSuperAdmin } from '@/utils/auth'
import api from '../api'

const admin = computed(() => isAdmin() || isSuperAdmin())
const visible = ref(false)
const busy = ref(false)
const kind = ref('proxy')
const rules = ref([])
const users = ref([])
const departments = ref([])
const principal = ref(null)
const substitute = ref(null)
const period = ref(null)
const disabled = computed(() => !substitute.value || (kind.value === 'proxy' ? !period.value : !principal.value))
const label = key => [...departments.value, ...users.value].find(row => row.value === key)?.label || key

async function open() {
  visible.value = true
  kind.value = 'proxy'
  users.value = (await api.directory()).data
  await load('proxy')
}

async function load(tab) {
  principal.value = null
  substitute.value = null
  period.value = null
  rules.value = []
  busy.value = true
  try {
    if (tab === 'department')
      departments.value = (await api.directory('departments')).data
    const { data } = await api.assignments(tab)
    if (tab === kind.value)
      rules.value = data
  }
  finally {
    busy.value = false
  }
}

async function save() {
  await api.saveAssignment({ kind: kind.value, principal: principal.value, substitute: substitute.value, startsAt: period.value?.[0], endsAt: period.value?.[1] })
  $message.success('已保存')
  await load(kind.value)
}

async function clear(row) {
  await api.saveAssignment({ kind: kind.value, principal: row.principal })
  await load(kind.value)
}
</script>
