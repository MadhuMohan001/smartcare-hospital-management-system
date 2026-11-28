import axiosInstance, { unwrapResponse } from "./axiosInstance";

export const departmentApi = {
  async list() {
    return unwrapResponse(await axiosInstance.get("/departments"));
  },
  async getById(id) {
    return unwrapResponse(await axiosInstance.get(`/departments/${id}`));
  },
  async getDoctors(id, params = {}) {
    return unwrapResponse(await axiosInstance.get(`/departments/${id}/doctors`, { params }));
  },
  async create(payload) {
    return unwrapResponse(await axiosInstance.post("/departments", payload));
  },
  async update(id, payload) {
    return unwrapResponse(await axiosInstance.put(`/departments/${id}`, payload));
  },
  async deactivate(id) {
    return axiosInstance.delete(`/departments/${id}`);
  },
};
