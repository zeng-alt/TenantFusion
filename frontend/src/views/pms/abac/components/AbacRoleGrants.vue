<template>
  <NButton class="shrink-0" :disabled="!permission || disabled" secondary @click="load">
    授权角色
  </NButton>
  <NModal
    v-model:show="open" preset="card" title="方法授权角色"
    :mask-closable="!busy" :close-on-esc="!busy" :closable="!busy"
    style="width: min(480px, 92vw)"
  >
    <NForm label-placement="top">
      <NFormItem :label="target">
        <NSelect v-model:value="selected" :options="options" :loading="busy" :disabled="busy" multiple filterable clearable placeholder="选择可执行该方法的角色" />
      </NFormItem>
    </NForm>
    <template #footer>
      <div class="flex justify-end gap-12">
        <NButton :disabled="busy" @click="open = false">
          取消
        </NButton>
        <NButton type="primary" :loading="busy" @click="save">
          保存授权
        </NButton>
      </div>
    </template>
  </NModal>
</template>

<script setup>
import { ref } from 'vue'
import userApi from '../../user/api.js'
import api from '../api.js'

const props = defineProps({
  permission: { type: String, default: '' },
  disabled: Boolean,
})
const open = ref(false)
const busy = ref(false)
const options = ref([])
const selected = ref([])
const target = ref('')

async function load() {
  target.value = props.permission
  open.value = true
  busy.value = true
  try {
    const [roles, grants] = await Promise.all([userApi.getAllRoles(), api.roleGrants(target.value)])
    options.value = roles.data.map(({ code, name }) => ({ value: code, label: name }))
    selected.value = grants.data
  }
  catch {
    open.value = false
  }
  finally {
    busy.value = false
  }
}

async function save() {
  if (busy.value)
    return
  busy.value = true
  try {
    await api.updateRoleGrants(target.value, selected.value)
    open.value = false
    window.$message.success('方法授权已保存')
  }
  catch {
    // 请求拦截器展示失败原因。
  }
  finally {
    busy.value = false
  }
}
</script>
