import { useCallback, useEffect, useState } from 'react'
import type { FormEvent } from 'react'
import { api, ApiError } from './api'
import type { Account, Me, Session } from './api'
import { loadSession, storeSession } from './session'
import Dashboard from './Dashboard'
import Records, { isRecordPage } from './Records'
import Orders from './Orders'
import StockMovements from './StockMovements'
import { Catalog, MyOrders } from './Storefront'
import { ProfilePage, Employees } from './Accounts'
import Reports from './Reports'
import { loadCart, saveCart } from './cart'
import { Icon } from './Icons'
import { ConfirmProvider } from './Confirm'
import { groupsFor, pageFromHash, slug } from './navigation'

const roles = { ADMIN: 'Administrator', MANAGER: 'Inventory manager', CUSTOMER: 'Customer' }

function Brand() {
  return <div className="brand"><span className="mark" aria-hidden="true">SF</span><span>StockFlow<small>Inventory &amp; orders</small></span></div>
}

export default function App() {
  const [session, setSessionState] = useState<Session | null>(loadSession)
  const setSession = useCallback((value: Session | null) => { storeSession(value); setSessionState(value) }, [])
  const [mode, setMode] = useState<'login' | 'register'>('login')
  const [notice, setNotice] = useState('')
  useEffect(() => { if (!session) document.title = 'Sign in | StockFlow' }, [session])
  useEffect(() => {
    if (!session) return
    const timeout = window.setTimeout(() => {
      setSession(null); setNotice('Your session expired. Please sign in again.')
    }, Math.max(0, new Date(session.expiresAt).getTime() - Date.now()))
    return () => window.clearTimeout(timeout)
  }, [session, setSession])
  const expire = useCallback(() => { setSession(null); setNotice('Your session is no longer valid. Please sign in again.') }, [setSession])
  async function logout() {
    if (!session) return
    try {
      await api<void>('/auth/logout', { method: 'POST', token: session.accessToken })
      setNotice('Signed out successfully.')
    } catch (error) {
      setNotice(error instanceof ApiError && error.status === 401 ? 'Your session has ended.' : 'Signed out locally. Server revocation could not be confirmed.')
    } finally { setSession(null); setMode('login') }
  }
  if (session) return <ConfirmProvider key={session.account.id}><Workspace session={session} logout={logout} expire={expire} /></ConfirmProvider>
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
  const [page, setPage] = useState(()=>pageFromHash(session.account.role))
  const [menuOpen,setMenuOpen]=useState(false)
  const [cartJump,setCartJump]=useState(0)
  const [cart, setCart] = useState<Record<number, number>>(()=>loadCart(session.account.id))
  useEffect(()=>{ if(session.account.role==='CUSTOMER') saveCart(session.account.id,cart) },[session.account.id,session.account.role,cart])
  const [retry, setRetry] = useState(0)
  const account = me?.account ?? session.account
  const customer = account.role === 'CUSTOMER'
  const groups = groupsFor(account.role)
  const cartCount=Object.values(cart).reduce((sum,n)=>sum+n,0)
  useEffect(()=>{
    const update=()=>{
      const next=pageFromHash(account.role)
      const canonical='#'+slug(next)
      if(window.location.hash!==canonical)window.history.replaceState(null,'',canonical)
      setPage(next);setMenuOpen(false)
    }
    window.addEventListener('hashchange',update)
    update()
    return()=>window.removeEventListener('hashchange',update)
  },[account.role])
  function navigate(label:string){
    if(!groups.some(g=>g.items.some(i=>i.label===label)))return
    const hash='#'+slug(label)
    if(window.location.hash!==hash)window.location.hash=hash
    setPage(label);setMenuOpen(false)
  }
  useEffect(()=>{
    document.title=page+' | StockFlow'
    window.scrollTo({top:0,behavior:'instant'})
  },[page])
  useEffect(()=>{
    if(page!=='Catalog'||cartJump===0)return
    const frame=window.requestAnimationFrame(()=>{
      const cartPanel=document.getElementById('shopping-cart')
      if(cartPanel){cartPanel.focus({preventScroll:true});cartPanel.scrollIntoView({block:'start',behavior:'instant'})}
      setCartJump(0)
    })
    return()=>window.cancelAnimationFrame(frame)
  },[page,cartJump])
  useEffect(() => {
    const controller = new AbortController()
    setError('')
    api<Me>('/auth/me', { token: session.accessToken, signal: controller.signal }).then(value => {
      if (!controller.signal.aborted) setMe(value)
    }).catch(err => {
      if (controller.signal.aborted) return
      if (err instanceof ApiError && err.status === 401) expire()
      else setError(err instanceof Error ? err.message : 'Unable to load profile')
    })
    return () => controller.abort()
  }, [session.accessToken, expire, retry])
  if (!me) return <main className="session-check"><section className="panel"><Brand /><h2>{error ? 'Unable to verify your session' : 'Checking your session…'}</h2>{error && <><p className="error" role="alert">{error}</p><div className="button-row"><button className="primary" onClick={() => setRetry(v => v + 1)}>Retry</button><button className="secondary" onClick={logout}>Sign out</button></div></>}</section></main>
  return <div className="workspace">

    <a className="skip-link" href="#workspace-main" onClick={e=>{e.preventDefault();document.getElementById('workspace-main')?.focus()}}>Skip to content</a>
    <aside className="sidebar"><div className="sidebar-heading"><Brand/><button className="mobile-toggle" aria-label={menuOpen?'Close navigation':'Open navigation'} aria-expanded={menuOpen} aria-controls="workspace-nav" onClick={()=>setMenuOpen(v=>!v)}><Icon name={menuOpen?'close':'menu'}/></button></div>
      <div className={'sidebar-body'+(menuOpen?' mobile-open':'')} id="workspace-nav"><div className="role-label">{roles[account.role]}</div><nav aria-label="Workspace navigation">{groups.map(group=><div className="nav-group" key={group.label}><span className="nav-group-label">{group.label}</span>{group.items.map(item=><a key={item.label} href={'#'+slug(item.label)} aria-current={page===item.label?'page':undefined} className={page===item.label?'nav-active':''} onClick={e=>{if(e.ctrlKey||e.metaKey||e.shiftKey||e.altKey)return;e.preventDefault();navigate(item.label)}}><Icon name={item.icon}/><span>{item.label}</span>{customer&&item.label==='Catalog'&&cartCount>0&&<span className="nav-count">{cartCount}</span>}</a>)}</div>)}</nav>
      <div className="sidebar-account"><span className="account-avatar">{(me.customer?.firstName??account.email).slice(0,1).toUpperCase()}</span><div><strong>{me.customer?me.customer.firstName+' '+me.customer.lastName:roles[account.role]}</strong><small>{account.email}</small></div></div></div>
    </aside>
    <main className="content" id="workspace-main" tabIndex={-1}><header className="topbar"><div><span className="eyebrow muted">{customer?'STOCKFLOW STORE':'MANAGEMENT WORKSPACE'}</span><h1>{page}</h1></div><div className="topbar-actions">{customer&&<button className="secondary icon-button" onClick={()=>{navigate('Catalog');setCartJump(v=>v+1)}}><Icon name="cart"/> Cart ({cartCount})</button>}<button className="secondary icon-button" disabled={busy} onClick={async () => { setBusy(true); await logout(); setBusy(false) }}><Icon name="logout"/> Sign out</button></div></header>
      {error && <p className="error" role="alert">{error}</p>}
      {page === 'Overview' && !customer ? <Dashboard token={session.accessToken} onUnauthorized={expire} navigate={navigate} /> : !customer && isRecordPage(page) ? <Records key={page} kind={page} token={session.accessToken} onUnauthorized={expire} /> : !customer && (page === 'Sales orders' || page === 'Purchase orders') ? <Orders key={page} purchase={page === 'Purchase orders'} token={session.accessToken} onUnauthorized={expire} /> : !customer && page === 'Reports' ? <Reports token={session.accessToken} onUnauthorized={expire} /> : !customer && page === 'Stock movements' ? <StockMovements token={session.accessToken} onUnauthorized={expire} /> : customer && page === 'Catalog' && account.customerId != null ? <Catalog token={session.accessToken} customerId={account.customerId} cart={cart} setCart={setCart} onUnauthorized={expire} onOrders={()=>navigate('My orders')} /> : customer && page === 'My orders' ? <MyOrders token={session.accessToken} onUnauthorized={expire} /> : page === 'My profile' ? <ProfilePage me={me} token={session.accessToken} onUpdated={setMe} onUnauthorized={expire} onPasswordChanged={()=>{expire()}} /> : page === 'Employees' && account.role === 'ADMIN' ? <Employees token={session.accessToken} onUnauthorized={expire} /> : <section className="panel"><h2>Page unavailable</h2></section>}
    </main>
  </div>
}
