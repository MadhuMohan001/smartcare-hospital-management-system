import { fireEvent, render, screen, waitFor } from "@testing-library/react";
import { beforeEach, describe, expect, it, vi } from "vitest";
import AdminPatientsPage from "./AdminPatientsPage";
import { patientApi } from "../../api/patientApi";

vi.mock("../../api/patientApi", () => ({
  patientApi: { getById: vi.fn(), updateById: vi.fn(), deactivate: vi.fn() },
}));

describe("AdminPatientsPage", () => {
  beforeEach(() => {
    patientApi.getById.mockResolvedValue({
      id: 7,
      fullName: "Taylor Patient",
      email: "taylor@example.com",
      dateOfBirth: "1992-06-03",
      gender: "female",
      address: "Old address",
      emergencyContact: "555-0123",
    });
    patientApi.updateById.mockResolvedValue({
      id: 7,
      fullName: "Taylor Patient",
      email: "taylor@example.com",
      address: "New address",
    });
  });

  it("looks up a patient by ID and updates only the supported profile fields", async () => {
    render(<AdminPatientsPage />);
    fireEvent.change(screen.getByLabelText("Patient ID"), { target: { value: "7" } });
    fireEvent.click(screen.getByRole("button", { name: "Find patient" }));

    expect(await screen.findByText("Patient #7 · taylor@example.com")).toBeInTheDocument();
    fireEvent.change(screen.getByLabelText("Address"), { target: { value: "New address" } });
    fireEvent.click(screen.getByRole("button", { name: "Update patient" }));

    await waitFor(() => expect(patientApi.updateById).toHaveBeenCalledWith(7, {
      dateOfBirth: "1992-06-03",
      gender: "female",
      address: "New address",
      emergencyContact: "555-0123",
    }));
    expect(await screen.findByText("Patient profile updated.")).toBeInTheDocument();
  });
});
