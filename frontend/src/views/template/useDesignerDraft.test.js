/* eslint test/no-import-node-test: off */
import assert from 'node:assert/strict'
import test from 'node:test'
import { useDesignerDraft } from './useDesignerDraft.js'

for (const field of ['bpmnXml', 'definition']) {
  const original = field === 'bpmnXml' ? '<definitions/>' : { root: { children: [] } }
  const blank = field === 'bpmnXml' ? '<new/>' : { root: { name: 'new' } }
  const initial = { status: 'DRAFT', version: 1 }
  const options = { field, versionId: '7', createDefault: () => blank }
  test(`${field} 读取失败不能保存，重试成功恢复原稿`, async () => {
    let attempts = 0
    const editor = useDesignerDraft({
      ...options,
      async readVersion(id) {
        assert.equal(id, '7')
        if (attempts++ === 0)
          throw new Error('网络中断')
        return { data: { ...initial, [field]: original } }
      },
    })
    assert.equal(editor.ready.value, false)
    await editor.load()
    assert.equal(editor.phase.value, 'error')
    assert.equal(editor.ready.value, false)
    assert.equal(editor.draft.value, undefined)
    const pending = editor.load()
    assert.equal(editor.ready.value, false)
    await pending
    assert.equal(editor.ready.value, true)
    assert.deepEqual(editor.draft.value, original)
  })

  test(`${field} 仅新建和空白初稿初始化默认内容`, async () => {
    const fresh = useDesignerDraft({ ...options, versionId: undefined })
    await fresh.load()
    assert.deepEqual(fresh.draft.value, blank)
    const empty = useDesignerDraft({ ...options, readVersion: async () => ({ data: initial }) })
    await empty.load()
    assert.equal(empty.ready.value, true)
    assert.deepEqual(empty.draft.value, blank)
  })

  test(`${field} 版本丢失、已发布内容为空或后续草稿缺失都不可保存`, async () => {
    for (const data of [null, { version: 1, status: 'PUBLISHED' }, { ...initial, version: 2 }, { ...initial, [field]: [] }]) {
      const editor = useDesignerDraft({ ...options, readVersion: async () => ({ data }) })
      await editor.load()
      assert.equal(editor.ready.value, false)
      assert.equal(editor.phase.value, 'error')
    }
  })
}
