import { fireEvent, render, screen, waitFor } from "@testing-library/react";
import { MemoryRouter, Route, Routes } from "react-router-dom";
import { beforeEach, describe, expect, it, vi } from "vitest";
import PatientDoctorDetailsPage from "./PatientDoctorDetailsPage";
import { appointmentApi } from "../../api/appointmentApi";
import { doctorApi } from "../../api/doctorApi";

vi.mock("../../api/appointmentApi", () => ({ appointmentApi: { book: vi.fn() } }));
vi.mock("../../api/doctorApi", () => ({
  doctorApi: { getById: vi.fn(), getSchedules: vi.fn(), getSlots: vi.fn() },
}));

describe("PatientDoctorDetailsPage", () => {
  beforeEach(() => {
    doctorApi.getById.mockResolvedValue({
      id: 12, fullName: "Dr. Avery Chen", specialization: "Cardiology", consultationFee: 80,
      experienceYears: 9, qualification: "MD",
    });
    doctorApi.getSchedules.mockResolvedValue([]);
    doctorApi.getSlots.mockResolvedValue([{ startTime: "10:00:00", endTime: "10:30:00" }]);
    appointmentApi.book.mockResolvedValue({
      id: 31, appointmentDate: new Date().toISOString().slice(0, 10), startTime: "10:00:00",
    });
  });

  it("books the selected backend slot once and displays confirmation", async () => {
    render(
      <MemoryRouter initialEntries={["/patient/doctors/12"]}>
        <Routes><Route path="/patient/doctors/:doctorId" element={<PatientDoctorDetailsPage />} /></Routes>
      </MemoryRouter>,
    );
    fireEvent.click(await screen.findByRole("button", { name: /10:00/ }));
    fireEvent.click(screen.getByRole("button", { name: "Confirm appointment" }));

    await waitFor(() => expect(appointmentApi.book).toHaveBeenCalledWith(expect.objectContaining({
      doctorId: 12,
      startTime: "10:00:00",
    })));
    expect(await screen.findByText(/Appointment #31 is booked/)).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Confirm appointment" })).toBeDisabled();
  });
});
