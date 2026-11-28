import { fireEvent, render, screen, waitFor } from "@testing-library/react";
import { beforeEach, describe, expect, it, vi } from "vitest";
import AdminDepartmentsPage from "./AdminDepartmentsPage";
import { departmentApi } from "../../api/departmentApi";

vi.mock("../../api/departmentApi", () => ({
  departmentApi: { list: vi.fn(), create: vi.fn(), update: vi.fn(), deactivate: vi.fn() },
}));

describe("AdminDepartmentsPage", () => {
  let departments;

  beforeEach(() => {
    departments = [];
    departmentApi.list.mockImplementation(async () => departments);
    departmentApi.create.mockImplementation(async (values) => {
      const created = { id: 3, ...values };
      departments = [created];
      return created;
    });
  });

  it("creates a department and refreshes the active department list", async () => {
    render(<AdminDepartmentsPage />);
    fireEvent.change(screen.getByLabelText("Name"), { target: { value: "Cardiology" } });
    fireEvent.change(screen.getByLabelText("Description"), { target: { value: "Heart care" } });
    fireEvent.click(screen.getByRole("button", { name: "Create department" }));

    await waitFor(() => expect(departmentApi.create).toHaveBeenCalledWith({
      name: "Cardiology",
      description: "Heart care",
    }));
    expect(await screen.findByText("Department created.")).toBeInTheDocument();
    expect(await screen.findByText("Cardiology")).toBeInTheDocument();
    expect(departmentApi.list).toHaveBeenCalledTimes(2);
  });
});
