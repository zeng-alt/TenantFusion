<template>
  <NDrawer :show="show" :width="680" class="max-w-full" @update:show="emit('update:show', $event)">
    <NDrawerContent :title="editing ? '编辑租户' : '新增租户'" closable>
      <NAlert type="info" :show-icon="false" class="mb-24">
        {{ editing ? '编辑基础资料和访问状态，保留原数据源、数据库与隔离方式。' : '先选择数据源和数据库，再设置隔离方式与租户资料。' }}
      </NAlert>
      <NForm label-placement="top" :show-feedback="false" :disabled="loading" class="grid gap-20">
        <h3 class="m-0 text-15 font-semibold">
          连接与隔离
        </h3>
        <template v-if="!editing">
          <div class="grid grid-cols-1 gap-20 sm:grid-cols-2">
            <NFormItem label="1. 数据源" required>
              <NSelect :value="form.sourceId" :options="sourceOptions" :disabled="databaseLoading" filterable placeholder="请选择数据源" @update:value="changeSource" />
            </NFormItem>
            <NFormItem label="2. 数据库" required>
              <NSelect :value="form.databaseName" :options="databases" :loading="databaseLoading" :disabled="!form.sourceId || databaseLoading" filterable placeholder="请选择数据库" @update:value="change('databaseName', $event)" />
            </NFormItem>
          </div>
          <NAlert v-if="databaseError" type="error" :show-icon="false">
            {{ databaseError }}
            <NButton text type="primary" class="ml-12" @click="emit('selectSource', form.sourceId)">
              重新读取
            </NButton>
          </NAlert>
          <NFormItem label="3. 隔离方式" required>
            <NRadioGroup :value="form.isolationMode" :disabled="!form.databaseName" class="w-full" @update:value="changeMode">
              <NRadioButton value="ROW">
                行级隔离
              </NRadioButton>
              <NRadioButton value="SCHEMA">
                Schema
              </NRadioButton>
              <NRadioButton value="DATABASE">
                DB
              </NRadioButton>
            </NRadioGroup>
          </NFormItem>
          <NFormItem v-if="form.isolationMode === 'SCHEMA'" label="Schema 名称" required>
            <NInput :value="form.schemaName" :maxlength="63" :disabled="!form.databaseName" placeholder="例如：tenant_xinghe" @update:value="change('schemaName', $event)" />
          </NFormItem>
          <NText depth="3" class="text-12 leading-relaxed">
            {{ form.isolationMode === 'ROW' ? '使用租户标识作为行级隔离值，无需额外填写。' : form.isolationMode === 'SCHEMA' ? '在所选数据库中为租户使用独立 Schema。' : '所选数据库将作为该租户的独立数据库，不能与其他租户共用。' }}
          </NText>
        </template>
        <div v-else class="border border-light_border rounded-8 p-16 dark:border-dark_border">
          <NDescriptions :column="1" label-placement="left">
            <NDescriptionsItem label="数据源">
              {{ form.sourceName || '历史连接' }}
            </NDescriptionsItem>
            <NDescriptionsItem label="数据库">
              {{ form.databaseName || '默认库' }}
            </NDescriptionsItem>
            <NDescriptionsItem label="隔离方式">
              {{ isolationLabels[form.isolationMode] || '默认隔离' }}
            </NDescriptionsItem>
            <NDescriptionsItem v-if="form.schemaName" label="Schema">
              {{ form.schemaName }}
            </NDescriptionsItem>
            <NDescriptionsItem v-if="form.isolationMode === 'ROW'" label="行级标识">
              {{ form.tenantId }}
            </NDescriptionsItem>
          </NDescriptions>
        </div>
        <NDivider class="my-0" />
        <h3 class="m-0 text-15 font-semibold">
          基础资料
        </h3>
        <NFormItem label="租户名称" required>
          <NInput :value="form.tenantName" :maxlength="255" placeholder="例如：星河科技" @update:value="change('tenantName', $event)" />
        </NFormItem>
        <NFormItem label="租户标识" required>
          <div class="w-full">
            <NInput :value="form.tenantId" :disabled="editing" :maxlength="64" placeholder="例如：xinghe" @update:value="change('tenantId', $event)" />
            <NText v-if="!editing" depth="3" class="mt-8 block text-12 leading-relaxed">
              小写字母开头，支持小写字母、数字、下划线和短横线，最长 64 位。
            </NText>
          </div>
        </NFormItem>
        <NFormItem label="访问状态">
          <div class="flex items-center gap-12">
            <NSwitch :value="form.enabled" :disabled="form.tenantId === 'master'" @update:value="change('enabled', $event)" />
            <span>{{ form.enabled ? '启用' : '停用' }}</span>
            <NText v-if="form.tenantId === 'master'" depth="3" class="text-12">
              内置租户保持启用
            </NText>
          </div>
        </NFormItem>
      </NForm>
      <template #footer>
        <div class="flex gap-12">
          <NButton :disabled="loading" @click="emit('update:show', false)">
            取消
          </NButton>
          <NButton type="primary" :loading="loading" @click="emit('save')">
            保存租户
          </NButton>
        </div>
      </template>
    </NDrawerContent>
  </NDrawer>
</template>

<script setup>
import { isolationLabels } from '../model.js'

const props = defineProps({
  show: Boolean,
  loading: Boolean,
  editing: Boolean,
  form: { type: Object, required: true },
  sourceOptions: { type: Array, default: () => [] },
  databases: { type: Array, default: () => [] },
  databaseLoading: Boolean,
  databaseError: { type: String, default: '' },
})
const emit = defineEmits(['update:show', 'update:form', 'save', 'selectSource'])

function change(key, value) {
  emit('update:form', { ...props.form, [key]: value })
}

function changeSource(sourceId) {
  emit('update:form', { ...props.form, sourceId, databaseName: null, schemaName: '' })
  emit('selectSource', sourceId)
}

function changeMode(isolationMode) {
  emit('update:form', { ...props.form, isolationMode, schemaName: '' })
}
</script>
