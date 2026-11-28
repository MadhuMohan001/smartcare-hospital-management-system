import { render, screen } from "@testing-library/react";
import { MemoryRouter } from "react-router-dom";
import { beforeEach, describe, expect, it, vi } from "vitest";
import PatientDashboardPage from "./PatientDashboardPage";
import { appointmentApi } from "../../api/appointmentApi";
import { patientApi } from "../../api/patientApi";
import { queueApi } from "../../api/queueApi";

vi.mock("../../api/appointmentApi", () => ({ appointmentApi: { getMine: vi.fn() } }));
vi.mock("../../api/patientApi", () => ({ patientApi: { getMe: vi.fn() } }));
vi.mock("../../api/queueApi", () => ({ queueApi: { getMine: vi.fn() } }));

describe("PatientDashboardPage", () => {
  beforeEach(() => {
    patientApi.getMe.mockResolvedValue({ fullName: "Morgan Patient" });
    appointmentApi.getMine.mockResolvedValue({
      content: [{ id: 19, appointmentDate: "2099-04-04", startTime: "10:00:00", endTime: "10:30:00", status: "BOOKED" }],
    });
    queueApi.getMine.mockResolvedValue([]);
  });

  it("renders the patient's overview and upcoming visit from backend data", async () => {
    render(<MemoryRouter><PatientDashboardPage /></MemoryRouter>);
    expect(await screen.findByText("Good day, Morgan")).toBeInTheDocument();
    expect(screen.getByText("Appointment #19")).toBeInTheDocument();
    expect(screen.getByText("Book an appointment")).toBeInTheDocument();
  });
});
