<template>
  <NDrawer :show="show" :width="600" class="max-w-full" @update:show="emit('update:show', $event)">
    <NDrawerContent :title="form.sourceId ? '编辑数据源' : '新增数据源'" closable>
      <NAlert :show-icon="false" type="info" class="mb-24">
        {{ locked ? '连接来自配置文件或已关联租户，仅可修改名称，保留现有租户的数据位置。' : '选择数据库类型，填写默认连接。租户创建时可以继续选择该连接下的数据库。' }}
      </NAlert>
      <NForm label-placement="top" :show-feedback="false" :disabled="loading || testing" class="grid gap-20">
        <h3 class="m-0 text-15 font-semibold">
          数据源资料
        </h3>
        <NFormItem label="数据源名称" required>
          <NInput :value="form.sourceName" :maxlength="128" placeholder="例如：生产业务库" @update:value="change('sourceName', $event)" />
        </NFormItem>
        <NFormItem label="数据库类型" required>
          <NRadioGroup :value="form.dbType" :disabled="locked" @update:value="changeType">
            <NRadioButton value="PG">
              PostgreSQL
            </NRadioButton>
            <NRadioButton value="H2">
              H2
            </NRadioButton>
          </NRadioGroup>
        </NFormItem>
        <NDivider class="my-0" />
        <h3 class="m-0 text-15 font-semibold">
          连接配置
        </h3>
        <NFormItem label="JDBC 地址" required>
          <div class="w-full">
            <NInput :value="form.jdbcUrl" :disabled="locked" placeholder="填写包含默认数据库的 JDBC 地址" @update:value="change('jdbcUrl', $event)" />
            <NText depth="3" class="mt-8 block break-anywhere text-12 leading-relaxed">
              {{ form.dbType === 'PG' ? '例如 jdbc:postgresql://127.0.0.1:5432/postgres' : '例如 jdbc:h2:mem:business;DB_CLOSE_DELAY=-1 或 jdbc:h2:tcp://127.0.0.1/~/business' }}
            </NText>
          </div>
        </NFormItem>
        <div class="grid grid-cols-1 gap-20 sm:grid-cols-2">
          <NFormItem label="数据库账号">
            <NInput :value="form.username" :disabled="locked" :maxlength="255" placeholder="数据库账号" @update:value="change('username', $event)" />
          </NFormItem>
          <NFormItem label="数据库密码">
            <NInput :value="form.password" :disabled="locked" type="password" show-password-on="click" autocomplete="new-password" :maxlength="512" :placeholder="form.passwordSet ? '已设置，留空保持原密码' : '输入密码（可为空）'" @update:value="change('password', $event)" />
          </NFormItem>
        </div>
        <NText depth="3" class="text-12 leading-relaxed">
          密码加密保存，不回显原密码。编辑时留空沿用已保存的密码。
        </NText>
        <NFormItem label="可选状态">
          <div class="flex items-center gap-12">
            <NSwitch :value="form.enabled" :disabled="locked" @update:value="change('enabled', $event)" />
            <span>{{ form.enabled ? '可供新租户选择' : '暂不提供选择' }}</span>
          </div>
        </NFormItem>
      </NForm>
      <template #footer>
        <div class="flex flex-wrap items-center justify-between gap-12">
          <NButton :loading="testing" :disabled="loading" @click="emit('test')">
            测试连接
          </NButton>
          <div class="flex gap-12">
            <NButton :disabled="loading || testing" @click="emit('update:show', false)">
              取消
            </NButton>
            <NButton type="primary" :loading="loading" :disabled="testing" @click="emit('save')">
              保存数据源
            </NButton>
          </div>
        </div>
      </template>
    </NDrawerContent>
  </NDrawer>
</template>

<script setup>
import { computed } from 'vue'

const props = defineProps({ show: Boolean, loading: Boolean, testing: Boolean, form: { type: Object, required: true } })
const emit = defineEmits(['update:show', 'update:form', 'save', 'test'])
const locked = computed(() => !!props.form.sourceId && (props.form.origin !== 'MANAGED' || props.form.tenantCount > 0))

function change(key, value) {
  emit('update:form', { ...props.form, [key]: value })
}

function changeType(dbType) {
  emit('update:form', {
    ...props.form,
    dbType,
    password: '',
    username: dbType === 'H2' ? 'sa' : 'postgres',
    jdbcUrl: dbType === 'H2' ? 'jdbc:h2:mem:business;DB_CLOSE_DELAY=-1' : 'jdbc:postgresql://localhost:5432/postgres',
  })
}
</script>
