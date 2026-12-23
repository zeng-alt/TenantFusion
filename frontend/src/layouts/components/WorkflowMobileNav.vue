<template>
  <AppCard class="flex shrink-0 items-center gap-8 px-12 py-8">
    <NDropdown trigger="click" :options="links" @select="path => router.push(path)">
      <NButton quaternary>
        <i class="i-carbon:menu mr-8" /> {{ route.path.startsWith('/template/') ? '模板管理' : '我的流程' }}
      </NButton>
    </NDropdown>
    <div class="flex-1" />
    <NotificationInbox />
    <UserAvatar />
  </AppCard>
</template>

<script setup>
import { NButton, NDropdown } from 'naive-ui'
import { computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { usePermissionStore } from '@/store'
import UserAvatar from './UserAvatar.vue'
import NotificationInbox from './NotificationInbox.vue'

const route = useRoute()
const router = useRouter()
const permissions = usePermissionStore()
const links = computed(() => [
  { label: '返回首页', key: '/' },
  ...['/template/', '/my-flow/'].flatMap(prefix => permissions.accessRoutes
    .filter(item => item.path.startsWith(prefix) && !item.meta.parentKey)
    .map(item => ({ label: item.meta.title, key: item.path }))),
])
</script>
