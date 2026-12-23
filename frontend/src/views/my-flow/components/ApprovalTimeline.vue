<template>
  <NSpin :show="busy">
    <NEmpty v-if="!busy && !entries.length" description="暂无审批记录" />
    <NTimeline v-else class="p-12">
      <NTimelineItem v-for="entry in groups" :key="entry.id" :type="typeOf(entry)" :time="entry.occurredAt">
        <template v-if="entry.items">
          <div class="flow-row">
            <strong>并行审批</strong>
            <span class="flow-muted">{{ entry.items.filter(item => item.action === 'approve').length }} / {{ entry.items.length }} 已通过</span>
          </div>
          <div class="branches">
            <div v-for="item in entry.items" :key="item.taskId" class="branch">
              <div class="flow-row">
                <strong>{{ item.taskName }}</strong>
                <NTag size="small" :type="typeOf(item)" :bordered="false">
                  {{ ACTION_MAP[item.action]?.text || item.action }}
                </NTag>
              </div>
              <div class="mt-8">
                {{ item.actor || '待认领' }}
              </div>
              <div v-if="item.comment" class="mt-6 whitespace-pre-wrap">
                {{ item.comment }}
              </div>
              <div class="flow-muted">
                {{ item.occurredAt }}
              </div>
            </div>
          </div>
        </template>
        <div v-else class="flex flex-wrap items-center gap-10">
          <strong>{{ entry.taskName || '流程' }}</strong>
          <NTag size="small" :type="ACTION_MAP[entry.action]?.type || 'default'">
            {{ entry.label || ACTION_MAP[entry.action]?.text || entry.action }}
          </NTag>
          {{ entry.actor }}
          <span v-if="entry.target">→ {{ entry.target }}</span>
          <NPopconfirm v-if="canRemove(entry)" @positive-click="remove(entry.taskId)">
            <template #trigger>
              <NButton text type="warning">
                撤回加签
              </NButton>
            </template>
            确认取消本次加签并收回任务？
          </NPopconfirm>
        </div>
        <div v-if="entry.comment" class="mt-6 whitespace-pre-wrap break-words">
          {{ entry.comment }}
        </div>
      </NTimelineItem>
    </NTimeline>
  </NSpin>
</template>

<script setup>
import { NButton, NEmpty, NPopconfirm, NSpin, NTag, NTimeline, NTimelineItem } from 'naive-ui'
import { computed, ref, watch } from 'vue'
import { useUserStore } from '@/store'
import api from '../api'
import { timelineEntries } from '../approval'
import { ACTION_MAP } from '../renderers'
import { groupTimeline, parallelBranches, purchaseHistory } from '../workspace'

const props = defineProps({ processId: String, processXml: String, processKey: String })
const emit = defineEmits(['refresh'])
const entries = ref([])
const history = ref([])
const groups = computed(() => groupTimeline(entries.value, history.value, parallelBranches(props.processXml)))
const busy = ref(false)
const typeOf = entry => ACTION_MAP[entry.action]?.type || 'default'

function canRemove(row) {
  if (row.actor !== useUserStore().username || row.action !== 'addSign')
    return false
  return !entries.value.slice(entries.value.indexOf(row) + 1)
    .some(next => next.action === 'withdraw' || (next.taskId === row.taskId && ['signed', 'removeSign'].includes(next.action)))
}

async function load() {
  if (!props.processId)
    return
  busy.value = true
  try {
    const [timeline, activities] = await Promise.all([api.timeline(props.processId), api.activities(props.processId)])
    history.value = activities.data || []
    const rows = timelineEntries(timeline.data || [], history.value)
    entries.value = props.processKey === 'demo_equipment_purchase' ? purchaseHistory(rows, history.value) : rows
  }
  finally {
    busy.value = false
  }
}

async function remove(id) {
  await api.act(id, { action: 'removeSign' })
  $message.success('已收回任务')
  emit('refresh')
}
watch(() => props.processId, load, { immediate: true })
</script>

<style scoped>
.branches {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(min(100%, 160px), 1fr));
  gap: 10px;
  margin-top: 10px;
}
.branch {
  border: 1px solid var(--flow-line);
  padding: 12px;
  border-radius: 8px;
  overflow-wrap: anywhere;
}
</style>
