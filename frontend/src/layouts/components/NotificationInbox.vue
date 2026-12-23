<template>
  <NBadge :value="unread" :max="99" :show="unread > 0" class="mx-8">
    <NButton quaternary circle title="站内消息" aria-label="站内消息" @click="open">
      <i class="i-carbon:notification text-20" />
    </NButton>
  </NBadge>
  <NDrawer v-model:show="visible" width="min(440px, 100vw)">
    <NDrawerContent title="站内消息" closable>
      <NEmpty v-if="!rows.length" description="暂无消息" class="mt-36" />
      <button
        v-for="row in rows" :key="row.id"
        class="w-full flex cursor-pointer items-center gap-12 border-b border-gray-200 bg-transparent py-16 text-left text-inherit hover:opacity-75"
        @click="view(row)"
      >
        <span class="h-8 w-8 shrink-0 rounded-full" :class="row.readAt ? 'bg-gray-300' : 'bg-primary'" />
        <span class="min-w-0 flex flex-col gap-6 break-words">
          <strong>{{ row.subject }}</strong>
          <span v-if="row.content" class="whitespace-pre-wrap text-13 opacity-80">{{ row.content }}</span>
          <span class="text-12 opacity-60">{{ row.sentAt }}</span>
        </span>
      </button>
      <template #footer>
        <NPagination :page="page" :item-count="total" :page-size="10" @update:page="load" />
      </template>
    </NDrawerContent>
  </NDrawer>
</template>

<script setup>
import { NBadge, NButton, NDrawer, NDrawerContent, NEmpty, NPagination } from 'naive-ui'
import { h, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { connectInbox } from '@/api/inbox-stream'
import api from '@/api/notifications'
import { useAuthStore, useUserStore } from '@/store'
import { getActiveTenant } from '@/utils/active-tenant'

const router = useRouter()
const auth = useAuthStore()
const user = useUserStore()
const rows = ref([])
const page = ref(1)
const total = ref(0)
const unread = ref(0)
const visible = ref(false)

async function load(next) {
  const { data } = await api.inbox(next)
  rows.value = data.pageData
  page.value = next
  total.value = data.total
}

function open() {
  visible.value = true
  load(1)
}

async function view(row) {
  if (!row.readAt) {
    await api.read(row.id)
    unread.value = Math.max(0, unread.value - 1)
  }
  visible.value = false
  if (row.targetPath)
    router.push(row.targetPath)
}

function showMessage(message, refresh) {
  const canMarkRead = message.persistent && message.id
  const marking = ref(false)
  const notification = window.$notification.info({
    title: message.subject,
    content: message.content || undefined,
    duration: 6000,
    keepAliveOnHover: true,
    action: canMarkRead || message.targetPath ? actions : undefined,
  })

  async function markRead() {
    marking.value = true
    try {
      await api.read(message.id)
      notification.destroy()
      await refresh()
    }
    finally {
      marking.value = false
    }
  }

  function actions() {
    return h('div', { class: 'inbox-actions flex items-center gap-12' }, [
      message.targetPath && h(NButton, {
        text: true,
        size: 'small',
        onClick: () => {
          notification.destroy()
          router.push(message.targetPath)
        },
      }, () => '查看详情'),
      canMarkRead && h(NButton, {
        text: true,
        type: 'primary',
        size: 'small',
        class: 'dark:brightness-150',
        loading: marking.value,
        onClick: markRead,
      }, () => '标为已读'),
    ])
  }
}

watch(() => [auth.accessToken, user.username, user.tenant], ([token, username, tenant], _, onCleanup) => {
  rows.value = []
  unread.value = 0
  total.value = 0
  const activeTenant = getActiveTenant()
  if (!token || !username || (activeTenant && activeTenant !== tenant))
    return

  const stream = new AbortController()
  let retry
  onCleanup(() => {
    stream.abort()
    clearTimeout(retry)
  })

  async function refresh() {
    const { data } = await api.unread()
    if (stream.signal.aborted)
      return
    unread.value = data
    if (visible.value)
      await load(page.value)
  }

  async function connect() {
    try {
      await refresh()
      if (!stream.signal.aborted)
        await connectInbox(token, activeTenant, stream.signal, refresh, message => showMessage(message, refresh))
    }
    catch {
      if (!stream.signal.aborted)
        retry = setTimeout(connect, 15000)
      return
    }
    if (!stream.signal.aborted)
      retry = setTimeout(connect, 1000)
  }
  connect()
}, { immediate: true })
</script>

<style>
.n-notification-main-footer__action:has(> .inbox-actions) {
  margin-inline-start: auto;
}
</style>
