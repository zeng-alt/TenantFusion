export const statusOptions = [
  { value: 'NEW', label: '待投递' },
  { value: 'PUBLISHED', label: '待处理' },
  { value: 'PROCESSING', label: '处理中' },
  { value: 'RESUBMITTED', label: '已重新提交' },
  { value: 'COMPLETED', label: '已完成' },
  { value: 'FAILED', label: '失败' },
  { value: 'ABANDONED', label: '已放弃' },
]

export const kindOptions = [
  { value: 'MODULITH', label: '应用内事件' },
  { value: 'OUTBOX', label: 'Outbox 投递' },
]

export function statusLabel(status) {
  return statusOptions.find(item => item.value === status)?.label || status
}

export function statusType(status) {
  if (status === 'COMPLETED')
    return 'success'
  if (['FAILED', 'ABANDONED'].includes(status))
    return 'error'
  return ['PROCESSING', 'RESUBMITTED'].includes(status) ? 'info' : 'warning'
}

export function statusSummary(counts) {
  return {
    total: Object.values(counts).reduce((sum, count) => sum + count, 0),
    pending: (counts.NEW || 0) + (counts.PUBLISHED || 0) + (counts.RESUBMITTED || 0),
    processing: counts.PROCESSING || 0,
    failed: (counts.FAILED || 0) + (counts.ABANDONED || 0),
    completed: counts.COMPLETED || 0,
  }
}

export function searchQuery(query) {
  return {
    kind: query.kind || '',
    status: query.status || '',
    keyword: query.keyword?.trim() || '',
    from: query.range ? new Date(query.range[0]).toISOString() : null,
    to: query.range ? new Date(query.range[1]).toISOString() : null,
    pageNo: query.pageNo,
    pageSize: query.pageSize,
  }
}

function parse(value) {
  try {
    return JSON.parse(value)
  }
  catch {
    return value || ''
  }
}

function pretty(value) {
  return typeof value === 'string' ? value : JSON.stringify(value, null, 2)
}

export function eventContent(detail) {
  const envelope = parse(detail.payload)
  const wrapped = envelope?.['$alt.event.context'] === 1
  const context = wrapped ? envelope.context : parse(detail.context)
  return {
    payload: pretty(wrapped ? parse(envelope.serialized) : envelope),
    context: pretty(context),
    tenant: context?.['request.tenantId'] || '',
  }
}
