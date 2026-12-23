import {render,screen,fireEvent} from '@testing-library/react';
import {test,expect,vi,beforeEach} from 'vitest';
import Dashboard from './Dashboard';
import {initializeIdentity,api} from './auth';
vi.mock('./auth',()=>({initializeIdentity:vi.fn(),signIn:vi.fn(),signOut:vi.fn(),api:vi.fn(),downloadFile:vi.fn()}));
beforeEach(()=>{vi.resetAllMocks();document.documentElement.dir='ltr';});
test('offers sign-in before loading entity data',async()=>{
  vi.mocked(initializeIdentity).mockResolvedValue(false);
  render(<Dashboard/>);
  expect(await screen.findByRole('button',{name:'Sign in with local identity provider'})).toBeInTheDocument();
  expect(api).not.toHaveBeenCalled();
});
test('navigates scoped views and switches to Arabic RTL',async()=>{
  vi.mocked(initializeIdentity).mockResolvedValue(true);
  vi.mocked(api).mockImplementation(async(path)=>{
    if(path==='/me')return {displayName:'Synthetic Operator',platformAdmin:false,entities:[{id:'a',organizationId:'o',code:'A',name:'Synthetic A',country:'SA'}]} as never;
    if(path.endsWith('/preferences'))return {language:'en',theme:'light',timezone:'Asia/Riyadh'} as never;
    if(path.endsWith('/dashboard'))return {invoiceCount:0,totals:[]} as never;
    return {items:[],total:0,page:0,size:20} as never;
  });
  render(<Dashboard/>);
  expect(await screen.findByText('Synthetic Operator')).toBeInTheDocument();
  fireEvent.click(screen.getByRole('button',{name:'Invoices'}));
  expect(await screen.findByRole('button',{name:'Create invoice'})).toBeInTheDocument();
  expect(api).toHaveBeenCalledWith('/legal-entities/a/invoices?page=0&size=20');
  fireEvent.click(screen.getByRole('button',{name:'العربية'}));
  expect(document.documentElement.dir).toBe('rtl');
  expect(screen.getByRole('heading',{name:'الفواتير',level:1})).toBeInTheDocument();
});

test('editing only a customer name preserves its tax identifier',async()=>{
  vi.mocked(initializeIdentity).mockResolvedValue(true);
  vi.mocked(api).mockImplementation(async(path)=>{
    if(path==='/me')return {displayName:'Operator',platformAdmin:false,entities:[{id:'a',organizationId:'o',code:'A',name:'Demo',country:'SA'}]} as never;
    if(path.endsWith('/preferences'))return {language:'en',theme:'light',timezone:'Asia/Riyadh'} as never;
    if(path.endsWith('/dashboard'))return {invoiceCount:0,totals:[]} as never;
    if(path.includes('/customers?'))return {items:[{id:'c',name:'Customer',externalCode:'CODE',taxIdentifier:'TEST-TAX'}],total:1} as never;
    return {items:[],total:0} as never;
  });
  render(<Dashboard/>);
  fireEvent.click(await screen.findByRole('button',{name:'Entities & branches'}));
  fireEvent.click(await screen.findByRole('button',{name:'View'}));
  expect(screen.getByLabelText('Tax identifier')).toHaveValue('TEST-TAX');
  fireEvent.change(screen.getByLabelText('Name'),{target:{value:'Updated'}});
  fireEvent.click(screen.getByRole('button',{name:'Save'}));
  expect(api).toHaveBeenCalledWith('/legal-entities/a/customers/c','PUT',{externalCode:'CODE',name:'Updated',taxIdentifier:'TEST-TAX'});
});
