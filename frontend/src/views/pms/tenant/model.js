export const isolationLabels = {
  NONE: '无隔离',
  ROW: '行级隔离',
  TABLE: '表级隔离',
  SCHEMA: '模式隔离',
  DATABASE: '数据库隔离',
}

export function createTenantForm(tenant) {
  return tenant
    ? { ...tenant }
    : { tenantId: '', tenantName: '', enabled: true, sourceId: null, databaseName: null, isolationMode: 'ROW', schemaName: '', rowIsolated: true }
}

export function validateTenant(form, editing = false) {
  if (!editing && !form.sourceId)
    return '请选择数据源'
  if (!editing && !form.databaseName)
    return '请选择数据库'
  if (!editing && form.isolationMode === 'SCHEMA' && (!/^[a-z_]\w{0,62}$/i.test(form.schemaName) || /^public$/i.test(form.schemaName)))
    return '请填写独立的有效 Schema 名称，不能使用 public'
  if (!/^[a-z][a-z0-9_-]{0,63}$/.test(form.tenantId))
    return '租户标识须以小写字母开头，限小写字母、数字、下划线和短横线，最长 64 位'
  if (!form.tenantName.trim())
    return '请输入租户名称'
  if (form.tenantName.length > 255)
    return '租户名称最长 255 个字符'
  return ''
}

export function isolationDetails(tenant) {
  return [
    tenant.sourceName,
    tenant.databaseName && `数据库：${tenant.databaseName}`,
    tenant.schemaName && `Schema：${tenant.schemaName}`,
    tenant.isolationMode === 'ROW' && `行级标识：${tenant.tenantId}`,
  ].filter(Boolean).join(' · ') || '—'
}

export function createSourceForm(source) {
  return source
    ? { ...source, password: '' }
    : {
        sourceId: null,
        sourceName: '',
        dbType: 'PG',
        jdbcUrl: 'jdbc:postgresql://localhost:5432/postgres',
        username: 'postgres',
        password: '',
        enabled: true,
        origin: 'MANAGED',
        tenantCount: 0,
      }
}

export function validateSource(form) {
  if (!form.sourceName.trim())
    return '请输入数据源名称'
  if (form.dbType === 'PG' && !form.username.trim())
    return '请输入 PostgreSQL 数据库账号'
  if (!(form.dbType === 'PG' && form.jdbcUrl.startsWith('jdbc:postgresql://')) && !(form.dbType === 'H2' && form.jdbcUrl.startsWith('jdbc:h2:')))
    return '连接地址与数据库类型不匹配'
  return ''
}

export function sourceCommand(form) {
  return {
    sourceName: form.sourceName.trim(),
    dbType: form.dbType,
    jdbcUrl: form.jdbcUrl.trim(),
    username: form.username,
    password: form.password || null,
    enabled: form.enabled,
  }
}
