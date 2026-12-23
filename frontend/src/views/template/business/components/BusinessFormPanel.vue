<template>
  <section v-if="business" class="flow-card" aria-labelledby="business-title">
    <header class="mb-20 flex flex-wrap items-start justify-between gap-12">
      <div class="min-w-0">
        <h2 id="business-title" class="m-0 break-words text-22 font-semibold leading-snug">
          {{ business.name }}
        </h2>
        <code v-if="business.code" class="mt-6 inline-block break-all text-12 opacity-75">
          {{ business.code }}
        </code>
        <p v-if="business.description" class="mb-0 mt-8 whitespace-pre-wrap break-words text-13 opacity-75">
          {{ business.description }}
        </p>
      </div>
      <NButton size="small" type="primary" secondary @click="emit('edit')">
        <template #icon>
          <i class="i-lucide:pencil" aria-hidden="true" />
        </template>
        编辑业务
      </NButton>
    </header>

    <section class="min-w-0 overflow-hidden card-border rounded-10" aria-label="关联配置表单">
      <header class="flex flex-wrap items-center justify-between gap-12 border-b border-light_border px-16 py-14 dark:border-dark_border">
        <div class="min-w-0 flex items-center gap-10">
          <i class="i-lucide:file-text shrink-0 text-20 opacity-75" aria-hidden="true" />
          <div class="min-w-0">
            <div v-if="business.formConfigName" class="text-12 opacity-60">
              配置表单
            </div>
            <h3 class="m-0 break-words text-15 font-semibold">
              {{ business.formConfigName || '配置表单' }}
            </h3>
          </div>
        </div>

        <div v-if="versions.length" class="w-full flex items-center gap-8 sm:w-auto">
          <NSelect
            :value="selectedVersionId" size="small" class="min-w-0 flex-1 sm:w-160 sm:flex-none"
            aria-label="表单版本" :options="versionOptions" :loading="loading"
            @update:value="selectVersion"
          />
          <NButton size="small" type="primary" secondary :loading="opening" :disabled="!selectedVersion" @click="openDesigner">
            <template #icon>
              <i class="i-lucide:pencil-ruler" aria-hidden="true" />
            </template>
            打开设计器
          </NButton>
        </div>
      </header>

      <div class="p-16 sm:p-20">
        <NAlert v-if="previewError" type="error">
          {{ previewError }}
          <NButton text type="primary" class="ml-8" @click="retryPreview">
            重试
          </NButton>
        </NAlert>

        <div v-else-if="loading" class="min-h-180 f-c-c">
          <NSpin size="small" />
        </div>

        <NEmpty v-else-if="!formConfigId" description="尚未关联配置表单" class="py-40">
          <template #icon>
            <i class="i-lucide:link-2-off" aria-hidden="true" />
          </template>
          <template #extra>
            <div class="flex flex-wrap justify-center gap-8">
              <NButton size="small" secondary @click="emit('edit')">
                关联已有表单
              </NButton>
              <NButton size="small" type="primary" @click="emit('bind')">
                新建并关联
              </NButton>
            </div>
          </template>
        </NEmpty>

        <FormPreviewRenderer
          v-else-if="selectedVersion" class="min-h-180"
          :fields="selectedVersion.fields || []" disabled
          :label-placement="selectedVersion.labelPlacement || 'left'"
          :label-width="selectedVersion.labelWidth ?? 90"
          :label-align="selectedVersion.labelAlign || 'right'"
          :size="selectedVersion.formSize || 'medium'"
        />

        <NEmpty v-else description="该表单暂无可预览的版本" class="py-40">
          <template #icon>
            <i class="i-lucide:layers" aria-hidden="true" />
          </template>
        </NEmpty>
      </div>
    </section>
  </section>
</template>

<script setup>
import { NAlert, NButton, NEmpty, NSelect, NSpin } from 'naive-ui'
import { computed, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import formConfigApi from '../../form-config/api'
import FormPreviewRenderer from '../../form-config/components/renderer/FormPreviewRenderer.vue'
import { designerRoute, latestFirst, openFromTemplate } from '../../template'

defineOptions({ name: 'BusinessFormPanel' })

const props = defineProps({
  business: { type: Object, default: null },
})
const emit = defineEmits(['edit', 'bind'])

const router = useRouter()
const opening = ref(false)
const loading = ref(false)
const previewError = ref('')
const versions = ref([])
const selectedVersionId = ref(null)
const selectedVersion = ref(null)
const formConfigId = computed(() => props.business?.formConfigId)
let latestRequest = 0

const versionLabels = { DRAFT: '草稿', PUBLISHED: '已发布', OFFLINE: '已下线' }
const versionOptions = computed(() => versions.value.map((version, index) => ({
  label: `v${version.version} · ${versionLabels[version.status] || version.status || '未知'}${index === 0 ? '（最新）' : ''}`,
  value: version.versionId,
})))

watch(formConfigId, (id, previous) => {
  const context = router.options.history.state.templateContext
  load(!previous && context?.businessId === props.business?.businessId ? context?.versionId : undefined)
}, { immediate: true })

defineExpose({
  refresh: () => load(selectedVersionId.value),
})

async function load(preferredVersionId) {
  const requestId = ++latestRequest
  const configId = formConfigId.value
  versions.value = []
  selectedVersionId.value = null
  previewError.value = ''
  selectedVersion.value = null
  loading.value = Boolean(configId)
  if (!configId)
    return

  try {
    const { data } = await formConfigApi.versions(configId)
    if (requestId !== latestRequest)
      return
    versions.value = latestFirst(data ?? [])
    const selected = versions.value.find(version => version.versionId === preferredVersionId) ?? versions.value[0]
    if (selected)
      await selectVersion(selected.versionId)
  }
  catch {
    if (requestId === latestRequest)
      previewError.value = '表单版本加载失败。'
  }
  finally {
    if (requestId === latestRequest)
      loading.value = false
  }
}

async function selectVersion(versionId) {
  const requestId = ++latestRequest
  selectedVersionId.value = versionId
  loading.value = true
  previewError.value = ''
  selectedVersion.value = null
  try {
    const { data } = await formConfigApi.versionDetail(versionId)
    if (requestId !== latestRequest)
      return
    selectedVersion.value = data
  }
  catch {
    if (requestId === latestRequest)
      previewError.value = '表单预览加载失败。'
  }
  finally {
    if (requestId === latestRequest)
      loading.value = false
  }
}

function retryPreview() {
  if (selectedVersionId.value)
    return selectVersion(selectedVersionId.value)
  return load()
}

async function openDesigner() {
  const version = selectedVersion.value
  const businessId = props.business.businessId
  opening.value = true
  try {
    const { data } = await formConfigApi.detail(formConfigId.value)
    await openFromTemplate(router, designerRoute('form-config', data, version), { businessId, versionId: version.versionId })
  }
  catch {
    $message.error('无法打开关联表单设计器')
  }
  finally {
    opening.value = false
  }
}
</script>
