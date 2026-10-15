import { CompareProvider } from './context/CompareContext';
import React from 'react';
import { createRoot } from 'react-dom/client';
import { BrowserRouter } from 'react-router-dom';
import { AuthProvider } from './context/AuthContext';
import { CartProvider } from './context/CartContext';
import App from './App';
import './style.css';
import './product-detail.css';
import './ai-trends.css';
import './theme-warm.css';
import './mega-catalog.css';
import './home-redesign.css';
import './musicstore-enhancements.css';
import './musicstore-order-ux.css';
import './operations-upgrade.css';
import './account-compare-upgrade.css';
import './predeploy-ux-upgrade.css';
createRoot(document.getElementById('root')).render(<React.StrictMode>
  <BrowserRouter>
    <AuthProvider>
      <CartProvider>
        <CompareProvider>
          <App />
        </CompareProvider>
      </CartProvider>
    </AuthProvider>
  </BrowserRouter>
</React.StrictMode>);
