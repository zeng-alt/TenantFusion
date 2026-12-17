import { computed, reactive, ref } from 'vue'
import api from './api.js'
import { createSourceForm, createTenantForm, sourceCommand, validateSource, validateTenant } from './model.js'

export function useTenantWorkbench(tenantList) {
  const query = reactive({ keyword: '', status: 'all', sourceId: null })
  const sources = ref([])
  const selectedSource = computed(() => sources.value.find(source => source.sourceId === query.sourceId))
  const sourceOptions = computed(() => sources.value.filter(source => source.enabled).map(source => ({ label: `${source.sourceName} · ${source.dbType}`, value: source.sourceId })))
  const total = ref(0)
  const acting = ref(false)
  const querying = ref(false)
  const loading = computed(() => acting.value || querying.value)
  const error = ref('')
  const editorOpen = ref(false)
  const editing = ref(false)
  const form = ref(createTenantForm())
  const databases = ref([])
  const databaseLoading = ref(false)
  const databaseError = ref('')
  const sourceEditorOpen = ref(false)
  const sourceForm = ref(createSourceForm())
  const sourceTesting = ref(false)

  async function execute(action) {
    acting.value = true
    error.value = ''
    try {
      await action()
    }
    catch (failure) {
      error.value = failure.detail || failure.message || '操作失败，请稍后重试'
    }
    finally {
      acting.value = false
    }
  }

  async function getData({ pageNo, pageSize }) {
    querying.value = true
    error.value = ''
    try {
      const [page, directory] = await Promise.all([
        api.page({
          keyword: query.keyword?.trim(),
          enabled: query.status === 'all' ? undefined : query.status === 'enabled',
          sourceId: query.sourceId || undefined,
          pageNo,
          pageSize,
        }),
        api.sources(),
      ])
      total.value = page.data.total
      sources.value = directory.data
      return page
    }
    catch (failure) {
      total.value = 0
      error.value = failure.detail || failure.message || '租户列表加载失败'
      throw failure
    }
    finally {
      querying.value = false
    }
  }

  function search() {
    return tenantList.value?.handleSearch()
  }

  function reset() {
    query.keyword = ''
    query.status = 'all'
    return search()
  }

  async function edit(tenant) {
    editing.value = !!tenant
    form.value = createTenantForm(tenant)
    databases.value = []
    databaseError.value = ''
    editorOpen.value = true
    if (!tenant && selectedSource.value?.enabled) {
      form.value.sourceId = selectedSource.value.sourceId
      await loadDatabases(form.value.sourceId)
    }
  }

  function save() {
    const validation = validateTenant(form.value, editing.value)
    if (validation) {
      $message.warning(validation)
      return
    }
    return execute(async () => {
      const command = { tenantName: form.value.tenantName.trim(), enabled: form.value.enabled }
      if (editing.value) {
        await api.update(form.value.tenantId, command)
      }
      else {
        await api.create({
          ...command,
          tenantId: form.value.tenantId,
          sourceId: form.value.sourceId,
          databaseName: form.value.databaseName,
          isolationMode: form.value.isolationMode,
          schemaName: form.value.isolationMode === 'SCHEMA' ? form.value.schemaName : null,
        })
      }
      editorOpen.value = false
      query.sourceId = form.value.sourceId
      await search()
      $message.success('租户已保存')
    })
  }

  function toggle(tenant) {
    const action = tenant.enabled ? '停用' : '启用'
    $dialog.warning({
      title: `${action}租户`,
      content: `确认${action}“${tenant.tenantName}”？${tenant.enabled ? '停用后该租户将无法访问系统。' : '启用后恢复该租户访问。'}`,
      positiveText: `确认${action}`,
      negativeText: '取消',
      onPositiveClick: () => execute(async () => {
        await api.update(tenant.tenantId, { tenantName: tenant.tenantName, enabled: !tenant.enabled })
        await tenantList.value?.handleSearch(true)
        $message.success(`租户已${action}`)
      }),
    })
  }

  function remove(tenant) {
    $dialog.warning({
      title: '删除租户',
      content: `确认删除“${tenant.tenantName}”？业务数据将保留，租户标识不能再次使用。`,
      positiveText: '确认删除',
      negativeText: '取消',
      onPositiveClick: () => execute(async () => {
        await api.delete(tenant.tenantId)
        await tenantList.value?.handleSearch(true)
        $message.success('租户已删除')
      }),
    })
  }

  function selectSource(id) {
    query.sourceId = id || null
    return search()
  }

  async function loadDatabases(id) {
    form.value.databaseName = null
    databases.value = []
    databaseError.value = ''
    if (!id)
      return
    databaseLoading.value = true
    try {
      const response = await api.databases(id)
      if (form.value.sourceId === id)
        databases.value = response.data.map(name => ({ label: name, value: name }))
    }
    catch (failure) {
      databaseError.value = failure.detail || failure.message || '读取数据库失败'
    }
    finally {
      databaseLoading.value = false
    }
  }

  function editSource(source) {
    sourceForm.value = createSourceForm(source)
    sourceEditorOpen.value = true
  }

  function saveSource() {
    const validation = validateSource(sourceForm.value)
    if (validation) {
      $message.warning(validation)
      return
    }
    return execute(async () => {
      const response = sourceForm.value.sourceId
        ? await api.updateSource(sourceForm.value.sourceId, sourceCommand(sourceForm.value))
        : await api.createSource(sourceCommand(sourceForm.value))
      query.sourceId = response.data.sourceId
      sourceEditorOpen.value = false
      await search()
      $message.success('数据源已保存')
    })
  }

  async function testSource(source = sourceForm.value) {
    const validation = validateSource(source)
    if (validation) {
      $message.warning(validation)
      return
    }
    sourceTesting.value = true
    try {
      const response = await api.testSource(source.sourceId || undefined, sourceCommand(source))
      $message.success(response.data)
    }
    catch (failure) {
      $message.warning(failure.detail || failure.message || '连接测试失败')
    }
    finally {
      sourceTesting.value = false
    }
  }

  function removeSource(source) {
    $dialog.warning({
      title: '删除数据源',
      content: `确认删除“${source.sourceName}”？`,
      positiveText: '确认删除',
      negativeText: '取消',
      onPositiveClick: () => execute(async () => {
        await api.deleteSource(source.sourceId)
        if (query.sourceId === source.sourceId)
          query.sourceId = null
        await tenantList.value?.handleSearch(true)
        $message.success('数据源已删除')
      }),
    })
  }

  return {
    query,
    total,
    loading,
    error,
    editorOpen,
    editing,
    form,
    search,
    reset,
    getData,
    edit,
    save,
    toggle,
    remove,
    sources,
    selectedSource,
    sourceOptions,
    selectSource,
    databases,
    databaseLoading,
    databaseError,
    loadDatabases,
    sourceEditorOpen,
    sourceForm,
    sourceTesting,
    editSource,
    saveSource,
    testSource,
    removeSource,
  }
}
