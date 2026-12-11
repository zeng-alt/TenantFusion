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
    const newToken = headers['x-new-access-token']
    if (newToken) {
      useAuthStore().setAccessToken(newToken)
    }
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
  axiosInstance.interceptors.response.use(resResolve, resReject)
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
  // if (refreshToken) {
  //   config.headers['X-Refresh-Token'] = refreshToken
  // }

  return config
}

function reqReject(error) {
  return Promise.reject(error)
}

async function resReject(error) {
  if (!error || !error.response) {
    const code = error?.code
    /** 根据code处理对应的操作，并返回处理后的message */
    const message = resolveResError(code, error.message)
    return Promise.reject({ code, message, error })
  }

  const { data, status, config } = error.response
  const code = data?.code ?? data?.status ?? status

  const needTip = config?.needTip !== false
  const message = resolveResError(code, data?.title ?? error.message, needTip, data?.detail)
  return Promise.reject({ code, message, error: error.response?.data || error.response, detail: data?.detail })
}
