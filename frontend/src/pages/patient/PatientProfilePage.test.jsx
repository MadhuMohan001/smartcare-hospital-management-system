import { fireEvent, render, screen, waitFor } from "@testing-library/react";
import { beforeEach, describe, expect, it, vi } from "vitest";
import PatientProfilePage from "./PatientProfilePage";
import { patientApi } from "../../api/patientApi";

vi.mock("../../api/patientApi", () => ({
  patientApi: { getMe: vi.fn(), updateMe: vi.fn() },
}));

describe("PatientProfilePage", () => {
  beforeEach(() => {
    patientApi.getMe.mockResolvedValue({
      id: 8,
      fullName: "Morgan Patient",
      email: "morgan@example.com",
      phoneNumber: "555-0101",
      dateOfBirth: "1990-04-12",
      gender: "female",
      address: "Old address",
      emergencyContact: "555-0199",
    });
    patientApi.updateMe.mockResolvedValue({
      id: 8,
      fullName: "Morgan Patient",
      email: "morgan@example.com",
      address: "New address",
    });
  });

  it("loads the patient profile, submits edits, and confirms the update", async () => {
    render(<PatientProfilePage />);

    expect(await screen.findByRole("heading", { name: "Morgan Patient" })).toBeInTheDocument();
    fireEvent.change(screen.getByLabelText("Address"), { target: { value: "New address" } });
    fireEvent.click(screen.getByRole("button", { name: "Save profile" }));

    await waitFor(() => expect(patientApi.updateMe).toHaveBeenCalledWith({
      dateOfBirth: "1990-04-12",
      gender: "female",
      address: "New address",
      emergencyContact: "555-0199",
    }));
    expect(await screen.findByText("Your profile has been updated.")).toBeInTheDocument();
  });
});
