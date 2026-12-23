/* eslint test/no-import-node-test: off */
import assert from 'node:assert/strict'
import test from 'node:test'
import { migrateLoginInfo, saveLoginName } from './loginPreference.js'

function storageWith(loginInfo) {
  const values = new Map([['loginInfo', loginInfo], ['theme', 'dark']])
  return {
    get: key => values.get(key),
    set: (key, value) => values.set(key, value),
    remove: key => values.delete(key),
  }
}

test('启动时清除旧密码，保留账号名和其他偏好', () => {
  const storage = storageWith({ username: 'staff', password: 'legacy' })
  migrateLoginInfo(storage)
  assert.deepEqual(storage.get('loginInfo'), { username: 'staff' })
  assert.equal(storage.get('theme'), 'dark')
})

test('没有用户名的旧记录直接移除', () => {
  const storage = storageWith({ password: 'legacy' })
  migrateLoginInfo(storage)
  assert.equal(storage.get('loginInfo'), undefined)
})

test('记住我只保存用户名，取消时移除', () => {
  const storage = storageWith()
  saveLoginName(storage, 'staff')
  assert.deepEqual(storage.get('loginInfo'), { username: 'staff' })
  saveLoginName(storage, '')
  assert.equal(storage.get('loginInfo'), undefined)
})
