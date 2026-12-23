<!--------------------------------
 - @Author: Ronnie Zhang
 - @LastEditor: Ronnie Zhang
 - @LastEditTime: 2023/12/04 22:51:42
 - @Email: zclzone@outlook.com
 - Copyright © 2023 Ronnie Zhang(大脸怪) | https://isme.top
 --------------------------------->

<template>
  <Teleport to="body" :disabled="!isMaximized || maximizedInModal">
    <div
      ref="container" v-bind="$attrs" class="flex flex-col"
      :class="isMaximized ? 'fixed inset-0 z-1000 overflow-hidden auto-bg p-12 !m-0 !h-auto !w-auto sm:p-24' : { 'h-full overflow-hidden': flexHeight }"
    >
      <AppCard v-if="$slots.default" bordered bg="#fafafc dark:black" class="me-query mb-30 min-h-60 shrink-0 rounded-4">
        <form class="query-form flex justify-between p-16" @submit.prevent="handleSearch()">
          <n-scrollbar x-scrollable>
            <n-space :wrap="!expand || isExpanded" :size="[32, 16]" class="me-query-fields p-10" :class="{ 'me-query-collapsed': expand && !isExpanded }">
              <slot />
            </n-space>
          </n-scrollbar>
          <div class="query-actions flex-shrink-0 p-10">
            <NButton ghost type="primary" @click="handleReset">
              <i class="i-fe:rotate-ccw mr-4" />
              重置
            </NButton>
            <NButton attr-type="submit" class="ml-20" type="primary">
              <i class="i-fe:search mr-4" />
              搜索
            </NButton>

            <NButton v-if="expand" type="primary" text :aria-expanded="isExpanded" @click="toggleExpand">
              <i class="ml-4" :class="isExpanded ? 'i-fe:chevrons-up' : 'i-fe:chevrons-down'" />
              {{ isExpanded ? '收起' : '展开' }}
            </NButton>
          </div>
        </form>
      </AppCard>

      <slot
        v-if="$slots.content" name="content" :rows="cardRows" :loading="loading" :error="loadError"
        :page="cardPage" :total="cardItemCount" :page-size="pagination.pageSize" :change-page="onPageChange"
      />

      <div v-else-if="$slots.card && viewMode === 'card'" class="min-h-0 flex flex-col" :class="{ 'flex-1': fillsHeight }">
        <NScrollbar class="min-h-0" :class="{ 'flex-1': fillsHeight }" :style="{ maxHeight: cardMaxHeight }" trigger="hover">
          <NSpin :show="loading" class="min-h-60">
            <div v-if="cardRows.length" class="grid grid-cols-[repeat(auto-fill,minmax(min(100%,288px),1fr))] gap-12">
              <div v-for="(row, index) in cardRows" :key="row[rowKey]" class="min-w-0">
                <slot name="card" :row="row" :index="index" />
              </div>
            </div>
            <NEmpty v-else-if="!loading" description="暂无数据" class="py-24" />
          </NSpin>
        </NScrollbar>
        <div v-if="isPagination" class="flex shrink-0 overflow-x-auto pt-12">
          <NPagination
            class="ml-auto" :page="cardPage" :page-size="pagination.pageSize" :item-count="cardItemCount"
            size="small" :page-slot="5"
            :prefix="renderPaginationPrefix" :disabled="loading" @update:page="onPageChange"
          />
        </div>
      </div>

      <ProDataTable
        v-if="!$slots.content"
        v-show="!$slots.card || viewMode === 'table'"
        :size="size"
        :remote="remote"
        :loading="loading"
        :scroll-x="visibleScrollX"
        :columns="visibleColumns"
        :data="tableData"
        :row-key="(row) => row[rowKey]"
        :pagination="isPagination ? (maximizable || $slots.card || columnSettings.length ? paginationWithControls : pagination) : false"
        :drag-sort-options="dragSortOptionsComputed"
        :flex-height="fillsHeight"
        :max-height="contentMaxHeight"
        :class="{ 'flex-1': fillsHeight }"
        @update:checked-row-keys="onChecked"
        @update:page="onPageChange"
        @update:sorter="emit('update:sorter', $event)"
      >
        <template v-if="$slots.empty" #empty>
          <slot name="empty" :error="loadError" :loading="loading" />
        </template>
      </ProDataTable>

      <div v-if="!isPagination && (maximizable || $slots.card || columnSettings.length)" class="flex shrink-0 justify-end pt-12">
        <FooterControls />
      </div>
    </div>
  </Teleport>
</template>

<script setup>
import { useEventListener } from '@vueuse/core'
import { NButton } from 'naive-ui'
import { ProDataTable } from 'pro-naive-ui'
import { h, onDeactivated, useSlots } from 'vue'
import ColumnSettings from './ColumnSettings.vue'
import { useColumnPreferences } from './useColumnPreferences'

defineOptions({ inheritAttrs: false })

const props = defineProps({
  /**
   * @remote true: 后端分页  false： 前端分页
   */
  remote: {
    type: Boolean,
    default: true,
  },
  /**
   * @isPagination 是否分页
   */
  isPagination: {
    type: Boolean,
    default: true,
  },
  defaultPage: {
    type: Number,
    default: 1,
  },
  defaultPageSize: {
    type: Number,
    default: 10,
  },
  size: String,
  scrollX: {
    type: Number,
    default: 1200,
  },
  /** 是否填满容器高度；关闭后按当前页数据自然撑高 */
  flexHeight: {
    type: Boolean,
    default: true,
  },
  /** 表格内容的最大高度；不设置时不限制 */
  maxHeight: {
    type: [Number, String],
    default: undefined,
  },
  rowKey: {
    type: String,
    default: 'id',
  },
  columns: {
    type: Array,
    required: true,
  },
  /** 可覆盖自动生成的列设置保存键。 */
  columnSettingsKey: String,
  /** 是否显示列设置。 */
  columnSettingsEnabled: {
    type: Boolean,
    default: true,
  },
  /** 在底部分页栏提供最大化按钮。 */
  maximizable: {
    type: Boolean,
    default: true,
  },
  /** queryBar中的参数 */
  queryItems: {
    type: Object,
    default() {
      return {}
    },
  },
  /**
   * ! 约定接口入参出参
   * 分页模式需约定分页接口入参
   *    @pageSize 分页参数：每页条数，初始值由 defaultPageSize 决定
   *    @pageNo   分页参数：页码，默认1
   * 需约定接口出参
   *    @pageData 分页模式必须,非分页模式如果没有pageData则取上一层data
   *    @total    分页模式必须，非分页模式如果没有total则取上一层data.length
   */
  getData: {
    type: Function,
    required: true,
  },
  /** 是否支持展开 */
  expand: Boolean,
  /**
   * 拖拽排序配置，传入 { columnPath: 'dragHandle' } 启用
   */
  dragSort: {
    type: Object,
    default: () => ({
      columnPath: 'dragSort',
    }),
  },
  /**
   * 排序处理函数，通常传入 useCrud 返回的 handleSort
   * 拖拽结束后调用，接收 { data, oldIndex, newIndex, rowKey }
   */
  batchSort: {
    type: Function,
    default: null,
  },
})

const emit = defineEmits(['update:queryItems', 'update:sorter', 'onChecked', 'onDataChange'])
const slots = useSlots()
const loading = ref(false)
const loadError = ref(null)
let latestQuery = 0
const initQuery = { ...props.queryItems }
const tableData = ref([])
const viewMode = defineModel('viewMode', { type: String, default: 'table' })
const container = ref()
const isMaximized = ref(false)
const maximizedInModal = ref(false)
const columnSettingsOpen = ref(false)
const fillsHeight = computed(() => isMaximized.value || props.flexHeight)
const contentMaxHeight = computed(() => isMaximized.value ? undefined : props.maxHeight)
const pagination = reactive({
  page: props.defaultPage,
  pageSize: props.defaultPageSize,
  prefix({ itemCount }) {
    return `共 ${itemCount} 条数据`
  },
})

const columnPreferences = useColumnPreferences(props)
const configurableColumns = computed(() => {
  if (!props.columnSettingsEnabled)
    return new Map()
  const dragPath = props.batchSort && props.dragSort?.columnPath
  const columns = props.columns.filter(column => column.key != null && typeof column.title === 'string'
    && !column.type && !column.fixed && !column.children && !(dragPath && column.path === dragPath))
  return new Map(columns.map(column => [column.key, column]))
})
const columnSettings = computed(() => {
  const saved = new Map(columnPreferences.value.map(({ key, visible }) => [key, visible]))
  const current = configurableColumns.value
  const ordered = new Set([...saved.keys(), ...current.keys()])
  return [...ordered].filter(key => current.has(key)).map(key => ({
    key,
    title: current.get(key).title,
    visible: (saved.get(key) ?? current.get(key).defaultVisible) !== false,
  }))
})
const visibleColumns = computed(() => {
  if (!columnSettings.value.length)
    return props.columns
  const current = configurableColumns.value
  const ordered = columnSettings.value.values()
  return props.columns.flatMap((column) => {
    // 拖拽手柄与排序值列可以共用字段，只有参与列设置的列才消耗排序项。
    if (current.get(column.key) !== column)
      return [column]
    const entry = ordered.next().value
    return entry.visible ? [current.get(entry.key)] : []
  })
})
const visibleScrollX = computed(() => {
  const hiddenWidth = columnSettings.value.filter(column => !column.visible).reduce((width, column) => {
    const size = configurableColumns.value.get(column.key).width
    return width + (typeof size === 'number' ? size : 0)
  }, 0)
  return Math.max(0, props.scrollX - hiddenWidth)
})

function FooterControls() {
  const inCard = viewMode.value === 'card' && !!slots.card
  const viewLabel = inCard ? '切换到表格' : '切换到卡片'
  const maximizeLabel = isMaximized.value ? '还原列表' : '最大化列表'
  return h('div', { class: 'flex shrink-0 items-center gap-2' }, [
    slots.card && h(NButton, {
      'quaternary': true,
      'circle': true,
      'size': 'small',
      'title': viewLabel,
      'aria-label': viewLabel,
      'onClick': () => { viewMode.value = inCard ? 'table' : 'card' },
    }, { icon: () => h('i', { 'class': inCard ? 'i-fe:table' : 'i-fe:grid', 'aria-hidden': 'true' }) }),
    !inCard && columnSettings.value.length > 0 && h(ColumnSettings, {
      'columns': columnSettings.value,
      'sourceKeys': [...configurableColumns.value.keys()],
      'show': columnSettingsOpen.value,
      'onUpdate:show': (show) => { columnSettingsOpen.value = show },
      'onChange': (columns) => { columnPreferences.value = columns.map(({ key, visible }) => ({ key, visible })) },
      'onReset': () => { columnPreferences.value = [] },
    }),
    props.maximizable && h(NButton, {
      'quaternary': true,
      'circle': true,
      'size': 'small',
      'title': maximizeLabel,
      'aria-label': maximizeLabel,
      'data-me-crud-maximize': '',
      'onClick': toggleMaximized,
    }, { icon: () => h('i', { 'class': isMaximized.value ? 'i-fe:minimize-2' : 'i-fe:maximize-2', 'aria-hidden': 'true' }) }),
  ])
}

async function toggleMaximized() {
  columnSettingsOpen.value = false
  maximizedInModal.value = !isMaximized.value && !!container.value?.closest('.n-modal')
  isMaximized.value = !isMaximized.value
  await nextTick()
  const buttons = container.value?.querySelectorAll('[data-me-crud-maximize]') ?? []
  Array.from(buttons).find(button => button.getClientRects().length)?.focus({ preventScroll: true })
}

useEventListener(() => isMaximized.value ? window : undefined, 'keydown', async (event) => {
  if (event.key !== 'Escape' || event.defaultPrevented || event.isComposing || event.repeat)
    return
  // 在 Naive UI 更新下拉状态前判断，由当前的菜单或弹窗先处理 Escape。
  if (event.target instanceof Element) {
    const inSelect = event.target.closest('.n-base-selection--active, .n-select-menu, .n-tree-select-menu')
    const modal = event.target.closest('.n-modal-container')
    if (inSelect || (modal && modal !== container.value?.closest('.n-modal-container')))
      return
  }
  event.preventDefault()
  event.stopPropagation()
  if (columnSettingsOpen.value) {
    columnSettingsOpen.value = false
    await nextTick()
    container.value?.querySelector('[aria-label="列设置"]')?.focus({ preventScroll: true })
    return
  }
  await toggleMaximized()
}, { capture: true })

onDeactivated(() => {
  columnSettingsOpen.value = false
  isMaximized.value = false
})

function renderPaginationPrefix(info) {
  return h('div', { class: 'flex items-center gap-8 sm:gap-12' }, [
    h(FooterControls),
    h('span', { class: 'whitespace-nowrap text-gray-600 dark:text-gray-300' }, pagination.prefix(info)),
  ])
}

const paginationWithControls = computed(() => ({ ...pagination, size: 'small', pageSlot: 5, prefix: renderPaginationPrefix }))
const cardMaxHeight = computed(() => typeof contentMaxHeight.value === 'number' ? `${contentMaxHeight.value}px` : contentMaxHeight.value)
const cardItemCount = computed(() => props.remote ? Number(pagination.itemCount ?? 0) : tableData.value.length)
const cardPage = computed(() => {
  if (props.remote)
    return pagination.page
  const pageCount = Math.ceil(cardItemCount.value / pagination.pageSize)
  return Math.max(1, Math.min(pagination.page, pageCount))
})
const cardRows = computed(() => {
  if (props.remote || !props.isPagination)
    return tableData.value
  const start = (cardPage.value - 1) * pagination.pageSize
  return tableData.value.slice(start, start + pagination.pageSize)
})

const dragSortOptionsComputed = computed(() => {
  if (!props.dragSort || !props.batchSort)
    return undefined
  return {
    ...props.dragSort,
    disabled: loading.value || props.dragSort.disabled,
    onEnd: onDragEnd,
  }
})

// 是否展开
const isExpanded = ref(false)

function toggleExpand() {
  isExpanded.value = !isExpanded.value
}

async function handleQuery() {
  const queryId = ++latestQuery
  loading.value = true
  loadError.value = null
  try {
    let paginationParams = {}
    if (props.isPagination && props.remote) {
      paginationParams = { pageNo: pagination.page, pageSize: pagination.pageSize }
    }
    const { data } = await props.getData({
      ...props.queryItems,
      ...paginationParams,
    })
    if (queryId !== latestQuery)
      return
    tableData.value = data?.pageData || data
    pagination.itemCount = data.total ?? data.length
    const lastPage = Math.max(1, Math.ceil(pagination.itemCount / pagination.pageSize))
    if (props.remote && props.isPagination && pagination.page > lastPage) {
      pagination.page = lastPage
      if (pagination.itemCount)
        await handleQuery()
    }
  }
  catch (error) {
    if (queryId !== latestQuery)
      return
    console.error(error)
    loadError.value = error
    tableData.value = []
    pagination.itemCount = 0
  }
  finally {
    if (queryId === latestQuery) {
      emit('onDataChange', tableData.value)
      loading.value = false
    }
  }
}

function handleSearch(keepCurrentPage = false) {
  if (props.remote && !keepCurrentPage)
    pagination.page = 1
  return handleQuery()
}

const dragColumn = computed(() =>
  props.columns.find(item => item.path === props.dragSort?.columnPath),
)

async function onDragEnd({ newIndex, oldIndex }) {
  if (newIndex === oldIndex || !props.batchSort)
    return
  if (!dragColumn.value?.key) {
    throw new Error(`${props.dragSort?.columnPath} 行没有定义key`)
  }
  const previousData = tableData.value
  const data = [...previousData]
  const [moved] = data.splice(oldIndex, 1)
  data.splice(newIndex, 0, moved)
  tableData.value = data
  loading.value = true
  try {
    const saved = await props.batchSort({
      data,
      previousData,
      oldIndex,
      newIndex,
      rowKey: props.rowKey,
      sortKey: dragColumn.value.key,
      pageNo: pagination.page,
      pageSize: pagination.pageSize,
    })
    if (saved === false)
      tableData.value = previousData
    else
      await handleQuery()
  }
  catch {
    // 请求拦截器展示错误，恢复拖拽前的顺序。
    tableData.value = previousData
  }
  finally {
    loading.value = false
  }
}

async function handleReset() {
  const queryItems = { ...props.queryItems }
  for (const key in queryItems) {
    queryItems[key] = null
  }
  emit('update:queryItems', { ...queryItems, ...initQuery })
  await nextTick()
  pagination.page = 1
  handleQuery()
}
function onPageChange(currentPage) {
  pagination.page = currentPage
  if (props.remote) {
    handleQuery()
  }
}
function onChecked(rowKeys) {
  if (props.columns.some(item => item.type === 'selection')) {
    emit('onChecked', rowKeys)
  }
}
async function handleExport(columns = props.columns, data = tableData.value) {
  if (!data?.length)
    return $message.warning('没有数据')
  const { utils, writeFile } = await import('xlsx')
  const columnsData = columns.filter(item => !!item.title && !item.hideInExcel)
  const thKeys = columnsData.map(item => item.key)
  const thData = columnsData.map(item => item.title)
  const trData = data.map(item => thKeys.map(key => item[key]))
  const sheet = utils.aoa_to_sheet([thData, ...trData])
  const workBook = utils.book_new()
  utils.book_append_sheet(workBook, sheet, '数据报表')
  writeFile(workBook, '数据报表.xlsx')
}

defineExpose({
  handleSearch,
  handleReset,
  handleExport,
})
</script>

<style scoped>
.me-query {
  container: me-query / inline-size;
}
@container me-query (max-width: 640px) {
  .query-form {
    flex-direction: column;
    padding: 2px;
  }
  .me-query-fields {
    width: calc(100cqi - 4px);
  }
  .query-form :deep(.me-query-collapsed > div:not(:first-child)) {
    display: none;
  }
  .query-actions {
    display: flex;
    align-items: center;
    justify-content: flex-end;
    gap: 10px;
    padding-top: 0;
  }
  .query-actions .n-button {
    margin-left: 0;
  }
}
</style>
