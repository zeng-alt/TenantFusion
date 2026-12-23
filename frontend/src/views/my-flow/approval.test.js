/* eslint test/no-import-node-test: off */
import assert from 'node:assert/strict'
import test from 'node:test'
import { approvalPayload, splitOptions, timelineEntries, versionOptions } from './approval.js'

test('处理任务时仅提交当前操作需要的字段', () => {
  const input = { target: 'amy', node: 'edit', comment: ' 同意 ' }
  assert.deepEqual(approvalPayload('approve', input, { days: 3 }), {
    action: 'approve',
    comment: '同意',
    variables: { days: 3 },
  })
  assert.deepEqual(approvalPayload('return', input), { action: 'return', comment: '同意', node: 'edit' })
  assert.deepEqual(approvalPayload('copy', input), { action: 'copy', comment: '同意', target: 'amy' })
})

test('流程设计器按名称或编码查找并分页', () => {
  const rows = [{ label: '李四', value: 'li' }, { label: '王五', value: 'wang' }]
  assert.equal(splitOptions(rows, 'WA', 1, 1).data[0].value, 'wang')
  assert.equal(splitOptions(rows, '', 2, 1).total, 2)
  assert.equal(splitOptions(rows, '李').total, 1)
})

test('时间线保留退回原因，取消节点不重复显示已办', () => {
  const rows = [{ taskId: '1', action: 'return', occurredAt: '02' }]
  const activities = [
    { id: 'a', activityType: 'startEvent', startTime: '01' },
    { id: 'b', activityType: 'userTask', taskId: '1', endTime: '02' },
    { id: 'c', activityType: 'userTask', taskId: '2', canceled: true, endTime: '02' },
    { id: 'd', activityType: 'userTask', taskId: '3', startTime: '03' },
  ]
  assert.deepEqual(timelineEntries(rows, activities).map(row => row.action), ['started', 'return', 'waiting'])
})

test('已部署的同编码流程合并版本并保留名称', () => {
  const rows = [{ value: 'leave', label: '请假', version: 2 }, { value: 'leave', label: '请假', version: 1 }]
  assert.deepEqual(versionOptions(rows), [{ value: 'leave', label: '请假', version: ['2', '1'] }])
})
