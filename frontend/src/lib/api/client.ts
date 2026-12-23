import axios, { type AxiosError } from 'axios';
import { getAccessToken } from './tokenStore';
import { parseApiError } from './errors';

function normalizeApiBaseUrl(raw?: string): string {
  const cleaned = (raw?.trim() || 'http://localhost:8080/api/v1').replace(/\/+$/, '');
  return cleaned.endsWith('/api/v1') ? cleaned : `${cleaned}/api/v1`;
}

const API_BASE_URL = normalizeApiBaseUrl(import.meta.env.VITE_API_BASE_URL);

type AuthCallback = () => void;

let onUnauthorizedCallback: AuthCallback | null = null;
let handlingUnauthorized = false;

export function registerUnauthorizedHandler(handler: AuthCallback): () => void {
  onUnauthorizedCallback = handler;
  return () => {
    if (onUnauthorizedCallback === handler) {
      onUnauthorizedCallback = null;
    }
  };
}

export const apiClient = axios.create({
  baseURL: API_BASE_URL,
  headers: {
    'Content-Type': 'application/json',
  },
  timeout: 15_000,
});

apiClient.interceptors.request.use((config) => {
  const token = getAccessToken();
  if (token) {
    config.headers.Authorization = `Bearer ${token}`;
  }
  return config;
});

apiClient.interceptors.response.use(
  (response) => response,
  (error: AxiosError) => {
    const status = error.response?.status;
    const requestUrl = error.config?.url ?? '';
    const isAuthEndpoint =
      requestUrl.includes('/auth/login') || requestUrl.includes('/auth/register');

    // Handle 401 separately from 403 and guard against redirect loops.
    if (status === 401 && !isAuthEndpoint && !handlingUnauthorized) {
      handlingUnauthorized = true;
      try {
        onUnauthorizedCallback?.();
      } finally {
        setTimeout(() => {
          handlingUnauthorized = false;
        }, 500);
      }
    }

    return Promise.reject(parseApiError(error));
  },
);

export function getApiBaseUrl(): string {
  return API_BASE_URL;
}
