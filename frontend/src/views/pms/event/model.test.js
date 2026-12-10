/* eslint test/no-import-node-test: off */
import assert from 'node:assert/strict'
import test from 'node:test'
import { eventContent, searchQuery, statusSummary } from './model.js'

test('保留时间范围和精确页码，清空的筛选转换为空字符串', () => {
  assert.deepEqual(searchQuery({ kind: null, status: null, keyword: ' order ', range: [0, 1000], pageNo: 2, pageSize: 50 }), {
    kind: '',
    status: '',
    keyword: 'order',
    from: '1970-01-01T00:00:00.000Z',
    to: '1970-01-01T00:00:01.000Z',
    pageNo: 2,
    pageSize: 50,
  })
})

test('公共查询组件重置后的空筛选可以直接提交', () => {
  const query = searchQuery({ keyword: null, pageNo: 1, pageSize: 10 })
  assert.equal(query.keyword, '')
  assert.equal(query.pageSize, 10)
  assert.equal(query.from, null)
  assert.equal(query.to, null)
})

test('Modulith 包装正文恢复业务内容和租户，兼容旧裸 JSON', () => {
  const detail = { payload: JSON.stringify({ '$alt.event.context': 1, 'context': { 'request.tenantId': 't001' }, 'serialized': '{"id":1}' }) }
  assert.deepEqual(eventContent(detail), { payload: '{\n  "id": 1\n}', context: '{\n  "request.tenantId": "t001"\n}', tenant: 't001' })
  assert.equal(eventContent({ payload: '{"id":2}' }).tenant, '')
})

test('Outbox 上下文单独解析，非法 JSON 仍可原样查看', () => {
  assert.equal(eventContent({ payload: 'legacy text', context: '{"request.tenantId":"t002"}' }).payload, 'legacy text')
  assert.equal(eventContent({ payload: '{}', context: '{"request.tenantId":"t002"}' }).tenant, 't002')
  assert.equal(statusSummary({ NEW: 2, PUBLISHED: 1, RESUBMITTED: 1, FAILED: 3, ABANDONED: 1 }).pending, 4)
  assert.equal(statusSummary({ NEW: 2, PUBLISHED: 1, FAILED: 3 }).total, 6)
})
