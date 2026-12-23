export function saveLoginName(storage, username) {
  if (username)
    storage.set('loginInfo', { username })
  else
    storage.remove('loginInfo')
}

// 已登录的用户可能直接进入首页，升级时也要清理旧版保存的密码。
export function migrateLoginInfo(storage) {
  const saved = storage.get('loginInfo')
  if (saved && Object.hasOwn(saved, 'password'))
    saveLoginName(storage, saved.username)
}
