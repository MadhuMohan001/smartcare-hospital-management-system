import { render, screen } from "@testing-library/react";
import { MemoryRouter } from "react-router-dom";
import { beforeEach, describe, expect, it, vi } from "vitest";
import AdminDashboardPage from "./AdminDashboardPage";
import { appointmentApi } from "../../api/appointmentApi";
import { departmentApi } from "../../api/departmentApi";
import { doctorApi } from "../../api/doctorApi";

vi.mock("../../api/appointmentApi", () => ({ appointmentApi: { getAll: vi.fn() } }));
vi.mock("../../api/departmentApi", () => ({ departmentApi: { list: vi.fn() } }));
vi.mock("../../api/doctorApi", () => ({ doctorApi: { list: vi.fn() } }));

describe("AdminDashboardPage", () => {
  beforeEach(() => {
    departmentApi.list.mockResolvedValue([{ id: 1 }, { id: 2 }]);
    doctorApi.list.mockResolvedValue({ content: [], totalElements: 7 });
    appointmentApi.getAll.mockResolvedValue({ content: [], totalElements: 12 });
  });

  it("renders operational totals from supported admin APIs", async () => {
    render(<MemoryRouter><AdminDashboardPage /></MemoryRouter>);

    expect(await screen.findByText("Operational workspaces")).toBeInTheDocument();
    expect(screen.getByText("7")).toBeInTheDocument();
    expect(screen.getByText("12")).toBeInTheDocument();
    expect(doctorApi.list).toHaveBeenCalled();
    expect(appointmentApi.getAll).toHaveBeenCalled();
  });
});
