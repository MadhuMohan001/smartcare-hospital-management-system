import { fireEvent, render, screen, waitFor } from "@testing-library/react";
import { beforeEach, describe, expect, it, vi } from "vitest";
import AdminDoctorsPage from "./AdminDoctorsPage";
import { departmentApi } from "../../api/departmentApi";
import { doctorApi } from "../../api/doctorApi";

vi.mock("../../api/departmentApi", () => ({ departmentApi: { list: vi.fn() } }));
vi.mock("../../api/doctorApi", () => ({
  doctorApi: { list: vi.fn(), create: vi.fn(), update: vi.fn(), deactivate: vi.fn() },
}));

describe("AdminDoctorsPage", () => {
  beforeEach(() => {
    departmentApi.list.mockResolvedValue([{ id: 3, name: "Cardiology" }]);
    doctorApi.list.mockResolvedValue({ content: [], totalElements: 0 });
    doctorApi.create.mockResolvedValue({ id: 14, fullName: "Dr. Noor" });
  });

  it("creates a doctor account through the supported admin API", async () => {
    render(<AdminDoctorsPage />);
    await screen.findByRole("heading", { name: "Doctor accounts" });
    fireEvent.change(screen.getByLabelText("Full name"), { target: { value: "Dr. Noor" } });
    fireEvent.change(screen.getByLabelText("Email address"), { target: { value: "noor@example.com" } });
    fireEvent.change(screen.getByLabelText("Department"), { target: { value: "3" } });
    fireEvent.change(screen.getByLabelText("Specialization"), { target: { value: "Cardiology" } });
    fireEvent.change(screen.getByLabelText("Temporary password"), { target: { value: "temporary-password" } });
    fireEvent.click(screen.getByRole("button", { name: "Create doctor" }));

    await waitFor(() => expect(doctorApi.create).toHaveBeenCalledWith({
      profile: {
        fullName: "Dr. Noor",
        email: "noor@example.com",
        phoneNumber: null,
        departmentId: 3,
        specialization: "Cardiology",
        qualification: null,
        experienceYears: 0,
        consultationFee: 0,
        averageConsultationMinutes: 30,
      },
      initialPassword: "temporary-password",
    }));
    expect(await screen.findByText(/Doctor account created/)).toBeInTheDocument();
  });
});
