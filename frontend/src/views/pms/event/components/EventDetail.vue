<template>
  <NDrawer :show="show" width="min(760px, 100vw)" @update:show="$emit('update:show', $event)">
    <NDrawerContent title="事件详情" closable>
      <template v-if="detail">
        <NDescriptions bordered :column="2" label-placement="top" size="small">
          <NDescriptionsItem label="记录编号" :span="2">
            <span class="break-all font-mono">{{ record.id }}</span>
          </NDescriptionsItem>
          <NDescriptionsItem label="事件来源">
            {{ record.kind === 'OUTBOX' ? 'Outbox 投递' : '应用内事件' }}
          </NDescriptionsItem>
          <NDescriptionsItem label="状态">
            <NTag size="small" :type="statusType(record.status)">
              {{ statusLabel(record.status) }}
            </NTag>
          </NDescriptionsItem>
          <NDescriptionsItem label="原业务租户">
            {{ content.tenant || '未记录' }}
          </NDescriptionsItem>
          <NDescriptionsItem :label="record.kind === 'OUTBOX' ? '失败次数' : '处理尝试次数'">
            {{ record.attempts }}
          </NDescriptionsItem>
          <NDescriptionsItem label="事件类型" :span="2">
            <span class="break-all font-mono">{{ record.eventType }}</span>
          </NDescriptionsItem>
          <NDescriptionsItem label="处理器" :span="2">
            <span class="break-all font-mono">{{ record.handlerId }}</span>
          </NDescriptionsItem>
          <NDescriptionsItem v-if="record.eventKey" label="业务分组键" :span="2">
            {{ record.eventKey }}
          </NDescriptionsItem>
          <NDescriptionsItem label="创建时间">
            {{ formatTime(record.createdAt) }}
          </NDescriptionsItem>
          <NDescriptionsItem label="完成时间">
            {{ formatTime(record.completedAt) }}
          </NDescriptionsItem>
          <NDescriptionsItem v-if="record.kind === 'OUTBOX'" label="下次尝试时间" :span="2">
            {{ record.status === 'NEW' ? formatTime(record.nextRetryAt) : '—' }}
          </NDescriptionsItem>
        </NDescriptions>
        <NAlert v-if="detail.failureReason" type="error" class="mt-20" title="失败原因">
          <span class="whitespace-pre-wrap break-all">{{ detail.failureReason }}</span>
        </NAlert>
        <NText v-else-if="record.status === 'FAILED'" depth="3" class="mt-16 block text-12">
          此框架未在事件表中记录异常详情，请结合所属服务日志查看。
        </NText>
        <NTabs class="mt-20" type="line" animated>
          <NTabPane name="payload" tab="事件内容">
            <pre class="event-json">{{ content.payload || '未记录' }}</pre>
          </NTabPane>
          <NTabPane name="context" tab="上下文">
            <pre class="event-json">{{ content.context || '未记录' }}</pre>
          </NTabPane>
        </NTabs>
      </template>
      <template #footer>
        <NButton v-if="record?.status === 'FAILED'" type="primary" :disabled="loading" @click="$emit('retry', record)">
          重试此事件
        </NButton>
        <NButton v-else @click="$emit('update:show', false)">
          关闭
        </NButton>
      </template>
    </NDrawerContent>
  </NDrawer>
</template>

<script setup>
import dayjs from 'dayjs'
import { computed } from 'vue'
import { eventContent, statusLabel, statusType } from '../model.js'

const props = defineProps({ show: Boolean, detail: Object, loading: Boolean })
defineEmits(['update:show', 'retry'])
const record = computed(() => props.detail?.record)
const content = computed(() => props.detail ? eventContent(props.detail) : {})
const formatTime = value => value ? dayjs(value).format('YYYY-MM-DD HH:mm:ss') : '—'
</script>

<style scoped>
.event-json {
  margin: 0;
  padding: 16px;
  border-radius: 6px;
  background: var(--n-color-modal);
  white-space: pre-wrap;
  overflow-wrap: anywhere;
  line-height: 1.7;
  font-size: 12px;
}
</style>
