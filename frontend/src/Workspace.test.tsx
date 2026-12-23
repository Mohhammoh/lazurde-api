import {render,screen,fireEvent} from '@testing-library/react';
import {test,expect,vi,beforeEach} from 'vitest';
import Workspace from './Workspace';
import {initializeIdentity,signIn,api} from './auth';
vi.mock('./auth',()=>({identity:{authenticated:false},initializeIdentity:vi.fn(),signIn:vi.fn(),signOut:vi.fn(),api:vi.fn()}));
beforeEach(()=>vi.resetAllMocks());
test('offers local sign-in without inventing a user session',async()=>{
  vi.mocked(initializeIdentity).mockResolvedValue(false);
  vi.mocked(signIn).mockResolvedValue();
  render(<Workspace/>);
  fireEvent.click(await screen.findByRole('button',{name:'Sign in with local identity provider'}));
  expect(signIn).toHaveBeenCalledOnce();
  expect(api).not.toHaveBeenCalled();
});
test('renders the server-provided scope and scoped master data',async()=>{
  vi.mocked(initializeIdentity).mockResolvedValue(true);
  vi.mocked(api).mockImplementation(async(path)=>{
    if(path==='/me')return {displayName:'Synthetic Auditor',platformAdmin:false,entities:[{id:'a',name:'Synthetic A',country:'SA'}]};
    return {items:[]};
  });
  render(<Workspace/>);
  expect(await screen.findByText('Synthetic Auditor')).toBeInTheDocument();
  expect(screen.queryByRole('button',{name:'Prepare synthetic test data'})).not.toBeInTheDocument();
  expect(screen.getByRole('option',{name:'Synthetic A · SA'})).toBeInTheDocument();
});
