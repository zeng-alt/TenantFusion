export const valueTypes = [
  { label: '字符串', value: 'STRING' },
  { label: '整数', value: 'INTEGER' },
  { label: '小数', value: 'DECIMAL' },
  { label: '布尔', value: 'BOOLEAN' },
  { label: 'JSON', value: 'JSON' },
]

export function validateParameter(form) {
  if (!form.displayName.trim() || !form.dataId.trim() || !form.group.trim())
    return '请填写参数名称、配置键和分组'
  if (form.valueType === 'INTEGER' && !/^[+-]?\d+$/.test(form.content.trim()))
    return '请输入有效整数'
  if (form.valueType === 'DECIMAL' && !/^[+-]?(?:\d+(?:\.\d*)?|\.\d+)(?:e[+-]?\d+)?$/i.test(form.content.trim()))
    return '请输入有效小数'
  if (form.valueType === 'JSON') {
    try {
      JSON.parse(form.content)
    }
    catch {
      return 'JSON 格式不正确，请检查后保存'
    }
  }
  return ''
}

export function createParameterForm(row, group) {
  return row
    ? { ...row.config }
    : {
        configId: null,
        displayName: '',
        dataId: '',
        group: group || 'DEFAULT_GROUP',
        valueType: 'STRING',
        content: '',
        description: '',
      }
}

export function categoryTree(categories, counts = {}, parentId = null) {
  return categories.filter(item => item.parentId === parentId).map((item) => {
    const children = categoryTree(categories, counts, item.categoryId)
    return {
      key: String(item.categoryId),
      label: item.name,
      category: item,
      count: (counts[item.categoryId] || 0) + children.reduce((sum, child) => sum + child.count, 0),
      ...(children.length ? { children } : {}),
    }
  })
}

export function categoryParentOptions(nodes, excludedId) {
  return nodes.filter(item => item.category.categoryId !== excludedId).map(item => ({
    ...item,
    ...(item.children ? { children: categoryParentOptions(item.children, excludedId) } : {}),
  }))
}
