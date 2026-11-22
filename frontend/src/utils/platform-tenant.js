export function canManageTenants(user) {
  return user?.tenant === 'master' && String(user?.id) === '1'
}
