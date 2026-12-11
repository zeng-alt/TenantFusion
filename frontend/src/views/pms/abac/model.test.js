/* eslint test/no-import-node-test: off */
import assert from 'node:assert/strict'
import test from 'node:test'
import { builderContext, completionOptions, positionalMethodParameters, sampleContext } from './model.js'

const leaf = (path, type = 'java.lang.Long', nullable = true) => ({ path, type, nullable, source: '方法参数', fields: [] })
const schema = {
  globals: [{ ...leaf('principal', 'Object'), fields: [leaf('principal.deptId')] }],
  methods: [{ method: 'Users.update', transactional: true, parameters: [
    { name: 'id', index: 0, schema: leaf('#id') },
    { name: 'p0', index: 0, schema: leaf('#p0'), declaredName: 'id' },
    { name: 'a0', index: 0, schema: leaf('#a0') },
    { name: 'dto', index: 1, schema: { ...leaf('#dto', 'PatchUserDto'), fields: [leaf('#dto.deptId')] } },
    { name: 'p1', index: 1, schema: { ...leaf('#p1', 'PatchUserDto'), fields: [leaf('#p1.deptId')] }, declaredName: 'dto' },
    { name: 'a1', index: 1, schema: leaf('#a1') },
  ], returned: { ...leaf('returnObject', 'UserVO'), fields: [leaf('returnObject.deptId')] } }],
  functions: ['hasRole', 'isAuthenticated'],
}

test('前置补全只提供 p 位置变量和子字段，后置才补全返回对象', () => {
  const before = completionOptions(schema, true).map(item => item.label)
  assert.ok(before.includes('#p1.deptId'))
  assert.ok(before.includes('#p0'))
  assert.ok(!before.some(label => /^#(?:a\d+|id|dto)/.test(label)))
  assert.ok(before.includes('hasRole()'))
  assert.ok(!before.includes('returnObject.deptId'))
  assert.ok(completionOptions(schema, false).some(item => item.label === 'returnObject.deptId'))
})

test('试算样本使用 p 位置变量', () => {
  const context = sampleContext(schema, true)
  assert.deepEqual(context.variables, { p0: null, p1: { deptId: null } })
  assert.ok(!('returnObject' in context))
  assert.equal(sampleContext(schema, false).returnObject.deptId, 0)
})

test('编辑器将声明名和位置编码绑定到同一样本', () => {
  const { locals } = builderContext(schema, true, 'Users.update')
  assert.equal(locals.id, locals.p0)
  assert.strictEqual(locals.dto, locals.p1)
  assert.ok(!('a0' in locals))
})

test('字段树按位置显示 p 变量并保留 DTO 子字段', () => {
  const parameters = positionalMethodParameters([...schema.methods[0].parameters].reverse())
  assert.deepEqual(parameters.map(parameter => parameter.name), ['p0', 'p1'])
  assert.equal(parameters[1].schema.fields[0].path, '#p1.deptId')
})

test('切换方法只补全所选方法参数，未加载时没有旧变量建议', () => {
  assert.deepEqual(completionOptions(null), [])
  assert.ok(!completionOptions(schema, true, 'Other.method').some(item => item.label.startsWith('#')))
  assert.ok(!completionOptions(schema, true).some(item => item.label.startsWith('subject') || item.label.startsWith('environment')))
})

test('字段补全只来自后端 schema，不从试算 JSON 注入可用字段', () => {
  const options = completionOptions(schema, true)
  assert.ok(options.every(item => !item.label.includes('password')))
  assert.ok(options.every(item => !item.label.includes('credentials')))
})
