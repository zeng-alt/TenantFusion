/**********************************
 * @Author: Ronnie Zhang
 * @LastEditor: Ronnie Zhang
 * @LastEditTime: 2023/12/05 21:25:17
 * @Email: zclzone@outlook.com
 * Copyright © 2023 Ronnie Zhang(大脸怪) | https://isme.top
 **********************************/

import { useTabStore } from '@/store'

export const EXCLUDE_TAB = ['/404', '/403', '/login', '/template/form/design', '/template/form-config/design', '/template/process/design']

export function createTabGuard(router) {
  router.afterEach((to) => {
    if (EXCLUDE_TAB.includes(to.path))
      return
    const tabStore = useTabStore()
    const { name, fullPath: path } = to
    // 连续办理、切换草稿或查看同类模板时复用页签。
    if (name === 'MyFlowProcess' || name === 'MyFlowStart' || (to.path.startsWith('/template/') && to.path.endsWith('/detail')))
      tabStore.setTabs(tabStore.tabs.filter(tab => tab.name !== name || tab.path === path))
    const title = to.meta?.title
    const icon = to.meta?.icon
    const keepAlive = to.meta?.keepAlive
    tabStore.addTab({ name, path, title, icon, keepAlive })
  })
}
