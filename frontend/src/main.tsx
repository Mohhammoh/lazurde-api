import React from 'react';
import ReactDOM from 'react-dom/client';
import App from './App';
import Workspace from './Workspace';
import Dashboard from './Dashboard';
import './styles.css';
ReactDOM.createRoot(document.getElementById('root')!).render(<React.StrictMode>{location.pathname === '/dashboard' ? <Dashboard /> : location.pathname === '/workspace' ? <Workspace /> : <App />}</React.StrictMode>);
