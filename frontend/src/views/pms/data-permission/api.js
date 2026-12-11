import { request } from '@/utils'

const base = '/admin/v1/data-permissions'

export default {
  permissionServices: () => request.get(`${base}/permissions/services`),
  roleOptions: () => request.get(`${base}/roles`),
  pagePermissions: query => request.post(`${base}/permissions/search`, query),
  page: query => request.post(`${base}/search`, query),
  create: command => request.post(base, command),
  update: (id, command) => request.put(`${base}/${encodeURIComponent(id)}`, command),
  delete: id => request.delete(`${base}/${encodeURIComponent(id)}`),
}
