import { fireEvent, render, screen, waitFor } from "@testing-library/react";
import { MemoryRouter } from "react-router-dom";
import { beforeEach, describe, expect, it, vi } from "vitest";
import PatientAppointmentsPage from "./PatientAppointmentsPage";
import { appointmentApi } from "../../api/appointmentApi";

vi.mock("../../api/appointmentApi", () => ({ appointmentApi: { getMine: vi.fn(), cancel: vi.fn() } }));

describe("PatientAppointmentsPage", () => {
  beforeEach(() => {
    appointmentApi.getMine.mockResolvedValue({
      content: [{
        id: 10, doctorId: 2, appointmentDate: "2099-01-15", startTime: "09:00:00",
        endTime: "09:30:00", status: "BOOKED",
      }],
    });
    appointmentApi.cancel.mockResolvedValue({ id: 10, status: "CANCELLED" });
    vi.spyOn(window, "confirm").mockReturnValue(true);
  });

  it("asks for confirmation before cancellation and shows the updated status", async () => {
    render(<MemoryRouter><PatientAppointmentsPage /></MemoryRouter>);
    fireEvent.click(await screen.findByRole("button", { name: "Cancel" }));

    await waitFor(() => expect(appointmentApi.cancel).toHaveBeenCalledWith(10));
    expect(window.confirm).toHaveBeenCalled();
    expect(await screen.findByText("Cancelled")).toBeInTheDocument();
  });
});
