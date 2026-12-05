import { del, get, post, put } from './http.js'

export function getAccounts() {
  return get('/api/accounts')
}

export function createAccount(account) {
  return post('/api/accounts', account)
}

// The name, the role and, if not empty, a new password. The username cannot change.
export function updateAccount(id, changes) {
  return put(`/api/accounts/${id}`, changes)
}

// Refused for your own account, the last administrator and accounts still in use.
export function deleteAccount(id) {
  return del(`/api/accounts/${id}`)
}
