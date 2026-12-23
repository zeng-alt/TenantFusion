// 业务动作只改变提示和按钮文案，流转条件及真实办理人仍由引擎决定。
export function taskPresentation(processKey, node, values = {}, application = {}) {
  if (processKey !== 'demo_equipment_purchase')
    return { label: '同意' }

  const review = { label: '通过评审', next: `技术、预算审核均通过后进入${application.amount >= 20000 ? '供应商比价' : '到货验收'}` }
  const steps = {
    technical: review,
    budget: { ...review, label: '通过预算审核' },
    sourcing: { label: '提交比价结果', next: '下一步 · 采购终审' },
    authorize: { label: '确认采购', next: '下一步 · 到货验收' },
    replacement: { label: '完成退换', next: '由申请人重新验收' },
    archive: { label: '确认入账', next: '本流程办结' },
    acceptance: {
      accepted: { label: '确认验收', next: '下一步 · 资产入账' },
      replace: { label: '发起退换', next: '下一步 · 退换处理，完成后由申请人重新验收' },
    }[values.inspectionResult] || { label: '提交验收结果', next: '选择验收结果后显示下一步' },
  }
  return steps[node] || { label: '同意' }
}

// 按实际待办页计算相邻任务。完成后，原位置由下一项补齐。
export function nextPosition(rows, taskId, page, size, total, completedIndex) {
  if (!total)
    return null
  const offset = (page - 1) * size
  const index = rows.findIndex(item => item.id === taskId)
  if (index >= 0 && total === 1)
    return null
  const target = index >= 0 ? index + 1 : Math.max(0, completedIndex ?? 0)
  const absolute = (offset + target) % total
  return { page: Math.floor(absolute / size) + 1, index: absolute % size }
}

export function parallelBranches(xml) {
  if (!xml)
    return []
  const doc = new DOMParser().parseFromString(xml, 'application/xml')
  const nodes = name => Array.from(doc.getElementsByTagNameNS('*', name))
  const users = new Set(nodes('userTask').map(element => element.id))
  const edges = nodes('sequenceFlow')
  return nodes('parallelGateway').map(gateway => edges
    .filter(edge => edge.getAttribute('sourceRef') === gateway.id)
    .map(edge => edge.getAttribute('targetRef'))
    .filter(id => users.has(id))).filter(ids => ids.length > 1)
}

// 以任务实例 ID 区分退回、重走产生的同名节点，保留转办、加签等独立事件。
export function groupTimeline(entries, activities, branches) {
  const terminal = new Set(['approve', 'reject', 'return', 'completed', 'waiting'])
  const decisions = new Map(entries.filter(row => terminal.has(row.action)).map(row => [row.taskId, row]))
  const groups = new Map()
  for (const ids of branches) {
    const byNode = ids.map(id => activities.filter(activity => activity.activityId === id && activity.taskId))
    for (const [round, first] of byNode[0].entries()) {
      const tasks = byNode.map(items => items[round]).filter(Boolean)
      if (tasks.length !== ids.length || !tasks.every(task => decisions.has(task.taskId) || task.canceled))
        continue
      const items = tasks.map(task => decisions.get(task.taskId) || {
        id: task.id,
        taskId: task.taskId,
        taskName: task.activityName,
        action: 'canceled',
        actor: task.assignee,
        occurredAt: task.endTime,
      })
      const group = { id: `parallel-${first.id}`, action: 'parallel', items, occurredAt: first.startTime }
      items.forEach(item => groups.set(item.taskId, group))
    }
  }
  const shown = new Set()
  return entries.flatMap((entry) => {
    const group = terminal.has(entry.action) && groups.get(entry.taskId)
    if (!group)
      return [entry]
    if (shown.has(group))
      return []
    shown.add(group)
    return [group]
  })
}

// 历史日志只保存了 approve。验收结果以该次验收后实际进入的节点为准。
export function purchaseHistory(entries, activities) {
  const tasks = activities.filter(item => item.activityType === 'userTask')
  const labels = new Map()
  tasks.forEach((task, index) => {
    if (task.activityId !== 'acceptance') {
      labels.set(task.taskId, taskPresentation('demo_equipment_purchase', task.activityId).label)
      return
    }
    const next = tasks[index + 1]?.activityId
    if (next === 'archive' || next === 'replacement')
      labels.set(task.taskId, next === 'archive' ? '确认验收' : '发起退换')
  })
  return entries.map(row => row.action === 'approve' ? { ...row, label: labels.get(row.taskId) } : row)
}
