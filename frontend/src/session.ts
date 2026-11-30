import type { Session } from './api'

const KEY = 'stockflow.session.v1'

// Tab-scoped persistence. The server verifies the token on each restored session.
export function loadSession(): Session | null {
  try {
    const raw = sessionStorage.getItem(KEY)
    if (!raw) return null
    const saved = JSON.parse(raw) as Session
    if (typeof saved.accessToken !== 'string' || !saved.accessToken ||
        !Number.isFinite(Date.parse(saved.expiresAt)) || Date.parse(saved.expiresAt) <= Date.now() ||
        !saved.account || typeof saved.account.id !== 'number' ||
        !['ADMIN', 'MANAGER', 'CUSTOMER'].includes(saved.account.role)) {
      sessionStorage.removeItem(KEY)
      return null
    }
    return saved
  } catch {
    try { sessionStorage.removeItem(KEY) } catch { /* Storage may be disabled. */ }
    return null
  }
}

export function storeSession(session: Session | null) {
  try {
    if (session) sessionStorage.setItem(KEY, JSON.stringify(session))
    else sessionStorage.removeItem(KEY)
  } catch { /* Fall back to the in-memory session if browser storage is disabled. */ }
}
