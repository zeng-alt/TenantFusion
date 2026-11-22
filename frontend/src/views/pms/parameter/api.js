import { request } from '@/utils'

const base = '/admin/api/config/admin'

export default {
  categories: appCode => request.get(`${base}/categories`, { params: { appCode } }),
  createCategory: command => request.post(`${base}/categories`, command),
  updateCategory: (id, command) => request.put(`${base}/categories/${id}`, command),
  deleteCategory: id => request.delete(`${base}/categories/${id}`),
  page: params => request.get(`${base}/configs`, { params }),
  create: command => request.post(`${base}/config`, command),
  update: (id, command) => request.put(`${base}/config/${id}`, command),
  delete: id => request.delete(`${base}/config/${id}`),
}
