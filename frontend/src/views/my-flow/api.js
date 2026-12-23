import { request } from '@/utils'

const base = '/camunda/v1/workflow'

function extractElementIds(processXml) {
  const ids = new Set()
  if (!processXml)
    return ids
  const doc = new DOMParser().parseFromString(processXml, 'application/xml')
  doc.querySelectorAll('[id]').forEach(node => ids.add(node.getAttribute('id')))
  return ids
}

/** 过滤执行状态：仅保留 BPMN 图中存在的元素/连线，并按序过滤 executionOrder/timestamps */
function filterExecutionState(state, processXml) {
  if (!state)
    return state
  const validIds = extractElementIds(processXml)
  if (!validIds.size)
    return state
  const pick = obj => Object.fromEntries(Object.entries(obj || {}).filter(([id]) => validIds.has(id)))
  const executionOrder = (state.executionOrder || []).filter(id => validIds.has(id))
  const timestamps = (state.timestamps || []).filter((_, index) => validIds.has(state.executionOrder?.[index]))
  return { ...state, elements: pick(state.elements), sequenceFlows: pick(state.sequenceFlows), executionOrder, timestamps }
}

export default {
  /** 待办任务：分页查询当前用户可办理/候选的任务 */
  todo(params = {}) {
    const { pageNo, pageSize, name, businessKey, initiator } = params
    return request.get('/camunda/v1/workflow/tasks', {
      params: {
        pageNo: pageNo || 1,
        pageSize: pageSize || 10,
        processDefinitionName: name || undefined,
        businessKey: businessKey || undefined,
        initiator: initiator || undefined,
      },
    })
  },

  /** 任务详情 */
  process: taskId => request.get(`/camunda/v1/workflow/tasks/${taskId}`),

  /** 获取任务表单定义 */
  taskForms: taskId => request.get(`/camunda/v1/workflow/tasks/${taskId}/forms`),

  /** 按流程实例ID查询活动任务（当前节点未定义表单时兜底获取任务ID） */
  taskByProcessInstance(processInstanceId) {
    return request.get('/camunda/v1/workflow/tasks', {
      params: { processInstanceId, pageNo: 1, pageSize: 10 },
    })
  },

  /** 提交全局表单数据（同一流程实例重复提交时覆盖） */
  submitGlobalForm(payload) {
    return request.post('/camunda/v1/global-form-data', payload)
  },

  /** 完成任务 */
  complete(data) {
    return request.post(`/camunda/v1/workflow/tasks/complete`, data)
  },

  /** 认领任务 */
  claim(taskId, userId) {
    return request.post(`/camunda/v1/workflow/tasks/${taskId}/claim`, { userId })
  },

  /** 取消认领任务 */
  unclaim(taskId) {
    return request.post(`/camunda/v1/workflow/tasks/${taskId}/unclaim`)
  },

  /** 流程实例流转记录（审批链） */
  activities: processInstanceId => request.get('/camunda/v1/workflow/history/activities', {
    params: { processInstanceId },
  }),

  /** 流程实例详情（实例信息 + 流转记录 + BPMN XML + 执行状态，均由后端返回） */
  async detail(processInstanceId) {
    const hpiRes = await request.get(`/camunda/v1/workflow/history/process-instances/${processInstanceId}`)
    const hpi = hpiRes.data || {}
    const STATUS_MAP = { active: 'running', completed: 'completed', deleted: 'terminated', suspended: 'suspended' }

    const processXml = hpi.bpmnXml || ''

    return {
      data: {
        ...hpi,
        initiator: hpi.startUserId,
        status: hpi.status || STATUS_MAP[hpi.state] || 'running',
        processXml,
        executionState: filterExecutionState(hpi.executionState, processXml),
        history: hpi.history || [],
      },
    }
  },

  /** 可发起的流程定义（仅最新、未挂起） */
  definitions(params = {}) {
    return request.get('/camunda/v1/workflow/definitions', {
      params: {
        latestVersion: true,
        suspended: false,
        pageNum: 1,
        pageSize: 100,
        ...params,
      },
    })
  },

  /** 业务列表（发起流程时选择业务，取业务关联的配置表单） */
  businessList() {
    return request.get('/camunda/v1/business')
  },

  /** 按编码查询流程模板（用于取绑定的业务分类） */
  workflowByKey(key) {
    return request.get('/camunda/v1/workflow', {
      params: { workflowKey: key, pageNo: 1, pageSize: 20 },
    })
  },

  /** 查询流程版本列表 */
  versions(workflowId) {
    return request.get(`/camunda/v1/workflow/${workflowId}/versions`)
  },

  /** 发起流程（按流程定义Key启动，对应 WorkflowStarterController#startByProcessDefinition） */
  startProcess(payload) {
    return request.post('/camunda/v1/workflow/starter/definition', payload)
  },

  /** 我发起的流程实例：分页查询当前用户发起的实例 */
  initiated(params = {}) {
    const { pageNo, pageSize, name, businessKey, status } = params
    return request.get('/camunda/v1/workflow/history/process-instances', {
      params: {
        pageNo: pageNo || 1,
        pageSize: pageSize || 10,
        processDefinitionName: name || undefined,
        businessKey: businessKey || undefined,
        state: status || undefined,
      },
    })
  },

  async done(params) {
    const response = await request.get(`${base}/mine/done`, { params })
    response.data.pageData = response.data.pageData.map(row => ({ ...row, id: row.id || row.taskId }))
    return response
  },
  copied: params => request.get(`${base}/mine/copied`, { params }),
  cancel: (id, reason = '发起人撤回') => request.post(`${base}/instances/${id}/withdraw`, null, { params: { reason } }),
  remind: id => request.post(`${base}/instances/${id}/remind`),
  timeline: id => request.get(`${base}/instances/${id}/timeline`),
  options: id => request.get(`${base}/tasks/${id}/options`),
  act: (id, payload) => request.post(`${base}/tasks/${id}/actions`, payload),
  directory: (kind = 'users') => request.get('/admin/v1/workflow-directory', { params: { kind } }),
  catalog: () => request.get(`${base}/designer/catalog`),
  assignments: kind => request.get(`${base}/assignments`, { params: { kind } }),
  saveAssignment: payload => request.post(`${base}/assignments`, payload),
  drafts: () => request.get(`${base}/drafts`),
  saveDraft: payload => request.post(`${base}/drafts`, payload),
  deleteDraft: id => request.delete(`${base}/drafts/${id}`),
}
