import { render, screen } from "@testing-library/react";
import { MemoryRouter } from "react-router-dom";
import { beforeEach, describe, expect, it, vi } from "vitest";
import PatientQueuePage from "./PatientQueuePage";
import { appointmentApi } from "../../api/appointmentApi";
import { queueApi } from "../../api/queueApi";

vi.mock("../../api/appointmentApi", () => ({ appointmentApi: { getMine: vi.fn() } }));
vi.mock("../../api/queueApi", () => ({ queueApi: { getMine: vi.fn(), checkIn: vi.fn() } }));
vi.mock("../../hooks/useQueueUpdates", () => ({ useQueueUpdates: () => "connected" }));

describe("PatientQueuePage", () => {
  beforeEach(() => {
    appointmentApi.getMine.mockResolvedValue({ content: [] });
    queueApi.getMine.mockResolvedValue([{
      id: 43, queueNumber: 5, queueDate: "2026-01-20", position: 2,
      status: "WAITING", priority: 0, checkedInAt: null,
    }]);
  });

  it("renders only the queue fields returned for the authenticated patient", async () => {
    render(<MemoryRouter><PatientQueuePage /></MemoryRouter>);
    expect(await screen.findByText("#5")).toBeInTheDocument();
    expect(screen.getByText("Waiting")).toBeInTheDocument();
    expect(screen.getByText("#2")).toBeInTheDocument();
    expect(screen.getByText("Live updates: connected")).toBeInTheDocument();
  });
});
