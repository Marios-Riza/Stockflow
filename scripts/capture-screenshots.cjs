// Capture real browser screenshots from a disposable, seeded StockFlow stack.
const { chromium } = require('playwright')
const fs = require('node:fs/promises')
const path = require('node:path')
const assert = require('node:assert/strict')
const website = 'http://127.0.0.1:8088'
const backend = 'http://127.0.0.1:18080/api'
const directory = path.resolve('docs/screenshots')

async function values(file) {
  const lines = (await fs.readFile(file,'utf8')).split(/\r?\n/)
  return Object.fromEntries(lines.filter(l => /^[A-Z_]+=/.test(l)).map(l => {
    const i = l.indexOf('=')
    return [l.slice(0,i),l.slice(i+1)]
  }))
}
async function request(route, { method='GET', token, body }={}) {
  const headers = {}
  if(token) headers.Authorization = 'Bearer '+token
  if(body) headers['Content-Type']='application/json'
  const response = await fetch(backend+route,{method,headers,body:body?JSON.stringify(body):undefined})
  assert(response.ok, 'API '+method+' '+route+' returned '+response.status)
  return response.status===204?null:response.json()
}
async function signIn(page,email,password) {
  await page.locator('input[name=email]').fill(email)
  await page.locator('input[name=password]').fill(password)
  await page.getByRole('button',{name:'Sign in',exact:true}).click()
  await page.getByRole('button',{name:'Sign out',exact:true}).waitFor()
}
async function capture(page,file,fullPage=false) {
  await page.evaluate(async () => {
    await document.fonts.ready
    window.scrollTo(0,0)
    await Promise.all([...document.images].filter(i => i.getBoundingClientRect().top < innerHeight).map(i => i.decode().catch(()=>{})))
  })
  await page.screenshot({path:path.join(directory,file),fullPage,animations:'disabled'})
}

async function main(){
  await fs.mkdir(directory,{recursive:true})
  const admin = await values('.env')
  const demo = await values('.env.demo-accounts')
  const browser = await chromium.launch({headless:true})
  try {
    const context = await browser.newContext({viewport:{width:1600,height:1000},deviceScaleFactor:1,locale:'en-GB',timezoneId:'UTC'})
    const page = await context.newPage()
    page.setDefaultTimeout(30000)
    await page.goto(website)
    await signIn(page,admin.STOCKFLOW_DOCKER_ADMIN_EMAIL,admin.STOCKFLOW_DOCKER_ADMIN_PASSWORD)
    await page.getByRole('heading',{name:'Inventory overview'}).waitFor()
    await page.getByText('Live API data',{exact:false}).waitFor()
    await capture(page,'overview.png')
    await page.getByRole('link',{name:'Reports',exact:true}).click()
    await page.getByRole('heading',{name:'Sales and purchases over time'}).waitFor()
    await capture(page,'reports.png',true)
    await page.getByRole('button',{name:'Sign out',exact:true}).click()
    await page.locator('input[name=email]').waitFor()

    const customer = await request('/auth/login',{method:'POST',body:{email:demo.DEMO_CUSTOMER_EMAIL,password:demo.DEMO_CUSTOMER_PASSWORD}})
    try {
      const products = await request('/products')
      const available=products.filter(p=>p.quantity>0&&p.hasImage).slice(0,2)
      assert.equal(available.length,2)
      await request('/orders',{method:'POST',token:customer.accessToken,body:{customerId:customer.account.customerId,items:available.map(p=>({productId:p.id,quantity:1}))}})
    } finally { await request('/auth/logout',{method:'POST',token:customer.accessToken}) }

    await signIn(page,demo.DEMO_CUSTOMER_EMAIL,demo.DEMO_CUSTOMER_PASSWORD)
    await page.getByRole('heading',{name:'Shop the catalog'}).waitFor()
    await page.locator('.catalog-card img').first().waitFor()
    await page.locator('.catalog-card img').first().evaluate(i=>i.decode())
    await capture(page,'catalog.png')
    await page.getByRole('link',{name:'My orders',exact:true}).click()
    await page.getByRole('button',{name:'View details',exact:true}).first().click()
    await page.locator('.order-detail').waitFor()
    await capture(page,'order.png')
    await context.close()
    await fs.writeFile(path.join(directory,'README.md'),`# StockFlow in action

Real application screenshots captured from a disposable Docker instance with synthetic portfolio data. No personal customer data or credentials are displayed.

## Inventory overview

![Inventory dashboard](overview.png)

## Business reporting

![Business reports with order and inventory analytics](reports.png)

## Customer storefront

![Customer product catalog](catalog.png)

## Customer order details

![Customer order details](order.png)

[Return to StockFlow README](../../README.md)
`)
  } finally { await browser.close() }
}
main().catch(e=>{console.error(e.message);process.exitCode=1})
