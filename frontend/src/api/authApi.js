import axiosInstance, { unwrapResponse } from "./axiosInstance";

export const authApi = {
  async login(credentials) {
    return unwrapResponse(await axiosInstance.post("/auth/login", credentials));
  },
  async register(details) {
    return unwrapResponse(await axiosInstance.post("/auth/register", details));
  },
};
