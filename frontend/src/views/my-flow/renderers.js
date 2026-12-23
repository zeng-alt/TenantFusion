import { NTag } from 'naive-ui'
import { h } from 'vue'

export const PROCESS_STATUS_MAP = {
  running: { type: 'processing', text: '进行中' },
  completed: { type: 'success', text: '已完成' },
  terminated: { type: 'error', text: '已终止' },
  suspended: { type: 'warning', text: '已挂起' },
}

export const ACTION_MAP = {
  started: { type: 'info', text: '发起' },
  canceled: { type: 'default', text: '已取消' },
  waiting: { type: 'warning', text: '待办理' },
  ended: { type: 'success', text: '结束' },
  completed: { type: 'default', text: '历史办结' },
  claim: { type: 'info', text: '认领' },
  unclaim: { type: 'warning', text: '取消认领' },
  delegate: { type: 'info', text: '委派' },
  resolve: { type: 'success', text: '办结并归还' },
  copy: { type: 'info', text: '抄送' },
  addSign: { type: 'info', text: '前加签' },
  signed: { type: 'success', text: '完成加签' },
  removeSign: { type: 'warning', text: '减签' },
  proxy: { type: 'info', text: '代理接收' },
  restore: { type: 'info', text: '代理结束' },
  withdraw: { type: 'warning', text: '撤回' },
  remind: { type: 'info', text: '催办' },
  approve: { type: 'success', text: '同意' },
  reject: { type: 'error', text: '驳回' },
  return: { type: 'warning', text: '退回' },
  transfer: { type: 'info', text: '转办' },
}

export function renderStatusTag(status) {
  const cfg = PROCESS_STATUS_MAP[status] || { type: 'default', text: status || '—' }
  return h(NTag, { size: 'small', type: cfg.type, bordered: false }, { default: () => cfg.text })
}

export function renderActionTag(action) {
  const cfg = ACTION_MAP[action] || { type: 'default', text: action || '—' }
  return h(NTag, { size: 'small', type: cfg.type, bordered: false }, { default: () => cfg.text })
}

export function renderDueTimeTag(dueTime) {
  return dueTime
    ? h(NTag, { size: 'small', type: 'warning', bordered: false }, { default: () => dueTime })
    : '—'
}

export function renderFlowName(row) {
  return h('div', { class: 'min-w-0 py-4' }, [
    h('div', { class: 'font-500 break-all' }, row.processDefinitionName || row.processDefinitionKey),
    h('div', { class: 'mt-3 text-12 opacity-65 break-all' }, row.businessKey || row.processDefinitionKey),
  ])
}
