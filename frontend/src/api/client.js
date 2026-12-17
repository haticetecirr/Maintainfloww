import axios from 'axios';
import { clearSession, getToken } from '../auth/session';

// One Axios instance for the whole app (SDD Section 2.4):
// adds the JWT to every request and sends the user to Login on HTTP 401.
const client = axios.create({ baseURL: '/api' });

client.interceptors.request.use((config) => {
  const token = getToken();
  if (token) {
    config.headers.Authorization = `Bearer ${token}`;
  }
  return config;
});

client.interceptors.response.use(
  (response) => response,
  (error) => {
    const isLoginRequest = error.config?.url?.includes('/auth/login');
    if (error.response?.status === 401 && !isLoginRequest) {
      clearSession();
      window.location.assign('/login');
    }
    return Promise.reject(error);
  },
);

export default client;
