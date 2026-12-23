// Requires the running local stack, a seeded synthetic entity and Chrome.
const {chromium}=require('../frontend/node_modules/@playwright/test');
const fs=require('node:fs');
const path=require('node:path');
const assert=require('node:assert/strict');
const env=Object.fromEntries(fs.readFileSync(path.join(__dirname,'../.env'),'utf8').split('\n')
  .filter(l=>l&&!l.startsWith('#')).map(l=>{const i=l.indexOf('=');return[l.slice(0,i),l.slice(i+1)];}));
(async()=>{
 const browser=await chromium.launch({headless:true,channel:'chrome'});
 try{
  const page=await browser.newPage({viewport:{width:1440,height:900}});
  page.setDefaultTimeout(20000);
  await page.goto('http://127.0.0.1:5173/dashboard');
  await page.getByRole('button',{name:'Sign in with local identity provider'}).click();
  await page.locator('#username').fill('demo.operator');
  await page.locator('#password').fill(env.DEV_USER_PASSWORD);await page.locator('#kc-login').click();
  await page.getByRole('heading',{name:'Overview',exact:true,level:1}).waitFor();
  await page.getByRole('button',{name:'Invoices',exact:true}).click();
  await page.getByRole('button',{name:'Create invoice',exact:true}).click();
  const source='DASHBOARD-E2E-'+Date.now();
  await page.getByLabel('Source number',{exact:true}).fill(source);
  await page.getByLabel('Branch',{exact:true}).selectOption({index:1});
  await page.getByLabel('Customer',{exact:true}).selectOption({index:1});
  await page.getByLabel('Description',{exact:true}).fill('Synthetic dashboard item');
  await page.getByLabel('Unit price',{exact:true}).fill('100');
  await page.getByRole('button',{name:'Save',exact:true}).click();
  await page.getByRole('button',{name:'PDF preview'}).waitFor();
  const download=page.waitForEvent('download');await page.getByRole('button',{name:'PDF preview'}).click();
  assert.equal((await download).suggestedFilename(),'invoice-preview.pdf');
  await page.getByLabel('Search source number').fill(source);
  await page.getByRole('button',{name:'View',exact:true}).first().click();
  await page.getByRole('cell',{name:source,exact:true}).waitFor();
  await page.getByRole('button',{name:'Integrations',exact:true}).click();
  await page.getByText('External submissions',{exact:true}).waitFor();
  await page.getByRole('button',{name:'Audit log',exact:true}).click();
  await page.getByRole('heading',{name:'Audit log',level:1}).waitFor();
  await page.setViewportSize({width:390,height:844});
  await page.getByRole('button',{name:'العربية',exact:true}).click();
  assert.equal(await page.locator('html').getAttribute('dir'),'rtl');
  await page.getByRole('button',{name:'الإعدادات',exact:true}).click();
  await page.getByRole('heading',{name:'الإعدادات',level:1}).waitFor();
  await page.getByRole('button',{name:'تغيير المظهر'}).click();
  assert(await page.locator('.enterprise.dark').count());
  assert(!(await page.evaluate(()=>document.documentElement.scrollWidth>window.innerWidth)));
  await page.getByRole('button',{name:'تسجيل الخروج'}).click();
  console.log('Phase 6 browser checks passed.');
 }finally{await browser.close();}
})().catch(e=>{console.error(e.message);process.exit(1);});
