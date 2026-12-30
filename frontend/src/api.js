const API_BASE_URL = import.meta.env?.VITE_API_URL || 'http://localhost:5000/api';

const PUBLIC_AUTH_ENDPOINTS = [
  '/auth/login',
  '/auth/register',
  '/auth/forgot-password',
  '/auth/verify-reset-token',
  '/auth/reset-password',
  '/auth/google',
  '/auth/google/url'
];

function isPublicAuthEndpoint(endpoint) {
  return PUBLIC_AUTH_ENDPOINTS.includes(endpoint.split('?')[0]);
}

function handleExpiredSession(response, token, endpoint) {
  if (response.status !== 401 || !token || isPublicAuthEndpoint(endpoint)
      || localStorage.getItem('internlog_token') !== token) return;
  localStorage.removeItem('internlog_token');
  if (window.location.pathname !== '/login') {
    window.location.assign('/login');
  }
}

/**
 * Helper to make authenticated JSON API requests to the InternLog backend
 */
export async function apiRequest(endpoint, options = {}) {
  const token = localStorage.getItem('internlog_token');

  const headers = {
    'Content-Type': 'application/json',
    ...((token && !isPublicAuthEndpoint(endpoint)) ? { Authorization: `Bearer ${token}` } : {}),
    ...(options.headers || {})
  };

  const response = await fetch(`${API_BASE_URL}${endpoint}`, {
    ...options,
    headers
  });

  handleExpiredSession(response, token, endpoint);
  const data = await response.json().catch(() => ({
    success: false,
    message: 'Unexpected server response.'
  }));

  if (!response.ok) {
    const error = new Error(data.message || `Request failed with status ${response.status}`);
    error.status = response.status;
    throw error;
  }

  return data;
}

/**
 * Downloads a binary endpoint (for example a PDF) using the stored session token.
 * The server's Content-Disposition filename wins; the fallback keeps browsers safe.
 */
export async function downloadFile(endpoint, fallbackName) {
  const token = localStorage.getItem('internlog_token');
  const response = await fetch(`${API_BASE_URL}${endpoint}`, {
    headers: token ? { Authorization: `Bearer ${token}` } : {}
  });

  if (!response.ok) {
    handleExpiredSession(response, token, endpoint);
    const data = await response.json().catch(() => ({}));
    throw new Error(data.message || `Download failed with status ${response.status}`);
  }

  const blob = await response.blob();
  const disposition = response.headers.get('Content-Disposition') || '';
  const match = /filename="?([^";]+)"?/.exec(disposition);
  const filename = match?.[1] || fallbackName;
  const url = URL.createObjectURL(blob);
  const anchor = document.createElement('a');
  anchor.href = url;
  anchor.download = filename;
  document.body.appendChild(anchor);
  anchor.click();
  anchor.remove();
  URL.revokeObjectURL(url);
}
