<template>
  <section class="min-w-0" aria-label="权限目录">
    <NInput
      v-model:value="keyword" clearable :maxlength="256" placeholder="搜索权限名称或编码"
      :input-props="{ 'aria-label': '搜索权限名称或编码' }"
    >
      <template #prefix>
        <i class="i-lucide:search" aria-hidden="true" />
      </template>
    </NInput>

    <div v-if="services.length > 1" class="mt-10 flex flex-wrap gap-6" role="group" aria-label="所属服务">
      <NButton
        v-for="service in ['', ...services]" :key="service" size="small"
        :type="service === serviceId ? 'primary' : 'default'" :secondary="service === serviceId"
        :aria-pressed="service === serviceId" @click="selectService(service)"
      >
        {{ service || '全部服务' }}
      </NButton>
    </div>

    <NSpin :show="loading" class="mt-10">
      <NAlert v-if="failed" type="error">
        权限目录加载失败。
        <NButton text type="primary" class="ml-8" @click="loadPage(page)">
          重试
        </NButton>
      </NAlert>
      <ul v-else-if="permissions.length" class="permission-list m-0 list-none p-0">
        <li v-for="permission in permissions" :key="`${permission.serviceId}/${permission.code}`">
          <button
            type="button" class="permission-option w-full rounded-6 px-10 py-8 text-left"
            :aria-pressed="permission.serviceId === selection?.serviceId && permission.code === selection?.code"
            :disabled="enabledOnly && !permission.enabled" @click="selection = permission"
          >
            <span class="flex flex-wrap items-baseline gap-x-8">
              <span class="break-all font-600">{{ permission.name || permission.code }}</span>
              <span v-if="!permission.enabled" class="text-12 opacity-70">已停用</span>
            </span>
            <span class="mt-3 flex flex-wrap gap-x-8 break-all text-12 opacity-75">
              <span>{{ permission.serviceId }}</span>
              <code class="font-mono">{{ permission.code }}</code>
            </span>
          </button>
        </li>
      </ul>
      <NEmpty v-else-if="!loading" class="py-28" :description="keyword.trim() ? '未找到匹配权限' : '暂无查询权限'" />
    </NSpin>

    <div v-if="!failed && total" class="mt-10 flex flex-wrap items-center justify-between gap-8">
      <span class="text-12 opacity-75" aria-live="polite">{{ total }} 项权限</span>
      <PermissionPagination
        :page="page" :page-size="PAGE_SIZE" :total="total" :disabled="loading" @update:page="loadPage"
      />
    </div>
  </section>
</template>

<script setup>
import { watchDebounced } from '@vueuse/core'
import { useThemeVars } from 'naive-ui'
import { onMounted, ref } from 'vue'
import api from '../api'
import PermissionPagination from './PermissionPagination.vue'

defineProps({
  services: { type: Array, default: () => [] },
  enabledOnly: Boolean,
})
const emit = defineEmits(['serviceChange'])
const selection = defineModel({ type: Object, default: null })

const PAGE_SIZE = 20
const theme = useThemeVars()
const keyword = ref('')
const serviceId = ref('')
const permissions = ref([])
const page = ref(1)
const total = ref(0)
const loading = ref(true)
const failed = ref(false)
let latestRequest = 0

async function loadPage(pageNo = 1) {
  const requestId = ++latestRequest
  loading.value = true
  failed.value = false
  page.value = pageNo
  try {
    const { data } = await api.pagePermissions({ serviceId: serviceId.value, keyword: keyword.value.trim(), pageNo, pageSize: PAGE_SIZE })
    if (requestId === latestRequest) {
      permissions.value = data.pageData ?? []
      total.value = data.total
    }
  }
  catch {
    if (requestId === latestRequest)
      failed.value = true
  }
  finally {
    if (requestId === latestRequest)
      loading.value = false
  }
}

function selectService(service) {
  if (serviceId.value === service)
    return
  serviceId.value = service
  emit('serviceChange', service)
  loadPage()
}

watchDebounced(keyword, () => loadPage(), { debounce: 250 })
onMounted(() => loadPage())
</script>

<style scoped>
.permission-list {
  max-height: min(60vh, 36rem);
  overflow-y: auto;
  scrollbar-gutter: stable;
}

.permission-option {
  border: 1px solid transparent;
  background: transparent;
  color: inherit;
}

.permission-option:not(:disabled):hover {
  background: color-mix(in srgb, v-bind('theme.primaryColor') 7%, transparent);
}

.permission-option[aria-pressed='true'] {
  border-color: v-bind('theme.primaryColor');
  background: color-mix(in srgb, v-bind('theme.primaryColor') 12%, transparent);
}

.permission-option:focus-visible {
  outline: 2px solid v-bind('theme.primaryColor');
  outline-offset: -2px;
}
</style>
