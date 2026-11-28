import axios from "axios";
import { clearSession, SESSION_EXPIRED_EVENT, SESSION_STORAGE_KEY } from "../utils/session";

export const API_BASE_URL = import.meta.env.VITE_API_BASE_URL || "http://localhost:8080/api";

const axiosInstance = axios.create({
  baseURL: API_BASE_URL.replace(/\/+$/, ""),
  headers: {
    Accept: "application/json",
    "Content-Type": "application/json",
  },
});

axiosInstance.interceptors.request.use((config) => {
  const stored = sessionStorage.getItem(SESSION_STORAGE_KEY);
  if (stored) {
    try {
      const { accessToken } = JSON.parse(stored);
      if (accessToken) config.headers.Authorization = `Bearer ${accessToken}`;
    } catch {
      clearSession();
    }
  }
  return config;
});

axiosInstance.interceptors.response.use(
  (response) => response,
  (error) => {
    if (error.response?.status === 401) {
      clearSession();
      window.dispatchEvent(new Event(SESSION_EXPIRED_EVENT));
    }
    return Promise.reject(error);
  },
);

export function unwrapResponse(response) {
  return response?.data?.data;
}

export default axiosInstance;
