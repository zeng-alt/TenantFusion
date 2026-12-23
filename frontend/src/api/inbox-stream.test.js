/* eslint test/no-import-node-test: off */
import assert from 'node:assert/strict'
import test from 'node:test'
import { connectInbox, inboxPath } from './inbox-stream.js'

test('SSE 只对新消息弹窗，就绪和收件箱同步信号只刷新', async (t) => {
  const message = { id: '9007199254740993', persistent: true, subject: '采购待审批', content: '请查看申请', targetPath: '/my-flow/todo' }
  const stream = new ReadableStream({
    start(controller) {
      for (const chunk of ['data:ready\n\n', ':keepalive\n\ndata:in', 'box\r\n\r\n', `data:${JSON.stringify(message)}\n\n`])
        controller.enqueue(new TextEncoder().encode(chunk))
      controller.close()
    },
  })
  const requests = t.mock.method(globalThis, 'fetch', async () => new Response(stream, {
    headers: { 'Content-Type': 'text/event-stream;charset=UTF-8' },
  }))
  const refresh = t.mock.fn()
  const received = []
  const { signal } = new AbortController()
  await connectInbox('token', 'tenant-a', signal, refresh, item => received.push(item))
  assert.equal(requests.mock.callCount(), 1)
  const [url, options] = requests.mock.calls[0].arguments
  assert.equal(url, '/admin/v1/notifications/inbox/stream')
  assert.equal(options.headers.Authorization, 'Bearer token')
  assert.equal(options.headers['X-Active-Tenant'], 'tenant-a')
  assert.deepEqual(received, [message])
  assert.equal(refresh.mock.callCount(), 3)
})

test('SSE 不可用时转长轮询，超时只刷新不弹窗，退出后不再发请求', async (t) => {
  const controller = new AbortController()
  const requests = t.mock.method(globalThis, 'fetch', async (url) => {
    if (url.endsWith('/stream'))
      return new Response(null, { status: 404 })
    return Response.json({ status: 200, data: null })
  })
  const refresh = t.mock.fn(() => controller.abort())
  const showMessage = t.mock.fn()
  await connectInbox('token', 'tenant-a', controller.signal, refresh, showMessage)
  assert.deepEqual(requests.mock.calls.map(call => call.arguments[0]), [`${inboxPath}/stream`, `${inboxPath}/poll`])
  assert.equal(showMessage.mock.callCount(), 0)
  assert.equal(refresh.mock.callCount(), 1)
})

test('SSE 同一批里的多条临时消息逐条显示，不刷新未读数', async (t) => {
  const message = { persistent: false, subject: '导出完成', content: '报表已生成', targetPath: '/reports' }
  const frame = JSON.stringify(message)
  const stream = new ReadableStream({
    start(controller) {
      const bytes = new TextEncoder().encode(`data:${frame}\n\ndata:${frame}\n\n`)
      controller.enqueue(bytes.slice(0, 39))
      controller.enqueue(bytes.slice(39))
      controller.close()
    },
  })
  t.mock.method(globalThis, 'fetch', async () => new Response(stream, {
    headers: { 'Content-Type': 'text/event-stream' },
  }))
  const received = []
  const refresh = t.mock.fn()
  await connectInbox('token', 'master', new AbortController().signal, refresh, item => received.push(item))
  assert.deepEqual(received, [message, message])
  assert.equal(refresh.mock.callCount(), 0)
})

test('长轮询两类消息都弹窗，只有持久化消息刷新收件箱', async (t) => {
  const controller = new AbortController()
  const items = [{ persistent: false, subject: '已连接' }, { id: '9007199254740993', persistent: true, subject: '新消息' }]
  t.mock.method(globalThis, 'fetch', async url => url.endsWith('/stream')
    ? new Response(null, { status: 404 })
    : Response.json({ status: 200, data: items.shift() }))
  const received = []
  const refresh = t.mock.fn(() => controller.abort())
  await connectInbox('token', 'master', controller.signal, refresh, item => received.push([item.subject, item.id]))
  assert.deepEqual(received, [['已连接', undefined], ['新消息', '9007199254740993']])
  assert.equal(refresh.mock.callCount(), 1)
})
