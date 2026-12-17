/* eslint test/no-import-node-test: off */
import assert from 'node:assert/strict'
import test from 'node:test'
import { buildSortChanges } from './crudSort.js'

const options = { rowKey: 'id', sortKey: 'order', pageNo: 1, pageSize: 10 }

test('拖动同序号的字典数据后，按新排序值重查仍保留目标顺序', () => {
  const first = { id: 19, order: 0 }
  const second = { id: 20, order: 0 }
  const third = { id: 21, order: 1 }
  const changes = buildSortChanges({
    ...options,
    previousData: [first, second, third],
    data: [second, first, third],
  })
  assert.deepEqual(changes, [{ id: 19, sort: 1 }, { id: 21, sort: 2 }])
  assert.equal(first.order, 0)
})

test('跨行拖动复用原排序值，保留未移动行及字符串 ID', () => {
  const previousData = [2, 5, 9, 20].map(order => ({ id: String(order), order }))
  const [a, b, c, d] = previousData
  assert.deepEqual(buildSortChanges({ ...options, previousData, data: [b, c, a, d] }), [
    { id: '5', sort: 2 },
    { id: '9', sort: 5 },
    { id: '2', sort: 9 },
  ])
  assert.deepEqual(buildSortChanges({ ...options, previousData, data: [c, a, b, d] }), [
    { id: '9', sort: 2 },
    { id: '2', sort: 5 },
    { id: '5', sort: 9 },
  ])
})

test('缺失排序值时从当前页起始位置分配', () => {
  const previousData = [{ id: 'a' }, { id: 'b' }]
  const data = [...previousData].reverse()
  assert.deepEqual(buildSortChanges({ ...options, previousData, data, pageNo: 2 }), [
    { id: 'b', sort: 11 },
    { id: 'a', sort: 12 },
  ])
})
