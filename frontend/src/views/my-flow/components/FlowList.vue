<template>
  <FlowPage class="flow-list">
    <template #bar>
      <h3 class="flow-grow">
        {{ route.meta.title }}
      </h3>
      <slot name="action" />
    </template>
    <section class="flow-card listing">
      <MeCrud
        ref="table" v-model:query-items="queryItems" v-model:view-mode="view" expand
        :columns="columns" :get-data="getData" row-key="id" :scroll-x="scrollX"
      >
        <MeQueryItem label="流程名称" :label-width="70">
          <NInput v-model:value="queryItems.name" clearable placeholder="请输入流程名称" />
        </MeQueryItem>
        <MeQueryItem label="业务编号" :label-width="70">
          <NInput v-model:value="queryItems.businessKey" clearable placeholder="请输入业务编号" />
        </MeQueryItem>
        <MeQueryItem v-if="!initiated" label="发起人" :label-width="70">
          <NInput v-model:value="queryItems.initiator" clearable placeholder="请输入发起人" />
        </MeQueryItem>
        <MeQueryItem v-if="statusOptions" label="流程状态" :label-width="70">
          <NSelect v-model:value="queryItems.status" clearable :options="statusOptions" placeholder="请选择流程状态" />
        </MeQueryItem>
        <MeQueryItem v-if="actionOptions" label="处理结果" :label-width="70">
          <NSelect v-model:value="queryItems.action" clearable :options="actionOptions" placeholder="请选择处理结果" />
        </MeQueryItem>
        <template #card="{ row }">
          <div class="list-tile">
            <strong>{{ row.processDefinitionName || row.processDefinitionKey }}</strong>
            <div class="flow-muted">
              {{ row.businessKey }}
            </div>
            <div v-for="column in facts" :key="column.key" class="flow-row">
              <span class="flow-muted">{{ column.title }}</span>
              <div class="flow-grow">
                <component :is="() => column.render(row)" v-if="column.render" />
                <template v-else>
                  {{ row[column.key] || '—' }}
                </template>
              </div>
            </div>
            <div class="flow-footer">
              <component :is="() => actions.render(row)" />
            </div>
          </div>
        </template>
      </MeCrud>
    </section>
  </FlowPage>
</template>

<script setup>
import { useMediaQuery } from '@vueuse/core'
import { NInput, NSelect } from 'naive-ui'
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { MeCrud, MeQueryItem } from '@/components'
import FlowPage from './FlowPage.vue'

const props = defineProps({
  columns: { type: Array, required: true },
  getData: { type: Function, required: true },
  scrollX: Number,
  initiated: Boolean,
  statusOptions: Array,
  actionOptions: Array,
})
const route = useRoute()
const table = ref(null)
const queryItems = ref({})
const narrow = useMediaQuery('(max-width: 900px)')
const view = ref('table')
const actions = computed(() => props.columns.find(column => column.key === 'actions'))
const facts = computed(() => props.columns.filter(column => !['actions', 'processDefinitionName'].includes(column.key)))

watch(narrow, (compact) => {
  view.value = compact ? 'card' : 'table'
}, { immediate: true })
onMounted(() => table.value.handleSearch())

defineExpose({ refresh: () => table.value.handleSearch(true) })
</script>

<style scoped>
.flow-list :deep(.flow-body),
.listing {
  height: 100%;
}
.listing {
  min-height: 350px;
}
.list-tile {
  border: 1px solid var(--flow-line);
  padding: 14px;
  border-radius: 10px;
  display: grid;
  gap: 8px;
  overflow-wrap: anywhere;
}
.list-tile .flow-row > .flow-muted {
  width: 68px;
}
.list-tile .flow-footer {
  gap: 0;
}
@container flow (max-width:580px) {
  .flow-list :deep(.flow-bar) {
    gap: 4px;
  }
}
</style>
