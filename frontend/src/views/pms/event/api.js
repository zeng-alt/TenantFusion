import { request } from '@/utils'

const base = '/admin/v1/events'
const key = value => encodeURIComponent(value)

export default {
  services: () => request.get(`${base}/services`),
  source: service => request.get(`${base}/${key(service)}/source`),
  page: (service, query) => request.post(`${base}/${key(service)}/search`, query),
  statistics: (service, query) => request.post(`${base}/${key(service)}/statistics`, query),
  detail: (service, record) => request.get(`${base}/${key(service)}/${record.kind}/${key(record.id)}`),
  retry: (service, record) => request.post(`${base}/${key(service)}/${record.kind}/${key(record.id)}/retry`),
}
