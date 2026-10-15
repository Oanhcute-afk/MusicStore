import { createContext, useContext, useEffect, useState } from 'react';
import { api } from '../api';
import { useAuth } from './AuthContext';
const Context = createContext(null);
export function CartProvider({
  children
}) {
  const [items, setItems] = useState([]),
    {
      user
    } = useAuth();
  async function reload() {
    try {
      const r = await api.get('/cart');
      setItems(r.data);
    } catch {
      setItems([]);
    }
  }
  useEffect(() => {
    reload();
  }, [user?.id]);
  async function add(variantId, quantity = 1) {
    const r = await api.post('/cart', {
      variantId,
      quantity
    });
    setItems(r.data);
  }
  async function qty(id, quantity) {
    const r = await api.put(`/cart/${id}`, {
      quantity
    });
    setItems(r.data);
  }
  async function remove(id) {
    await api.delete(`/cart/${id}`);
    await reload();
  }
  return <Context.Provider
    value={{
      items,
      add,
      qty,
      remove,
      reload,
      count: items.reduce((a, x) => a + x.quantity, 0)
    }}
  >
    {children}
  </Context.Provider>;
}
export const useCart = () => useContext(Context);
