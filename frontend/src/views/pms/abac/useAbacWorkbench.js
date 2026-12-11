import { computed, reactive, toRefs, watch } from 'vue'
import api from './api.js'
import { sampleContext } from './model.js'

export function useAbacWorkbench(target) {
  const state = reactive({
    id: null,
    preAuth: true,
    condition: '',
    schema: null,
    method: '',
    context: '{}',
    result: null,
    loading: false,
    saving: false,
    simulating: false,
    loadError: '',
    actionError: '',
  })
  const methodOptions = computed(() => state.schema?.methods.map(item => ({ label: item.method, value: item.method })) ?? [])
  const busy = computed(() => state.loading || state.saving || state.simulating)
  const canRun = computed(() => !!state.method && !!state.condition.trim() && !busy.value)

  function resetSample() {
    if (state.schema)
      state.context = JSON.stringify(sampleContext(state.schema, state.preAuth, state.method), null, 2)
    state.result = null
  }

  async function load() {
    const scope = target.value
    Object.assign(state, { loadError: '', actionError: '', schema: null, id: scope.id || null, result: null })
    if (!scope.permission || !scope.serviceId || !scope.tenant || (scope.id && !/^\d+$/.test(scope.id))) {
      state.loadError = '策略编辑地址缺少有效的租户、服务或权限信息'
      state.loading = false
      return
    }
    state.loading = true
    const params = { serviceId: scope.serviceId, permission: scope.permission }
    try {
      const [{ data: schema }, policy] = await Promise.all([
        api.metadata(params, scope.tenant),
        scope.id ? api.policy({ ...params, id: scope.id }, scope.tenant) : null,
      ])
      if (scope !== target.value)
        return
      state.schema = schema
      state.condition = policy?.data.condition ?? ''
      state.preAuth = policy?.data.preAuth ?? true
      state.method = schema.methods[0]?.method ?? ''
      resetSample()
    }
    catch (error) {
      if (scope === target.value)
        state.loadError = error.detail || error.message || '策略工作区加载失败'
    }
    finally {
      if (scope === target.value)
        state.loading = false
    }
  }

  function changePhase(preAuth) {
    state.preAuth = preAuth
    resetSample()
  }

  function changeMethod(method) {
    state.method = method
    resetSample()
  }

  function command(scope) {
    return { permission: scope.permission, preAuth: state.preAuth, condition: state.condition }
  }

  async function simulate() {
    if (!canRun.value)
      return
    state.actionError = ''
    state.result = null
    let context
    try {
      context = JSON.parse(state.context)
      if (!context || typeof context !== 'object' || Array.isArray(context))
        throw new Error('模拟上下文须为 JSON 对象')
    }
    catch {
      state.result = { allowed: false, code: 'INVALID_CONTEXT', message: '请输入有效的 JSON 对象作为模拟上下文' }
      return
    }

    const scope = target.value
    state.simulating = true
    try {
      const { data } = await api.simulate({ ...command(scope), method: state.method, context }, { serviceId: scope.serviceId }, scope.tenant)
      if (scope === target.value)
        state.result = data
    }
    catch (error) {
      if (scope === target.value)
        state.actionError = error.detail || error.message || '后端试算失败'
    }
    finally {
      state.simulating = false
    }
  }

  async function save() {
    if (!canRun.value)
      return null
    const scope = target.value
    const params = { serviceId: scope.serviceId }
    state.saving = true
    state.actionError = ''
    try {
      const response = state.id
        ? await api.update(state.id, command(scope), params, scope.tenant)
        : await api.create(command(scope), params, scope.tenant)
      if (scope !== target.value)
        return null
      state.id = response.data.id
      window.$message.success('策略已保存，缓存刷新通知已提交')
      return state.id
    }
    catch (error) {
      if (scope === target.value)
        state.actionError = error.detail || error.message || '策略保存失败'
      return null
    }
    finally {
      state.saving = false
    }
  }

  watch(target, load, { immediate: true })
  watch(() => [state.condition, state.context], () => {
    state.result = null
  })
  return {
    ...toRefs(state),
    methodOptions,
    busy,
    canRun,
    load,
    resetSample,
    changeMethod,
    changePhase,
    simulate,
    save,
  }
}
