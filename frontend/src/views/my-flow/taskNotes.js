import { defineStore } from 'pinia'
import { watch } from 'vue'
import { useUserStore } from '@/store'

// 办理页按路由重建。仅在当前登录会话的内存中暂存，不把审批内容写入浏览器存储。
export const useTaskNotes = defineStore('flow-task-notes', () => {
  const user = useUserStore()
  const drafts = new Map()
  watch([() => user.tenant, () => user.username], () => drafts.clear(), { flush: 'sync' })

  return {
    read: id => drafts.get(id) || { values: {}, comment: '' },
    save: (id, draft) => drafts.set(id, JSON.parse(JSON.stringify(draft))),
    remove: id => drafts.delete(id),
  }
})
