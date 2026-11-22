<template>
  <NDrawer :show="show" :width="680" class="max-w-full" @update:show="emit('update:show', $event)">
    <NDrawerContent :title="form.configId ? '编辑参数' : '新增参数'" closable>
      <NAlert type="info" :show-icon="false" class="mb-24">
        保存后立即生效，请确认参数值和影响范围。
      </NAlert>
      <NForm label-placement="top" :show-feedback="false" :disabled="loading">
        <h3 class="mb-16 mt-0 text-15 font-semibold">
          参数定义
        </h3>
        <div class="grid grid-cols-1 gap-18 sm:grid-cols-2">
          <NFormItem label="参数名称" required>
            <NInput :value="form.displayName" :maxlength="128" placeholder="例如：商户号" @update:value="change('displayName', $event)" />
          </NFormItem>
          <NFormItem label="配置键" required>
            <NInput :value="form.dataId" :disabled="!!form.configId" :maxlength="255" placeholder="例如：merchant-id" @update:value="change('dataId', $event)" />
          </NFormItem>
          <NFormItem label="所属分类" required>
            <NTreeSelect
              :value="form.categoryId ? String(form.categoryId) : null" :options="categoryOptions" :disabled="!!form.configId"
              placeholder="选择配置分类" check-strategy="all" @update:value="change('categoryId', $event ? Number($event) : null)"
            />
          </NFormItem>
          <NFormItem label="值类型" required>
            <NSelect :value="form.valueType" :options="valueTypes" :disabled="!!form.configId" @update:value="changeType" />
          </NFormItem>
          <NFormItem label="用途说明" class="sm:col-span-2">
            <NInput :value="form.description || ''" type="textarea" :maxlength="512" :autosize="{ minRows: 2, maxRows: 4 }" placeholder="说明参数的用途和影响范围" @update:value="change('description', $event)" />
          </NFormItem>
        </div>
        <NDivider />
        <h3 class="mb-16 mt-0 text-15 font-semibold">
          参数内容
        </h3>
        <NFormItem label="参数值" required>
          <div v-if="form.valueType === 'BOOLEAN'" class="flex items-center gap-12 py-6">
            <NSwitch :value="form.content.trim().toLowerCase() === 'true'" @update:value="change('content', $event ? 'true' : 'false')" />
            <NText>{{ form.content.trim().toLowerCase() === 'true' ? '开启 · true' : '关闭 · false' }}</NText>
          </div>
          <NInputNumber
            v-else-if="['INTEGER', 'DECIMAL'].includes(form.valueType)" :key="form.valueType"
            :value="form.content.trim() ? Number(form.content) : null"
            :validator="form.valueType === 'INTEGER' ? Number.isInteger : undefined"
            :step="form.valueType === 'INTEGER' ? 1 : 0.1"
            :input-props="{
              'inputmode': form.valueType === 'INTEGER' ? 'numeric' : 'decimal',
              'aria-label': '参数值',
            }"
            clearable placeholder="输入数值" class="w-full"
            @update:value="change('content', $event === null ? '' : String($event))"
          />
          <NInput
            v-else :value="form.content" type="textarea" :autosize="{ minRows: form.valueType === 'JSON' ? 12 : 4, maxRows: 22 }"
            :placeholder="form.valueType === 'JSON' ? '输入合法 JSON' : '输入参数值，允许空字符串'"
            aria-label="参数值" class="[&_textarea]:font-mono" @update:value="change('content', $event)"
          />
        </NFormItem>
      </NForm>
      <template #footer>
        <div class="flex items-center gap-12">
          <NButton :disabled="loading" @click="emit('update:show', false)">
            取消
          </NButton>
          <NButton type="primary" :loading="loading" @click="emit('save')">
            保存参数
          </NButton>
        </div>
      </template>
    </NDrawerContent>
  </NDrawer>
</template>

<script setup>
import { valueTypes } from '../model.js'

const props = defineProps({
  show: Boolean,
  loading: Boolean,
  form: { type: Object, required: true },
  categoryOptions: { type: Array, default: () => [] },
})
const emit = defineEmits(['update:show', 'update:form', 'save'])
function change(key, value) {
  emit('update:form', { ...props.form, [key]: value })
}
function changeType(value) {
  emit('update:form', { ...props.form, valueType: value, content: value === 'BOOLEAN' ? 'false' : '' })
}
</script>
