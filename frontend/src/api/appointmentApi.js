import axiosInstance, { unwrapResponse } from "./axiosInstance";

export const appointmentApi = {
  async book(payload) {
    return unwrapResponse(await axiosInstance.post("/appointments", payload));
  },
  async getMine(params = {}) {
    return unwrapResponse(await axiosInstance.get("/appointments/my", { params }));
  },
  async getForDoctor(doctorId, params = {}) {
    return unwrapResponse(await axiosInstance.get(`/appointments/doctor/${doctorId}`, { params }));
  },
  async getAll(params = {}) {
    return unwrapResponse(await axiosInstance.get("/appointments", { params }));
  },
  async getById(id) {
    return unwrapResponse(await axiosInstance.get(`/appointments/${id}`));
  },
  async cancel(id) {
    return unwrapResponse(await axiosInstance.put(`/appointments/${id}/cancel`));
  },
  async updateStatus(id, status) {
    return unwrapResponse(await axiosInstance.put(`/appointments/${id}/status`, { status }));
  },
};
