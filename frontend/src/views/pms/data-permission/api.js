import { request } from '@/utils'

const base = '/admin/v1/data-permissions'

export default {
  permissions: () => request.get(`${base}/permissions`),
  page: query => request.post(`${base}/search`, query),
  create: command => request.post(base, command),
  update: (id, command) => request.put(`${base}/${encodeURIComponent(id)}`, command),
  delete: id => request.delete(`${base}/${encodeURIComponent(id)}`),
}
