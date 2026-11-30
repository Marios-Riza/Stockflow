import { createContext, useCallback, useContext, useEffect, useRef, useState } from 'react'
import type { ReactNode } from 'react'
import { Icon } from './Icons'

type Confirm = (message:string)=>Promise<boolean>
const Context=createContext<Confirm|null>(null)
export function useConfirm(){
  const confirm=useContext(Context)
  if(!confirm)throw new Error('Confirmation provider missing')
  return confirm
}
export function ConfirmProvider({children}:{children:ReactNode}){
  const [message,setMessage]=useState<string|null>(null)
  const pending=useRef<((answer:boolean)=>void)|null>(null)
  const dialog=useRef<HTMLDialogElement>(null)
  const trigger=useRef<HTMLElement|null>(null)
  const ask=useCallback<Confirm>((text)=>new Promise(resolve=>{
    if(pending.current){resolve(false);return}
    trigger.current=document.activeElement instanceof HTMLElement?document.activeElement:null
    pending.current=resolve
    setMessage(text)
  }),[])
  const finish=useCallback((answer:boolean)=>{
    const resolve=pending.current
    pending.current=null
    if(dialog.current?.open)dialog.current.close()
    setMessage(null)
    if(trigger.current?.isConnected)trigger.current.focus()
    trigger.current=null
    resolve?.(answer)
  },[])
  useEffect(()=>{
    if(message!==null&&dialog.current&&!dialog.current.open)dialog.current.showModal()
  },[message])
  useEffect(()=>()=>{pending.current?.(false);pending.current=null},[])
  return <Context.Provider value={ask}>{children}<dialog ref={dialog} className="confirm-dialog" aria-labelledby="confirm-title" aria-describedby="confirm-description" onCancel={e=>{e.preventDefault();finish(false)}} onClose={()=>{if(pending.current&&!dialog.current?.open)finish(false)}}>
    <div className="confirm-heading"><span className="confirm-icon"><Icon name="alert"/></span><h2 id="confirm-title">Confirm action</h2></div>
    <p id="confirm-description">{message}</p><div className="confirm-actions"><button className="secondary" autoFocus onClick={()=>finish(false)}>Cancel</button><button className="primary" onClick={()=>finish(true)}>Continue</button></div>
  </dialog></Context.Provider>
}
