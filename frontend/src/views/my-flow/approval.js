export function splitOptions(rows, name = '', pageNum = 1, pageSize = 20) {
  const keyword = (name || '').toLowerCase()
  const filtered = rows.filter(row => [row.label, row.value].some(text => text?.toLowerCase().includes(keyword)))
  const start = (pageNum - 1) * pageSize
  return { pageNum, pageSize, total: filtered.length, data: filtered.slice(start, start + pageSize) }
}

export function approvalPayload(action, { comment = '', target, node }, variables = {}) {
  const cmd = { action, comment: comment.trim() }
  if (['approve', 'resolve', 'signed'].includes(action))
    cmd.variables = variables
  if (['transfer', 'delegate', 'copy', 'addSign'].includes(action))
    cmd.target = target
  if (action === 'return')
    cmd.node = node
  return cmd
}

export function versionOptions(rows) {
  const items = new Map()
  for (const { label, value, version } of rows) {
    if (!items.has(value))
      items.set(value, { label: label || value, value, version: [] })
    if (version)
      items.get(value).version.push(String(version))
  }
  return Array.from(items.values())
}

/** 历史活动补足上线前的办理节点，取消任务不能推断为同意。 */
export function timelineEntries(rows, activities) {
  const logged = new Set(rows.filter(row => ['approve', 'reject', 'return'].includes(row.action)).map(row => row.taskId))
  const events = []
  for (const item of activities) {
    const { activityType, activityName, startTime, endTime, taskId } = item
    let action
    if (activityType === 'startEvent')
      action = 'started'
    else if (activityType === 'endEvent')
      action = 'ended'
    else if (activityType === 'userTask' && !item.canceled && !logged.has(taskId))
      action = endTime ? 'completed' : 'waiting'
    if (action) {
      events.push({
        id: `engine-${item.id}`,
        taskId,
        taskName: activityName || item.activityId,
        action,
        actor: item.assignee,
        occurredAt: endTime || startTime,
      })
    }
  }
  return [...events, ...rows].sort((a, b) => (a.occurredAt || '').localeCompare(b.occurredAt || ''))
}
