import { computed, reactive, ref } from 'vue'
import api from './api.js'
import { categoryParentOptions, categoryTree, createParameterForm, validateParameter } from './model.js'

export function useParameterWorkbench() {
  const appCode = 'admin'
  const categories = ref([])
  const query = reactive({ group: null, keyword: '', page: 1, size: 20, categoryId: null })
  const workspace = ref({ records: [], total: 0, categoryCounts: {} })
  const loading = ref(false)
  const error = ref('')
  const editorOpen = ref(false)
  const form = ref(createParameterForm(null))
  const categoryOpen = ref(false)
  const categoryForm = ref({ categoryId: null, parentId: null, name: '', sortOrder: 0 })
  const selectedCategory = computed(() => categories.value.find(item => item.categoryId === query.categoryId))
  const selectedKey = computed(() => query.categoryId ? String(query.categoryId) : query.group ? 'uncategorized' : 'all')
  const categoryOptions = computed(() => categoryTree(categories.value))
  const parentOptions = computed(() => categoryParentOptions(categoryOptions.value, categoryForm.value.categoryId))

  async function execute(action) {
    loading.value = true
    error.value = ''
    try {
      return await action()
    }
    catch (failure) {
      error.value = failure.detail || failure.message || '请求失败，请稍后重试'
    }
    finally {
      loading.value = false
    }
  }

  async function load() {
    const [page, tree] = await Promise.all([api.page({ appCode, ...query }), api.categories(appCode)])
    workspace.value = page.data
    categories.value = tree.data
  }

  function init() {
    return execute(load)
  }

  function search() {
    query.page = 1
    return execute(load)
  }

  function selectCategory(key) {
    query.categoryId = key && !['all', 'uncategorized'].includes(key) ? Number(key) : null
    query.group = key === 'uncategorized' ? 'DEFAULT_GROUP' : null
    return search()
  }

  function editCategory(parentId = null, category = null) {
    categoryForm.value = category ? { ...category } : { categoryId: null, parentId, name: '', sortOrder: 0 }
    categoryOpen.value = true
  }

  function saveCategory() {
    if (!categoryForm.value.name.trim()) {
      $message.warning('请输入分类名称')
      return
    }
    return execute(async () => {
      const command = { ...categoryForm.value, appCode, name: categoryForm.value.name.trim() }
      const response = command.categoryId
        ? await api.updateCategory(command.categoryId, command)
        : await api.createCategory(command)
      categoryOpen.value = false
      query.categoryId = response.data.categoryId
      query.group = null
      query.page = 1
      await load()
      $message.success('分类已保存')
    })
  }

  function removeCategory(category) {
    $dialog.warning({
      title: '删除分类',
      content: `确认删除“${category.name}”？包含子分类或参数的分类无法删除。`,
      positiveText: '删除',
      negativeText: '取消',
      onPositiveClick: () => execute(async () => {
        await api.deleteCategory(category.categoryId)
        query.categoryId = null
        query.group = null
        query.page = 1
        await load()
        $message.success('分类已删除')
      }),
    })
  }

  function changePage(value) {
    query.page = value
    return execute(load)
  }

  function edit(row) {
    form.value = {
      ...createParameterForm(row, 'DEFAULT_GROUP'),
      categoryId: row ? row.config.categoryId || null : query.categoryId,
    }
    editorOpen.value = true
  }

  async function save() {
    const validation = !form.value.configId && !form.value.categoryId ? '请选择所属分类' : validateParameter(form.value)
    if (validation) {
      $message.warning(validation)
      return
    }
    await execute(async () => {
      const command = {
        ...form.value,
        appCode,
        dataId: form.value.dataId.trim(),
        displayName: form.value.displayName.trim(),
        group: form.value.group || 'DEFAULT_GROUP',
        format: form.value.valueType === 'JSON' ? 'json' : 'text',
      }
      if (form.value.configId)
        await api.update(form.value.configId, { content: command.content, displayName: command.displayName, description: command.description })
      else
        await api.create(command)
      editorOpen.value = false
      await load()
      $message.success('参数已保存并生效')
    })
  }

  function remove(row) {
    return execute(async () => {
      await api.delete(row.config.configId)
      await load()
      $message.success('参数已删除')
    })
  }

  return {
    categories,
    query,
    workspace,
    loading,
    error,
    editorOpen,
    form,
    categoryOpen,
    categoryForm,
    selectedCategory,
    selectedKey,
    categoryOptions,
    parentOptions,
    init,
    search,
    selectCategory,
    editCategory,
    saveCategory,
    removeCategory,
    changePage,
    edit,
    save,
    remove,
  }
}
