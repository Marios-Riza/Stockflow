import type { SVGProps } from 'react'

const paths: Record<string, string> = {
  dashboard: 'M3 3h7v7H3z M14 3h7v7h-7z M3 14h7v7H3z M14 14h7v7h-7z',
  package: 'M3 7l9-4 9 4v10l-9 4-9-4z M3 7l9 4 9-4 M12 11v10 M7.5 5l9 4',
  tags: 'M3 3h9l9 9-9 9-9-9z M7.5 7.5h.01',
  users: 'M16 21v-2a4 4 0 0 0-4-4H6a4 4 0 0 0-4 4v2 M9 11a4 4 0 1 0 0-8 4 4 0 0 0 0 8 M17 4a4 4 0 0 1 0 7 M22 21v-2a4 4 0 0 0-3-3.9',
  truck: 'M2 5h13v13H2z M15 10h4l3 4v4h-7 M7 21a2 2 0 1 0 0-4 2 2 0 0 0 0 4 M18 21a2 2 0 1 0 0-4 2 2 0 0 0 0 4',
  sales: 'M5 4h14v16H5z M8 8h8 M8 12h8 M8 16h5',
  purchase: 'M4 5h16v16H4z M8 3v4 M16 3v4 M8 12h8 M12 9v6',
  history: 'M3 12a9 9 0 1 1 3 6.7 M3 5v7h7 M12 7v5l3 2',
  chart: 'M3 3v18h18 M7 16v-4 M12 16V8 M17 16V5',
  shield: 'M12 2l9 4v6c0 5-9 10-9 10S3 17 3 12V6z M8 12l3 3 5-6',
  profile: 'M12 12a4 4 0 1 0 0-8 4 4 0 0 0 0 8 M4 21v-2a5 5 0 0 1 5-5h6a5 5 0 0 1 5 5v2',
  cart: 'M2 3h3l3 13h11l3-9H6 M9 21h.01 M19 21h.01',
  shop: 'M3 9l2-6h14l2 6 M3 9v12h18V9 M3 9h18 M9 21v-7h6v7',
  menu: 'M4 6h16 M4 12h16 M4 18h16',
  close: 'M6 6l12 12 M18 6L6 18',
  logout: 'M10 3H4v18h6 M14 8l5 4-5 4 M8 12h11',
  refresh: 'M20 7v5h-5 M20 12a8 8 0 1 0-2 5.3',
  alert: 'M12 3l10 18H2z M12 9v4 M12 17h.01',
  money: 'M20 7H4v13h16z M4 7V4h14v3 M20 11h-5v5h5',
  arrow: 'M5 12h14 M14 7l5 5-5 5',
}
export function Icon({name,...props}:SVGProps<SVGSVGElement>&{name:string}){
  return <svg viewBox="0 0 24 24" width="20" height="20" fill="none" stroke="currentColor" strokeWidth="1.7" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true" focusable="false" {...props}><path d={paths[name]??paths.package}/></svg>
}
