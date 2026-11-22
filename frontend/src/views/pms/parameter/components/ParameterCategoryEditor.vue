<template>
  <NDrawer :show="show" :width="460" class="max-w-full" @update:show="emit('update:show', $event)">
    <NDrawerContent :title="form.categoryId ? '编辑分类' : '新建分类'" closable>
      <NText depth="3" class="mb-24 block text-13 leading-relaxed">
        按业务建立父子分类，例如“支付配置 → 微信支付”。调整分类名称或父级不会改变已有参数的配置键。
      </NText>
      <NForm label-placement="top" :show-feedback="false" :disabled="loading" class="grid gap-20">
        <NFormItem label="分类名称" required>
          <NInput :value="form.name" :maxlength="128" placeholder="例如：支付配置、微信支付" @update:value="change('name', $event)" />
        </NFormItem>
        <NFormItem label="父分类">
          <NTreeSelect
            :value="form.parentId ? String(form.parentId) : null" :options="parentOptions" clearable
            placeholder="顶级分类" check-strategy="all" @update:value="change('parentId', $event ? Number($event) : null)"
          />
        </NFormItem>
        <NFormItem label="同级排序">
          <NInputNumber :value="form.sortOrder" :precision="0" class="w-full" @update:value="change('sortOrder', $event || 0)" />
        </NFormItem>
      </NForm>
      <template #footer>
        <div class="flex gap-12">
          <NButton :disabled="loading" @click="emit('update:show', false)">
            取消
          </NButton>
          <NButton type="primary" :loading="loading" @click="emit('save')">
            保存分类
          </NButton>
        </div>
      </template>
    </NDrawerContent>
  </NDrawer>
</template>

<script setup>
const props = defineProps({
  show: Boolean,
  loading: Boolean,
  form: { type: Object, required: true },
  parentOptions: { type: Array, default: () => [] },
})
const emit = defineEmits(['update:show', 'update:form', 'save'])
function change(key, value) {
  emit('update:form', { ...props.form, [key]: value })
}
</script>
