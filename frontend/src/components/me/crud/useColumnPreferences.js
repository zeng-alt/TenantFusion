import { useLocalStorage } from '@vueuse/core'
import { getCurrentInstance, inject, onScopeDispose } from 'vue'
import { routeLocationKey } from 'vue-router'

const mountedTables = new Map()

export function useColumnPreferences(props) {
  const route = inject(routeLocationKey, null)
  const { vnode, parent } = getCurrentInstance()
  // 插槽里的表格仍使用声明它的组件，而不是渲染插槽的容器。
  const owner = vnode.ctx ?? parent
  const ownerName = owner?.type.name ?? owner?.type.__name
  const refName = vnode.ref?.k ?? vnode.ref?.r
  const tableId = vnode.props?.id ?? vnode.key ?? (typeof refName === 'string' ? refName : null)
  const columnKeys = props.columns.filter(column => column.key != null).map(column => String(column.key)).sort()
  const page = String(route?.name ?? route?.matched.at(-1)?.path ?? window.location.pathname)
  const table = tableId == null ? [props.rowKey, columnKeys] : String(tableId)
  const identity = JSON.stringify([page, ownerName, table])

  // 同页中外观相同的表格按挂载顺序分配位置。查询参数变化时沿用保存键。
  const pageInstance = JSON.stringify([route?.fullPath, identity])
  const positions = mountedTables.get(pageInstance) ?? new Set()
  let position = 0
  while (positions.has(position))
    position++
  positions.add(position)
  mountedTables.set(pageInstance, positions)
  onScopeDispose(() => {
    positions.delete(position)
    if (!positions.size)
      mountedTables.delete(pageInstance)
  })

  const automaticKey = `auto:${identity}:${position}`
  return useLocalStorage(() => `me-crud:columns:${props.columnSettingsKey || automaticKey}`, [], { writeDefaults: false })
}
