import Keycloak from 'keycloak-js';
export const identity = new Keycloak({
  url: 'https://lazurde-einvoice-demo-keycloak.onrender.com',
  realm: 'lazurde-dev',
  clientId: 'lazurde-dashboard'
});
let initialization: Promise<boolean> | undefined;
const redirect=()=>location.origin+(location.pathname==='/dashboard'?'/dashboard':'/workspace');
export function initializeIdentity() {
  initialization ??= identity.init({onLoad:sessionStorage.getItem('lazurde-login')?'check-sso':undefined,pkceMethod:'S256',checkLoginIframe:false,redirectUri:redirect()});
  return initialization;
}
export async function signIn(){await initializeIdentity();sessionStorage.setItem('lazurde-login','1');await identity.login({redirectUri:redirect()});}
export async function signOut(){sessionStorage.removeItem('lazurde-login');await identity.logout({redirectUri:redirect()});}
export async function downloadFile(path:string,filename:string){
  if(!identity.authenticated)throw new Error('Sign in to continue.');
  await identity.updateToken(30);
  const response=await fetch('/api/v1'+path,{headers:{Authorization:`Bearer ${identity.token}`}});
  if(!response.ok)throw new Error(`Download unavailable (${response.status})`);
  const url=URL.createObjectURL(await response.blob());
  const link=document.createElement('a');link.href=url;link.download=filename;link.click();
  setTimeout(()=>URL.revokeObjectURL(url),1000);
}
export async function openFile(path:string){
  const tab=window.open('about:blank','_blank');
  if(!tab)throw new Error('Allow pop-ups to open the receipt preview.');
  try{
    if(!identity.authenticated)throw new Error('Sign in to continue.');
    await identity.updateToken(30);
    const response=await fetch('/api/v1'+path,{headers:{Authorization:`Bearer ${identity.token}`}});
    if(!response.ok)throw new Error(`Receipt preview unavailable (${response.status})`);
    const url=URL.createObjectURL(await response.blob());
    tab.location.href=url;
    setTimeout(()=>URL.revokeObjectURL(url),60000);
  }catch(error){tab.close();throw error;}
}
export async function api<T>(path:string,method='GET',body?:unknown,headers?:Record<string,string>):Promise<T>{
  if(!identity.authenticated)throw new Error('Sign in to continue.');
  await identity.updateToken(30);
  const response=await fetch('/api/v1'+path,{method,headers:{Authorization:`Bearer ${identity.token}`,...(body?{'Content-Type':'application/json'}:{}),...headers},body:body?JSON.stringify(body):undefined});
  if(!response.ok){const error=await response.json().catch(()=>({}));throw new Error(error.detail||error.message||`Request failed (${response.status})`);}
  return response.status===204?undefined as T:response.json() as Promise<T>;
}
