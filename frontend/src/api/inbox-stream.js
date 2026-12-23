export const inboxPath = '/admin/v1/notifications/inbox'

export async function connectInbox(token, tenant, signal, refresh, showMessage) {
  async function receive(message) {
    if (signal.aborted)
      return
    if (message?.subject)
      showMessage(message)
    // 订阅就绪和长轮询超时也需要同步收件箱，但不弹窗。
    if (message?.persistent !== false)
      await refresh()
  }

  const headers = { Authorization: `Bearer ${token}` }
  if (tenant)
    headers['X-Active-Tenant'] = tenant

  try {
    const response = await fetch(`${inboxPath}/stream`, {
      headers: { ...headers, Accept: 'text/event-stream' },
      signal,
    })
    if (response.ok && response.headers.get('content-type')?.includes('text/event-stream')) {
      await readEvents(response.body, signal, receive)
      return
    }
  }
  catch {
    if (signal.aborted)
      return
  }

  while (!signal.aborted) {
    const response = await fetch(`${inboxPath}/poll`, { headers, signal, cache: 'no-store' })
    if (!response.ok)
      throw new Error('消息订阅不可用')
    const result = await response.json()
    if ((result.status ?? result.code) !== 200)
      throw new Error('消息订阅响应异常')
    await receive(result.data)
  }
}

async function readEvents(body, signal, receive) {
  const reader = body.pipeThrough(new TextDecoderStream()).getReader()
  let pending = ''
  try {
    while (!signal.aborted) {
      const { done, value } = await reader.read()
      if (done)
        break
      const frames = (pending + value).split(/\r?\n\r?\n/)
      pending = frames.pop()
      for (const frame of frames) {
        const payload = frame.split(/\r?\n/)
          .filter(line => line.startsWith('data:'))
          .map(line => line.slice(5).trimStart())
          .join('\n')
        if (payload)
          await receive(payload === 'ready' || payload === 'inbox' ? null : JSON.parse(payload))
      }
    }
  }
  finally {
    await reader.cancel()
  }
}
