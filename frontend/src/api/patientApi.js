import axiosInstance, { unwrapResponse } from "./axiosInstance";

export const patientApi = {
  async getMe() {
    return unwrapResponse(await axiosInstance.get("/patients/me"));
  },
  async updateMe(profile) {
    return unwrapResponse(await axiosInstance.put("/patients/me", profile));
  },
  async getById(patientId) {
    return unwrapResponse(await axiosInstance.get(`/patients/${patientId}`));
  },
  async updateById(patientId, profile) {
    return unwrapResponse(await axiosInstance.put(`/patients/${patientId}`, profile));
  },
  async deactivate(patientId) {
    return axiosInstance.delete(`/patients/${patientId}`);
  },
};
