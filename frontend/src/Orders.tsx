import { useEffect, useState } from 'react'
import type { FormEvent } from 'react'
import { api, ApiError } from './api'
import { useConfirm } from './Confirm'

interface Product { id:number; name:string; sku:string; price:number; quantity:number }
interface Party { id:number; active:boolean; firstName?:string; lastName?:string; companyName?:string }
interface Item { id:number; productId:number; sku:string; name:string; quantity:number; unitPrice?:number; unitCost?:number; lineTotal:number }
interface Order { id:number; customerId?:number; supplierId?:number; status:string; total:number; items:Item[]; createdAt:string; receivedAt?:string|null }
interface Page { content:Order[]; totalElements:number; totalPages:number }
interface Draft { productId:string; quantity:string; unitCost:string }
const money = new Intl.NumberFormat('en-IE',{style:'currency',currency:'EUR'})
const date = new Intl.DateTimeFormat('en-GB',{dateStyle:'medium',timeStyle:'short'})
const salesStatuses = ['PENDING','CONFIRMED','SHIPPED','DELIVERED','CANCELLED']
const purchaseStatuses = ['PENDING','ORDERED','RECEIVED','CANCELLED']
const salesNext:Record<string,string[]>={PENDING:['CONFIRMED','CANCELLED'],CONFIRMED:['SHIPPED','CANCELLED'],SHIPPED:['DELIVERED']}
const purchaseNext:Record<string,string[]>={PENDING:['ORDERED','CANCELLED'],ORDERED:['RECEIVED','CANCELLED']}
const labels:Record<string,string>={CONFIRMED:'Confirm',SHIPPED:'Mark shipped',DELIVERED:'Mark delivered',ORDERED:'Mark ordered',RECEIVED:'Receive delivery',CANCELLED:'Cancel order'}
const emptyLine=():Draft=>({productId:'',quantity:'1',unitCost:''})
const msg=(e:unknown)=>e instanceof Error?e.message:'Unexpected error'
const partyName=(p:Party,purchase:boolean)=>purchase?p.companyName??'#'+p.id:[p.firstName,p.lastName].filter(Boolean).join(' ')
export default function Orders({purchase,token,onUnauthorized}:{purchase:boolean;token:string;onUnauthorized:()=>void}) {
  const confirm=useConfirm()
  const endpoint=purchase?'/purchase-orders':'/orders'
  const title=purchase?'Purchase orders':'Sales orders'
  const partyLabel=purchase?'Supplier':'Customer'
  const partyKey=purchase?'supplierId':'customerId'
  const statuses=purchase?purchaseStatuses:salesStatuses
  const next=purchase?purchaseNext:salesNext
  const [products,setProducts]=useState<Product[]>([])
  const [parties,setParties]=useState<Party[]>([])
  const [ready,setReady]=useState(false)
  const [data,setData]=useState<Page|null>(null)
  const [status,setStatus]=useState('')
  const [partyFilter,setPartyFilter]=useState('')
  const [page,setPage]=useState(0)
  const [version,setVersion]=useState(0)
  const [loading,setLoading]=useState(true)
  const [error,setError]=useState('')
  const [actionError,setActionError]=useState('')
  const [notice,setNotice]=useState('')
  const [busy,setBusy]=useState(false)
  const [creating,setCreating]=useState(false)
  const [detail,setDetail]=useState<Order|null>(null)
  const [party,setParty]=useState('')
  const [lines,setLines]=useState<Draft[]>([emptyLine()])
  function partyDisplay(o:Order){const id=o[partyKey];const p=parties.find(x=>x.id===id);return p?partyName(p,purchase):'#'+id}
  useEffect(()=>{
    const controller=new AbortController()
    setReady(false)
    Promise.all([api<Product[]>('/products',{token,signal:controller.signal}),api<Party[]>(purchase?'/suppliers':'/customers',{token,signal:controller.signal})]).then(([p,c])=>{
      if(!controller.signal.aborted){setProducts(p);setParties(c);setReady(true)}
    }).catch(e=>{if(controller.signal.aborted)return;if(e instanceof ApiError&&e.status===401)onUnauthorized();else setActionError(msg(e))})
    return ()=>controller.abort()
  },[purchase,token,version,onUnauthorized])
  useEffect(()=>{
    const controller=new AbortController()
    setLoading(true);setError('');setData(null)
    const params=new URLSearchParams({page:String(page),size:'10'})
    if(status)params.set('status',status)
    if(partyFilter)params.set(partyKey,partyFilter)
    api<Page>(endpoint+'?'+params,{token,signal:controller.signal}).then(result=>{
      if(controller.signal.aborted)return
      if(page>0&&page>=result.totalPages){setPage(Math.max(0,result.totalPages-1));return}
      setData(result)
    }).catch(e=>{if(controller.signal.aborted)return;if(e instanceof ApiError&&e.status===401)onUnauthorized();else setError(msg(e))}).finally(()=>{if(!controller.signal.aborted)setLoading(false)})
    return ()=>controller.abort()
  },[endpoint,partyKey,token,status,partyFilter,page,version,onUnauthorized])
  function handle(e:unknown){if(e instanceof ApiError&&e.status===401)onUnauthorized();else setActionError(msg(e))}
  function start(){setCreating(true);setDetail(null);setParty('');setLines([emptyLine()]);setActionError('');setNotice('')}
  function editLine(i:number,field:keyof Draft,value:string){setLines(old=>old.map((l,j)=>i===j?{...l,[field]:value}:l))}
  function linePrice(l:Draft){return purchase?Number(l.unitCost):products.find(p=>p.id===Number(l.productId))?.price??0}
  const total=lines.reduce((sum,l)=>sum+Math.round(linePrice(l)*100)*Number(l.quantity||0),0)/100
  async function create(e:FormEvent<HTMLFormElement>){
    e.preventDefault();if(busy)return;setActionError('');setNotice('')
    if(!party||!parties.some(p=>p.id===Number(party)&&p.active)){setActionError('Select an active '+partyLabel.toLowerCase()+'.');return}
    const ids=new Set<number>()
    const items=[]
    for(const l of lines){
      const productId=Number(l.productId),quantity=Number(l.quantity),unitCost=Number(l.unitCost)
      const p=products.find(x=>x.id===productId)
      if(!p||ids.has(productId)||!Number.isInteger(quantity)||quantity<1||quantity>2147483647){setActionError('Choose distinct products and positive whole quantities.');return}
      if(!purchase&&quantity>p.quantity){setActionError('Insufficient available stock for '+p.name);return}
      if(purchase&&(!l.unitCost.trim()||!Number.isFinite(unitCost)||unitCost<0||unitCost>9999999999.99)){setActionError('Enter a valid purchase cost.');return}
      ids.add(productId);items.push(purchase?{productId,quantity,unitCost}:{productId,quantity})
    }
    setBusy(true)
    try{
      const order=await api<Order>(endpoint,{method:'POST',token,body:{[partyKey]:Number(party),items}})
      setCreating(false);setDetail(order);setStatus('');setPartyFilter('');setPage(0);setVersion(v=>v+1);setNotice('Order #'+order.id+' created successfully.')
    }catch(e){handle(e)}finally{setBusy(false)}
  }
  async function changeStatus(order:Order,target:string){
    if(busy)return
    if(!await confirm(labels[target]+' #'+order.id+'? '+(target==='RECEIVED'?'This adds the delivered quantities to inventory.':target==='CANCELLED'&&!purchase?'Reserved stock will be restored.':'')))return
    setBusy(true);setActionError('');setNotice('')
    try{
      const updated=await api<Order>(endpoint+'/'+order.id+'/status',{method:'PATCH',token,body:{status:target}})
      setDetail(updated);setCreating(false);setNotice('Order #'+order.id+' is now '+updated.status+'.');setVersion(v=>v+1)
    }catch(e){handle(e)}finally{setBusy(false)}
  }
  function actions(o:Order){return <div className="record-actions">{(next[o.status]??[]).map(s=><button key={s} disabled={busy} className={(s==='CANCELLED'?'danger-button':'secondary')+' compact'} onClick={()=>void changeStatus(o,s)}>{labels[s]}</button>)}</div>}
  return <div className="records">
    <div className="records-intro"><div><h2>{title}</h2><p className="muted">{purchase?'Order stock from suppliers and record deliveries.':'Create customer orders and manage fulfillment.'}</p></div><div className="record-actions"><button className="secondary" disabled={busy||loading} onClick={()=>setVersion(v=>v+1)}>Refresh</button><button className="primary" disabled={busy||!ready} onClick={start}>+ New order</button></div></div>
    {notice&&<p className="notice" role="status">{notice}</p>}{actionError&&<p className="error" role="alert">{actionError}</p>}
    {creating&&<section className="dashboard-panel record-editor"><header><div><h3>New {purchase?'purchase':'sales'} order</h3><p className="muted">{purchase?'Stock increases only when the delivery is received.':'Stock is reserved immediately on successful creation.'}</p></div><button className="secondary" disabled={busy} onClick={()=>setCreating(false)}>Close</button></header>
      <form onSubmit={create}><fieldset disabled={busy}><label>{partyLabel}<select required value={party} onChange={e=>setParty(e.target.value)}><option value="">Select {partyLabel.toLowerCase()}</option>{parties.filter(p=>p.active).map(p=><option key={p.id} value={p.id}>{partyName(p,purchase)} (#{p.id})</option>)}</select></label><div className="order-lines">{lines.map((l,i)=><div className="order-line" key={i}>
        <label>Product<select required value={l.productId} onChange={e=>editLine(i,'productId',e.target.value)}><option value="">Select product</option>{products.filter(p=>!lines.some((other,j)=>j!==i&&Number(other.productId)===p.id)).map(p=><option key={p.id} value={p.id} disabled={!purchase&&p.quantity===0}>{p.name} · {p.sku} · {p.quantity} available</option>)}</select></label>
        <label>Quantity<input required type="number" min={1} max={2147483647} step={1} value={l.quantity} onChange={e=>editLine(i,'quantity',e.target.value)}/></label>
        {purchase?<label>Unit cost (€)<input required type="number" min={0} max={9999999999.99} step=".01" value={l.unitCost} onChange={e=>editLine(i,'unitCost',e.target.value)}/></label>:<div className="line-total">{money.format(linePrice(l))} / unit</div>}
        <button type="button" className="danger-button compact" disabled={lines.length===1} onClick={()=>setLines(v=>v.filter((_,j)=>j!==i))}>Remove</button>
      </div>)}</div><button type="button" className="secondary" disabled={lines.length>=Math.min(100,products.length)} onClick={()=>setLines(v=>[...v,emptyLine()])}>+ Add item</button></fieldset>
      <div className="order-total"><span>{purchase?'Purchase total':'Estimated sales total'}</span><strong>{money.format(total)}</strong></div><div className="record-actions"><button type="button" className="secondary" disabled={busy} onClick={()=>setCreating(false)}>Cancel</button><button className="primary" disabled={busy||!ready}>{busy?'Saving…':'Create order'}</button></div></form>
    </section>}
    {detail&&!creating&&<section className="dashboard-panel"><header><div><h3>Order #{detail.id}</h3><p className="muted">{partyDisplay(detail)}</p></div><button className="secondary" onClick={()=>setDetail(null)}>Close</button></header><div className="order-summary"><span>Status<strong>{detail.status}</strong></span><span>Created<strong>{date.format(new Date(detail.createdAt))}</strong></span>{detail.receivedAt&&<span>Received<strong>{date.format(new Date(detail.receivedAt))}</strong></span>}</div><div className="table-scroll"><table><thead><tr><th>Product</th><th>SKU</th><th>Quantity</th><th>{purchase?'Unit cost':'Unit price'}</th><th>Line total</th></tr></thead><tbody>{detail.items.map(i=><tr key={i.id}><td>{i.name}</td><td>{i.sku}</td><td>{i.quantity}</td><td>{money.format((purchase?i.unitCost:i.unitPrice)??0)}</td><td>{money.format(i.lineTotal)}</td></tr>)}</tbody></table></div><div className="order-total"><span>Total</span><strong>{money.format(detail.total)}</strong></div>{actions(detail)}</section>}
    <section className="dashboard-panel"><div className="record-filters"><label>Status<select value={status} onChange={e=>{setStatus(e.target.value);setPage(0)}}><option value="">All statuses</option>{statuses.map(s=><option key={s}>{s}</option>)}</select></label><label>{partyLabel}<select value={partyFilter} onChange={e=>{setPartyFilter(e.target.value);setPage(0)}}><option value="">All</option>{parties.map(p=><option key={p.id} value={p.id}>{partyName(p,purchase)} (#{p.id})</option>)}</select></label></div>
      {error&&<p className="error" role="alert">{error}</p>}{loading?<p className="empty-state">Loading orders…</p>:data&&<>{data.content.length===0?<p className="empty-state">No matching orders.</p>:<div className="table-scroll"><table><thead><tr><th>Order</th><th>{partyLabel}</th><th>Created</th><th>Status</th><th>Total</th><th>Actions</th></tr></thead><tbody>{data.content.map(o=><tr key={o.id}><td><button className="link" disabled={busy} onClick={()=>{setDetail(o);setCreating(false);setActionError('')}}>#{o.id}</button></td><td>{partyDisplay(o)}</td><td>{date.format(new Date(o.createdAt))}</td><td><span className={'status-tag '+(o.status==='CANCELLED'?'status-danger':o.status==='PENDING'?'status-warning':'')}>{o.status}</span></td><td>{money.format(o.total)}</td><td>{actions(o)}</td></tr>)}</tbody></table></div>}<div className="pagination"><span>{data.totalElements} orders</span><div className="record-actions"><button className="secondary compact" disabled={page===0} onClick={()=>setPage(p=>p-1)}>Previous</button><span>Page {page+1} of {Math.max(1,data.totalPages)}</span><button className="secondary compact" disabled={page+1>=data.totalPages} onClick={()=>setPage(p=>p+1)}>Next</button></div></div></>}
    </section>
  </div>
}
