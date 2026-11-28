import axiosInstance, { unwrapResponse } from "./axiosInstance";

export const queueApi = {
  async checkIn(appointmentId) {
    return unwrapResponse(await axiosInstance.post("/queue/check-in", { appointmentId }));
  },
  async getMine(date) {
    return unwrapResponse(await axiosInstance.get("/queue/my", { params: date ? { date } : {} }));
  },
  async getForDoctor(doctorId, date) {
    return unwrapResponse(await axiosInstance.get(`/queue/${doctorId}`, { params: date ? { date } : {} }));
  },
  async getMyPosition(doctorId, date) {
    return unwrapResponse(await axiosInstance.get(`/queue/${doctorId}/position`, { params: date ? { date } : {} }));
  },
  async getNext(doctorId, date) {
    return unwrapResponse(await axiosInstance.get(`/queue/${doctorId}/next`, { params: date ? { date } : {} }));
  },
  async callNext(doctorId) {
    return unwrapResponse(await axiosInstance.post(`/queue/${doctorId}/call-next`));
  },
  async call(id) {
    return unwrapResponse(await axiosInstance.put(`/queue/${id}/call`));
  },
  async start(id) {
    return unwrapResponse(await axiosInstance.put(`/queue/${id}/start`));
  },
  async complete(id) {
    return unwrapResponse(await axiosInstance.put(`/queue/${id}/complete`));
  },
  async cancel(id) {
    return unwrapResponse(await axiosInstance.put(`/queue/${id}/cancel`));
  },
  async updatePriority(id, priority) {
    return unwrapResponse(await axiosInstance.put(`/queue/${id}/priority`, { priority }));
  },
};
