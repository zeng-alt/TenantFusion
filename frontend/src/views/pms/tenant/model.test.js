/* eslint test/no-import-node-test: off */
import assert from 'node:assert/strict'
import test from 'node:test'
import { canManageTenants } from '../../../utils/platform-tenant.js'
import { createSourceForm, createTenantForm, isolationDetails, sourceCommand, validateSource, validateTenant } from './model.js'

test('租户管理仅允许 master 的 1 号登录身份，与角色名称无关', () => {
  assert.equal(canManageTenants({ id: 1, tenant: 'master' }), true)
  assert.equal(canManageTenants({ id: '1', tenant: 'master' }), true)
  assert.equal(canManageTenants({ id: 1, tenant: 't001', currentRole: { code: 'superAdmin' } }), false)
  assert.equal(canManageTenants({ id: 2, tenant: 'master', currentRole: { code: 'superAdmin' } }), false)
  assert.equal(canManageTenants(null), false)
})

test('新租户先选数据源与数据库，编辑时保留原路由', () => {
  const created = createTenantForm()
  assert.equal(created.isolationMode, 'ROW')
  assert.equal(created.enabled, true)
  assert.equal(created.sourceId, null)
  assert.equal(created.databaseName, null)
  const original = { tenantId: 't001', tenantName: '已有租户', isolationMode: 'SCHEMA', schemaName: 'existing' }
  const edit = createTenantForm(original)
  edit.tenantName = '修改名称'
  assert.equal(original.tenantName, '已有租户')
  assert.equal(edit.schemaName, 'existing')
  assert.match(isolationDetails(edit), /existing/)
})

test('校验标识和名称，阻止空白与不合法标识', () => {
  const form = { ...createTenantForm(), tenantId: 'tenant_a-1', tenantName: '租户 A', sourceId: 'primary', databaseName: 'business' }
  assert.equal(validateTenant(form), '')
  assert.match(validateTenant({ ...form, tenantId: '../master' }), /租户标识/)
  assert.match(validateTenant({ ...form, tenantName: '  ' }), /租户名称/)
  assert.match(validateTenant({ ...form, tenantId: 'a'.repeat(65) }), /租户标识/)
})

test('三种隔离都需要数据库，只有 Schema 需要填写模式名', () => {
  const form = { ...createTenantForm(), tenantId: 'a', tenantName: '租户', sourceId: 'primary' }
  assert.match(validateTenant(form), /数据库/)
  assert.equal(validateTenant({ ...form, databaseName: 'business', isolationMode: 'ROW' }), '')
  assert.equal(validateTenant({ ...form, databaseName: 'business', isolationMode: 'DATABASE' }), '')
  assert.match(validateTenant({ ...form, databaseName: 'business', isolationMode: 'SCHEMA' }), /Schema/)
  assert.equal(validateTenant({ ...form, databaseName: 'business', isolationMode: 'SCHEMA', schemaName: 'tenant_a' }), '')
})

test('编辑数据源不回显密码，空密码提交为沿用旧值，并只提交连接字段', () => {
  const form = createSourceForm({ sourceId: 'managed', sourceName: '连接', dbType: 'PG', jdbcUrl: 'jdbc:postgresql://localhost/postgres', username: 'postgres', passwordSet: true, enabled: true })
  assert.equal(form.password, '')
  assert.equal(sourceCommand(form).password, null)
  assert.equal('passwordSet' in sourceCommand(form), false)
  assert.match(validateSource({ ...form, username: '' }), /账号/)
  assert.match(validateSource({ ...form, dbType: 'MYSQL' }), /类型/)
})
