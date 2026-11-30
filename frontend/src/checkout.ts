export type Item={productId:number;quantity:number}
export type PendingCheckout={key:string;items:Item[]}
const storageKey=(id:number)=>'stockflow.checkout.v1.'+id
export function newPending(items:Item[]):PendingCheckout{
  return {key:crypto.randomUUID(),items:items.slice().sort((a,b)=>a.productId-b.productId)}
}
export function loadPending(id:number):PendingCheckout|null{
  try{
    const v=JSON.parse(localStorage.getItem(storageKey(id))??'null') as PendingCheckout|null
    if(!v||typeof v.key!=='string'||!/^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i.test(v.key)||!Array.isArray(v.items)||!v.items.length||v.items.length>100)return null
    if(v.items.some(i=>!i||!Number.isSafeInteger(i.productId)||i.productId<=0||!Number.isInteger(i.quantity)||i.quantity<=0||i.quantity>2147483647)||new Set(v.items.map(i=>i.productId)).size!==v.items.length)return null
    return v
  }catch{return null}
}
export function savePending(id:number,value:PendingCheckout|null){
  try{if(value)localStorage.setItem(storageKey(id),JSON.stringify(value));else localStorage.removeItem(storageKey(id))}catch{/* In-memory retry remains available. */}
}
