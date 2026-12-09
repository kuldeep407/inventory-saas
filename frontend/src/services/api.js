import axios from 'axios';

const api = axios.create({
  baseURL: import.meta.env.VITE_API_BASE_URL || '/api',
  headers: {
    'Content-Type': 'application/json',
  },
});

// Request interceptor: attach token
api.interceptors.request.use(
  (config) => {
    const token = localStorage.getItem('inventory_access_token');
    if (token) {
      config.headers['Authorization'] = `Bearer ${token}`;
    }
    return config;
  },
  (error) => Promise.reject(error)
);

// Response interceptor: handle 401
api.interceptors.response.use(
  (response) => response.data,
  async (error) => {
    const originalRequest = error.config;
    if (error.response?.status === 401 && !originalRequest._retry) {
      originalRequest._retry = true;
      const refreshToken = localStorage.getItem('inventory_refresh_token');
      if (refreshToken) {
        try {
          const res = await axios.post('/api/auth/refresh', { refreshToken });
          if (res.data?.success && res.data?.data?.accessToken) {
            const newToken = res.data.data.accessToken;
            localStorage.setItem('inventory_access_token', newToken);
            originalRequest.headers['Authorization'] = `Bearer ${newToken}`;
            return axios(originalRequest);
          }
        } catch (refreshErr) {
          localStorage.removeItem('inventory_access_token');
          localStorage.removeItem('inventory_refresh_token');
          localStorage.removeItem('inventory_user');
          localStorage.removeItem('inventory_company');
          window.location.href = '/login';
        }
      }
    }
    let message = error.response?.data?.message || error.message || 'An error occurred';
    if (error.response?.data instanceof Blob) {
      try {
        const text = await error.response.data.text();
        const parsed = JSON.parse(text);
        if (parsed?.message) message = parsed.message;
      } catch (e) {
        // Fallback to default message if blob is not JSON
      }
    }
    return Promise.reject(new Error(message));
  }
);

// Auth endpoints
export const authApi = {
  login: (data) => api.post('/auth/login', data),
  register: (data) => api.post('/auth/register', data),
  refreshToken: (data) => api.post('/auth/refresh', data),
  switchCompany: (companyId) => api.post(`/auth/switch-company/${companyId}`),
  me: () => api.get('/auth/me'),
};

// Products endpoints
export const productsApi = {
  getProducts: (params) => api.get('/products', { params }),
  getAllProducts: () => api.get('/products/all'),
  getProductById: (id) => api.get(`/products/${id}`),
  createProduct: (data) => api.post('/products', data),
  updateProduct: (id, data) => api.put(`/products/${id}`, data),
  deleteProduct: (id) => api.delete(`/products/${id}`),
};

// Categories endpoints
export const categoriesApi = {
  getCategories: (params) => api.get('/categories', { params }),
  getAllCategories: () => api.get('/categories/all'),
  getCategoryById: (id) => api.get(`/categories/${id}`),
  createCategory: (data) => api.post('/categories', data),
  updateCategory: (id, data) => api.put(`/categories/${id}`, data),
  deleteCategory: (id) => api.delete(`/categories/${id}`),
};

// Warehouses endpoints
export const warehousesApi = {
  getWarehouses: (params) => api.get('/warehouses', { params }),
  getAllWarehouses: () => api.get('/warehouses/all'),
  getWarehouseById: (id) => api.get(`/warehouses/${id}`),
  createWarehouse: (data) => api.post('/warehouses', data),
  updateWarehouse: (id, data) => api.put(`/warehouses/${id}`, data),
  deleteWarehouse: (id) => api.delete(`/warehouses/${id}`),
};

// Inventory & Ledger endpoints
export const inventoryApi = {
  getInventories: (params) => api.get('/inventory', { params }),
  getInventoryByProduct: (productId) => api.get(`/inventory/product/${productId}`),
  getMovements: (params) => api.get('/inventory/movements', { params }),
  getLowStock: () => api.get('/inventory/low-stock'),
  adjustStock: (data) => api.post('/inventory/adjust', data),
  transferStock: (data) => api.post('/inventory/transfer', data),
};

// Orders endpoints
export const ordersApi = {
  getOrders: (params) => api.get('/orders', { params }),
  getOrderById: (id) => api.get(`/orders/${id}`),
  createOrder: (data) => api.post('/orders', data),
  updateOrderStatus: (id, data) => api.patch(`/orders/${id}/status`, data),
  getPaymentDetails: (id, refresh = false) => api.get(`/orders/${id}/payment-details`, { params: { refresh } }),
  verifyPaymentStatus: (id, data = {}) => api.post(`/orders/${id}/verify-payment-status`, data),
  verifyPublicPaymentLink: (data) => api.post('/public/payments/verify-link', data),
  generatePaymentLink: (id, sendEmail = true, callbackUrl) => api.post(`/orders/${id}/payment-link`, { sendEmail, callbackUrl }),
  resendPaymentEmail: (id) => api.post(`/orders/${id}/resend-payment-email`),
  recordManualAdjustment: (id, data) => api.post(`/orders/${id}/payment-adjustment`, data),
};

// Purchase Orders endpoints
export const purchaseOrdersApi = {
  getPurchaseOrders: (params) => api.get('/purchase-orders', { params }),
  getPurchaseOrderById: (id) => api.get(`/purchase-orders/${id}`),
  createPurchaseOrder: (data) => api.post('/purchase-orders', data),
  submitForApproval: (id) => api.post(`/purchase-orders/${id}/submit`),
  approve: (id) => api.post(`/purchase-orders/${id}/approve`),
  reject: (id, reason) => api.post(`/purchase-orders/${id}/reject`, { reason }),
  cancel: (id) => api.post(`/purchase-orders/${id}/cancel`),
  updateStatus: (id, status, reason) => api.patch(`/purchase-orders/${id}/status`, { status, reason }),
  receiveItems: (id, data) => api.post(`/purchase-orders/${id}/receive`, data),
};

// Suppliers endpoints
export const suppliersApi = {
  getSuppliers: (params) => api.get('/suppliers', { params }),
  getAllSuppliers: () => api.get('/suppliers/all'),
  getSupplierById: (id) => api.get(`/suppliers/${id}`),
  createSupplier: (data) => api.post('/suppliers', data),
  updateSupplier: (id, data) => api.put(`/suppliers/${id}`, data),
  deleteSupplier: (id) => api.delete(`/suppliers/${id}`),
};

// Customers endpoints
export const customersApi = {
  getCustomers: (params) => api.get('/customers', { params }),
  getAllCustomers: () => api.get('/customers/all'),
  getCustomerById: (id) => api.get(`/customers/${id}`),
  createCustomer: (data) => api.post('/customers', data),
  updateCustomer: (id, data) => api.put(`/customers/${id}`, data),
  deleteCustomer: (id) => api.delete(`/customers/${id}`),
};

// Team & Employees
export const employeesApi = {
  getEmployees: () => api.get('/employees'),
  addEmployee: (data) => api.post('/employees', data),
  updateRole: (id, role) => api.patch(`/employees/${id}/role`, { role }),
  removeEmployee: (id) => api.delete(`/employees/${id}`),
};

// Notifications endpoints
export const notificationsApi = {
  getNotifications: (params) => api.get('/notifications', { params }),
  getUnreadCount: () => api.get('/notifications/unread-count'),
  markAllRead: () => api.post('/notifications/mark-all-read'),
  markRead: (id) => api.patch(`/notifications/${id}/read`),
};

// Audit logs endpoints
export const auditLogsApi = {
  getAuditLogs: (params) => api.get('/audit-logs', { params }),
};

// Analytics & Reports
export const analyticsApi = {
  getDashboardMetrics: (range = '6M') => api.get('/analytics/dashboard', { params: { range } }),
  downloadInventoryCsv: () => api.get('/analytics/reports/inventory-csv', { responseType: 'blob' }),
  downloadOrdersCsv: () => api.get('/analytics/reports/orders-csv', { responseType: 'blob' }),
};

// Grounded AI Assistant
export const aiApi = {
  query: (prompt) => api.post('/ai/query', { prompt }),
};

export default api;

