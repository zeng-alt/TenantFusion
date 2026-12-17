import { request } from '@/utils'

const base = '/admin/v1/data-permissions'

export default {
  roleOptions: () => request.get(`${base}/roles`),
  services: () => request.get(`${base}/permissions/services`),
  matrix: query => request.post(`${base}/matrix/search`, query),
  create: command => request.post(base, command),
  update: (id, command) => request.put(`${base}/${encodeURIComponent(id)}`, command),
  delete: id => request.delete(`${base}/${encodeURIComponent(id)}`),
}
