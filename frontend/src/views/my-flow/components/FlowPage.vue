<template>
  <main class="flow-page" :style="colors">
    <header class="flow-bar">
      <slot name="bar" />
    </header>
    <div ref="content" class="flow-scroll cus-scroll">
      <div class="flow-body">
        <slot />
      </div>
    </div>
  </main>
</template>

<script setup>
import { useThemeVars } from 'naive-ui'
import { computed, ref } from 'vue'

const theme = useThemeVars()
const content = ref(null)
const colors = computed(() => ({
  '--flow-paper': theme.value.cardColor,
  '--flow-muted': theme.value.textColor3,
  '--flow-line': theme.value.dividerColor,
  '--flow-brand': theme.value.primaryColor,
  '--flow-tint': theme.value.primaryColorSuppl,
  '--flow-ink': theme.value.textColor1,
  '--flow-light': theme.value.actionColor,
}))

defineExpose({ scrollTop: () => content.value?.scrollTo(0, 0) })
</script>

<style>
.flow-page {
  display: flex;
  flex-direction: column;
  flex: 1;
  height: 100%;
  min-height: 0;
  width: 100%;
  min-width: 0;
  color: var(--flow-ink);
  container: flow / inline-size;
  background: color-mix(in srgb, var(--flow-paper) 93%, var(--flow-muted));
  line-height: 1.55;
}
.flow-page .flow-bar,
.flow-page .flow-row {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 12px;
}
.flow-page .flow-bar {
  padding: 12px 22px;
  min-height: 58px;
  background: var(--flow-paper);
  border-bottom: 1px solid var(--flow-line);
  flex-shrink: 0;
}
.flow-page .flow-scroll {
  flex: 1;
  min-height: 0;
  overflow: auto;
}
.flow-page .flow-body {
  padding: 20px;
  max-width: 1640px;
  margin: auto;
}
.flow-page .flow-card {
  min-width: 0;
  background: var(--flow-paper);
  border: 1px solid var(--flow-line);
  border-radius: 12px;
  padding: 20px;
}
.flow-page .flow-muted {
  color: var(--flow-muted);
  font-size: 13px;
  overflow-wrap: anywhere;
}
.flow-page .flow-grow {
  flex: 1;
  min-width: 0;
}
.flow-page .flow-stack {
  display: flex;
  flex-direction: column;
  gap: 16px;
  min-width: 0;
}
.flow-page :is(h2, h3) {
  font-weight: 600;
  margin: 0;
  overflow-wrap: anywhere;
}
.flow-page h2 {
  font-size: 20px;
}
.flow-page h3 {
  font-size: 16px;
}
.flow-page .flow-icon {
  display: inline-grid;
  flex: none;
  place-items: center;
  height: 36px;
  width: 36px;
  font-size: 19px;
  background: color-mix(in srgb, var(--flow-tint) 10%, var(--flow-paper));
  color: var(--flow-brand);
  border-radius: 9px;
}
.flow-page .flow-tile {
  color: inherit;
  font: inherit;
  cursor: pointer;
  text-align: left;
  overflow-wrap: anywhere;
  transition:
    background 0.15s,
    border-color 0.15s;
}
.flow-page .flow-tile:hover,
.flow-page .flow-tile[aria-current='true'] {
  border-color: var(--flow-brand);
  background: color-mix(in srgb, var(--flow-tint) 7%, var(--flow-paper));
}
.flow-page .flow-tile:focus-visible {
  outline: 2px solid var(--flow-brand);
  outline-offset: -2px;
}
.flow-page .formkit-label {
  color: var(--flow-ink);
  font-size: 13px !important;
  font-weight: 500 !important;
}
.flow-page .flow-footer {
  display: flex;
  gap: 12px;
  flex-wrap: wrap;
  align-items: center;
  justify-content: flex-end;
  border-top: 1px solid var(--flow-line);
  padding-top: 16px;
}
@container flow (max-width: 640px) {
  .flow-page .flow-body {
    padding: 10px;
  }
  .flow-page .flow-card {
    padding: 14px;
  }
  .flow-page .flow-bar {
    padding: 10px;
    gap: 8px;
  }
  .flow-page h2 {
    font-size: 17px;
  }
  .flow-page .flow-stack {
    gap: 12px;
  }
}
@container flow (max-width: 400px) {
  .flow-page .flow-bar .n-button {
    padding-inline: 8px;
  }
}
</style>
