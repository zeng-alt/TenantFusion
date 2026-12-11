<template>
  <NTree
    v-if="options.length" block-line :selectable="false" :data="options"
    :default-expanded-keys="['principal', 'resource']" :render-label="renderLabel"
    aria-label="可插入的 ABAC 字段"
  />
  <NEmpty v-else description="暂无可用字段" />
</template>

<script setup>
import { NButton } from 'naive-ui'
import { computed, h } from 'vue'
import { completionOptions, positionalMethodParameters } from '../model.js'

const props = defineProps({
  schema: { type: Object, required: true },
  method: { type: String, default: '' },
  preAuth: { type: Boolean, default: true },
  disabled: Boolean,
})
const emit = defineEmits(['insert'])

const titles = {
  authentication: '认证信息',
  principal: '访问主体',
  resource: '业务资源',
  env: '运行环境',
  returnObject: '返回值',
}

const options = computed(() => {
  const method = props.schema.methods.find(item => item.method === props.method)
  const nodes = props.schema.globals.map(field => fieldNode(field))
  const parameters = positionalMethodParameters(method?.parameters)
  if (parameters.length) {
    nodes.push({
      key: 'parameters',
      label: '方法参数',
      children: parameters.map(parameter => fieldNode(parameter.schema, parameter)),
    })
  }
  if (!props.preAuth && method?.returned)
    nodes.push(fieldNode(method.returned))
  const functions = completionOptions(props.schema, props.preAuth, props.method).filter(option => option.type === 'function')
  if (functions.length) {
    nodes.push({ key: 'functions', label: '授权函数', children: functions.map(option => ({
      key: option.label,
      label: option.label,
      insert: option.apply,
    })) })
  }
  return nodes
})

function fieldNode(field, parameter) {
  const parameterPath = parameter?.schema.path
  const declaredName = parameter?.declaredName
  return {
    key: field.path,
    label: titles[field.path] ? `${titles[field.path]} · ${field.path}` : field.path,
    insert: declaredName ? `#${declaredName}${field.path.slice(parameterPath.length)}` : field.path,
    declaredName: field.path === parameterPath ? declaredName : undefined,
    type: field.type.replace(/\b(?:[\w$]+\.)+/g, ''),
    children: field.fields.length ? field.fields.map(child => fieldNode(child, parameter)) : undefined,
  }
}

function renderLabel({ option }) {
  if (!option.insert)
    return option.label
  const declaredVariable = option.declaredName ? `#${option.declaredName}` : ''
  return h(NButton, {
    'text': true,
    'type': 'primary',
    'disabled': props.disabled,
    'class': 'max-w-full whitespace-normal break-all text-left',
    'aria-label': declaredVariable ? `插入字段 ${option.insert}，位置变量 ${option.key}` : `插入字段 ${option.insert}`,
    'onClick': () => emit('insert', option.insert),
  }, () => [
    h('code', { class: 'whitespace-normal break-all' }, option.label),
    declaredVariable ? h('code', { class: 'ml-6 opacity-80' }, `· ${declaredVariable}`) : null,
    option.type ? h('span', { class: 'ml-6 text-12 opacity-70' }, option.type) : null,
  ])
}
</script>
