import { useUserStore } from '@/store'
import { request } from '@/utils'

const base = '/admin/v1/abac'

function workspaceConfig(params, tenant) {
  // Axios omits false headers and keeps the editor scoped to the login tenant.
  const activeTenant = tenant === useUserStore().tenant ? false : tenant
  return { params, headers: { 'X-Active-Tenant': activeTenant } }
}

export default {
  permissionServices: () => request.get(`${base}/permissions/services`),
  pagePermissions: params => request.get(`${base}/permissions/page`, { params }),
  pagePolicies: params => request.get(`${base}/policies/page`, { params }),
  roleGrants: permission => request.get(`${base}/role-grants`, { params: { permission } }),
  updateRoleGrants: (permission, roleCodes) => request.put(
    `${base}/role-grants`,
    { roleCodes },
    { params: { permission } },
  ),
  metadata: (params, tenant) => request.get(`${base}/metadata`, workspaceConfig(params, tenant)),
  policy: (id, params, tenant) => request.get(`${base}/policies/${id}`, workspaceConfig(params, tenant)),
  simulate: (command, params, tenant) => request.post(`${base}/simulations`, command, workspaceConfig(params, tenant)),
  create: (command, params, tenant) => request.post(`${base}/policies`, command, workspaceConfig(params, tenant)),
  update: (id, command, params, tenant) => request.put(`${base}/policies/${id}`, command, workspaceConfig(params, tenant)),
  move: (id, command) => request.put(`${base}/policies/${id}/order`, command),
  delete: id => request.delete(`${base}/policies/${id}`),
  refresh: permission => request.post(`${base}/policies/refresh`, null, { params: { permission } }),
}
