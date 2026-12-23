import { computed, ref } from 'vue'

/** 设计器在版本读取成功前保持只读。只有新建或确认未填写的首版草稿可以使用默认内容。 */
export function useDesignerDraft({ versionId, readVersion, field, createDefault }) {
  const phase = ref('loading')
  const draft = ref()
  const versionNumber = ref()
  const status = ref()
  const ready = computed(() => phase.value === 'ready')

  async function load() {
    phase.value = 'loading'
    try {
      const version = versionId ? (await readVersion(versionId)).data : undefined
      const content = version?.[field]
      const initial = version?.status === 'DRAFT' && Number(version.version) === 1 && content == null
      if (!versionId || initial) {
        draft.value = createDefault()
      }
      else {
        const valid = field === 'bpmnXml'
          ? typeof content === 'string' && content.trim()
          : content && typeof content === 'object' && !Array.isArray(content)
        if (!valid) {
          phase.value = 'error'
          return
        }
        draft.value = content
      }
      versionNumber.value = version?.version
      status.value = version?.status
      phase.value = 'ready'
    }
    catch {
      phase.value = 'error'
    }
  }

  return { draft, versionNumber, status, phase, ready, load }
}
