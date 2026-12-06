import React, { createContext, useContext, useState, useEffect } from 'react';
import { authApi } from '../services/api';

const AuthContext = createContext(null);

export const AuthProvider = ({ children }) => {
  const [user, setUser] = useState(() => {
    const saved = localStorage.getItem('inventory_user');
    return saved ? JSON.parse(saved) : null;
  });

  const [company, setCompany] = useState(() => {
    const saved = localStorage.getItem('inventory_company');
    return saved ? JSON.parse(saved) : null;
  });

  const [availableCompanies, setAvailableCompanies] = useState(() => {
    const saved = localStorage.getItem('inventory_available_companies');
    return saved ? JSON.parse(saved) : [];
  });

  const [isLoading, setIsLoading] = useState(true);

  useEffect(() => {
    const token = localStorage.getItem('inventory_access_token');
    if (token) {
      authApi.me()
        .then((res) => {
          if (res?.data) {
            setUser(res.data);
            localStorage.setItem('inventory_user', JSON.stringify(res.data));
          }
        })
        .catch(() => {
          // Token invalid, clear session
          logout();
        })
        .finally(() => setIsLoading(false));
    } else {
      setIsLoading(false);
    }
  }, []);

  const handleAuthSuccess = (data) => {
    localStorage.setItem('inventory_access_token', data.accessToken);
    localStorage.setItem('inventory_refresh_token', data.refreshToken);
    localStorage.setItem('inventory_user', JSON.stringify(data.user));
    localStorage.setItem('inventory_company', JSON.stringify(data.company));
    localStorage.setItem('inventory_available_companies', JSON.stringify(data.availableCompanies || []));

    setUser(data.user);
    setCompany(data.company);
    setAvailableCompanies(data.availableCompanies || []);
  };

  const login = async (email, password) => {
    const res = await authApi.login({ email, password });
    if (res?.data) {
      handleAuthSuccess(res.data);
      return res.data;
    }
    throw new Error(res?.message || 'Login failed');
  };

  const register = async (formData) => {
    const res = await authApi.register(formData);
    if (res?.data) {
      handleAuthSuccess(res.data);
      return res.data;
    }
    throw new Error(res?.message || 'Registration failed');
  };

  const switchCompany = async (companyId) => {
    const res = await authApi.switchCompany(companyId);
    if (res?.data) {
      handleAuthSuccess(res.data);
      return res.data;
    }
    throw new Error(res?.message || 'Failed to switch organization');
  };

  const logout = () => {
    localStorage.removeItem('inventory_access_token');
    localStorage.removeItem('inventory_refresh_token');
    localStorage.removeItem('inventory_user');
    localStorage.removeItem('inventory_company');
    localStorage.removeItem('inventory_available_companies');
    setUser(null);
    setCompany(null);
    setAvailableCompanies([]);
  };

  return (
    <AuthContext.Provider
      value={{
        user,
        company,
        availableCompanies,
        isAuthenticated: !!user,
        isLoading,
        login,
        register,
        switchCompany,
        logout,
      }}
    >
      {children}
    </AuthContext.Provider>
  );
};

export const useAuth = () => {
  const context = useContext(AuthContext);
  if (!context) {
    throw new Error('useAuth must be used within an AuthProvider');
  }
  return context;
};

