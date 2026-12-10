<template>
  <NPopover v-model:show="show" trigger="click" placement="top-end">
    <template #trigger>
      <NButton quaternary circle size="small" title="列设置" aria-label="列设置" :aria-expanded="show">
        <template #icon>
          <i class="i-fe:sliders" aria-hidden="true" />
        </template>
      </NButton>
    </template>

    <section class="w-[min(500px,calc(100vw_-_40px))]" aria-label="表格列设置">
      <header class="flex items-center justify-between gap-12 pb-8">
        <h3 class="m-0 text-14 font-semibold">
          列设置
        </h3>
        <NButton text type="primary" size="small" @click="$emit('reset')">
          恢复默认
        </NButton>
      </header>
      <NTransfer
        :value="visibleKeys" :options="options" show-selected size="small"
        source-title="全部列" target-title="已显示" select-all-text="全选"
        :render-target-list="renderTargetList"
        class="!h-[min(55vh,320px)] max-sm:flex-col max-sm:gap-8 max-sm:[&>.n-transfer-list]:min-h-0 max-sm:[&>.n-transfer-list--target>div:last-child]:![border-left:1px_solid_var(--n-border-color)] max-sm:[&>.n-transfer-list]:!h-auto"
        @update:value="setVisible"
      />
    </section>
  </NPopover>
</template>

<script setup>
import { NButton } from 'naive-ui'
import { h } from 'vue'

const props = defineProps({
  columns: { type: Array, required: true },
  sourceKeys: { type: Array, required: true },
})
const emit = defineEmits(['change', 'reset'])
const show = defineModel('show', { type: Boolean, default: false })
const visibleKeys = computed(() => props.columns.filter(column => column.visible).map(column => column.key))
const columnsByKey = computed(() => new Map(props.columns.map(column => [column.key, column])))
const options = computed(() => props.sourceKeys.map(key => ({
  value: key,
  label: columnsByKey.value.get(key).title,
  disabled: visibleKeys.value.length === 1 && visibleKeys.value[0] === key,
})))

function setVisible(keys) {
  const nextKeys = keys.length ? keys : visibleKeys.value.slice(0, 1)
  const selected = new Set(nextKeys)
  emit('change', [
    ...nextKeys.map(key => ({ ...columnsByKey.value.get(key), visible: true })),
    ...props.columns.filter(column => !selected.has(column.key)).map(column => ({ ...column, visible: false })),
  ])
}

function move(index, offset) {
  const keys = [...visibleKeys.value]
  const [key] = keys.splice(index, 1)
  keys.splice(index + offset, 0, key)
  setVisible(keys)
}

function iconButton(label, icon, disabled, onClick, type = 'default') {
  return h(NButton, {
    'quaternary': true,
    'circle': true,
    'size': 'tiny',
    type,
    'title': label,
    'aria-label': label,
    disabled,
    onClick,
  }, { icon: () => h('i', { 'class': icon, 'aria-hidden': 'true' }) })
}

function renderTargetList({ checkedOptions }) {
  return h('ul', { class: 'm-0 list-none px-8 pb-6' }, checkedOptions.map(({ value, label }, index) =>
    h('li', { key: value, class: 'group min-h-30 flex items-center justify-between gap-4 rounded-4 px-4 hover:bg-[var(--n-item-color-pending)]' }, [
      h('span', { class: 'min-w-0 truncate', title: label }, label),
      h('div', { class: 'flex shrink-0 items-center transition-opacity group-focus-within:opacity-100 group-hover:opacity-100 [@media(hover:hover)]:opacity-0' }, [
        iconButton(`上移${label}`, 'i-fe:chevron-up', index === 0, () => move(index, -1)),
        iconButton(`下移${label}`, 'i-fe:chevron-down', index === checkedOptions.length - 1, () => move(index, 1)),
        iconButton(`隐藏${label}`, 'i-fe:trash-2', checkedOptions.length === 1, () => setVisible(visibleKeys.value.filter(key => key !== value)), 'error'),
      ]),
    ]),
  ))
}
</script>
