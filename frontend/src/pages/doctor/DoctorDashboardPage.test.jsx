import { render, screen } from "@testing-library/react";
import { MemoryRouter } from "react-router-dom";
import { beforeEach, describe, expect, it, vi } from "vitest";
import DoctorDashboardPage from "./DoctorDashboardPage";
import { appointmentApi } from "../../api/appointmentApi";
import { doctorApi } from "../../api/doctorApi";
import { queueApi } from "../../api/queueApi";

vi.mock("../../api/appointmentApi", () => ({ appointmentApi: { getForDoctor: vi.fn() } }));
vi.mock("../../api/doctorApi", () => ({ doctorApi: { getMe: vi.fn() } }));
vi.mock("../../api/queueApi", () => ({ queueApi: { getForDoctor: vi.fn() } }));

describe("DoctorDashboardPage", () => {
  beforeEach(() => {
    doctorApi.getMe.mockResolvedValue({
      id: 14,
      fullName: "Dr. Avery Chen",
      specialization: "Cardiology",
    });
    appointmentApi.getForDoctor.mockResolvedValue({
      content: [{ id: 61, startTime: "10:00:00", endTime: "10:30:00", status: "BOOKED" }],
    });
    queueApi.getForDoctor.mockResolvedValue([
      { id: 41, queueNumber: 6, status: "WAITING" },
    ]);
  });

  it("shows assigned appointment and active queue totals", async () => {
    render(<MemoryRouter><DoctorDashboardPage /></MemoryRouter>);

    expect(await screen.findByRole("heading", { name: "Welcome, Dr. Avery Chen" })).toBeInTheDocument();
    expect(screen.getByText("Visit #61")).toBeInTheDocument();
    expect(screen.getByText("Cardiology")).toBeInTheDocument();
    expect(appointmentApi.getForDoctor).toHaveBeenCalledWith(
      14,
      expect.objectContaining({ page: 0, size: 50 }),
    );
    expect(queueApi.getForDoctor).toHaveBeenCalledWith(14, expect.any(String));
  });
});
