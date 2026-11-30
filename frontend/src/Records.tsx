import { useEffect, useState } from 'react'
import type { FormEvent } from 'react'
import { api, ApiError } from './api'
import { useConfirm } from './Confirm'

type Kind = 'Products' | 'Categories' | 'Customers' | 'Suppliers'
export function isRecordPage(page: string): page is Kind {
  return ['Products', 'Categories', 'Customers', 'Suppliers'].includes(page)
}
interface Category { id: number; name: string }
interface Row {
  id: number; version?: number; hasImage?: boolean; archived?: boolean; name?: string; sku?: string; price?: number; quantity?: number;
  description?: string | null; lowStock?: boolean; lowStockThreshold?: number; category?: Category | null;
  firstName?: string; lastName?: string; companyName?: string; contactPerson?: string | null;
  email?: string; phone?: string | null; address?: string | null; active?: boolean;
  createdAt?: string; updatedAt?: string;
}
interface Page { content: Row[]; page: number; size: number; totalPages: number; totalElements: number }
interface Field { key: string; label: string; type?: 'text' | 'email' | 'number' | 'textarea' | 'category' | 'active'; required?: boolean; max?: number; defaultValue?: string; integer?: boolean }
const contacts: Field[] = [
  {key:'email',label:'Email address',type:'email',required:true,max:254},
  {key:'phone',label:'Phone number',max:40},
  {key:'address',label:'Address',type:'textarea',max:500},
  {key:'active',label:'Status',type:'active',defaultValue:'true'},
]
const configs: Record<Kind, { endpoint: string; singular: string; subtitle: string; fields: Field[]; sorts: [string,string][] }> = {
  Products: {endpoint:'/products',singular:'product',subtitle:'Manage your catalog, stock levels and retail pricing.',fields:[
    {key:'sku',label:'SKU',required:true,max:50},{key:'name',label:'Product name',required:true,max:255},
    {key:'categoryId',label:'Category',type:'category'},{key:'price',label:'Selling price (€)',type:'number',required:true,defaultValue:'0'},
    {key:'quantity',label:'Available stock',type:'number',required:true,integer:true,defaultValue:'0'},
    {key:'lowStockThreshold',label:'Low-stock threshold',type:'number',required:true,integer:true,defaultValue:'5'},
    {key:'description',label:'Description',type:'textarea',max:1000},
  ],sorts:[['id','ID'],['name','Name'],['sku','SKU'],['price','Price'],['quantity','Quantity'],['updatedAt','Last updated']]},
  Categories: {endpoint:'/categories',singular:'category',subtitle:'Organize products into meaningful groups.',fields:[{key:'name',label:'Category name',required:true,max:100}],sorts:[['id','ID'],['name','Name']]},
  Customers: {endpoint:'/customers',singular:'customer',subtitle:'Manage customer profiles, including offline customers and online registrations.',fields:[
    {key:'firstName',label:'First name',required:true,max:100},{key:'lastName',label:'Last name',required:true,max:100},...contacts,
  ],sorts:[['id','ID'],['firstName','First name'],['lastName','Last name'],['email','Email'],['updatedAt','Last updated']]},
  Suppliers: {endpoint:'/suppliers',singular:'supplier',subtitle:'Manage the companies that supply your inventory.',fields:[
    {key:'companyName',label:'Company name',required:true,max:200},{key:'contactPerson',label:'Contact person',max:150},...contacts,
  ],sorts:[['id','ID'],['companyName','Company name'],['email','Email'],['updatedAt','Last updated']]},
}
const currency = new Intl.NumberFormat('en-IE',{style:'currency',currency:'EUR'})
const timestamp = new Intl.DateTimeFormat('en-GB',{dateStyle:'medium',timeStyle:'short'})
const size = 10
function title(kind: Kind, row: Row) {
  return kind === 'Customers' ? [row.firstName,row.lastName].filter(Boolean).join(' ') : kind === 'Suppliers' ? row.companyName : row.name
}
function message(error: unknown) { return error instanceof Error ? error.message : 'Unexpected error' }
function statusClass(row: Row, kind: Kind) {
  return kind === 'Products' ? row.archived ? 'status-archived' : row.quantity === 0 ? 'status-danger' : row.lowStock ? 'status-warning' : '' : row.active ? '' : 'status-danger'
}

export default function Records({kind,token,onUnauthorized}: {kind:Kind;token:string;onUnauthorized:()=>void}) {
  const confirm=useConfirm()
  const config = configs[kind]
  const products = kind === 'Products'
  const categoriesOnly = kind === 'Categories'
  const parties = kind === 'Customers' || kind === 'Suppliers'
  const [query,setQuery] = useState('')
  const [category,setCategory] = useState('')
  const [stock,setStock] = useState('')
  const [archiveFilter,setArchiveFilter] = useState('false')
  const [min,setMin] = useState('')
  const [max,setMax] = useState('')
  const [active,setActive] = useState('')
  const [sort,setSort] = useState('id')
  const [direction,setDirection] = useState('asc')
  const [page,setPage] = useState(0)
  const [version,setVersion] = useState(0)
  const [data,setData] = useState<Page | null>(null)
  const [categories,setCategories] = useState<Category[]>([])
  const [loading,setLoading] = useState(true)
  const [error,setError] = useState('')
  const [notice,setNotice] = useState('')
  const [editor,setEditor] = useState<Row | 'new' | null>(null)
  const [detail,setDetail] = useState<Row | null>(null)
  const [imageFile,setImageFile] = useState<File|null>(null)
  const [busy,setBusy] = useState(false)
  const [actionError,setActionError] = useState('')

  useEffect(() => {
    const controller = new AbortController()
    setLoading(true); setError(''); setData(null)
    const timer = window.setTimeout(async () => {
      try {
        const options = {token,signal:controller.signal}
        let result: Page
        if (categoriesOnly) {
          const all = await api<Row[]>(config.endpoint,options)
          const filtered = all.filter(r => (r.name ?? '').toLowerCase().includes(query.trim().toLowerCase()))
          filtered.sort((x,y) => (direction === 'asc' ? 1 : -1) * (sort === 'name' ? (x.name ?? '').localeCompare(y.name ?? '') || x.id-y.id : x.id-y.id))
          result = {content:filtered.slice(page*size,(page+1)*size),page,size,totalPages:Math.ceil(filtered.length/size),totalElements:filtered.length}
        } else {
          const params = new URLSearchParams({page:String(page),size:String(size),sort,direction})
          if (query.trim()) params.set('q',query.trim())
          if (products) {
            if (archiveFilter) params.set('archived',archiveFilter)
            if (category) params.set('categoryId',category)
            if (stock) params.set('lowStock',stock)
            if (min) params.set('minPrice',min)
            if (max) params.set('maxPrice',max)
          }
          if (parties && active) params.set('active',active)
          result = await api<Page>(config.endpoint+(products?'/manage/search?':'/search?')+params,options)
        }
        if (controller.signal.aborted) return
        if (page > 0 && page >= result.totalPages) { setPage(Math.max(0,result.totalPages-1)); return }
        setData(result)
      } catch (err) {
        if (controller.signal.aborted) return
        if (err instanceof ApiError && err.status === 401) onUnauthorized()
        else setError(message(err))
      } finally { if (!controller.signal.aborted) setLoading(false) }
    },200)
    return () => { window.clearTimeout(timer); controller.abort() }
  },[token,config,query,category,stock,archiveFilter,min,max,active,sort,direction,page,version,products,parties,categoriesOnly,onUnauthorized])

  useEffect(() => {
    if (!products) return
    const controller = new AbortController()
    api<Category[]>('/categories',{token,signal:controller.signal}).then(value => {
      if (!controller.signal.aborted) setCategories(value)
    }).catch(err => {
      if (controller.signal.aborted) return
      if (err instanceof ApiError && err.status === 401) onUnauthorized()
      else setActionError('Could not load categories: '+message(err))
    })
    return () => controller.abort()
  },[products,token,version,onUnauthorized])

  function change(setter:(value:string)=>void,value:string) { setter(value); setPage(0) }
  function openEditor(row: Row | 'new') { setEditor(row); setDetail(null); setActionError(''); setNotice('') }
  function handleError(err: unknown) {
    if (err instanceof ApiError && err.status === 401) onUnauthorized()
    else setActionError(message(err))
  }
  async function save(body:Record<string,unknown>) {
    if (busy || !editor) return
    setBusy(true); setActionError(''); setNotice('')
    try {
      const creating = editor === 'new'
      await api<Row>(config.endpoint+(creating?'':'/'+editor.id),{method:creating?'POST':'PUT',body:products&&!creating?{...body,version:editor.version}:body,token})
      setEditor(null); setNotice((creating?'Created':'Updated')+' '+config.singular+' successfully.')
      if (creating) setPage(0)
      setVersion(v=>v+1)
    } catch (err) { handleError(err) }
    finally { setBusy(false) }
  }
  async function remove(row: Row) {
    if (busy) return
    const action = parties ? 'Deactivate' : 'Delete'
    if (!await confirm(action+' '+title(kind,row)+'? '+(parties?'Historical records will be preserved.':'This cannot be undone. Records with dependencies may be protected.'))) return
    setBusy(true); setActionError(''); setNotice('')
    try {
      await api<void>(config.endpoint+'/'+row.id,{method:'DELETE',token})
      if (detail?.id === row.id) setDetail(null)
      setNotice((parties?'Deactivated':'Deleted')+' '+config.singular+' successfully.'); setVersion(v=>v+1)
    } catch (err) { handleError(err) }
    finally { setBusy(false) }
  }
  async function toggleArchive(row: Row) {
    if (busy) return
    const archived = !row.archived
    if (!await confirm((archived?'Archive':'Restore')+' '+title(kind,row)+'? '+(archived?'It will be hidden from the catalog. Existing orders and stock are preserved.':'It will become available for new orders.'))) return
    setBusy(true);setActionError('');setNotice('')
    try {
      await api<Row>('/products/'+row.id+'/archive',{method:'PATCH',body:{archived},token})
      setDetail(null);setEditor(null);setNotice(archived?'Product archived. Use the Product visibility filter to find it.':'Product restored.');setVersion(v=>v+1)
    } catch(err) {handleError(err)} finally {setBusy(false)}
  }
  async function changeImage(row:Row,remove=false) {
    if(busy||(!remove&&!imageFile))return
    if(remove&&!await confirm('Remove this product image?'))return
    setBusy(true);setActionError('');setNotice('')
    try {
      const body=new FormData();if(imageFile)body.append('file',imageFile)
      await api<void>('/products/'+row.id+'/image',{method:remove?'DELETE':'POST',token,form:remove?undefined:body})
      setDetail({...row,hasImage:!remove});setImageFile(null);setVersion(v=>v+1);setNotice(remove?'Image removed.':'Image saved.')
    } catch(e){handleError(e)}finally{setBusy(false)}
  }
  function reset() { setArchiveFilter('false'); setQuery('');setCategory('');setStock('');setMin('');setMax('');setActive('');setSort('id');setDirection('asc');setPage(0) }

  return <div className="records">
    <div className="records-intro"><div><h2>{kind}</h2><p className="muted">{config.subtitle}</p></div><div className="record-actions"><button className="secondary" disabled={loading||busy} onClick={()=>setVersion(v=>v+1)}>Refresh</button><button className="primary" disabled={busy} onClick={()=>openEditor('new')}>+ Add {config.singular}</button></div></div>
    {notice && <p className="notice" role="status">{notice}</p>}
    {actionError && !editor && <p className="error" role="alert">{actionError}</p>}
    {editor && <RecordEditor key={editor==='new'?'new':editor.id} kind={kind} record={editor} categories={categories} busy={busy} error={actionError} save={save} close={()=>{setEditor(null);setActionError('')}} />}
    {detail && <section className="dashboard-panel record-detail"><header><div><h3>{title(kind,detail)}</h3><p className="muted">Record #{detail.id}</p></div><button className="secondary" onClick={()=>setDetail(null)}>Close</button></header><dl>{config.fields.map(f=><div key={f.key}><dt>{f.label}</dt><dd>{f.key==='categoryId'?detail.category?.name??'Uncategorized':f.key==='active'?detail.active?'Active':'Inactive':f.key==='price'?currency.format(detail.price??0):String(detail[f.key as keyof Row]??'—')}</dd></div>)}{detail.createdAt&&<div><dt>Created</dt><dd>{timestamp.format(new Date(detail.createdAt))}</dd></div>}{detail.updatedAt&&<div><dt>Updated</dt><dd>{timestamp.format(new Date(detail.updatedAt))}</dd></div>}</dl>{products&&<div className="image-editor"><h3>Product image</h3>{detail.hasImage&&!detail.archived&&<img className="product-photo" src={'/api/products/'+detail.id+'/image?v='+version} alt={detail.name??'Product image'}/>}<label>JPEG or PNG, up to 2 MB<input key={detail.id+'-'+version} type="file" accept="image/jpeg,image/png" disabled={busy} onChange={e=>setImageFile(e.target.files?.[0]??null)}/></label><div className="record-actions"><button className="primary compact" disabled={busy||!imageFile} onClick={()=>void changeImage(detail)}>Upload image</button>{detail.hasImage&&<button className="danger-button compact" disabled={busy} onClick={()=>void changeImage(detail,true)}>Remove image</button>}</div>{detail.archived&&<p className="muted small">Archived images are not publicly visible. Restore the product to preview its image.</p>}</div>}</section>}
    <section className="dashboard-panel">
      <div className="record-filters">
        <label className="search-field">Search<input type="search" value={query} maxLength={200} onChange={e=>change(setQuery,e.target.value)} placeholder={products?'Name or SKU':categoriesOnly?'Category name':'Name, email or phone'} /></label>
        {products && <><label>Product visibility<select value={archiveFilter} onChange={e=>change(setArchiveFilter,e.target.value)}><option value="false">Active products</option><option value="true">Archived products</option><option value="">All products</option></select></label><label>Category<select value={category} onChange={e=>change(setCategory,e.target.value)}><option value="">All categories</option>{categories.map(c=><option key={c.id} value={c.id}>{c.name}</option>)}</select></label><label>Stock<select value={stock} onChange={e=>change(setStock,e.target.value)}><option value="">All stock</option><option value="true">Low or out of stock</option><option value="false">Above threshold</option></select></label><label>Min price (€)<input type="number" min="0" step="0.01" value={min} onChange={e=>change(setMin,e.target.value)}/></label><label>Max price (€)<input type="number" min="0" step="0.01" value={max} onChange={e=>change(setMax,e.target.value)}/></label></>}
        {parties && <label>Status<select value={active} onChange={e=>change(setActive,e.target.value)}><option value="">All statuses</option><option value="true">Active</option><option value="false">Inactive</option></select></label>}
        <label>Sort by<select value={sort} onChange={e=>change(setSort,e.target.value)}>{config.sorts.map(([value,label])=><option key={value} value={value}>{label}</option>)}</select></label>
        <label>Direction<select value={direction} onChange={e=>change(setDirection,e.target.value)}><option value="asc">Ascending</option><option value="desc">Descending</option></select></label>
        <button className="secondary reset-filters" onClick={reset}>Reset filters</button>
      </div>
      {error && <p className="error" role="alert">{error}</p>}
      {loading ? <p className="empty-state" role="status">Loading {kind.toLowerCase()}…</p> : data && <>
        {data.content.length===0 ? <p className="empty-state">No matching {kind.toLowerCase()} found.</p> : <div className="table-scroll"><table><thead><tr><th>{categoriesOnly?'Category':kind==='Suppliers'?'Company':'Name'}</th>{products&&<><th>SKU</th><th>Category</th><th className="numeric">Price</th><th className="numeric">Stock</th></>}{parties&&<><th>Email</th><th>Phone</th></>}{!categoriesOnly&&<th>Status</th>}<th>Actions</th></tr></thead><tbody>
          {data.content.map(row=><tr key={row.id}><td><button className="link record-name" onClick={()=>{setDetail(row);setImageFile(null);setEditor(null);setActionError('')}}>{title(kind,row)}</button><small className="record-id">#{row.id}{kind==='Suppliers'&&row.contactPerson?' · '+row.contactPerson:''}</small></td>
          {products&&<><td>{row.sku}</td><td>{row.category?.name??'Uncategorized'}</td><td className="numeric">{currency.format(row.price??0)}</td><td className="numeric">{row.quantity}</td></>}
          {parties&&<><td>{row.email}</td><td>{row.phone??'—'}</td></>}
          {!categoriesOnly&&<td><span className={'status-tag '+statusClass(row,kind)}>{products?row.archived?'Archived':row.quantity===0?'Out of stock':row.lowStock?'Low stock':'In stock':row.active?'Active':'Inactive'}</span></td>}
          <td><div className="record-actions"><button className="secondary compact" disabled={busy} onClick={()=>openEditor(row)}>Edit</button>{products&&<button className="secondary compact" disabled={busy} onClick={()=>void toggleArchive(row)}>{row.archived?'Restore':'Archive'}</button>}{(!parties||row.active)&&<button className="danger-button compact" disabled={busy} onClick={()=>void remove(row)}>{parties?'Deactivate':'Delete'}</button>}</div></td></tr>)}
        </tbody></table></div>}
        <div className="pagination"><span className="muted">{data.totalElements===0?'0 records':(page*size+1)+'–'+Math.min((page+1)*size,data.totalElements)+' of '+data.totalElements+' records'}</span><div className="record-actions"><button className="secondary compact" disabled={page===0||loading} onClick={()=>setPage(p=>p-1)}>Previous</button><span>Page {page+1} of {Math.max(1,data.totalPages)}</span><button className="secondary compact" disabled={page+1>=data.totalPages||loading} onClick={()=>setPage(p=>p+1)}>Next</button></div></div>
      </>}
    </section>
  </div>
}

function RecordEditor({kind,record,categories,busy,error,save,close}: {kind:Kind;record:Row|'new';categories:Category[];busy:boolean;error:string;save:(body:Record<string,unknown>)=>Promise<void>;close:()=>void}) {
  const config = configs[kind]
  const [values,setValues] = useState<Record<string,string>>(()=>Object.fromEntries(config.fields.map(f=>[f.key,record==='new'?f.defaultValue??'':f.key==='categoryId'?String(record.category?.id??''):String(record[f.key as keyof Row]??'')])))
  const [localError,setLocalError] = useState('')
  function submit(e:FormEvent<HTMLFormElement>) {
    e.preventDefault();setLocalError('')
    const body:Record<string,unknown> = {}
    for (const f of config.fields) {
      const raw = values[f.key]??''
      const value = raw.trim()
      if (f.required&&!value) {setLocalError(f.label+' is required.');return}
      if (f.type==='number') {
        const n = Number(value)
        if (!value||!Number.isFinite(n)||n<0||(f.integer&&(!Number.isInteger(n)||n>2147483647))||(!f.integer&&n>9999999999.99)) {setLocalError('Invalid '+f.label.toLowerCase()+'.');return}
        body[f.key]=n
      } else if (f.type==='category') body[f.key]=value?Number(value):null
      else if (f.type==='active') body[f.key]=value==='true'
      else body[f.key]=value||null
    }
    void save(body)
  }
  return <section className="dashboard-panel record-editor"><header><div><h3>{record==='new'?'Add':'Edit'} {config.singular}</h3><p className="muted">{kind==='Customers'?'Manual customer records do not create login accounts.':kind==='Products'?'Quantity changes are recorded in stock movement history.':'Changes are saved to the database.'}</p></div><button className="secondary" disabled={busy} onClick={close}>Close</button></header>
    <form onSubmit={submit}><fieldset disabled={busy}><div className="editor-grid">{config.fields.map(f=><label key={f.key} className={f.type==='textarea'?'wide-field':''}>{f.label}{f.type==='textarea'?<textarea rows={3} maxLength={f.max} value={values[f.key]} onChange={e=>setValues(v=>({...v,[f.key]:e.target.value}))}/>:f.type==='category'?<select value={values[f.key]} onChange={e=>setValues(v=>({...v,[f.key]:e.target.value}))}><option value="">Uncategorized</option>{record!=='new'&&record.category&&!categories.some(c=>c.id===record.category?.id)&&<option value={record.category.id}>{record.category.name}</option>}{categories.map(c=><option key={c.id} value={c.id}>{c.name}</option>)}</select>:f.type==='active'?<select value={values[f.key]} onChange={e=>setValues(v=>({...v,[f.key]:e.target.value}))}><option value="true">Active</option><option value="false">Inactive</option></select>:<input type={f.type??'text'} value={values[f.key]} onChange={e=>setValues(v=>({...v,[f.key]:e.target.value}))} required={f.required} maxLength={f.max} min={f.type==='number'?0:undefined} max={f.type==='number'?f.integer?2147483647:9999999999.99:undefined} step={f.type==='number'?f.integer?1:0.01:undefined} pattern={f.key==='sku'?'[A-Za-z0-9][A-Za-z0-9_\\-]{0,49}':undefined} />}</label>)}</div></fieldset>
      {(localError||error)&&<p className="error" role="alert">{localError||error}</p>}
      <div className="record-actions"><button type="button" className="secondary" disabled={busy} onClick={close}>Cancel</button><button className="primary" disabled={busy}>{busy?'Saving…':'Save '+config.singular}</button></div>
    </form>
  </section>
}
