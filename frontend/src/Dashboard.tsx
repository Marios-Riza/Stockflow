import { useEffect, useState } from 'react'
import { api, ApiError } from './api'
import { Icon } from './Icons'

interface Product {
  id: number; sku: string; name: string; price: number; quantity: number;
  lowStock: boolean; lowStockThreshold: number;
}
interface Party { id: number; active: boolean }
interface Customer extends Party { firstName: string; lastName: string }
interface Supplier extends Party { companyName: string }
interface Order {
  id: number; status: string; total: number; createdAt: string;
  customerId?: number; supplierId?: number;
}
interface Page<T> { content: T[]; totalElements: number }
interface Snapshot {
  products: Product[]; customers: Customer[]; suppliers: Supplier[];
  sales: Page<Order>; purchases: Page<Order>; pendingSales: number; incomingPurchases: number;
  updated: Date;
}
const money = new Intl.NumberFormat('en-IE', { style: 'currency', currency: 'EUR' })
const count = new Intl.NumberFormat('en-IE')
const date = new Intl.DateTimeFormat('en-GB', { dateStyle: 'medium', timeStyle: 'short' })

export default function Dashboard({ token, onUnauthorized, navigate }: { token: string; onUnauthorized: () => void; navigate: (page:string)=>void }) {
  const [data, setData] = useState<Snapshot | null>(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [version, setVersion] = useState(0)

  useEffect(() => {
    const controller = new AbortController()
    const options = { token, signal: controller.signal }
    setLoading(true); setError('')
    Promise.all([
      api<Product[]>('/products', options),
      api<Customer[]>('/customers', options),
      api<Supplier[]>('/suppliers', options),
      api<Page<Order>>('/orders?page=0&size=5', options),
      api<Page<Order>>('/purchase-orders?page=0&size=5', options),
      api<Page<Order>>('/orders?status=PENDING&size=1', options),
      api<Page<Order>>('/purchase-orders?status=ORDERED&size=1', options),
    ]).then(([products, customers, suppliers, sales, purchases, pending, incoming]) => {
      if (!controller.signal.aborted) setData({ products, customers, suppliers, sales, purchases,
        pendingSales: pending.totalElements, incomingPurchases: incoming.totalElements, updated: new Date() })
    }).catch(err => {
      if (controller.signal.aborted) return
      if (err instanceof ApiError && err.status === 401) onUnauthorized()
      else setError(err instanceof Error ? err.message : 'Dashboard could not be loaded.')
    }).finally(() => { if (!controller.signal.aborted) setLoading(false) })
    return () => controller.abort()
  }, [token, onUnauthorized, version])

  const products = data?.products ?? []
  const low = products.filter(p => p.lowStock).sort((a,b) => a.quantity - b.quantity || a.id - b.id)
  const units = products.reduce((sum,p) => sum + p.quantity, 0)
  const retailValue = products.reduce((sum,p) => sum + Math.round(p.price * 100) * p.quantity, 0) / 100
  const customers = new Map(data?.customers.map(c => [c.id, c.firstName + ' ' + c.lastName] as const) ?? [])
  const suppliers = new Map(data?.suppliers.map(s => [s.id, s.companyName] as const) ?? [])
  return <div className="dashboard">
    <div className="dashboard-intro"><div><h2>Inventory overview</h2><p className="muted">Monitor your stock, customers and order activity.</p></div><button className="secondary" disabled={loading} onClick={() => setVersion(v => v + 1)}>{loading ? 'Loading…' : 'Refresh data'}</button></div>
    {error && <p className="error" role="alert">{error}{data ? ' Showing the last loaded data.' : ''}</p>}
    {!data ? <>{loading?<><span className="sr-only" role="status">Loading live business data</span><div className="metrics-grid" aria-hidden="true">{Array.from({length:6},(_,i)=><div className="metric skeleton-card" key={i}><span/><strong/><small/></div>)}</div></>:<section className="panel"><p role="status">No dashboard data available. Use Refresh data to retry.</p></section>}</> : <>
      <div className="quick-actions"><button className="secondary icon-button" onClick={()=>navigate('Products')}><Icon name="package"/> Manage products <Icon name="arrow"/></button><button className="secondary icon-button" onClick={()=>navigate('Sales orders')}><Icon name="sales"/> Sales orders <Icon name="arrow"/></button><button className="secondary icon-button" onClick={()=>navigate('Purchase orders')}><Icon name="truck"/> Purchases <Icon name="arrow"/></button></div>
      <div className="dashboard-updated">Last loaded {date.format(data.updated)} · Live API data</div>
      <div className="metrics-grid">
        <Metric label="Active products" value={count.format(products.length)} detail={count.format(units) + ' available units'} />
        <Metric label="Active stock value" value={money.format(retailValue)} detail="At current selling prices, not cost" />
        <Metric label="Low stock" value={count.format(low.length)} detail={products.filter(p => p.quantity === 0).length + ' out of stock'} alert={low.length > 0} />
        <Metric label="Pending sales" value={count.format(data.pendingSales)} detail={count.format(data.sales.totalElements) + ' sales orders total'} />
        <Metric label="Active customers" value={count.format(data.customers.filter(c => c.active).length)} detail={count.format(data.customers.length) + ' customer records'} />
        <Metric label="Active suppliers" value={count.format(data.suppliers.filter(s => s.active).length)} detail={count.format(data.incomingPurchases) + ' ordered deliveries awaiting receipt'} />
      </div>
      <section className="dashboard-panel">
        <header><div><h3>Stock alerts</h3><p className="muted">Products at or below their reorder threshold.</p></div><span className="status-tag">{low.length} flagged</span></header>
        {low.length === 0 ? <p className="empty-state">No low-stock products. All available quantities are above their thresholds.</p> : <div className="table-scroll"><table><thead><tr><th>Product</th><th>SKU</th><th className="numeric">Available</th><th className="numeric">Threshold</th><th>Status</th></tr></thead><tbody>{low.slice(0,8).map(p => <tr key={p.id}><td>{p.name}</td><td className="muted">{p.sku}</td><td className="numeric">{p.quantity}</td><td className="numeric">{p.lowStockThreshold}</td><td><span className={'status-tag ' + (p.quantity === 0 ? 'status-danger' : 'status-warning')}>{p.quantity === 0 ? 'Out of stock' : 'Low stock'}</span></td></tr>)}</tbody></table></div>}
        {low.length > 8 && <p className="muted small">Showing 8 of {low.length} flagged products.</p>}
      </section>
      <OrderTable title="Recent sales orders" description="Latest customer orders" orders={data.sales.content} total={data.sales.totalElements} partyLabel="Customer" party={o => customers.get(o.customerId ?? 0) ?? '#' + o.customerId} />
      <OrderTable title="Recent purchase orders" description="Latest supplier purchases" orders={data.purchases.content} total={data.purchases.totalElements} partyLabel="Supplier" party={o => suppliers.get(o.supplierId ?? 0) ?? '#' + o.supplierId} />
    </>}
  </div>
}
function Metric({label,value,detail,alert=false}: {label:string;value:string;detail:string;alert?:boolean}) {
  const icons:Record<string,string>={'Active products':'package','Active stock value':'money','Low stock':'alert','Pending sales':'sales','Active customers':'users','Active suppliers':'truck'}
  return <article className={'metric' + (alert ? ' metric-alert' : '')}><div className="metric-heading"><span className="muted">{label}</span><span className="metric-icon"><Icon name={icons[label]??'chart'}/></span></div><strong>{value}</strong><small>{detail}</small></article>
}
function OrderTable({title,description,orders,total,partyLabel,party}: {title:string;description:string;orders:Order[];total:number;partyLabel:string;party:(order:Order)=>string}) {
  return <section className="dashboard-panel"><header><div><h3>{title}</h3><p className="muted">{description}</p></div><span className="status-tag">{total} total</span></header>
    {orders.length === 0 ? <p className="empty-state">No orders yet.</p> : <div className="table-scroll"><table><thead><tr><th>Order</th><th>{partyLabel}</th><th>Created</th><th>Status</th><th className="numeric">Total</th></tr></thead><tbody>{orders.map(o => <tr key={o.id}><td>#{o.id}</td><td>{party(o)}</td><td className="muted">{date.format(new Date(o.createdAt))}</td><td><span className={'status-tag ' + (o.status === 'CANCELLED' ? 'status-danger' : o.status === 'PENDING' ? 'status-warning' : '')}>{o.status}</span></td><td className="numeric">{money.format(o.total)}</td></tr>)}</tbody></table></div>}
  </section>
}
