import { computed, ref } from 'vue'
import api from './api.js'
import { searchQuery, statusSummary } from './model.js'

export function useEventWorkbench(table) {
  const services = ref([])
  const selectedService = ref('local')
  const source = ref(null)
  const querying = ref(false)
  const acting = ref(false)
  const loading = computed(() => querying.value || acting.value)
  const error = ref('')
  const detail = ref(null)
  const detailOpen = ref(false)
  const queryItems = ref({ kind: null, status: null, keyword: '', range: null })
  const statusCounts = ref({})
  const summary = computed(() => statusSummary(statusCounts.value))
  const serviceOptions = computed(() => services.value.map(item => ({ label: item.name, value: item.id })))

  async function execute(action) {
    acting.value = true
    error.value = ''
    try {
      await action()
    }
    catch (failure) {
      error.value = failure.detail || failure.message || '事件查询失败，请稍后重试'
    }
    finally {
      acting.value = false
    }
  }

  async function getData(params) {
    querying.value = true
    error.value = ''
    statusCounts.value = {}
    try {
      const query = searchQuery(params)
      const [metadata, statistics, page] = await Promise.all([
        api.source(selectedService.value),
        api.statistics(selectedService.value, query),
        api.page(selectedService.value, query),
      ])
      source.value = metadata.data
      statusCounts.value = statistics.data
      return page
    }
    catch (failure) {
      error.value = failure.detail || failure.message || '事件查询失败，请稍后重试'
      throw failure
    }
    finally {
      querying.value = false
    }
  }

  function refresh(keepCurrentPage = true) {
    table.value?.handleSearch(keepCurrentPage)
  }

  async function init() {
    await execute(async () => {
      services.value = (await api.services()).data
    })
    if (services.value.length)
      refresh(false)
  }

  function selectService(value) {
    selectedService.value = value
    source.value = null
    detail.value = null
    detailOpen.value = false
    refresh(false)
  }

  function showDetail(record) {
    detail.value = null
    return execute(async () => {
      detail.value = (await api.detail(selectedService.value, record)).data
      detailOpen.value = true
    })
  }

  function retry(record) {
    $dialog.warning({
      title: '重新处理事件',
      content: '将使用原事件内容和租户上下文重新处理这条失败记录，确认继续？',
      positiveText: '确认重试',
      negativeText: '取消',
      onPositiveClick: () => execute(async () => {
        await api.retry(selectedService.value, record)
        detailOpen.value = false
        refresh()
        $message.success('已提交重试，请刷新查看处理结果')
      }),
    })
  }

  return { selectedService, source, loading, error, detail, detailOpen, queryItems, summary, serviceOptions, init, getData, refresh, selectService, showDetail, retry }
}
