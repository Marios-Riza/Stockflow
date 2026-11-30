import { useEffect, useState } from 'react'
import type { FormEvent } from 'react'
import { api, ApiError } from './api'
import { useConfirm } from './Confirm'
import type { Account, Me } from './api'

const roles={ADMIN:'Administrator',MANAGER:'Manager',CUSTOMER:'Customer'}
const date=new Intl.DateTimeFormat('en-GB',{dateStyle:'medium',timeStyle:'short'})
const msg=(e:unknown)=>e instanceof Error?e.message:'Unexpected error'
function passwordValid(s:string){return s.length>=12&&new TextEncoder().encode(s).length<=72}
export function ProfilePage({me,token,onUpdated,onUnauthorized,onPasswordChanged}:{me:Me;token:string;onUpdated:(m:Me)=>void;onUnauthorized:()=>void;onPasswordChanged:()=>void}){
  const confirm=useConfirm()
  const [busy,setBusy]=useState(false)
  const [error,setError]=useState('')
  const [notice,setNotice]=useState('')
  function handle(e:unknown){if(e instanceof ApiError&&e.status===401)onUnauthorized();else setError(msg(e))}
  async function update(e:FormEvent<HTMLFormElement>){
    e.preventDefault();if(busy)return;setBusy(true);setError('');setNotice('')
    const data=new FormData(e.currentTarget)
    try{
      const result=await api<Me>('/auth/me/profile',{method:'PUT',token,body:{firstName:String(data.get('firstName')).trim(),lastName:String(data.get('lastName')).trim(),phone:String(data.get('phone')??'').trim(),address:String(data.get('address')??'').trim()}})
      onUpdated(result);setNotice('Your profile was updated.')
    }catch(e){handle(e)}finally{setBusy(false)}
  }
  async function password(e:FormEvent<HTMLFormElement>){
    e.preventDefault();if(busy)return;setError('');setNotice('')
    const data=new FormData(e.currentTarget), currentPassword=String(data.get('current')),newPassword=String(data.get('new'))
    if(!passwordValid(newPassword)||newPassword!==data.get('confirm')){setError('New passwords must match and contain at least 12 characters, up to 72 UTF-8 bytes.');return}
    if(!await confirm('Change your password? All your login sessions will end.'))return
    setBusy(true)
    try{await api<void>('/auth/change-password',{method:'POST',token,body:{currentPassword,newPassword}});onPasswordChanged()}
    catch(e){handle(e)}finally{setBusy(false)}
  }
  return <div className="profile-layout"><section className="panel"><h2>Account details</h2><dl><dt>Email</dt><dd>{me.account.email}</dd><dt>Role</dt><dd>{roles[me.account.role]}</dd><dt>Account created</dt><dd>{date.format(new Date(me.account.createdAt))}</dd></dl><p className="muted small">Your sign-in email cannot currently be changed.</p></section>
  {error&&<p className="error" role="alert">{error}</p>}{notice&&<p className="notice" role="status">{notice}</p>}
  {me.customer&&<section className="panel"><h2>Personal information</h2><form key={JSON.stringify(me.customer)} onSubmit={update}><div className="two-fields"><label>First name<input name="firstName" defaultValue={me.customer.firstName} maxLength={100} required disabled={busy}/></label><label>Last name<input name="lastName" defaultValue={me.customer.lastName} maxLength={100} required disabled={busy}/></label></div><label>Phone<input name="phone" defaultValue={me.customer.phone??''} maxLength={40} disabled={busy}/></label><label>Address<textarea name="address" rows={3} maxLength={500} defaultValue={me.customer.address??''} disabled={busy}/></label><button className="primary" disabled={busy}>Save profile</button></form></section>}
  <section className="panel"><h2>Change password</h2><p className="muted">You will need to sign in again on all devices.</p><form onSubmit={password}><label>Current password<input name="current" type="password" autoComplete="current-password" maxLength={72} required disabled={busy}/></label><label>New password<input name="new" type="password" autoComplete="new-password" minLength={12} maxLength={72} required disabled={busy}/></label><label>Confirm new password<input name="confirm" type="password" autoComplete="new-password" minLength={12} maxLength={72} required disabled={busy}/></label><button className="primary" disabled={busy}>Change password</button></form></section></div>
}

export function Employees({token,onUnauthorized}:{token:string;onUnauthorized:()=>void}){
  const confirm=useConfirm()
  const [employees,setEmployees]=useState<Account[]>([])
  const [query,setQuery]=useState('')
  const [filter,setFilter]=useState('')
  const [version,setVersion]=useState(0)
  const [loading,setLoading]=useState(true)
  const [busy,setBusy]=useState(false)
  const [creating,setCreating]=useState(false)
  const [error,setError]=useState('')
  const [notice,setNotice]=useState('')
  useEffect(()=>{
    const controller=new AbortController();setLoading(true);setError('')
    api<Account[]>('/admin/employees',{token,signal:controller.signal}).then(value=>{if(!controller.signal.aborted)setEmployees(value)}).catch(e=>{if(controller.signal.aborted)return;if(e instanceof ApiError&&e.status===401)onUnauthorized();else setError(msg(e))}).finally(()=>{if(!controller.signal.aborted)setLoading(false)})
    return()=>controller.abort()
  },[token,version,onUnauthorized])
  function handle(e:unknown){if(e instanceof ApiError&&e.status===401)onUnauthorized();else setError(msg(e))}
  async function create(e:FormEvent<HTMLFormElement>){
    e.preventDefault();if(busy)return;setError('');setNotice('')
    const data=new FormData(e.currentTarget),email=String(data.get('email')).trim(),password=String(data.get('password'))
    if(!passwordValid(password)||password!==data.get('confirm')){setError('Passwords must match and contain at least 12 characters, up to 72 UTF-8 bytes.');return}
    setBusy(true)
    try{await api<Account>('/admin/managers',{method:'POST',token,body:{email,password}});setCreating(false);setQuery('');setFilter('');setNotice('Manager account created. Share the credentials securely with the employee.');setVersion(v=>v+1)}
    catch(e){handle(e)}finally{setBusy(false)}
  }
  async function toggle(account:Account){
    if(busy||account.role!=='MANAGER')return
    if(!await confirm((account.active?'Deactivate':'Activate')+' '+account.email+'? '+(account.active?'Existing login sessions will be revoked.':'')))return
    setBusy(true);setError('');setNotice('')
    try{await api<Account>('/admin/managers/'+account.id+'/active',{method:'PATCH',token,body:{active:!account.active}});setNotice('Manager '+(account.active?'deactivated':'activated')+'.');setVersion(v=>v+1)}
    catch(e){handle(e)}finally{setBusy(false)}
  }
  const visible=employees.filter(e=>e.email.toLowerCase().includes(query.trim().toLowerCase())&&(!filter||String(e.active)===filter))
  return <div className="records"><div className="records-intro"><div><h2>Employees</h2><p className="muted">Administrator-only access to staff accounts and manager permissions.</p></div><div className="record-actions"><button className="secondary" disabled={busy||loading} onClick={()=>setVersion(v=>v+1)}>Refresh</button><button className="primary" disabled={busy} onClick={()=>{setCreating(true);setError('');setNotice('')}}>+ Add manager</button></div></div>
  {error&&<p className="error" role="alert">{error}</p>}{notice&&<p className="notice" role="status">{notice}</p>}
  {creating&&<section className="dashboard-panel employee-form"><header><h3>Create manager account</h3><button className="secondary" disabled={busy} onClick={()=>setCreating(false)}>Close</button></header><form onSubmit={create}><label>Email<input name="email" type="email" maxLength={254} required disabled={busy}/></label><label>Password<input name="password" type="password" autoComplete="new-password" minLength={12} maxLength={72} required disabled={busy}/></label><label>Confirm password<input name="confirm" type="password" autoComplete="new-password" minLength={12} maxLength={72} required disabled={busy}/></label><button className="primary" disabled={busy}>{busy?'Saving…':'Create manager'}</button></form></section>}
  <section className="dashboard-panel"><div className="record-filters"><label className="search-field">Email<input type="search" value={query} onChange={e=>setQuery(e.target.value)}/></label><label>Status<select value={filter} onChange={e=>setFilter(e.target.value)}><option value="">All</option><option value="true">Active</option><option value="false">Inactive</option></select></label></div>
  {loading?<p className="empty-state">Loading employees…</p>:visible.length===0?<p className="empty-state">No matching employee accounts.</p>:<div className="table-scroll"><table><thead><tr><th>Email</th><th>Role</th><th>Status</th><th>Created</th><th>Action</th></tr></thead><tbody>{visible.map(e=><tr key={e.id}><td>{e.email}<small className="record-id">#{e.id}</small></td><td>{roles[e.role]}</td><td><span className={'status-tag '+(!e.active?'status-danger':'')}>{e.active?'Active':'Inactive'}</span></td><td>{date.format(new Date(e.createdAt))}</td><td>{e.role==='MANAGER'?<button className={(e.active?'danger-button':'secondary')+' compact'} disabled={busy} onClick={()=>void toggle(e)}>{e.active?'Deactivate':'Activate'}</button>:<span className="muted small">Protected</span>}</td></tr>)}</tbody></table></div>}</section></div>
}
