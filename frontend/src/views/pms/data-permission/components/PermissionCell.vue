<template>
  <NDropdown
    trigger="click" :disabled="locked" :options="options" :value="scope" placement="bottom-start"
    @select="key => emit('select', key)"
  >
    <NButton
      :type="option?.listClass || undefined" secondary size="small" icon-placement="right"
      :loading="saving" :disabled="locked" :aria-label="`${label} · ${text}`"
      :title="title" :aria-haspopup="readonly ? undefined : 'menu'"
    >
      <NEllipsis class="!max-w-116 max-sm:!max-w-88">
        {{ text }}
      </NEllipsis>
      <template #icon>
        <i :class="readonly ? 'i-fe:lock' : 'i-fe:chevron-down'" aria-hidden="true" />
      </template>
    </NButton>
  </NDropdown>
</template>

<script setup>
import { computed } from 'vue'

const props = defineProps({
  rule: Object,
  label: { type: String, required: true },
  options: { type: Array, required: true },
  administrator: Boolean,
  retired: Boolean,
  disabled: Boolean,
  saving: Boolean,
})
const emit = defineEmits(['select'])

const readonly = computed(() => props.administrator || props.retired)
const locked = computed(() => readonly.value || props.disabled)
const scope = computed(() => {
  if (props.administrator)
    return 'ALL'
  return props.rule?.enabled ? props.rule.scope : ''
})

const option = computed(() => props.options.find(item => item.key === scope.value))
const text = computed(() => !scope.value && props.rule ? '已停用' : option.value?.label ?? scope.value)
const title = computed(() => {
  if (props.retired)
    return '该资源已停用'
  if (props.administrator)
    return `系统授权 · ${text.value}`
  if (props.rule && !props.rule.enabled)
    return '规则已停用，选择数据范围可重新启用'
  if (scope.value === 'DEPT_SET')
    return `已指定 ${props.rule.departmentIds.length} 个部门，点击查看或修改`
  return props.label
})
</script>
