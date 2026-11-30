import { useEffect, useState } from 'react'
import { api, ApiError } from './api'

interface Movement { id:number; productId:number; productSku:string; productName:string; type:string; quantityBefore:number; quantityChange:number; quantityAfter:number; orderId:number|null; actorUserId:number|null; createdAt:string; actor?:{id:number;name:string|null;email:string;role:string}|null }
interface Page { content:Movement[]; totalPages:number; totalElements:number }
const types:Record<string,string>={OPENING_BALANCE:'Opening balance',INITIAL_STOCK:'Initial stock',MANUAL_ADJUSTMENT:'Manual adjustment',SALE_RESERVED:'Sales order reserved',SALE_CANCELLED:'Sales order cancelled',PURCHASE_RECEIVED:'Purchase received',PRODUCT_DELETED:'Product deleted'}
const date=new Intl.DateTimeFormat('en-GB',{dateStyle:'medium',timeStyle:'short'})
export default function StockMovements({token,onUnauthorized}:{token:string;onUnauthorized:()=>void}){
  const [productId,setProductId]=useState('')
  const [type,setType]=useState('')
  const [orderId,setOrderId]=useState('')
  const [from,setFrom]=useState('')
  const [to,setTo]=useState('')
  const [page,setPage]=useState(0)
  const [version,setVersion]=useState(0)
  const [data,setData]=useState<Page|null>(null)
  const [loading,setLoading]=useState(true)
  const [error,setError]=useState('')
  useEffect(()=>{
    const controller=new AbortController()
    setLoading(true);setError('');setData(null)
    const timer=window.setTimeout(async()=>{
      try{
        const params=new URLSearchParams({page:String(page),size:'10'})
        if(productId)params.set('productId',productId)
        if(type)params.set('type',type)
        if(orderId)params.set('orderId',orderId)
        if(from)params.set('from',new Date(from).toISOString())
        if(to)params.set('to',new Date(to).toISOString())
        const result=await api<Page>('/stock-movements?'+params,{token,signal:controller.signal})
        if(controller.signal.aborted)return
        if(page>0&&page>=result.totalPages){setPage(Math.max(0,result.totalPages-1));return}
        setData(result)
      }catch(e){if(controller.signal.aborted)return;if(e instanceof ApiError&&e.status===401)onUnauthorized();else setError(e instanceof Error?e.message:'Unable to load stock movements.')}
      finally{if(!controller.signal.aborted)setLoading(false)}
    },200)
    return()=>{window.clearTimeout(timer);controller.abort()}
  },[productId,type,orderId,from,to,page,version,token,onUnauthorized])
  function change(setter:(v:string)=>void,value:string){setter(value);setPage(0)}
  return <div className="records"><div className="records-intro"><div><h2>Stock movement history</h2><p className="muted">Read-only inventory audit trail, including archived and deleted products.</p></div><button className="secondary" disabled={loading} onClick={()=>setVersion(v=>v+1)}>Refresh</button></div><section className="dashboard-panel"><div className="record-filters">
    <label>Product ID<input type="number" min="1" step="1" value={productId} onChange={e=>change(setProductId,e.target.value)} placeholder="All products"/></label>
    <label>Movement type<select value={type} onChange={e=>change(setType,e.target.value)}><option value="">All movements</option>{Object.entries(types).map(([v,l])=><option key={v} value={v}>{l}</option>)}</select></label>
    <label>Order ID<input type="number" min="1" step="1" value={orderId} onChange={e=>change(setOrderId,e.target.value)} placeholder="All orders"/></label>
    <label>From (local time)<input type="datetime-local" value={from} onChange={e=>change(setFrom,e.target.value)}/></label><label>To (local time)<input type="datetime-local" value={to} onChange={e=>change(setTo,e.target.value)}/></label>
    <button className="secondary reset-filters" onClick={()=>{setProductId('');setType('');setOrderId('');setFrom('');setTo('');setPage(0)}}>Reset filters</button>
    </div>{error&&<p className="error" role="alert">{error}</p>}{loading?<p className="empty-state">Loading history…</p>:data&&<>{data.content.length===0?<p className="empty-state">No matching movements.</p>:<div className="table-scroll"><table><thead><tr><th>Product</th><th>Movement</th><th>Before</th><th>Change</th><th>After</th><th>Order</th><th>Performed by</th><th>Date</th></tr></thead><tbody>{data.content.map(m=><tr key={m.id}><td>{m.productName}<small className="record-id">#{m.productId} · {m.productSku}</small></td><td>{types[m.type]??m.type}</td><td className="numeric">{m.quantityBefore}</td><td className={'numeric '+(m.quantityChange>0?'movement-in':m.quantityChange<0?'movement-out':'')}>{m.quantityChange>0?'+':''}{m.quantityChange}</td><td className="numeric">{m.quantityAfter}</td><td>{m.orderId==null?'—':(m.type==='PURCHASE_RECEIVED'?'Purchase #':'Sale #')+m.orderId}</td><td>{m.actor ? <>{m.actor.name || m.actor.email}<small className="record-id">{m.actor.role === 'ADMIN' ? 'Administrator' : m.actor.role === 'MANAGER' ? 'Manager' : 'Customer'} · #{m.actor.id}</small></> : m.actorUserId==null?'Historical record / system':'User #'+m.actorUserId}</td><td>{date.format(new Date(m.createdAt))}</td></tr>)}</tbody></table></div>}<div className="pagination"><span>{data.totalElements} movements</span><div className="record-actions"><button className="secondary compact" disabled={page===0} onClick={()=>setPage(p=>p-1)}>Previous</button><span>Page {page+1} of {Math.max(1,data.totalPages)}</span><button className="secondary compact" disabled={page+1>=data.totalPages} onClick={()=>setPage(p=>p+1)}>Next</button></div></div></>}
  </section></div>
}
