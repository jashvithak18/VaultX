import React, { createContext, useState, useEffect } from 'react';
import type { ReactNode } from 'react';
import type { User, AuthResponseData, ApiResponseEnvelope } from '../types/auth';
import { api } from '../services/api';

interface AuthContextType {
  user: User | null;
  loading: boolean;
  login: (email: LoginPayload) => Promise<void>;
  register: (payload: RegisterPayload) => Promise<void>;
  logout: () => Promise<void>;
  isAuthenticated: boolean;
}

export type LoginPayload = Pick<User, 'email'> & { password: string };
export type RegisterPayload = Omit<User, 'id' | 'roles'> & { password: string };

export const AuthContext = createContext<AuthContextType | undefined>(undefined);

export const AuthProvider: React.FC<{ children: ReactNode }> = ({ children }) => {
  const [user, setUser] = useState<User | null>(null);
  const [loading, setLoading] = useState<boolean>(true);

  const fetchProfile = async () => {
    try {
      const response = await api.get<ApiResponseEnvelope<User>>('/auth/me');
      setUser(response.data.data);
    } catch (error) {
      console.error('Failed to retrieve user profile:', error);
      handleSessionClear();
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    const token = localStorage.getItem('vaultx_access_token');
    if (token) {
      fetchProfile();
    } else {
      setLoading(false);
    }

    // Listener for interceptor expiration events
    const handleAuthExpired = () => {
      handleSessionClear();
    };

    window.addEventListener('vaultx_auth_expired', handleAuthExpired);
    return () => {
      window.removeEventListener('vaultx_auth_expired', handleAuthExpired);
    };
  }, []);

  const handleSessionClear = () => {
    localStorage.removeItem('vaultx_access_token');
    localStorage.removeItem('vaultx_refresh_token');
    setUser(null);
  };

  const login = async (payload: LoginPayload) => {
    setLoading(true);
    try {
      const response = await api.post<ApiResponseEnvelope<AuthResponseData>>('/auth/login', payload);
      const { accessToken, refreshToken, email, firstName, lastName, roles } = response.data.data;

      localStorage.setItem('vaultx_access_token', accessToken);
      localStorage.setItem('vaultx_refresh_token', refreshToken);

      // Populate user immediately from response (and optionally refresh profile)
      setUser({ id: '', email, firstName, lastName, roles });
      await fetchProfile(); // Ensure fresh server status
    } catch (error) {
      setLoading(false);
      throw error;
    }
  };

  const register = async (payload: RegisterPayload) => {
    setLoading(true);
    try {
      await api.post<ApiResponseEnvelope<User>>('/auth/register', payload);
    } finally {
      setLoading(false);
    }
  };

  const logout = async () => {
    const refreshToken = localStorage.getItem('vaultx_refresh_token');
    if (refreshToken) {
      try {
        await api.post('/auth/logout', { refreshToken });
      } catch (err) {
        console.warn('Logout request failed:', err);
      }
    }
    handleSessionClear();
  };

  const value: AuthContextType = {
    user,
    loading,
    login,
    register,
    logout,
    isAuthenticated: !!user,
  };

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
};
