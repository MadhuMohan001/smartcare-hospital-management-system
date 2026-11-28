import axiosInstance, { unwrapResponse } from "./axiosInstance";

export const doctorApi = {
  async list(params = {}) {
    return unwrapResponse(await axiosInstance.get("/doctors", { params }));
  },
  async search(params = {}) {
    return unwrapResponse(await axiosInstance.get("/doctors/search", { params }));
  },
  async getById(id) {
    return unwrapResponse(await axiosInstance.get(`/doctors/${id}`));
  },
  async getMe() {
    return unwrapResponse(await axiosInstance.get("/doctors/me"));
  },
  async updateMe(payload) {
    return unwrapResponse(await axiosInstance.put("/doctors/me", payload));
  },
  async create(payload) {
    return unwrapResponse(await axiosInstance.post("/doctors", payload));
  },
  async update(id, payload) {
    return unwrapResponse(await axiosInstance.put(`/doctors/${id}`, payload));
  },
  async deactivate(id) {
    return axiosInstance.delete(`/doctors/${id}`);
  },
  async getSchedules(id) {
    return unwrapResponse(await axiosInstance.get(`/doctors/${id}/schedules`));
  },
  async getSlots(id, date) {
    return unwrapResponse(await axiosInstance.get(`/doctors/${id}/slots`, { params: { date } }));
  },
  async createSchedule(id, payload) {
    return unwrapResponse(await axiosInstance.post(`/doctors/${id}/schedules`, payload));
  },
  async updateSchedule(scheduleId, payload) {
    return unwrapResponse(await axiosInstance.put(`/schedules/${scheduleId}`, payload));
  },
  async deactivateSchedule(scheduleId) {
    return axiosInstance.delete(`/schedules/${scheduleId}`);
  },
};
