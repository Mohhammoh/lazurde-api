import { render, screen, fireEvent } from '@testing-library/react';
import { afterEach, expect, test, vi } from 'vitest';
import App from './App';
afterEach(() => vi.unstubAllGlobals());
test('shows live service state without claiming regulatory validation', async () => {
  vi.stubGlobal('fetch', vi.fn().mockResolvedValue({ok:true,json:async()=>({environment:'DEVELOPMENT',regulatoryStatus:'NOT_VALIDATED',submissionsEnabled:false})}));
  render(<App/>);
  expect(await screen.findByText('Backend connected')).toBeInTheDocument();
  expect(screen.getByText('Synthetic planning data · Regulatory submissions disabled')).toBeInTheDocument();
  fireEvent.click(screen.getByRole('button',{name:'العربية'}));
  expect(document.documentElement.dir).toBe('rtl');
  expect(screen.getByRole('heading',{name:'نظرة عامة على المنصة'})).toBeInTheDocument();
  fireEvent.click(screen.getByRole('button',{name:'تغيير المظهر'}));
  expect(document.querySelector('.app')).toHaveClass('dark');
});
test('failed backend displays unavailable rather than fabricated success',async()=>{
  vi.stubGlobal('fetch',vi.fn().mockRejectedValue(new Error('network')));
  render(<App/>);
  expect(await screen.findByText('Backend unavailable')).toBeInTheDocument();
  expect(screen.getByRole('button',{name:'Retry connection'})).toBeInTheDocument();
});
