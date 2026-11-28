import { fireEvent, render, screen } from "@testing-library/react";
import { beforeEach, describe, expect, it, vi } from "vitest";
import DoctorQueuePage from "./DoctorQueuePage";
import { doctorApi } from "../../api/doctorApi";
import { queueApi } from "../../api/queueApi";

vi.mock("../../api/doctorApi", () => ({ doctorApi: { getMe: vi.fn() } }));
vi.mock("../../api/queueApi", () => ({
  queueApi: {
    getForDoctor: vi.fn(),
    callNext: vi.fn(),
    start: vi.fn(),
    complete: vi.fn(),
  },
}));
vi.mock("../../hooks/useQueueUpdates", () => ({ useQueueUpdates: () => "connected" }));

function entry(status) {
  return { id: 41, queueNumber: 6, position: 1, status, priority: 0 };
}

describe("DoctorQueuePage", () => {
  let queue;

  beforeEach(() => {
    queue = [entry("WAITING")];
    doctorApi.getMe.mockResolvedValue({ id: 14, fullName: "Dr. Avery Chen" });
    queueApi.getForDoctor.mockImplementation(async () => queue);
    queueApi.callNext.mockImplementation(async () => { queue = [entry("CALLED")]; });
    queueApi.start.mockImplementation(async () => { queue = [entry("IN_PROGRESS")]; });
    queueApi.complete.mockImplementation(async () => { queue = []; });
  });

  it("advances a waiting patient through call, start, and completion actions", async () => {
    render(<DoctorQueuePage />);

    expect(await screen.findByText("#6")).toBeInTheDocument();
    expect(screen.getByText("Live updates: connected")).toBeInTheDocument();
    fireEvent.click(screen.getByRole("button", { name: "Call next patient" }));
    expect(await screen.findByRole("button", { name: "Start consultation" })).toBeInTheDocument();
    expect(queueApi.callNext).toHaveBeenCalledWith(14);

    fireEvent.click(screen.getByRole("button", { name: "Start consultation" }));
    expect(await screen.findByRole("button", { name: "Complete" })).toBeInTheDocument();
    expect(queueApi.start).toHaveBeenCalledWith(41);

    fireEvent.click(screen.getByRole("button", { name: "Complete" }));
    expect(await screen.findByText("No active queue entries for this date.")).toBeInTheDocument();
    expect(queueApi.complete).toHaveBeenCalledWith(41);
  });
});
