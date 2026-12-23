<template>
  <dl class="application-fields">
    <div v-for="field in visible" :key="fieldValueKey(field)" :class="{ wide: field.children?.length || field.colSpan === 24 }">
      <dt>{{ field.fieldLabel || field.fieldKey }}</dt>
      <dd v-if="field.fieldType === 'LIST'">
        <span v-if="!rows(field).length">—</span>
        <div v-else-if="simple(field)" class="detail-table">
          <table>
            <thead>
              <tr>
                <th v-for="col in columns(field)" :key="col.fieldKey">
                  {{ col.fieldLabel }}
                </th>
              </tr>
            </thead>
            <tbody>
              <tr v-for="(row, index) in rows(field)" :key="index">
                <td v-for="col in columns(field)" :key="col.fieldKey">
                  {{ evaluateVisibility(col, row) ? formatValue(col, row[fieldValueKey(col)]) : '—' }}
                </td>
              </tr>
            </tbody>
          </table>
        </div>
        <ApplicationFields v-for="(row, index) in simple(field) ? [] : rows(field)" :key="index" :fields="field.children" :values="row" />
      </dd>
      <dd v-else-if="field.children?.length">
        <ApplicationFields :fields="field.children" :values="values" />
      </dd>
      <dd v-else>
        {{ formatValue(field, values[fieldValueKey(field)]) }}
      </dd>
    </div>
  </dl>
</template>

<script setup>
import { computed } from 'vue'
import { formatDate, formatDateTime } from '@/utils'
import { fieldValueKey } from '@/views/template/form-config/components/renderer/helpers'
import { evaluateVisibility } from '@/views/template/form-config/components/renderer/validation'

const props = defineProps({ fields: Array, values: Object })
const visible = computed(() => props.fields.filter(field => !field.hidden && evaluateVisibility(field, props.values)))
const rows = field => Array.isArray(props.values[fieldValueKey(field)]) ? props.values[fieldValueKey(field)] : []
const columns = field => (field.children || []).filter(child => !child.hidden)
const simple = field => columns(field).every(col => !col.children?.length)
function formatValue(field, value) {
  if (value === null || value === undefined || value === '')
    return '—'
  if (field.fieldType === 'DATE' || field.fieldType === 'DATETIME') {
    const date = /^\d{13}$/.test(value) ? Number(value) : value
    return field.fieldType === 'DATE' ? formatDate(date) : formatDateTime(date)
  }
  if (field.fieldType === 'BOOLEAN')
    return value === true || value === 'true' ? '是' : '否'
  if (field.fieldType === 'SELECT' || field.fieldType === 'MULTI_SELECT') {
    const list = Array.isArray(value) ? value : [value]
    return list.map(v => optionLabel(field.options, v) ?? v).join('、')
  }
  if (Array.isArray(value))
    return value.map(v => (v && typeof v === 'object' ? (v.name || v.url || JSON.stringify(v)) : v)).join('、')
  if (value && typeof value === 'object')
    return value.name || value.url || JSON.stringify(value)
  return value
}

function optionLabel(options, value) {
  return (options || []).find(opt => String(opt.value) === String(value))?.label ?? null
}
</script>

<style scoped>
.application-fields {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 20px 24px;
  margin: 0;
}
.application-fields .application-fields {
  padding: 12px 0;
  border-bottom: 1px solid var(--flow-line);
}
.application-fields > div {
  min-width: 0;
}
.wide {
  grid-column: 1/-1;
}
dt {
  font-size: 13px;
  color: var(--flow-muted);
  margin-bottom: 5px;
}
dd {
  margin: 0;
  white-space: pre-wrap;
  overflow-wrap: anywhere;
}
.detail-table {
  overflow: auto;
  border: 1px solid var(--flow-line);
  border-radius: 8px;
}
table {
  width: 100%;
  border-collapse: collapse;
  text-align: left;
}
td,
th {
  padding: 10px 12px;
  min-width: 68px;
}
th {
  color: var(--flow-muted);
  font-weight: 500;
  font-size: 13px;
  background: var(--flow-light);
}
td {
  border-top: 1px solid var(--flow-line);
}
@container flow (max-width:520px) {
  .application-fields {
    gap: 14px;
    grid-template-columns: minmax(0, 1fr);
  }
}
</style>
