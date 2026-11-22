import { request } from '@/utils'

const base = '/admin/v1/tenant'

export default {
  page: params => request.get(base, { params }),
  create: command => request.post(base, command),
  update: (id, command) => request.patch(`${base}/${encodeURIComponent(id)}`, command),
  delete: id => request.delete(`${base}/${encodeURIComponent(id)}`),
  sources: () => request.get('/admin/v1/tenant-datasource'),
  createSource: command => request.post('/admin/v1/tenant-datasource', command),
  updateSource: (id, command) => request.patch(`/admin/v1/tenant-datasource/${encodeURIComponent(id)}`, command),
  deleteSource: id => request.delete(`/admin/v1/tenant-datasource/${encodeURIComponent(id)}`),
  databases: id => request.get(`/admin/v1/tenant-datasource/${encodeURIComponent(id)}/databases`),
  testSource: (sourceId, command) => request.post('/admin/v1/tenant-datasource/test', command, { params: { sourceId } }),
}
