import { createContext, useContext, useEffect, useMemo, useState } from 'react';
import { api, errorText, guestToken } from '../api';
const AuthContext = createContext(null);
export function AuthProvider({
                                 children
                             }) {
    const [user, setUser] = useState(null),
        [loading, setLoading] = useState(true);
    useEffect(() => {
        if (localStorage.getItem('musicstore_jwt')) api.get('/auth/me').then(r => setUser(r.data)).catch(() => {
            localStorage.removeItem('musicstore_jwt');
        }).finally(() => setLoading(false)); else setLoading(false);
    }, []);
    useEffect(() => {
        const expire = () => setUser(null);
        window.addEventListener('musicstore:session-expired', expire);
        return () => window.removeEventListener('musicstore:session-expired', expire);
    }, []);
    async function login(username, password) {
        const {
            data
        } = await api.post('/auth/login', {
            username,
            password
        });
        localStorage.setItem('musicstore_jwt', data.token);
        setUser(data.user);
        try {
            await api.post('/cart/merge', {}, {
                headers: {
                    'X-Guest-Token': guestToken()
                }
            });
        } catch (e) {
            console.warn('Merge cart:', errorText(e));
        }
        return data.user;
    }
    function logout() {
        localStorage.removeItem('musicstore_jwt');
        setUser(null);
    }
    const value = useMemo(() => ({
        user,
        loading,
        login,
        logout,
        refresh: () => api.get('/auth/me').then(r => setUser(r.data))
    }), [user, loading]);
    return <AuthContext.Provider value={value}>
        {children}
    </AuthContext.Provider>;
}
export const useAuth = () => useContext(AuthContext);
