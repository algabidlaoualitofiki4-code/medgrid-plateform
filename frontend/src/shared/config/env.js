const env = import.meta.env || {};

export const API_BASE_URL = String(env.VITE_API_BASE_URL || '/api/v1').replace(/\/+$/, '');
export const SIMULATOR_BASE_URL = String(env.VITE_SIMULATOR_BASE_URL || '').replace(/\/+$/, '');
export const USE_MOCKS = env.VITE_USE_MOCKS === 'true';
export const API_TIMEOUT_MS = Math.max(1000, Number(env.VITE_API_TIMEOUT_MS) || 8000);
