import React from 'react';
import ReactDOM from 'react-dom/client';
import App from './App';
import './shared/styles/tokens.css';
import './styles.css';
import './shared/ui/clinical.css';
import './features/styles/modules.css';

try {
  const savedTheme = window.localStorage.getItem('medgrid.theme');
  document.documentElement.dataset.theme =
    savedTheme || (window.matchMedia('(prefers-color-scheme: dark)').matches ? 'dark' : 'light');
} catch {
  document.documentElement.dataset.theme = 'light';
}

ReactDOM.createRoot(document.getElementById('root')).render(
  <React.StrictMode>
    <App />
  </React.StrictMode>,
);
