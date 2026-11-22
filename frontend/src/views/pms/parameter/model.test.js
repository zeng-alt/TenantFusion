/* eslint test/no-import-node-test: off */
import assert from 'node:assert/strict'
import test from 'node:test'
import { categoryParentOptions, categoryTree, validateParameter } from './model.js'

const categories = [
  { categoryId: 1, parentId: null, name: '支付配置' },
  { categoryId: 2, parentId: 1, name: '微信支付' },
  { categoryId: 3, parentId: 2, name: '服务商渠道' },
  { categoryId: 4, parentId: 1, name: '支付宝' },
]

test('分类树按父子关系嵌套，父级汇总所有后代的直属参数数', () => {
  const tree = categoryTree(categories, { 2: 1, 3: 2, 4: 1 })
  assert.equal(tree[0].count, 4)
  assert.equal(tree[0].children[0].count, 3)
  assert.equal(tree[0].children[0].children[0].label, '服务商渠道')
})

test('编辑父级时排除自身和整个后代分支，保留可移动的其他分类', () => {
  const options = categoryParentOptions(categoryTree(categories), 2)
  assert.deepEqual(options[0].children.map(item => item.key), ['4'])
  assert.equal(categoryParentOptions(categoryTree(categories), 1).length, 0)
})

test('参数校验接受大整数与精确小数字符串，并拒绝非法数值和 JSON', () => {
  const form = { displayName: '配置', dataId: 'payment.limit', group: 'DEFAULT_GROUP' }
  assert.equal(validateParameter({ ...form, valueType: 'INTEGER', content: '123456789012345678901234567890' }), '')
  assert.equal(validateParameter({ ...form, valueType: 'DECIMAL', content: '1234567890.1234567890123456789' }), '')
  assert.notEqual(validateParameter({ ...form, valueType: 'INTEGER', content: '3.1' }), '')
  assert.notEqual(validateParameter({ ...form, valueType: 'JSON', content: '{' }), '')
  assert.equal(validateParameter({ ...form, valueType: 'STRING', content: '' }), '')
})
