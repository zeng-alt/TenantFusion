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
    <div class="parameter-workbench h-full flex-col">
      <NAlert v-if="error" type="error" closable class="mb-16 shrink-0" @close="error = ''">
        {{ error }}
      </NAlert>
      <NSpin :show="acting" class="min-h-480 flex-1" content-class="h-full">
        <div class="parameter-layout grid grid-rows-[auto_minmax(0,1fr)] grid-cols-1 h-full min-h-480 items-stretch gap-24 lg:grid-cols-[250px_minmax(0,1fr)] lg:grid-rows-[minmax(0,1fr)]">
          <ParameterCategories
            :categories="categories" :counts="categoryCounts" :selected-key="selectedKey" :loading="loading"
            @select="selectCategory" @create="editCategory" @edit="editCategory(null, $event)" @remove="removeCategory"
          />
          <section class="min-h-480 min-w-0 flex-col" aria-labelledby="list-title">
            <h3 id="list-title" class="mb-16 mt-0 shrink-0 text-16 font-semibold">
              {{ selectedCategory?.name || (query.group ? '未分类' : '全部参数') }}
            </h3>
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
            <ParameterList ref="parameterList" :get-data="getData" :loading="loading" @edit="edit" @remove="remove" />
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
import { onMounted, ref } from 'vue'
import ParameterCategories from './components/ParameterCategories.vue'
import ParameterCategoryEditor from './components/ParameterCategoryEditor.vue'
import ParameterEditor from './components/ParameterEditor.vue'
import ParameterList from './components/ParameterList.vue'
import { useParameterWorkbench } from './useParameterWorkbench.js'

defineOptions({ name: 'SystemPerMgt' })
const parameterList = ref(null)
const {
  categories,
  categoryCounts,
  query,
  acting,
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
  getData,
  search,
  selectCategory,
  editCategory,
  saveCategory,
  removeCategory,
  edit,
  save,
  remove,
} = useParameterWorkbench(parameterList)
onMounted(init)
</script>
