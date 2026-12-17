import { computed, ref, watch } from 'vue'
import { useDictStore } from '@/store'
import { request } from '@/utils'
import { dedupeAsync } from '@/utils/common'

const TAG_TYPE_MAP = {
  default: 'default',
  primary: 'primary',
  success: 'success',
  info: 'info',
  warning: 'warning',
  error: 'error',
}

const fetchDictByCode = dedupeAsync(async (code) => {
  const res = await request.get('/admin/v1/dict/data/all', { params: { dictCode: code } })
  return res?.data || []
}, code => code)

export function useDict(code) {
  const dictStore = useDictStore()
  const dictData = computed(() => dictStore.dictMap[code] ?? [])
  const loading = ref(false)

  async function fetchDict() {
    loading.value = true
    try {
      const data = await fetchDictByCode(code)
      dictStore.setDictData(code, data)
    }
    catch {
      // 请求拦截器展示错误，保留重试入口。
    }
    finally {
      loading.value = false
    }
  }

  watch(() => dictStore.dictMap[code], (items) => {
    if (!items)
      fetchDict()
  }, { immediate: true })

  const options = computed(() =>
    dictData.value.map(item => ({
      label: item.dictLabel,
      value: item.dictValue,
      listClass: item.listClass,
      disabled: item.enabled === false,
    })),
  )

  function getLabel(value) {
    const item = dictData.value.find(d => String(d.dictValue) === String(value))
    return item?.dictLabel ?? value
  }

  function getTagType(value) {
    const item = dictData.value.find(d => String(d.dictValue) === String(value))
    return TAG_TYPE_MAP[item?.listClass] ?? 'default'
  }

  function getListClass(value) {
    const item = dictData.value.find(d => String(d.dictValue) === String(value))
    return item?.listClass ?? ''
  }

  return { dictData, loading, options, getLabel, getTagType, getListClass, fetchDict }
}
