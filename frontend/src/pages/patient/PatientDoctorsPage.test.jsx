import { fireEvent, render, screen, waitFor } from "@testing-library/react";
import { MemoryRouter } from "react-router-dom";
import { beforeEach, describe, expect, it, vi } from "vitest";
import PatientDoctorsPage from "./PatientDoctorsPage";
import { departmentApi } from "../../api/departmentApi";
import { doctorApi } from "../../api/doctorApi";

vi.mock("../../api/departmentApi", () => ({ departmentApi: { list: vi.fn() } }));
vi.mock("../../api/doctorApi", () => ({ doctorApi: { search: vi.fn() } }));

describe("PatientDoctorsPage", () => {
  beforeEach(() => {
    departmentApi.list.mockResolvedValue([{ id: 3, name: "Cardiology" }]);
    doctorApi.search.mockResolvedValue({
      content: [{
        id: 14,
        fullName: "Dr. Avery Chen",
        specialization: "Cardiology",
        departmentId: 3,
        consultationFee: 80,
      }],
    });
  });

  it("filters doctors using the backend search contract", async () => {
    render(<MemoryRouter><PatientDoctorsPage /></MemoryRouter>);
    expect(await screen.findByText("Dr. Avery Chen")).toBeInTheDocument();

    fireEvent.change(screen.getByLabelText("Doctor or specialty"), { target: { value: "Avery" } });
    fireEvent.change(screen.getByLabelText("Department"), { target: { value: "3" } });
    fireEvent.click(screen.getByRole("button", { name: "Search doctors" }));

    await waitFor(() => expect(doctorApi.search).toHaveBeenLastCalledWith({
      name: "Avery",
      departmentId: "3",
      page: 0,
      size: 50,
      sort: "id,asc",
    }));
    expect(screen.getByRole("link", { name: /View availability/ })).toHaveAttribute(
      "href",
      "/patient/doctors/14",
    );
  });
});
