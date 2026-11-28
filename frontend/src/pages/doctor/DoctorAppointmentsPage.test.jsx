import { render, screen } from "@testing-library/react";
import { beforeEach, describe, expect, it, vi } from "vitest";
import DoctorAppointmentsPage from "./DoctorAppointmentsPage";
import { appointmentApi } from "../../api/appointmentApi";
import { doctorApi } from "../../api/doctorApi";

vi.mock("../../api/appointmentApi", () => ({ appointmentApi: { getForDoctor: vi.fn() } }));
vi.mock("../../api/doctorApi", () => ({ doctorApi: { getMe: vi.fn() } }));

describe("DoctorAppointmentsPage", () => {
  beforeEach(() => {
    doctorApi.getMe.mockResolvedValue({ id: 14 });
    appointmentApi.getForDoctor.mockResolvedValue({
      content: [{
        id: 61,
        appointmentDate: "2099-04-04",
        startTime: "10:00:00",
        endTime: "10:30:00",
        status: "BOOKED",
      }],
    });
  });

  it("loads the signed-in doctor's appointments without patient details", async () => {
    render(<DoctorAppointmentsPage />);

    expect(await screen.findByText("#61")).toBeInTheDocument();
    expect(screen.getByText(/Patient details are not shown here/)).toBeInTheDocument();
    expect(appointmentApi.getForDoctor).toHaveBeenCalledWith(
      14,
      expect.objectContaining({ page: 0, size: 100 }),
    );
  });
});
