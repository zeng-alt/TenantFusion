/**********************************
 * @FilePath: interceptors.js
 * @Author: Ronnie Zhang
 * @LastEditor: Ronnie Zhang
 * @LastEditTime: 2023/12/04 22:46:40
 * @Email: zclzone@outlook.com
 * Copyright © 2023 Ronnie Zhang(大脸怪) | https://isme.top
 **********************************/

import { useAuthStore } from '@/store'
import { getActiveTenant } from '@/utils/active-tenant'
import { resolveResError } from './helpers'

export function setupInterceptors(axiosInstance) {
  const SUCCESS_CODES = [0, 200]
  function resResolve(response) {
    const { data, status, config, statusText, headers } = response
    acceptRenewal(response)
    if (headers['content-type']?.includes('json')) {
      const code = data?.code ?? data?.status ?? status
      if (SUCCESS_CODES.includes(code)) {
        return Promise.resolve(data)
      }
      const needTip = config?.needTip !== false

      // 根据code处理对应的操作，并返回处理后的message
      const message = resolveResError(code, data?.title ?? statusText, needTip, data?.detail)

      return Promise.reject({ code, message, error: data ?? response, detail: data?.detail })
    }
    return Promise.resolve(data ?? response)
  }

  axiosInstance.interceptors.request.use(reqResolve, reqReject)
  axiosInstance.interceptors.response.use(resResolve, error => resReject(error, axiosInstance))
}

// 身份可能已续签，但原请求已无权执行，此时 403 响应也会携带新令牌。
function acceptRenewal({ headers, config }) {
  const token = headers?.['x-new-access-token']
  if (!token)
    return
  const auth = useAuthStore()
  if (config.headers.Authorization === `Bearer ${auth.accessToken}`)
    auth.setAccessToken(token)
}

function reqResolve(config) {
  // 处理不需要token的请求
  if (config.needToken === false) {
    return config
  }

  const { accessToken } = useAuthStore()
  if (accessToken) {
    // token: Bearer + xxx
    config.headers.Authorization = `Bearer ${accessToken}`
  }
  const url = config.url || ''
  const identityRequest = url.startsWith('/admin/api/config/')
    || url === '/admin/v1/tenant'
    || url.startsWith('/admin/v1/tenant/')
    || url.startsWith('/admin/v1/tenant-datasource')
    || url.startsWith('/admin/v1/events/')
    || url.startsWith('/admin/v1/auth/')
    || url.startsWith('/admin/v1/user/detail')
    || url.startsWith('/admin/v1/user/profile/')
    || url.startsWith('/admin/v1/logout/')
  const tenant = getActiveTenant()
  if (tenant && !identityRequest && (url.startsWith('/admin/') || url.startsWith('/camunda/')))
    config.headers.set('X-Active-Tenant', tenant, false)
  return config
}

function reqReject(error) {
  return Promise.reject(error)
}

async function resReject(error, client) {
  if (!error || !error.response) {
    const code = error?.code
    /** 根据code处理对应的操作，并返回处理后的message */
    const message = resolveResError(code, error.message)
    return Promise.reject({ code, message, error })
  }

  const { data, status, config } = error.response
  acceptRenewal(error.response)
  // Workflow 仅验签。由 Admin 续签成功后，原请求最多重试一次。
  if (status === 401 && config.url?.startsWith('/camunda/') && !config.retriedAfterRefresh) {
    const auth = useAuthStore()
    const previous = auth.accessToken
    if (previous && config.headers.Authorization === `Bearer ${previous}`) {
      await client.get('/admin/v1/auth/admin', { needTip: config.needTip })
      if (auth.accessToken && auth.accessToken !== previous)
        return client.request({ ...config, retriedAfterRefresh: true })
    }
  }
  const code = data?.code ?? data?.status ?? status

  const needTip = config?.needTip !== false
  const message = resolveResError(code, data?.title ?? error.message, needTip, data?.detail)
  return Promise.reject({ code, message, error: error.response?.data || error.response, detail: data?.detail })
}
