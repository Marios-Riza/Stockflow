type Cart = Record<number,number>
const key=(id:number)=>'stockflow.cart.v1.'+id
export function loadCart(id:number):Cart{
  try {
    const raw=JSON.parse(localStorage.getItem(key(id))??'{}') as unknown
    if(!raw||typeof raw!=='object'||Array.isArray(raw))return {}
    return Object.fromEntries(Object.entries(raw).filter(([k,v])=>Number.isSafeInteger(Number(k))&&Number(k)>0&&typeof v==='number'&&Number.isInteger(v)&&v>0&&v<=2147483647).slice(0,100))
  } catch{return {}}
}
export function saveCart(id:number,cart:Cart){
  try{localStorage.setItem(key(id),JSON.stringify(cart))}catch{/* Browser storage may be disabled. */}
}
