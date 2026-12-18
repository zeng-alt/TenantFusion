/**********************************
 * @Author: Ronnie Zhang
 * @LastEditor: Ronnie Zhang
 * @LastEditTime: 2023/12/05 21:25:07
 * @Email: zclzone@outlook.com
 * Copyright © 2023 Ronnie Zhang(大脸怪) | https://isme.top
 **********************************/

import { watch } from 'vue'
import api from '@/api'
import { useAuthStore, useDictStore, usePermissionStore, useUserStore } from '@/store'
import { getAdmin, getPermissions, getUserInfo } from '@/store/helper'

const WHITE_LIST = ['/login', '/404']
export function createPermissionGuard(router) {
  const authStore = useAuthStore()
  const userStore = useUserStore()
  const permissionStore = usePermissionStore()
  const routeComponents = import.meta.glob('@/views/**/*.vue')
  const removeRoutes = []

  function installPermissions(permissions) {
    removeRoutes.splice(0).forEach(remove => remove())
    permissionStore.setPermissions(permissions)
    permissionStore.accessRoutes.forEach((route) => {
      route.component = routeComponents[route.component] || undefined
      if (!router.hasRoute(route.name))
        removeRoutes.push(router.addRoute(route))
    })
  }

  watch(() => authStore.accessToken, async (token, previous) => {
    if (!previous || !token || !userStore.userInfo)
      return
    const user = await getUserInfo()
    if (authStore.accessToken !== token)
      return
    const roleChanged = user.currentRole?.code !== userStore.currentRole?.code
    userStore.setUser(user)
    if (!roleChanged)
      return
    const permissions = await getPermissions()
    if (authStore.accessToken !== token)
      return
    installPermissions(permissions)
    const current = router.currentRoute.value
    if (current.name && !router.hasRoute(current.name))
      await router.replace({ name: '403', query: { path: current.fullPath }, state: { from: 'permission-guard' } })
  })

  router.beforeEach(async (to) => {
    const token = authStore.accessToken

    /** 没有token */
    if (!token) {
      if (WHITE_LIST.includes(to.path))
        return true
      return { path: 'login', query: { ...to.query, redirect: to.path } }
    }

    // 有token的情况
    if (to.path === '/login')
      return { path: '/' }
    if (WHITE_LIST.includes(to.path))
      return true

    if (!userStore.userInfo) {
      useDictStore().clearDicts()
      const [user, permissions, admin] = await Promise.all([getUserInfo(), getPermissions(), getAdmin()])
      userStore.setUser(user)
      permissionStore.setAdmin(admin)
      installPermissions(permissions)
      return { ...to, replace: true }
    }

    const routes = router.getRoutes()
    if (routes.find(route => route.name === to.name))
      return true

    // 判断是无权限还是404
    const { data: hasMenu } = await api.validateMenuPath(to.path)
    return hasMenu
      ? { name: '403', query: { path: to.fullPath }, state: { from: 'permission-guard' } }
      : { name: '404', query: { path: to.fullPath } }
  })
}
