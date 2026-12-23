import { request } from '@/utils'
import { inboxPath } from './inbox-stream'

export default {
  inbox: pageNo => request.get(inboxPath, { params: { pageNo, pageSize: 10 } }),
  unread: () => request.get(`${inboxPath}/unread`, { needTip: false }),
  read: id => request.post(`${inboxPath}/${id}/read`),
}
