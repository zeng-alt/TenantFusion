<template>
  <CommonPage title="系统参数管理">
    <template #action>
      <NButton type="primary" :disabled="loading" @click="edit()">
        <template #icon>
          <i class="i-fe:plus" />
        </template>
        新增参数
      </NButton>
    </template>
    <div class="parameter-workbench h-full min-h-640 flex-col">
      <NAlert v-if="error" type="error" closable class="mb-16 shrink-0" @close="error = ''">
        {{ error }}
      </NAlert>
      <section class="mb-24 flex shrink-0 flex-wrap items-start justify-between gap-16 border-b border-light_border pb-20 dark:border-dark_border" aria-labelledby="scope-title">
        <div>
          <div class="flex items-center gap-10">
            <h3 id="scope-title" class="m-0 text-18 font-semibold">
              平台参数
            </h3>
            <NTag type="primary" :bordered="false" size="small">
              平台级
            </NTag>
          </div>
          <NText depth="3" class="mt-8 block text-13">
            按业务分类管理系统参数，保存后立即生效。
          </NText>
        </div>
        <NText depth="3" class="text-12">
          分类支持父子层级 · 配置对所有租户生效
        </NText>
      </section>
      <NSpin :show="loading" class="min-h-480 flex-1" content-class="h-full">
        <div class="parameter-layout grid grid-rows-[auto_minmax(0,1fr)] grid-cols-1 h-full min-h-480 items-stretch gap-24 lg:grid-cols-[250px_minmax(0,1fr)] lg:grid-rows-[minmax(0,1fr)]">
          <ParameterCategories
            :categories="categories" :counts="workspace.categoryCounts" :selected-key="selectedKey" :loading="loading"
            @select="selectCategory" @create="editCategory" @edit="editCategory(null, $event)" @remove="removeCategory"
          />
          <section class="min-h-480 min-w-0 flex-col" aria-labelledby="list-title">
            <div class="mb-16 flex shrink-0 flex-wrap items-center justify-between gap-12">
              <h3 id="list-title" class="m-0 text-16 font-semibold">
                {{ selectedCategory?.name || (query.group ? '未分类' : '全部参数') }}
              </h3>
              <NText depth="3" class="text-12">
                共 {{ workspace.total }} 项参数
              </NText>
            </div>
            <div class="mb-16 flex shrink-0 gap-12">
              <NInput v-model:value="query.keyword" clearable placeholder="搜索参数名称或配置键" class="min-w-0 flex-1" :disabled="loading" @keyup.enter="search">
                <template #prefix>
                  <i class="i-fe:search" />
                </template>
              </NInput>
              <NButton :disabled="loading" @click="search">
                查询
              </NButton>
            </div>
            <ParameterList :rows="workspace.records" :loading="loading" @edit="edit" @remove="remove" />
            <div class="mt-16 flex shrink-0 justify-end border-t border-light_border pt-16 dark:border-dark_border">
              <NPagination :page="query.page" :page-size="query.size" :item-count="workspace.total" :disabled="loading" @update:page="changePage" />
            </div>
          </section>
        </div>
      </NSpin>
    </div>
    <ParameterEditor v-model:show="editorOpen" v-model:form="form" :category-options="categoryOptions" :loading="loading" @save="save" />
    <ParameterCategoryEditor
      v-model:show="categoryOpen" v-model:form="categoryForm" :parent-options="parentOptions" :loading="loading"
      @save="saveCategory"
    />
  </CommonPage>
</template>

<script setup>
import { onMounted } from 'vue'
import ParameterCategories from './components/ParameterCategories.vue'
import ParameterCategoryEditor from './components/ParameterCategoryEditor.vue'
import ParameterEditor from './components/ParameterEditor.vue'
import ParameterList from './components/ParameterList.vue'
import { useParameterWorkbench } from './useParameterWorkbench.js'

defineOptions({ name: 'SystemPerMgt' })
const {
  categories,
  query,
  workspace,
  loading,
  error,
  editorOpen,
  form,
  categoryOpen,
  categoryForm,
  selectedCategory,
  selectedKey,
  categoryOptions,
  parentOptions,
  init,
  search,
  selectCategory,
  editCategory,
  saveCategory,
  removeCategory,
  changePage,
  edit,
  save,
  remove,
} = useParameterWorkbench()
onMounted(init)
</script>
