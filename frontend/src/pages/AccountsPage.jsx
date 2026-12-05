import { useCallback, useEffect, useState } from 'react'
import { useAuth } from '../auth/useAuth.js'
import ConfirmDialog from '../components/ConfirmDialog.jsx'
import { useConfirm } from '../components/useConfirm.js'
import { createAccount, deleteAccount, getAccounts, updateAccount } from '../services/accountsApi.js'

const EMPTY_ACCOUNT = { id: null, username: '', displayName: '', password: '', role: 'TEACHER' }
const ROLE_LABEL = { ADMIN: 'Administrator', TEACHER: 'Teacher' }

// Admin only: who can log in to StudyMatch (UC1). Passwords are never shown: when editing, the
// password field is empty and only a new password replaces the current one.
export default function AccountsPage() {
  const { account: me } = useAuth()
  const [accounts, setAccounts] = useState([])
  const [account, setAccount] = useState(EMPTY_ACCOUNT)
  const [error, setError] = useState(null)
  const [message, setMessage] = useState(null)
  const { confirm, request, answer } = useConfirm()

  const loadAccounts = useCallback(
    () =>
      getAccounts()
        .then(setAccounts)
        .catch((err) => setError(err.message)),
    [],
  )

  useEffect(() => {
    loadAccounts()
  }, [loadAccounts])

  function handleChange(event) {
    setAccount({ ...account, [event.target.name]: event.target.value })
  }

  async function run(action, success) {
    setError(null)
    setMessage(null)
    try {
      await action()
      setMessage(success)
      await loadAccounts()
      return true
    } catch (err) {
      setError(err.message)
      return false
    }
  }

  async function handleSubmit(event) {
    event.preventDefault()
    const action = account.id
      ? () =>
          updateAccount(account.id, { displayName: account.displayName, role: account.role, password: account.password })
      : () => createAccount(account)
    if (await run(action, account.id ? `Account ${account.username} saved.` : `Account ${account.username} created.`)) {
      setAccount(EMPTY_ACCOUNT)
    }
  }

  function startEdit(existing) {
    setError(null)
    setMessage(null)
    setAccount({ ...existing, password: '' })
  }

  async function handleDelete(existing) {
    const confirmed = await confirm({
      title: `Delete the account ${existing.username}?`,
      message: `${existing.displayName} can no longer log in. Accounts that still teach course units or own projects are kept. This cannot be undone.`,
    })
    if (confirmed) {
      await run(() => deleteAccount(existing.id), `Account ${existing.username} deleted.`)
    }
  }

  return (
    <>
      <h1>Accounts</h1>
      {message && <p className="alert alert-success">{message}</p>}
      {error && <p className="alert alert-error">{error}</p>}

      <section>
        <h2>{account.id ? `Edit ${account.username}` : 'New account'}</h2>
        <form onSubmit={handleSubmit}>
          <div className="form-grid">
            <label>
              Username
              <input name="username" value={account.username} onChange={handleChange} required disabled={Boolean(account.id)} />
            </label>
            <label>
              Name
              <input name="displayName" value={account.displayName} onChange={handleChange} required />
            </label>
            <label>
              {account.id ? 'New password (leave empty to keep it)' : 'Password (at least 8 characters)'}
              <input
                name="password"
                type="password"
                minLength={8}
                value={account.password}
                onChange={handleChange}
                autoComplete="new-password"
                required={!account.id}
              />
            </label>
            <label>
              Role
              <select
                name="role"
                value={account.role}
                onChange={handleChange}
                disabled={account.id != null && account.id === me.id}
              >
                <option value="TEACHER">Teacher</option>
                <option value="ADMIN">Administrator</option>
              </select>
            </label>
          </div>
          <div className="actions">
            <button type="submit">{account.id ? 'Save changes' : 'Create account'}</button>
            {account.id && (
              <button type="button" className="btn-secondary" onClick={() => setAccount(EMPTY_ACCOUNT)}>
                Cancel
              </button>
            )}
          </div>
        </form>
      </section>

      <section>
        <h2>All accounts</h2>
        <div className="table-wrap">
          <table>
            <thead>
              <tr>
                <th>Username</th>
                <th>Name</th>
                <th>Role</th>
                <th />
              </tr>
            </thead>
            <tbody>
              {accounts.map((a) => (
                <tr key={a.id}>
                  <td>{a.username}</td>
                  <td>{a.displayName}</td>
                  <td>
                    <span className={a.role === 'ADMIN' ? 'badge badge-accent' : 'badge'}>{ROLE_LABEL[a.role]}</span>
                  </td>
                  <td>
                    <div className="actions">
                      <button type="button" className="btn-small btn-secondary" onClick={() => startEdit(a)}>
                        Edit
                      </button>
                      {a.id !== me.id && (
                        <button type="button" className="btn-small btn-danger" onClick={() => handleDelete(a)}>
                          Delete
                        </button>
                      )}
                    </div>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
        <p className="muted small">
          There is always at least one administrator. You cannot delete your own account or change your own role.
        </p>
      </section>
      <ConfirmDialog request={request} onAnswer={answer} />
    </>
  )
}
