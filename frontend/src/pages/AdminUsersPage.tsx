import { useCallback, useEffect, useState } from 'react'
import { LoaderCircle, ShieldAlert, UserCog, UserX } from 'lucide-react'
import ConfirmDialog from '../components/common/ConfirmDialog'
import { adminUserApi } from '../services/adminUserApi'
import { ApiError } from '../services/apiClient'
import type { UserProfile } from '../types/auth'

type PendingAction =
  | { type: 'deactivate'; user: UserProfile }
  | { type: 'erase'; user: UserProfile }
  | null

function AdminUsersPage() {
  const [users, setUsers] = useState<UserProfile[]>([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState<string | null>(null)
  const [pendingAction, setPendingAction] = useState<PendingAction>(null)
  const [submitting, setSubmitting] = useState(false)

  const loadUsers = useCallback(async () => {
    setLoading(true)
    setError(null)
    try {
      const response = await adminUserApi.getUsers()
      setUsers(response)
    } catch (err) {
      setError(
        err instanceof ApiError
          ? err.message
          : 'Unable to load users.',
      )
    } finally {
      setLoading(false)
    }
  }, [])

  useEffect(() => {
    let active = true

    adminUserApi
      .getUsers()
      .then((response) => {
        if (active) {
          setUsers(response)
          setError(null)
        }
      })
      .catch((err: unknown) => {
        if (active) {
          setError(
            err instanceof ApiError ? err.message : 'Unable to load users.',
          )
        }
      })
      .finally(() => {
        if (active) {
          setLoading(false)
        }
      })

    return () => {
      active = false
    }
  }, [])

  async function handleRoleToggle(user: UserProfile) {
    const nextRole = user.role === 'ADMIN' ? 'USER' : 'ADMIN'
    setError(null)
    setSubmitting(true)
    try {
      const updated = await adminUserApi.updateUser(user.id, {
        username: user.username,
        email: user.email,
        role: nextRole,
      })
      setUsers((prev) => prev.map((u) => (u.id === updated.id ? updated : u)))
    } catch (err) {
      setError(
        err instanceof ApiError
          ? err.message
          : 'Unable to update user role.',
      )
    } finally {
      setSubmitting(false)
    }
  }

  async function handleConfirmedAction() {
    if (!pendingAction) {
      return
    }
    setSubmitting(true)
    setError(null)
    try {
      if (pendingAction.type === 'deactivate') {
        await adminUserApi.deactivateUser(pendingAction.user.id)
      } else {
        await adminUserApi.eraseUser(pendingAction.user.id)
      }
      setPendingAction(null)
      await loadUsers()
    } catch (err) {
      setError(
        err instanceof ApiError
          ? err.message
          : 'Unable to complete user action.',
      )
    } finally {
      setSubmitting(false)
    }
  }

  return (
    <div className="dashboard-page">
      <header className="page-heading">
        <div>
          <p className="eyebrow">Administration</p>
          <h1>User management</h1>
          <p className="page-heading__description">
            Manage roles, deactivate accounts, and perform PII erasure.
          </p>
        </div>
      </header>

      {error && (
        <div className="form-message form-message--error" role="alert">
          {error}
        </div>
      )}

      {loading ? (
        <section className="content-card dashboard-feedback">
          <LoaderCircle className="dashboard-spinner" size={28} />
          <h2>Loading users</h2>
          <p>Fetching registered accounts.</p>
        </section>
      ) : users.length === 0 ? (
        <section className="content-card dashboard-feedback">
          <h2>No users found</h2>
          <p>There are no registered user accounts.</p>
        </section>
      ) : (
        <section className="content-card" aria-label="Registered users">
          <div className="table-scroll">
            <table className="data-table">
              <thead>
                <tr>
                  <th>Username</th>
                  <th>Email</th>
                  <th>Role</th>
                  <th>Status</th>
                  <th>Actions</th>
                </tr>
              </thead>
              <tbody>
                {users.map((item) => (
                  <tr key={item.id}>
                    <td>{item.username}</td>
                    <td>{item.email}</td>
                    <td>{item.role}</td>
                    <td>{item.active === false ? 'Inactive' : 'Active'}</td>
                    <td>
                      <div style={{ display: 'flex', gap: '0.5rem', flexWrap: 'wrap' }}>
                        <button
                          type="button"
                          className="button button--secondary"
                          disabled={submitting}
                          onClick={() => void handleRoleToggle(item)}
                        >
                          <UserCog size={15} />
                          {item.role === 'ADMIN' ? 'Make User' : 'Make Admin'}
                        </button>
                        <button
                          type="button"
                          className="button button--secondary"
                          disabled={submitting || item.active === false}
                          onClick={() =>
                            setPendingAction({ type: 'deactivate', user: item })
                          }
                        >
                          <UserX size={15} />
                          Deactivate
                        </button>
                        <button
                          type="button"
                          className="button button--danger"
                          disabled={submitting}
                          onClick={() =>
                            setPendingAction({ type: 'erase', user: item })
                          }
                        >
                          <ShieldAlert size={15} />
                          Erase PII
                        </button>
                      </div>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </section>
      )}

      <ConfirmDialog
        open={pendingAction !== null}
        title={
          pendingAction?.type === 'erase'
            ? 'Erase user personal data?'
            : 'Deactivate user account?'
        }
        message={
          pendingAction?.type === 'erase'
            ? `Permanently anonymize username, email, and credentials for "${pendingAction.user.username}"? Financial history remains intact.`
            : `Deactivate "${pendingAction?.user.username ?? ''}" and revoke all active sessions?`
        }
        confirmLabel={
          pendingAction?.type === 'erase' ? 'Erase PII' : 'Deactivate'
        }
        danger={pendingAction?.type === 'erase'}
        busy={submitting}
        onConfirm={() => void handleConfirmedAction()}
        onCancel={() => setPendingAction(null)}
      />
    </div>
  )
}

export default AdminUsersPage
