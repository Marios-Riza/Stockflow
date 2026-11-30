export type NavItem={label:string;icon:string}
export type NavGroup={label:string;items:NavItem[]}
export const staffGroups:NavGroup[]=[
  {label:'Workspace',items:[{label:'Overview',icon:'dashboard'},{label:'Reports',icon:'chart'}]},
  {label:'Inventory',items:[{label:'Products',icon:'package'},{label:'Categories',icon:'tags'},{label:'Stock movements',icon:'history'}]},
  {label:'Business',items:[{label:'Customers',icon:'users'},{label:'Suppliers',icon:'truck'},{label:'Sales orders',icon:'sales'},{label:'Purchase orders',icon:'purchase'}]},
]
export const customerGroups:NavGroup[]=[
  {label:'Shop',items:[{label:'Catalog',icon:'shop'},{label:'My orders',icon:'sales'}]},
  {label:'Account',items:[{label:'My profile',icon:'profile'}]},
]
export function groupsFor(role:string):NavGroup[]{
  if(role==='CUSTOMER')return customerGroups
  return [...staffGroups,{label:'Account',items:[...(role==='ADMIN'?[{label:'Employees',icon:'shield'}]:[]),{label:'My profile',icon:'profile'}]}]
}
export const slug=(label:string)=>label.toLowerCase().replaceAll(' ','-')
export function pageFromHash(role:string):string{
  const value=window.location.hash.slice(1)
  return groupsFor(role).flatMap(g=>g.items).find(i=>slug(i.label)===value)?.label??(role==='CUSTOMER'?'Catalog':'Overview')
}
