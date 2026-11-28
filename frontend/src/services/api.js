import axios from 'axios';

const API_BASE_URL =
  import.meta.env.VITE_API_BASE_URL !== undefined
    ? import.meta.env.VITE_API_BASE_URL
    : 'http://localhost:8090';

const api = axios.create({
  baseURL: API_BASE_URL,
  headers: {
    'Content-Type': 'application/json'
  }
});

// Request interceptor to attach JWT token
api.interceptors.request.use(
  (config) => {
    const token = localStorage.getItem('token');
    if (token) {
      config.headers['Authorization'] = `Bearer ${token}`;
    }
    return config;
  },
  (error) => Promise.reject(error)
);

// Response interceptor for consistent error handling
api.interceptors.response.use(
  (response) => response,
  (error) => {
    let errorMessage = 'An unexpected error occurred';
    if (error.response && error.response.data) {
      if (typeof error.response.data.message === 'string') {
        errorMessage = error.response.data.message;
      } else if (typeof error.response.data.message === 'object') {
        errorMessage = Object.values(error.response.data.message).join(', ');
      } else if (error.response.data.error) {
        errorMessage = error.response.data.error;
      }
    } else if (error.message) {
      errorMessage = error.message;
    }
    error.customMessage = errorMessage;
    return Promise.reject(error);
  }
);

// API Endpoints
export const authAPI = {
  register: (data) => api.post('/api/users/register', data),
  login: (data) => api.post('/api/users/login', data),
  getUser: (id) => api.get(`/api/users/${id}`),
  forgotPassword: (email) => api.post('/api/auth/forgot-password', { email }),
  resetPassword: (data) => api.post('/api/auth/reset-password', data)
};

export const propertyAPI = {
  getAll: (search) => api.get('/api/properties', { params: search ? { search } : {} }),
  getById: (id) => api.get(`/api/properties/${id}`),
  create: (data) => api.post('/api/properties', data),
  update: (id, data) => api.put(`/api/properties/${id}`, data),
  delete: (id) => api.delete(`/api/properties/${id}`)
};

export const roomAPI = {
  getAll: () => api.get('/api/rooms'),
  getById: (id) => api.get(`/api/rooms/${id}`),
  getByProperty: (propertyId) => api.get(`/api/rooms/property/${propertyId}`),
  getAvailable: () => api.get('/api/rooms/available'),
  create: (data) => api.post('/api/rooms', data),
  update: (id, data) => api.put(`/api/rooms/${id}`, data),
  updateAvailability: (id, status) => api.put(`/api/rooms/${id}/availability`, null, { params: { status } }),
  delete: (id) => api.delete(`/api/rooms/${id}`)
};

export const bookingAPI = {
  create: (data) => api.post('/api/bookings', data),
  pay: (id, data = {}) => api.post(`/api/bookings/${id}/pay`, data),
  getById: (id) => api.get(`/api/bookings/${id}`),
  getByUser: (userId) => api.get(`/api/bookings/user/${userId}`),
  getAll: () => api.get('/api/bookings'),
  cancel: (id) => api.put(`/api/bookings/${id}/cancel`)
};

export const notificationAPI = {
  getByUser: (userId) => api.get(`/api/notifications/user/${userId}`),
  markAsRead: (id) => api.put(`/api/notifications/${id}/read`)
};

export const aiAPI = {
  chat: (data) => api.post('/api/ai/chat', data),
  compare: (data) => api.post('/api/ai/compare', data),
  status: () => api.get('/api/ai/status')
};

export default api;
