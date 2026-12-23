/* eslint test/no-import-node-test: off */
import assert from 'node:assert/strict'
import test from 'node:test'
import { designerRoute, latestFirst, templates, versionState } from './template.js'

test('设计器使用选中的版本 ID，保留流程主键及编码', () => {
  const row = { workflowId: '2992919886449213440', workflowKey: 'demo_purchase', workflowName: '采购' }
  const version = { version: 3, versionId: '2992919886449213441' }
  assert.deepEqual(designerRoute('process', row, version), {
    path: '/template/process/design',
    query: { ...row, version: 3, id: version.versionId },
  })
})

test('表单模板与配置表单使用各自的主键、设计器和列表路由', () => {
  const row = { formTemplateId: '11', formConfigId: '22', code: 'bill', name: '报销单' }
  const version = { versionId: '33', version: 2 }
  const form = designerRoute('form', row, version)
  const config = designerRoute('form-config', row, version)
  assert.equal(config.path, '/template/form-config/design')
  assert.equal(templates['form-config'].path, '/template/config-form')
  assert.equal(config.query.formConfigId, '22')
  assert.equal(config.query.formTemplateId, undefined)
  assert.equal(form.path, '/template/form/design')
  assert.equal(form.query.formTemplateId, '11')
  assert.equal(form.query.formConfigId, undefined)
})

test('最新版本按数字排序，保留后端版本记录顺序和当前发布标志', () => {
  const rows = [{ version: '2', current: true }, { version: '10' }, { version: '1' }]
  assert.deepEqual(latestFirst(rows).map(v => v.version), ['10', '2', '1'])
  assert.equal(rows[0].current, true)
  assert.deepEqual(latestFirst([]), [])
})

test('流程与表单根据版本状态展示可执行的操作', () => {
  assert.equal(versionState('DRAFT', true).action, '发布')
  assert.equal(versionState('PUBLISHED', true).action, '挂起')
  assert.equal(versionState('OFFLINE', true).action, '激活')
  assert.equal(versionState('PUBLISHED', false).action, '下线')
  assert.equal(versionState('OFFLINE', false).action, '上线')
  assert.equal(versionState('UNKNOWN', false).action, undefined)
})
