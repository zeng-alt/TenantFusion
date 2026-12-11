<template>
  <div ref="editorRoot" aria-label="ABAC 表达式编辑器" @keydown.capture="shortcut">
    <div class="mb-12 flex flex-wrap items-center gap-x-16 gap-y-8">
      <NRadioGroup :value="mode" size="small" :disabled="disabled" @update:value="setMode">
        <NRadioButton value="code">
          表达式编辑
        </NRadioButton>
        <NRadioButton value="visual">
          可视化规则树
        </NRadioButton>
      </NRadioGroup>
      <NText depth="3" class="text-12">
        {{ mode === 'code' ? '直接编写表达式，支持字段补全' : '通过条件分组组合授权规则' }}
      </NText>
    </div>
    <NAlert v-if="conversionError" class="mb-12" type="warning" closable @close="conversionError = ''">
      {{ conversionError }}
    </NAlert>
    <QuerySpelEditor
      v-if="mode === 'code'" ref="codeEditor" :model-value="modelValue" :authentication="bindings.authentication"
      :principal="bindings.principal" :locals="bindings.locals" :globals="bindings.globals"
      :methods="methods" :height="200" :theme="theme" :disabled="disabled" size="small" locale="zh"
      @update:model-value="emit('update:modelValue', $event)"
    />
    <RuleTree
      v-else v-model="rule" :authentication="bindings.authentication" :principal="bindings.principal"
      :locals="bindings.locals" :globals="bindings.globals" :methods="methods" :theme="theme"
      :disabled="disabled" size="small" locale="zh" @change="changeRule"
    />
  </div>
</template>

<script setup>
import { EditorView } from '@codemirror/view'
import { useDark } from '@vueuse/core'
import { SpelEditor as QuerySpelEditor, RuleTree } from '@zeng-alt/vue-spel-query-builder'
import { computed, nextTick, ref, watch } from 'vue'
import { parseVisualRule, ruleNodeToSpel } from '../builder.js'
import { builderContext } from '../model.js'
import '@zeng-alt/vue-spel-query-builder/style.css'

const props = defineProps({
  modelValue: { type: String, default: '' },
  schema: { type: Object, default: null },
  preAuth: { type: Boolean, default: true },
  method: { type: String, default: '' },
  disabled: Boolean,
})
const emit = defineEmits(['update:modelValue', 'run'])
const editorRoot = ref(null)
const codeEditor = ref(null)
const mode = ref('code')
const rule = ref(parseVisualRule(''))
const conversionError = ref('')
const dark = useDark()
const theme = computed(() => dark.value ? 'dark' : 'light')
const bindings = computed(() => builderContext(props.schema, props.preAuth, props.method))
const methods = computed(() => (props.schema?.functions || []).map(name => ({
  name,
  argumentCount: name.startsWith('has') ? 1 : 0,
  params: name.startsWith('has') ? [{ name: 'code', type: 'string' }] : [],
  returnType: 'boolean',
  description: '服务端授权函数',
})))

function setMode(value) {
  conversionError.value = ''
  if (value === 'visual') {
    try {
      rule.value = parseVisualRule(props.modelValue)
    }
    catch (error) {
      conversionError.value = error.message
      return
    }
  }
  mode.value = value
}

function changeRule(value) {
  emit('update:modelValue', ruleNodeToSpel(value))
}

function shortcut(event) {
  if ((event.ctrlKey || event.metaKey) && event.key === 'Enter') {
    event.preventDefault()
    emit('run')
  }
}

async function insert(text) {
  if (props.disabled)
    return
  if (mode.value !== 'code') {
    setMode('code')
    await nextTick()
  }
  const view = editorRoot.value && EditorView.findFromDOM(editorRoot.value)
  if (view) {
    view.dispatch(view.state.replaceSelection(text))
    view.focus()
    return
  }
  emit('update:modelValue', props.modelValue + text)
  codeEditor.value?.focus()
}

defineExpose({ insert })

watch(() => props.modelValue, (value) => {
  if (mode.value === 'visual' && value !== ruleNodeToSpel(rule.value)) {
    try {
      rule.value = parseVisualRule(value)
    }
    catch (error) {
      conversionError.value = error.message
      mode.value = 'code'
    }
  }
})
</script>
