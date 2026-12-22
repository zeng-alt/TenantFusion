<template>
  <NAvatar :src="renewed || src" object-fit="cover" @error="renew">
    <template v-if="!src" #default>
      <slot>{{ initial }}</slot>
    </template>
    <template #fallback>
      <slot>{{ initial }}</slot>
    </template>
  </NAvatar>
</template>

<script setup>
import { NAvatar } from 'naive-ui'
import { computed, ref, watch } from 'vue'
import { useUserStore } from '@/store'
import { request } from '@/utils'

const props = defineProps({
  src: String,
  userId: [Number, String],
  name: String,
})
const user = useUserStore()
const initial = computed(() => (props.name || (!props.userId && (user.nickName || user.username)) || '?').slice(0, 1).toUpperCase())
const renewed = ref('')
watch(() => props.src, () => {
  renewed.value = ''
})

// 长时间打开页面后再次显示头像时，旧的 OSS 签名可能已过期。
async function renew() {
  const original = props.src
  if (renewed.value || !original?.includes('X-Amz-Signature='))
    return
  const other = props.userId != null
  const response = await request.get(other ? '/admin/v1/user/info' : '/admin/v1/user/detail', {
    params: other ? { userId: props.userId } : undefined,
    needTip: false,
  }).catch(() => null)
  if (response && props.src === original)
    renewed.value = (other ? response.data?.avatar : response.data?.profile?.avatar) || ''
}
</script>
