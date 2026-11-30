import { useEffect, useState } from 'react'
import { api, ApiError } from './api'
interface Daily {day:string;sales:number;purchases:number}
interface Seller {product_id:number;name:string;sku:string;units:number;sales:number}
interface Status {status:string;count:number}
interface Report {from:string;to:string;totals:{delivered_sales:number;received_purchases:number;delivered_orders:number;created_orders:number;active_stock_value:number;archived_stock_value:number;active_units:number};daily:Daily[];bestSellers:Seller[];orderStatuses:Status[]}
const money=new Intl.NumberFormat('en-IE',{style:'currency',currency:'EUR'})
const count=new Intl.NumberFormat('en-IE')
const iso=(d:Date)=>d.toISOString().slice(0,10)
const daysAgo=(n:number)=>{const d=new Date();d.setUTCDate(d.getUTCDate()-n);return iso(d)}
function csvCell(value:unknown){
  let s=String(value??'')
  if(typeof value==='string'&&/^[\s]*[=+\-@\t\r]/.test(s))s="'"+s
  return '"'+s.replaceAll('"','""')+'"'
}
function exportCsv(r:Report){
  const rows:unknown[][]=[['StockFlow report',r.from,r.to,'UTC'],['Metric','Value'],...Object.entries(r.totals),[],['Date','Delivered sales','Received purchases'],...r.daily.map(d=>[d.day,d.sales,d.purchases]),[],['Product ID','Name','SKU','Units delivered','Delivered sales'],...r.bestSellers.map(p=>[p.product_id,p.name,p.sku,p.units,p.sales]),[],['Current order status','Count by creation date'],...r.orderStatuses.map(s=>[s.status,s.count])]
  const url=URL.createObjectURL(new Blob(['\uFEFF'+rows.map(row=>row.map(csvCell).join(',')).join('\r\n')],{type:'text/csv;charset=utf-8'}))
  const link=document.createElement('a');link.href=url;link.download='stockflow-report-'+r.from+'-'+r.to+'.csv';document.body.append(link);link.click();link.remove();window.setTimeout(()=>URL.revokeObjectURL(url),1000)
}
export default function Reports({token,onUnauthorized}:{token:string;onUnauthorized:()=>void}){
  const [from,setFrom]=useState(()=>daysAgo(29))
  const [to,setTo]=useState(()=>daysAgo(0))
  const [range,setRange]=useState(()=>({from:daysAgo(29),to:daysAgo(0)}))
  const [version,setVersion]=useState(0)
  const [report,setReport]=useState<Report|null>(null)
  const [error,setError]=useState('')
  const [loading,setLoading]=useState(true)
  useEffect(()=>{
    const controller=new AbortController();setLoading(true);setError('');setReport(null)
    api<Report>('/reports/overview?'+new URLSearchParams(range),{token,signal:controller.signal}).then(r=>{if(!controller.signal.aborted)setReport(r)}).catch(e=>{if(controller.signal.aborted)return;if(e instanceof ApiError&&e.status===401)onUnauthorized();else setError(e instanceof Error?e.message:'Unable to load report')}).finally(()=>{if(!controller.signal.aborted)setLoading(false)})
    return()=>controller.abort()
  },[token,range,version,onUnauthorized])
  const valid=from&&to&&from<=to&&(Date.parse(to)-Date.parse(from))/86400000<=365
  const days:Daily[]=[]
  if(report){
    const map=new Map(report.daily.map(d=>[d.day,d]))
    for(let d=new Date(report.from+'T00:00:00Z');iso(d)<=report.to;d.setUTCDate(d.getUTCDate()+1)){const day=iso(d);days.push(map.get(day)??{day,sales:0,purchases:0})}
  }
  return <div className="records"><div className="records-intro"><div><h2>Business reports</h2><p className="muted">Delivered sales, received purchases and current inventory.</p></div><div className="record-actions"><button className="secondary" disabled={loading} onClick={()=>setVersion(v=>v+1)}>Refresh</button><button className="primary" disabled={!report||loading} onClick={()=>report&&exportCsv(report)}>Export CSV</button></div></div>
  <section className="dashboard-panel"><form className="record-filters report-filter" onSubmit={e=>{e.preventDefault();if(valid)setRange({from,to})}}><label>From (UTC)<input type="date" value={from} required onChange={e=>setFrom(e.target.value)}/></label><label>To (UTC)<input type="date" value={to} required onChange={e=>setTo(e.target.value)}/></label><button className="primary" disabled={!valid||loading}>Apply range</button><button type="button" className="secondary" onClick={()=>{const f=daysAgo(29),t=daysAgo(0);setFrom(f);setTo(t);setRange({from:f,to:t})}}>Last 30 days</button></form>{!valid&&<p className="error">Select a valid date range of at most 366 days.</p>}</section>
  {error&&<p className="error" role="alert">{error}</p>}{loading?<p className="empty-state">Loading reports…</p>:report&&<>
  <div className="report-note">Report period: {report.from} to {report.to} (inclusive, UTC). Inventory metrics are current, not historical.</div>
  <div className="metrics-grid">{[['Delivered sales',money.format(report.totals.delivered_sales),'Order value, not collected payments'],['Received purchases',money.format(report.totals.received_purchases),'Received supplier order value'],['Delivered orders',count.format(report.totals.delivered_orders),'By delivery date'],['Orders created',count.format(report.totals.created_orders),'All statuses in selected period'],['Active stock value',money.format(report.totals.active_stock_value),count.format(report.totals.active_units)+' available units'],['Archived stock value',money.format(report.totals.archived_stock_value),'At current retail prices']].map(([label,value,detail])=><article className="metric" key={label}><span className="muted">{label}</span><strong>{value}</strong><small>{detail}</small></article>)}</div>
  <section className="dashboard-panel"><header><div><h3>Sales and purchases over time</h3><p className="muted">Daily completed order values in EUR</p></div></header><Trend days={days}/><p className="report-note">Not a profit or cash-flow calculation. Orders are counted by delivery or receipt, not payment.</p></section>
  <section className="dashboard-panel"><header><h3>Best-selling products</h3><span className="status-tag">Top 10 by delivered units</span></header>{!report.bestSellers.length?<p className="empty-state">No delivered sales in this period.</p>:<div className="table-scroll"><table><thead><tr><th>Product</th><th>SKU</th><th className="numeric">Units delivered</th><th className="numeric">Sales value</th></tr></thead><tbody>{report.bestSellers.map(p=><tr key={p.product_id}><td>{p.name}</td><td>{p.sku}</td><td className="numeric">{count.format(p.units)}</td><td className="numeric">{money.format(p.sales)}</td></tr>)}</tbody></table></div>}</section>
  <section className="dashboard-panel"><header><div><h3>Sales order status breakdown</h3><p className="muted">Current statuses of orders created in this period</p></div></header>{!report.orderStatuses.length?<p className="empty-state">No orders created in this period.</p>:<div className="report-status">{report.orderStatuses.map(s=><div className="report-status-row" key={s.status}><span>{s.status}</span><div className="report-track"><div style={{width:100*s.count/Math.max(1,report.totals.created_orders)+'%'}}/></div><strong>{s.count}</strong></div>)}</div>}</section>
  </>}</div>
}
function Trend({days}:{days:Daily[]}){
  const max=Math.max(1,...days.flatMap(d=>[d.sales,d.purchases]))
  const width=700,height=240,left=62,top=12,bottom=202,right=690
  const x=(i:number)=>left+(right-left)*(days.length<=1?.5:i/(days.length-1))
  const y=(n:number)=>bottom-(bottom-top)*n/max
  const ticks=Array.from({length:5},(_,i)=>max*i/4)
  const line=(key:'sales'|'purchases')=>days.map((d,i)=>(i?'L':'M')+x(i)+' '+y(d[key])).join(' ')
  const indices=[...new Set([0,Math.floor((days.length-1)/2),days.length-1])].filter(i=>i>=0)
  return <div className="report-chart"><div className="chart-legend"><span>Delivered sales</span><span>Received purchases</span></div><svg viewBox={'0 0 '+width+' '+height} role="img" aria-label="Daily delivered sales and received purchase values in euros">
    {ticks.map(t=><g key={t}><line x1={left} x2={right} y1={y(t)} y2={y(t)} stroke="#dce5e1"/><text x={left-6} y={y(t)+4} fontSize="10" textAnchor="end" fill="#647573">{new Intl.NumberFormat('en-IE',{notation:'compact',maximumFractionDigits:1}).format(t)}</text></g>)}
    <path d={line('sales')} fill="none" stroke="#155c50" strokeWidth="2.5"/><path d={line('purchases')} fill="none" stroke="#b07939" strokeWidth="2.5"/>
    {days.length<=60&&days.map((d,i)=><g key={d.day}><circle cx={x(i)} cy={y(d.sales)} r="2.7" fill="#155c50"><title>{d.day}: {money.format(d.sales)}</title></circle><circle cx={x(i)} cy={y(d.purchases)} r="2.7" fill="#b07939"><title>{d.day}: {money.format(d.purchases)}</title></circle></g>)}
    {indices.map(i=><text key={i} x={x(i)} y={222} fontSize="10" textAnchor={i===0?'start':i===days.length-1?'end':'middle'} fill="#647573">{days[i]?.day}</text>)}
    </svg><details><summary>Daily data table</summary><div className="table-scroll report-table"><table><thead><tr><th>Date (UTC)</th><th>Sales</th><th>Purchases</th></tr></thead><tbody>{days.map(d=><tr key={d.day}><td>{d.day}</td><td>{money.format(d.sales)}</td><td>{money.format(d.purchases)}</td></tr>)}</tbody></table></div></details></div>
}
