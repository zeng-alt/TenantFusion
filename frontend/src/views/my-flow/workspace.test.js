/* eslint test/no-import-node-test: off */
import assert from 'node:assert/strict'
import test from 'node:test'
import { timelineEntries } from './approval.js'
import { groupTimeline, nextPosition, purchaseHistory, taskPresentation } from './workspace.js'

const purchase = 'demo_equipment_purchase'

test('采购提示区分金额边界与验收分支，其他流程不会沿用采购文案', () => {
  assert.match(taskPresentation(purchase, 'technical', {}, { amount: 19999 }).next, /到货验收/)
  assert.match(taskPresentation(purchase, 'budget', {}, { amount: 20000 }).next, /供应商比价/)
  assert.equal(taskPresentation(purchase, 'acceptance').label, '提交验收结果')
  assert.equal(taskPresentation(purchase, 'acceptance', { inspectionResult: 'replace' }).label, '发起退换')
  assert.equal(taskPresentation(purchase, 'acceptance', { inspectionResult: 'accepted' }).label, '确认验收')
  assert.deepEqual(taskPresentation('leave', 'acceptance', { inspectionResult: 'replace' }), { label: '同意' })
})

test('下一笔按待办顺序跨页，到末尾返回首页，只有当前一笔时禁用', () => {
  const rows = [{ id: 'one' }, { id: 'two' }]
  assert.deepEqual(nextPosition(rows, 'one', 1, 2, 3), { page: 1, index: 1 })
  assert.deepEqual(nextPosition(rows, 'two', 1, 2, 3), { page: 2, index: 0 })
  assert.deepEqual(nextPosition([{ id: 'last' }], 'last', 2, 2, 3), { page: 1, index: 0 })
  assert.equal(nextPosition([{ id: 'only' }], 'only', 1, 2, 1), null)
})

test('办理后从原位置继续，队列清空后不打开已完成的任务', () => {
  assert.deepEqual(nextPosition([{ id: 'b' }], 'a', 1, 2, 1, 0), { page: 1, index: 0 })
  assert.deepEqual(nextPosition([{ id: 'a' }, { id: 'c' }], 'b', 1, 2, 2, 1), { page: 1, index: 1 })
  assert.equal(nextPosition([], 'b', 1, 2, 0, 0), null)
})

test('并行分支按任务实例分组，已通过、待办和转办记录各保留一次', () => {
  const activities = [
    { id: 'a', activityId: 'technical', activityType: 'userTask', taskId: 't1', endTime: '02' },
    { id: 'b', activityId: 'budget', activityType: 'userTask', taskId: 't2', assignee: 'admin', startTime: '01' },
  ]
  const entries = timelineEntries([
    { taskId: 't1', action: 'transfer', occurredAt: '01' },
    { taskId: 't1', action: 'approve', actor: 'alice', occurredAt: '02' },
  ], activities)
  const grouped = groupTimeline(entries, activities, [['technical', 'budget']])
  const branches = grouped.find(entry => entry.action === 'parallel').items
  assert.equal(grouped.length, 2)
  assert.equal(grouped.filter(entry => entry.action === 'transfer').length, 1)
  assert.deepEqual(branches.map(item => [item.actor, item.action]), [['alice', 'approve'], ['admin', 'waiting']])
  assert.deepEqual(groupTimeline(entries, activities, []), entries)
})

test('驳回终止其他分支时不把取消标成同意', () => {
  const activities = [{ activityId: 'technical', taskId: 'a' }, { activityId: 'budget', taskId: 'b', canceled: true }]
  const entries = [{ taskId: 'a', action: 'reject' }]
  const [group] = groupTimeline(entries, activities, [['technical', 'budget']])
  assert.deepEqual(group.items.map(item => item.action), ['reject', 'canceled'])
})

test('多次验收以每次实际进入的节点还原历史，不把退换误标为驳回', () => {
  const activities = ['acceptance', 'replacement', 'acceptance', 'archive']
    .map((activityId, taskId) => ({ taskId, activityId, activityType: 'userTask' }))
  const rows = activities.map(({ taskId }) => ({ action: 'approve', taskId }))
  const history = purchaseHistory(rows, activities)
  assert.deepEqual(history.map(item => item.label), ['发起退换', '完成退换', '确认验收', '确认入账'])
  assert.equal(purchaseHistory([{ action: 'reject', taskId: 0 }], activities)[0].label, undefined)
})
