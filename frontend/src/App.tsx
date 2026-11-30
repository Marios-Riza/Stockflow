import { useEffect, useState } from 'react'
import type { FormEvent } from 'react'
import { api, ApiError } from './api'
import type { Account, Me, Session } from './api'

const roles = { ADMIN: 'Administrator', MANAGER: 'Inventory manager', CUSTOMER: 'Customer' }

function Brand() {
  return <div className="brand"><span className="mark" aria-hidden="true">SF</span><span>StockFlow<small>Inventory &amp; orders</small></span></div>
}

export default function App() {
  const [session, setSession] = useState<Session | null>(null)
  const [mode, setMode] = useState<'login' | 'register'>('login')
  const [notice, setNotice] = useState('')
  useEffect(() => {
    if (!session) return
    const timeout = window.setTimeout(() => {
      setSession(null); setNotice('Your session expired. Please sign in again.')
    }, Math.max(0, new Date(session.expiresAt).getTime() - Date.now()))
    return () => window.clearTimeout(timeout)
  }, [session])
  function expire() { setSession(null); setNotice('Your session is no longer valid. Please sign in again.') }
  async function logout() {
    if (!session) return
    try {
      await api<void>('/auth/logout', { method: 'POST', token: session.accessToken })
      setNotice('Signed out successfully.')
    } catch (error) {
      setNotice(error instanceof ApiError && error.status === 401 ? 'Your session has ended.' : 'Signed out locally. Server revocation could not be confirmed.')
    } finally { setSession(null); setMode('login') }
  }
  if (session) return <Workspace key={session.account.id} session={session} logout={logout} expire={expire} />
  return <main className="auth-layout">
    <section className="brand-panel"><Brand />
      <div className="hero"><span className="eyebrow">STOCKFLOW / WORKSPACE</span><h1>Stay in control.<br />Keep stock moving.</h1><p>Manage inventory, purchasing and customer orders from one connected workspace.</p>
        <div className="hero-features"><span>Inventory control</span><span>Order management</span><span>Stock traceability</span></div>
      </div><small>StockFlow · Inventory management system</small>
    </section>
    <section className="auth-panel"><div className="auth-card">
      <span className="eyebrow muted">YOUR WORKSPACE</span>
      <h2>{mode === 'login' ? 'Welcome back' : 'Create your account'}</h2>
      <p className="muted">{mode === 'login' ? 'Sign in to your StockFlow account.' : 'Register as a customer to browse and place orders.'}</p>
      {notice && <p className="notice" role="status">{notice}</p>}
      <AuthForm key={mode} mode={mode} onLogin={s => { setSession(s); setNotice('') }} onRegister={() => { setMode('login'); setNotice('Account created. Sign in to continue.') }} />
      <p className="switch">{mode === 'login' ? 'New to StockFlow?' : 'Already registered?'} <button className="link" onClick={() => { setMode(mode === 'login' ? 'register' : 'login'); setNotice('') }}>{mode === 'login' ? 'Create an account' : 'Sign in'}</button></p>
    </div></section>
  </main>
}

function AuthForm({ mode, onLogin, onRegister }: { mode: 'login' | 'register'; onLogin: (s: Session) => void; onRegister: (a: Account) => void }) {
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')
  const [show, setShow] = useState(false)
  const register = mode === 'register'
  async function submit(e: FormEvent<HTMLFormElement>) {
    e.preventDefault()
    const fields = new FormData(e.currentTarget)
    const email = String(fields.get('email')).trim()
    const password = String(fields.get('password'))
    if (new TextEncoder().encode(password).length > 72) { setError('Password must be at most 72 UTF-8 bytes.'); return }
    if (register && password !== fields.get('confirm')) { setError('Passwords do not match.'); return }
    setBusy(true); setError('')
    try {
      if (register) {
        const account = await api<Account>('/auth/register', { method: 'POST', body: {
          firstName: String(fields.get('firstName')).trim(), lastName: String(fields.get('lastName')).trim(), email, password,
        } })
        onRegister(account)
      } else {
        onLogin(await api<Session>('/auth/login', { method: 'POST', body: { email, password } }))
      }
    } catch (err) { setError(err instanceof Error ? err.message : 'Unexpected error') }
    finally { setBusy(false) }
  }
  return <form onSubmit={submit}>
    {register && <div className="two-fields"><label>First name<input name="firstName" autoComplete="given-name" maxLength={100} required /></label><label>Last name<input name="lastName" autoComplete="family-name" maxLength={100} required /></label></div>}
    <label>Email address<input name="email" type="email" autoComplete="username" placeholder="you@example.com" maxLength={254} required /></label>
    <label>Password<span className="password-field"><input name="password" type={show ? 'text' : 'password'} autoComplete={register ? 'new-password' : 'current-password'} minLength={register ? 12 : undefined} maxLength={72} required /><button type="button" className="link reveal" onClick={() => setShow(v => !v)} aria-pressed={show}>{show ? 'Hide' : 'Show'}</button></span></label>
    {register && <><small className="muted">Use at least 12 characters, maximum 72 UTF-8 bytes.</small><label>Confirm password<input name="confirm" type={show ? 'text' : 'password'} autoComplete="new-password" minLength={12} maxLength={72} required /></label></>}
    {error && <p className="error" role="alert">{error}</p>}
    <button className="primary" disabled={busy}>{busy ? 'Please wait…' : register ? 'Create customer account' : 'Sign in'}</button>
  </form>
}

function Workspace({ session, logout, expire }: { session: Session; logout: () => Promise<void>; expire: () => void }) {
  const [me, setMe] = useState<Me | null>(null)
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)
  const [page, setPage] = useState('Overview')
  const customer = session.account.role === 'CUSTOMER'
  const menu = customer ? ['Overview', 'Catalog', 'My orders', 'My profile'] : ['Overview', 'Products', 'Categories', 'Customers', 'Suppliers', 'Sales orders', 'Purchase orders', 'Stock movements', ...(session.account.role === 'ADMIN' ? ['Employees'] : []), 'My profile']
  useEffect(() => {
    const controller = new AbortController()
    api<Me>('/auth/me', { token: session.accessToken, signal: controller.signal }).then(setMe).catch(err => {
      if (controller.signal.aborted) return
      if (err instanceof ApiError && err.status === 401) expire()
      else setError(err instanceof Error ? err.message : 'Unable to load profile')
    })
    return () => controller.abort()
  }, [session.accessToken]) // Load current identity for this session.
  return <div className="workspace">
    <aside className="sidebar"><Brand /><div className="role-label">{roles[session.account.role]}</div><nav aria-label="Workspace navigation">{menu.map(item => <button key={item} className={page === item ? 'nav-active' : ''} onClick={() => setPage(item)}>{item}</button>)}</nav></aside>
    <main className="content"><header className="topbar"><div><span className="eyebrow muted">WORKSPACE</span><h1>{page}</h1></div><button className="secondary" disabled={busy} onClick={async () => { setBusy(true); await logout(); setBusy(false) }}>Sign out</button></header>
      {error && <p className="error" role="alert">{error}</p>}
      {page === 'Overview' || page === 'My profile' ? <section className="panel">
        <span className="eyebrow muted">AUTHENTICATED SESSION</span><h2>{page === 'Overview' ? 'Welcome to StockFlow' : 'Your account'}</h2>
        <p className="muted">You are signed in as {roles[session.account.role].toLowerCase()}.</p>
        <dl><dt>Email</dt><dd>{session.account.email}</dd><dt>Role</dt><dd>{roles[session.account.role]}</dd><dt>Customer profile</dt><dd>{me?.customer ? me.customer.firstName + ' ' + me.customer.lastName : customer ? 'Loading…' : 'Staff account'}</dd></dl>
        <p className="notice">Authentication is connected to the live backend. Business screens and profile editing will be implemented in the next batches.</p>
      </section> : <section className="panel"><h2>{page}</h2><p className="muted">This screen is planned for a later frontend batch. No placeholder records are being presented as real data.</p></section>}
    </main>
  </div>
}
