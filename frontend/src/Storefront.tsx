import { useEffect, useRef, useState } from 'react'
import type { Dispatch, SetStateAction } from 'react'
import { api, ApiError } from './api'
import { useConfirm } from './Confirm'
import { loadPending, savePending, newPending } from './checkout'
import type { PendingCheckout } from './checkout'

interface Product { hasImage?:boolean; id:number; name:string; sku:string; price:number; quantity:number; description:string|null; category:{id:number;name:string}|null }
interface Category { id:number; name:string }
interface Item { id:number; productId:number; name:string; sku:string; quantity:number; unitPrice:number; lineTotal:number }
interface Order { id:number; status:string; total:number; createdAt:string; items:Item[] }
interface Page<T> { content:T[]; totalElements:number; totalPages:number }
type Cart = Record<number,number>
const money = new Intl.NumberFormat('en-IE',{style:'currency',currency:'EUR'})
const date = new Intl.DateTimeFormat('en-GB',{dateStyle:'medium',timeStyle:'short'})
const msg = (e:unknown)=>e instanceof Error?e.message:'Unexpected error'
const statuses=['PENDING','CONFIRMED','SHIPPED','DELIVERED','CANCELLED']

function ProductPicture({product,version,lazy=false}:{product:Product;version:number;lazy?:boolean}){
  const [failed,setFailed]=useState(false)
  const src='/api/products/'+product.id+'/image?v='+version
  useEffect(()=>setFailed(false),[src])
  return product.hasImage&&!failed
    ? <img className="product-photo" src={src} alt={product.name} loading={lazy?'lazy':'eager'} onError={()=>setFailed(true)}/>
    : <div className="catalog-symbol" aria-hidden="true">{product.name.slice(0,2).toUpperCase()}</div>
}

export function Catalog({token,customerId,cart,setCart,onUnauthorized,onOrders}:{token:string;customerId:number;cart:Cart;setCart:Dispatch<SetStateAction<Cart>>;onUnauthorized:()=>void;onOrders:()=>void}) {
  const confirm=useConfirm()
  const [products,setProducts]=useState<Product[]>([])
  const [categories,setCategories]=useState<Category[]>([])
  const [detailId,setDetailId]=useState<number|null>(null)
  const detailRef=useRef<HTMLElement>(null)
  useEffect(()=>{if(detailId!==null){detailRef.current?.focus({preventScroll:true});detailRef.current?.scrollIntoView({block:'start',behavior:'instant'})}},[detailId])
  const [query,setQuery]=useState('')
  const [category,setCategory]=useState('')
  const [min,setMin]=useState('')
  const [max,setMax]=useState('')
  const [sort,setSort]=useState('name')
  const [onlyStock,setOnlyStock]=useState(false)
  const [version,setVersion]=useState(0)
  const [page,setPage]=useState(0)
  const [loading,setLoading]=useState(true)
  const [error,setError]=useState('')
  const [notice,setNotice]=useState('')
  const [busy,setBusy]=useState(false)
  const submitting=useRef(false)
  const [pending,setPending]=useState<PendingCheckout|null>(()=>loadPending(customerId))
  useEffect(()=>{
    const controller=new AbortController()
    setLoading(true);setError('')
    Promise.all([api<Product[]>('/products',{token,signal:controller.signal}),api<Category[]>('/categories',{token,signal:controller.signal})]).then(([p,c])=>{
      if(!controller.signal.aborted){setProducts(p);setCategories(c)}
    }).catch(e=>{if(controller.signal.aborted)return;if(e instanceof ApiError&&e.status===401)onUnauthorized();else setError(msg(e))}).finally(()=>{if(!controller.signal.aborted)setLoading(false)})
    return()=>controller.abort()
  },[token,version,onUnauthorized])
  const filterError=min!==''&&max!==''&&Number(min)>Number(max)?'Minimum price cannot exceed maximum price.':''
  const filtered=products.filter(p=>(!query.trim()||(p.name+' '+p.sku+' '+(p.description??'')).toLowerCase().includes(query.trim().toLowerCase()))&&(!category||p.category?.id===Number(category))&&(!min||p.price>=Number(min))&&(!max||p.price<=Number(max))&&(!onlyStock||p.quantity>0)).sort((a,b)=>sort==='priceAsc'?a.price-b.price||a.id-b.id:sort==='priceDesc'?b.price-a.price||a.id-b.id:a.name.localeCompare(b.name)||a.id-b.id)
  const pageSize=12
  const pages=Math.max(1,Math.ceil(filtered.length/pageSize))
  const currentPage=Math.min(page,pages-1)
  const lines=Object.entries(cart).map(([id,quantity])=>({id:Number(id),quantity,product:products.find(p=>p.id===Number(id))}))
  const invalid=lines.some(l=>!l.product||l.quantity>l.product.quantity||l.quantity<1)
  const detail=products.find(p=>p.id===detailId)
  const total=lines.reduce((sum,l)=>sum+Math.round((l.product?.price??0)*100)*l.quantity,0)/100
  function quantity(id:number,n:number){
    setCart(old=>{const next={...old};if(n<=0)delete next[id];else next[id]=n;return next})
  }
  function change(setter:(v:string)=>void,value:string){setter(value);setPage(0)}
  async function checkout(retry=false){
    if(submitting.current||(!retry&&(pending||loading||error||invalid||!lines.length)))return
    if(retry&&!pending)return
    submitting.current=true
    try {
      if(!await confirm(retry?'Retry the unresolved checkout using its original order details? This will not create a duplicate if the original order succeeded.':'Place this order for '+money.format(total)+' (estimated)? No payment will be taken.'))return
      const request=retry&&pending?pending:newPending(lines.map(l=>({productId:l.id,quantity:l.quantity})))
      setPending(request);savePending(customerId,request)
      setBusy(true);setNotice('');setError('')
      try{
        const order=await api<Order>('/orders',{method:'POST',token,idempotencyKey:request.key,body:{customerId,items:request.items}})
        setCart(old=>{const next={...old};for(const item of request.items){if(next[item.productId]===item.quantity)delete next[item.productId]}return next})
        savePending(customerId,null);setPending(null);setNotice('Order #'+order.id+' placed. Current status: '+order.status+'. Final total: '+money.format(order.total)+'.');setVersion(v=>v+1)
      }catch(e){
        if(e instanceof ApiError&&e.status===401)onUnauthorized()
        else if(e instanceof ApiError&&(e.status===400||e.status===409)){
          savePending(customerId,null);setPending(null);setError(msg(e)+' Refresh the catalog to check current availability.')
        }else setError(msg(e)+' The result may be unknown. Retry the unresolved checkout using the same key.')
      }
    }catch(e){setError(msg(e))}
    finally{submitting.current=false;setBusy(false)}
  }
  async function discardPending(){
    if(submitting.current||!pending)return
    if(!await confirm('Only dismiss after checking My orders. If the original order succeeded, placing a new order may duplicate it. Dismiss this unresolved checkout?'))return
    savePending(customerId,null);setPending(null);setError('');setVersion(v=>v+1)
  }
  return <div className="storefront">
    <div className="records-intro"><div><h2>Shop the catalog</h2><p className="muted">Browse available products and place an order with StockFlow.</p></div><button className="secondary" disabled={loading||busy} onClick={()=>setVersion(v=>v+1)}>Refresh catalog</button></div>
    {notice&&<div className="notice" role="status">{notice} <button className="link" onClick={onOrders}>View my orders</button></div>}
    {error&&<p className="error" role="alert">{error}</p>}
    {pending&&<section className="dashboard-panel" role="status"><header><div><h3>Unresolved checkout</h3><p className="muted">Retry the original request safely, even if stock has changed.</p></div></header><div className="record-actions"><button className="primary" disabled={busy} onClick={()=>void checkout(true)}>Retry original checkout</button><button className="secondary" disabled={busy} onClick={onOrders}>Check My orders</button><button className="secondary" disabled={busy} onClick={()=>void discardPending()}>Dismiss after checking</button></div></section>}
    <div className="store-layout"><div>
      <section className="dashboard-panel record-filters">
        <label className="search-field">Search<input type="search" value={query} onChange={e=>change(setQuery,e.target.value)} placeholder="Product name or SKU"/></label>
        <label>Category<select value={category} onChange={e=>change(setCategory,e.target.value)}><option value="">All categories</option>{categories.map(c=><option key={c.id} value={c.id}>{c.name}</option>)}</select></label>
        <label>Min price (€)<input type="number" min="0" step=".01" value={min} onChange={e=>change(setMin,e.target.value)}/></label>
        <label>Max price (€)<input type="number" min="0" step=".01" value={max} onChange={e=>change(setMax,e.target.value)}/></label>
        <label>Sort<select value={sort} onChange={e=>change(setSort,e.target.value)}><option value="name">Name</option><option value="priceAsc">Price: low to high</option><option value="priceDesc">Price: high to low</option></select></label>
        <label className="checkbox-label"><span>Availability</span><select value={onlyStock?'yes':'no'} onChange={e=>{setOnlyStock(e.target.value==='yes');setPage(0)}}><option value="no">All products</option><option value="yes">In stock only</option></select></label>
        <button className="secondary reset-filters" onClick={()=>{setQuery('');setCategory('');setMin('');setMax('');setSort('name');setOnlyStock(false);setPage(0)}}>Reset</button>
      </section>
      {detailId!==null&&<section ref={detailRef} tabIndex={-1} aria-label="Product details" className="dashboard-panel product-detail"><header><div><h3>{detail?.name??'Product unavailable'}</h3><p className="muted">{detail?.sku}</p></div><button className="secondary" onClick={()=>setDetailId(null)}>Close details</button></header>{detail&&<><div className="product-detail-grid"><ProductPicture product={detail} version={version}/><div><p className="muted">{detail.category?.name??'Uncategorized'}</p><p>{detail.description||'No description provided.'}</p><strong className="catalog-price">{money.format(detail.price)}</strong><p>{detail.quantity} units available</p><button className="primary" disabled={busy||!!error||detail.quantity<=(cart[detail.id]??0)||(!(detail.id in cart)&&lines.length>=100)} onClick={()=>setCart(old=>({...old,[detail.id]:Math.min(detail.quantity,(old[detail.id]??0)+1)}))}>Add to cart</button></div></div></>}</section>}
      {filterError&&<p className="error" role="alert">{filterError}</p>}
      {!loading&&!filterError&&<div className="catalog-result" role="status">Showing {filtered.length===0?0:currentPage*pageSize+1}–{Math.min((currentPage+1)*pageSize,filtered.length)} of {filtered.length} products</div>}
      {loading?<p className="empty-state">Loading catalog…</p>:!filterError&&<>{filtered.length===0?<p className="empty-state">No matching products.</p>:<div className="catalog-grid">{filtered.slice(currentPage*pageSize,(currentPage+1)*pageSize).map(p=><article className="catalog-card" key={p.id}><ProductPicture product={p} version={version} lazy/><small className="muted">{p.category?.name??'Uncategorized'} · {p.sku}</small><h3><button className="link product-title" onClick={()=>setDetailId(p.id)}>{p.name}</button></h3><p className="product-description muted">{p.description||'No description provided.'}</p><strong className="catalog-price">{money.format(p.price)}</strong><span className={'status-tag '+(p.quantity===0?'status-danger':'')}>{p.quantity===0?'Out of stock':p.quantity+' available'}</span><button className="primary" disabled={busy||!!error||p.quantity<=(cart[p.id]??0)||(!(p.id in cart)&&lines.length>=100)} onClick={()=>setCart(old=>({...old,[p.id]:Math.min(p.quantity,(old[p.id]??0)+1)}))}>{p.quantity===0?'Unavailable':p.quantity<=(cart[p.id]??0)?'All available units in cart':'Add to cart'}</button></article>)}</div>}<div className="pagination"><span>{filtered.length} products</span><div className="record-actions"><button className="secondary compact" disabled={currentPage===0} onClick={()=>setPage(currentPage-1)}>Previous</button><span>Page {currentPage+1} of {pages}</span><button className="secondary compact" disabled={currentPage+1>=pages} onClick={()=>setPage(currentPage+1)}>Next</button></div></div></>}
    </div><aside id="shopping-cart" tabIndex={-1} aria-label="Shopping cart" className="dashboard-panel cart-panel"><header><h3>Shopping cart</h3><span className="status-tag">{lines.reduce((n,l)=>n+l.quantity,0)} units</span></header>
      {!lines.length?<p className="empty-state">Your cart is empty.</p>:<>{lines.map(l=><div className="cart-line" key={l.id}><div><strong>{l.product?.name??'Product #'+l.id}</strong><small>{l.product?money.format(l.product.price)+' / unit':'No longer available'}</small><button className="link" disabled={busy} onClick={()=>quantity(l.id,0)}>Remove</button></div><label>Qty<input aria-label={'Quantity for '+(l.product?.name??l.id)} type="number" min={1} max={Math.max(l.product?.quantity??1,1)} step={1} disabled={busy||!l.product} value={l.quantity} onChange={e=>{const n=Number(e.target.value);if(Number.isInteger(n)&&n>=1)quantity(l.id,n)}}/></label>{(!l.product||l.quantity>l.product.quantity)&&<small className="error">Adjust quantity or remove unavailable item.</small>}</div>)}
      <div className="cart-total"><span>Estimated total</span><span>{money.format(total)}</span></div><p className="muted small">Prices and stock are verified by the server. No online payment is collected.</p><button className="primary" disabled={busy||!!pending||loading||!!error||invalid||lines.length>100} onClick={()=>void checkout()}>{busy?'Placing order…':'Place order'}</button></>}
    </aside></div>
  </div>
}

export function MyOrders({token,onUnauthorized}:{token:string;onUnauthorized:()=>void}){
  const confirm=useConfirm()
  const [data,setData]=useState<Page<Order>|null>(null)
  const [status,setStatus]=useState('')
  const [page,setPage]=useState(0)
  const [version,setVersion]=useState(0)
  const [loading,setLoading]=useState(true)
  const [error,setError]=useState('')
  const [notice,setNotice]=useState('')
  const [detail,setDetail]=useState<Order|null>(null)
  const orderDetailRef=useRef<HTMLElement>(null)
  useEffect(()=>{if(detail){orderDetailRef.current?.focus({preventScroll:true});orderDetailRef.current?.scrollIntoView({block:'start',behavior:'instant'})}},[detail?.id])
  const [busy,setBusy]=useState(false)
  useEffect(()=>{
    const controller=new AbortController();setLoading(true);setError('');setData(null)
    const params=new URLSearchParams({page:String(page),size:'10'});if(status)params.set('status',status)
    api<Page<Order>>('/orders?'+params,{token,signal:controller.signal}).then(result=>{if(controller.signal.aborted)return;if(page>0&&page>=result.totalPages){setPage(Math.max(0,result.totalPages-1));return}setData(result)}).catch(e=>{if(controller.signal.aborted)return;if(e instanceof ApiError&&e.status===401)onUnauthorized();else setError(msg(e))}).finally(()=>{if(!controller.signal.aborted)setLoading(false)})
    return()=>controller.abort()
  },[token,status,page,version,onUnauthorized])
  async function cancel(order:Order){
    if(busy||!await confirm('Cancel order #'+order.id+'? Reserved stock will be restored.'))return
    setBusy(true);setError('');setNotice('')
    try{const updated=await api<Order>('/orders/'+order.id+'/cancel',{method:'POST',token});setDetail(updated);setNotice('Order #'+order.id+' cancelled.');setVersion(v=>v+1)}
    catch(e){if(e instanceof ApiError&&e.status===401)onUnauthorized();else setError(msg(e))}finally{setBusy(false)}
  }
  return <div className="records"><div className="records-intro"><div><h2>Your orders</h2><p className="muted">Track your purchases and cancel eligible orders.</p></div><button className="secondary" disabled={loading||busy} onClick={()=>{setDetail(null);setVersion(v=>v+1)}}>Refresh</button></div>
  {notice&&<p className="notice" role="status">{notice}</p>}{error&&<p className="error" role="alert">{error}</p>}
  {detail&&<section ref={orderDetailRef} tabIndex={-1} aria-label="Order details" className="dashboard-panel order-detail"><header><div><h3>Order #{detail.id}</h3><p className="muted">{date.format(new Date(detail.createdAt))} · <span className={'status-tag '+(detail.status==='CANCELLED'?'status-danger':detail.status==='PENDING'?'status-warning':'')}>{detail.status}</span></p></div><button className="secondary" onClick={()=>setDetail(null)}>Close</button></header><div className="order-item-list">{detail.items.map(i=><div key={i.id}><span>{i.name} · {i.quantity} × {money.format(i.unitPrice)}</span><strong>{money.format(i.lineTotal)}</strong></div>)}</div><div className="order-total"><span>Total</span><strong>{money.format(detail.total)}</strong></div>{['PENDING','CONFIRMED'].includes(detail.status)&&<button className="danger-button compact" disabled={busy} onClick={()=>void cancel(detail)}>Cancel order</button>}</section>}
  <section className="dashboard-panel"><div className="record-filters"><label>Status<select value={status} onChange={e=>{setStatus(e.target.value);setPage(0);setDetail(null)}}><option value="">All statuses</option>{statuses.map(s=><option key={s}>{s}</option>)}</select></label></div>
  {loading?<p className="empty-state">Loading orders…</p>:data&&<>{data.content.length===0?<p className="empty-state">No matching orders.</p>:<div className="table-scroll"><table><thead><tr><th>Order</th><th>Date</th><th>Status</th><th>Total</th><th>Action</th></tr></thead><tbody>{data.content.map(o=><tr key={o.id}><td>#{o.id}</td><td>{date.format(new Date(o.createdAt))}</td><td><span className={'status-tag '+(o.status==='CANCELLED'?'status-danger':o.status==='PENDING'?'status-warning':'')}>{o.status}</span></td><td>{money.format(o.total)}</td><td><button className="secondary compact" onClick={()=>setDetail(o)}>View details</button></td></tr>)}</tbody></table></div>}<div className="pagination"><span>{data.totalElements} orders</span><div className="record-actions"><button className="secondary compact" disabled={page===0} onClick={()=>setPage(p=>p-1)}>Previous</button><span>Page {page+1} of {Math.max(1,data.totalPages)}</span><button className="secondary compact" disabled={page+1>=data.totalPages} onClick={()=>setPage(p=>p+1)}>Next</button></div></div></>}
  </section></div>
}
