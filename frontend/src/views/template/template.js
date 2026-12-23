const form = { path: '/template/form', id: 'formTemplateId', name: 'name', code: 'code', label: '表单模板', prefix: 'form', icon: 'i-lucide:panels-top-left' }
export const templates = {
  form,
  'form-config': { ...form, path: '/template/config-form', id: 'formConfigId', label: '配置表单', prefix: 'fc', icon: 'i-lucide:sliders-horizontal' },
  'process': {
    path: '/template/process',
    id: 'workflowId',
    name: 'workflowName',
    code: 'workflowKey',
    label: '流程模板',
    prefix: 'Process',
    icon: 'i-lucide:workflow',
  },
}

export function designerRoute(kind, row, version) {
  const { id, name, code } = templates[kind]
  return {
    path: `/template/${kind}/design`,
    query: {
      id: version.versionId,
      [id]: row[id],
      [name]: row[name],
      [code]: row[code],
      version: version.version,
    },
  }
}

export function latestFirst(versions) {
  return [...versions].sort((a, b) => Number(b.version) - Number(a.version))
}

export function versionState(status, process) {
  switch (status) {
    case 'DRAFT':
      return { label: '草稿', type: 'warning', action: '发布' }
    case 'PUBLISHED':
      return { label: '已发布', type: 'success', action: process ? '挂起' : '下线' }
    case 'OFFLINE':
      return { label: process ? '已挂起' : '已下线', type: 'default', action: process ? '激活' : '上线' }
    default:
      return { label: status || '未知', type: 'default' }
  }
}

// 只在当前历史记录上保存列表定位，重新从菜单进入时使用默认值。
export function openFromTemplate(router, target, context) {
  router.options.history.replace(router.currentRoute.value.fullPath, { templateContext: context })
  return router.push(target)
}
