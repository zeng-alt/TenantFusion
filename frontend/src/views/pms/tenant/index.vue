<template>
  <CommonPage title="租户管理">
    <template #action>
      <div v-if="allowed" class="flex flex-wrap justify-end gap-12">
        <div class="hidden sm:block">
          <NButton :disabled="loading" @click="editSource()">
            新增数据源
          </NButton>
        </div>
        <NButton type="primary" :disabled="loading || !sourceOptions.length" @click="edit()">
          <template #icon>
            <i class="i-fe:plus" />
          </template>
          新增租户
        </NButton>
      </div>
    </template>
    <NResult v-if="!allowed" status="403" title="无权管理租户" description="仅 master 租户的 1 号管理员可操作。" class="min-h-400 justify-center" />
    <div v-else class="tenant-workbench h-full min-h-640 flex-col">
      <NAlert v-if="error" type="error" closable class="mb-16 shrink-0" @close="error = ''">
        {{ error }}
      </NAlert>
      <section class="mb-24 flex shrink-0 flex-wrap items-start justify-between gap-16 border-b border-light_border pb-20 dark:border-dark_border">
        <div>
          <div class="flex flex-wrap items-center gap-10">
            <h3 class="m-0 text-18 font-semibold">
              租户与数据源
            </h3>
            <NTag type="primary" size="small" :bordered="false">
              master · 管理员 1
            </NTag>
          </div>
          <NText depth="3" class="mt-8 block text-13 leading-relaxed">
            先选择数据源和数据库，再设置行级、Schema 或 DB 隔离。
          </NText>
        </div>
        <NText depth="3" class="text-12 leading-relaxed">
          已有租户保留原连接位置 · 内置租户不可停用或删除
        </NText>
      </section>
      <div class="tenant-layout grid grid-rows-[auto_minmax(0,1fr)] grid-cols-1 min-h-480 flex-1 gap-24 lg:grid-cols-[260px_minmax(0,1fr)] lg:grid-rows-[minmax(0,1fr)]">
        <DataSources :sources="sources" :selected-id="query.sourceId" :loading="loading || sourceTesting" @select="selectSource" @create="editSource()" @edit="editSource" @test="testSource" @remove="removeSource" />
        <section class="min-h-480 min-w-0 flex-col" aria-label="当前连接下的租户">
          <div class="mb-20 shrink-0">
            <div class="flex flex-wrap items-center justify-between gap-12">
              <div class="min-w-0 flex flex-wrap items-center gap-10">
                <h3 class="m-0 break-anywhere text-16 font-semibold">
                  {{ selectedSource?.sourceName || '全部租户' }}
                </h3>
                <NTag v-if="selectedSource" size="small" :bordered="false">
                  {{ selectedSource.dbType === 'PG' ? 'PostgreSQL' : 'H2' }}
                </NTag>
              </div>
              <NText depth="3" class="text-12">
                共 {{ workspace.total }} 个租户
              </NText>
            </div>
            <NText depth="3" class="mt-8 block break-anywhere text-12 leading-relaxed">
              {{ selectedSource?.jdbcUrl || '选择左侧数据源，查看其关联租户并维护连接。' }}
            </NText>
          </div>
          <div class="grid grid-cols-1 mb-20 shrink-0 gap-12 sm:grid-cols-[minmax(0,1fr)_120px_auto]">
            <NInput v-model:value="query.keyword" clearable :maxlength="255" :disabled="loading" placeholder="搜索租户名称或标识" aria-label="搜索租户名称或标识" @keyup.enter="search">
              <template #prefix>
                <i class="i-fe:search" />
              </template>
            </NInput>
            <NSelect v-model:value="query.status" :options="statusOptions" :disabled="loading" aria-label="租户状态筛选" @update:value="search" />
            <div class="flex gap-12">
              <NButton type="primary" :disabled="loading" @click="search">
                查询
              </NButton>
              <NButton :disabled="loading" @click="reset">
                重置
              </NButton>
            </div>
          </div>
          <TenantList :rows="workspace.pageData" :loading="loading" @edit="edit" @toggle="toggle" @remove="remove" />
          <div class="mt-16 flex shrink-0 justify-end border-t border-light_border pt-16 dark:border-dark_border">
            <NPagination :page="query.pageNo" :page-size="query.pageSize" :item-count="workspace.total" :disabled="loading" @update:page="changePage" />
          </div>
        </section>
      </div>
    </div>
    <TenantEditor
      v-model:show="editorOpen" v-model:form="form" :editing="editing" :loading="loading"
      :source-options="sourceOptions" :databases="databases" :database-loading="databaseLoading" :database-error="databaseError"
      @select-source="loadDatabases" @save="save"
    />
    <DataSourceEditor v-model:show="sourceEditorOpen" v-model:form="sourceForm" :loading="loading" :testing="sourceTesting" @save="saveSource" @test="testSource()" />
  </CommonPage>
</template>

<script setup>
import { computed, onMounted } from 'vue'
import { useUserStore } from '@/store'
import { canManageTenants } from '@/utils/platform-tenant.js'
import DataSourceEditor from './components/DataSourceEditor.vue'
import DataSources from './components/DataSources.vue'
import TenantEditor from './components/TenantEditor.vue'
import TenantList from './components/TenantList.vue'
import { useTenantWorkbench } from './useTenantWorkbench.js'

defineOptions({ name: 'TenantMgt' })
const user = useUserStore()
const allowed = computed(() => canManageTenants(user.userInfo))
const statusOptions = [
  { label: '全部状态', value: 'all' },
  { label: '启用', value: 'enabled' },
  { label: '停用', value: 'disabled' },
]
const {
  query,
  workspace,
  loading,
  error,
  editorOpen,
  editing,
  form,
  search,
  reset,
  changePage,
  edit,
  save,
  toggle,
  remove,
  sources,
  selectedSource,
  sourceOptions,
  selectSource,
  databases,
  databaseLoading,
  databaseError,
  loadDatabases,
  sourceEditorOpen,
  sourceForm,
  sourceTesting,
  editSource,
  saveSource,
  testSource,
  removeSource,
} = useTenantWorkbench()
onMounted(() => {
  if (allowed.value)
    search()
})
</script>
