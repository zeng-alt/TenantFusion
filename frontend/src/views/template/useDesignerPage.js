import { useRoute, useRouter } from 'vue-router'
import { templates } from './template'

export function useDesignerPage(kind) {
  const { query } = useRoute()
  const router = useRouter()
  const { name, code, id } = templates[kind]
  const template = query.id
    ? {
        [id]: query[id],
        [name]: query[name],
        [code]: query[code],
        [kind === 'process' ? 'id' : 'versionId']: query.id,
        version: query.version,
      }
    : undefined

  function close() {
    if (router.options.history.state.back?.startsWith('/template/'))
      return router.back()
    if (window.opener)
      return window.close()
    router.replace(templates[kind].path)
  }

  return { template, close }
}
