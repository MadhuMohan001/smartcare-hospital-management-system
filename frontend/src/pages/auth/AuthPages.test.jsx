import { fireEvent, render, screen, waitFor } from "@testing-library/react";
import { MemoryRouter } from "react-router-dom";
import { beforeEach, describe, expect, it, vi } from "vitest";
import LoginPage from "./LoginPage";
import RegisterPage from "./RegisterPage";
import { useAuth } from "../../context/AuthContext";

vi.mock("../../context/AuthContext", () => ({ useAuth: vi.fn() }));

describe("authentication forms", () => {
  const login = vi.fn();
  const register = vi.fn();

  beforeEach(() => {
    login.mockReset();
    register.mockReset();
    useAuth.mockReturnValue({ login, register });
  });

  it("requires login credentials and submits the entered email and password", async () => {
    login.mockResolvedValue({ role: "ROLE_PATIENT" });
    render(<MemoryRouter><LoginPage /></MemoryRouter>);
    const email = screen.getByLabelText("Email address");
    const password = screen.getByLabelText("Password");

    expect(email).toBeRequired();
    expect(password).toBeRequired();
    fireEvent.change(email, { target: { value: "patient@example.com" } });
    fireEvent.change(password, { target: { value: "example-password" } });
    fireEvent.click(screen.getByRole("button", { name: "Sign in" }));

    await waitFor(() => expect(login).toHaveBeenCalledWith({
      email: "patient@example.com",
      password: "example-password",
    }));
  });

  it("shows a safe message when login is rejected", async () => {
    login.mockRejectedValue({
      response: { data: { message: "Invalid email or password." } },
    });
    render(<MemoryRouter><LoginPage /></MemoryRouter>);
    fireEvent.change(screen.getByLabelText("Email address"), { target: { value: "patient@example.com" } });
    fireEvent.change(screen.getByLabelText("Password"), { target: { value: "wrong-password" } });
    fireEvent.click(screen.getByRole("button", { name: "Sign in" }));

    expect(await screen.findByText("Invalid email or password.")).toBeInTheDocument();
  });

  it("requires patient registration fields and offers no role selection", async () => {
    register.mockResolvedValue({ id: 2 });
    render(<MemoryRouter><RegisterPage /></MemoryRouter>);
    expect(screen.getByLabelText("Full name")).toBeRequired();
    expect(screen.getByLabelText("Email address")).toBeRequired();
    expect(screen.getByLabelText("Password")).toBeRequired();
    expect(screen.queryByLabelText(/role/i)).not.toBeInTheDocument();

    fireEvent.change(screen.getByLabelText("Full name"), { target: { value: "Taylor Patient" } });
    fireEvent.change(screen.getByLabelText("Email address"), { target: { value: "taylor@example.com" } });
    fireEvent.change(screen.getByLabelText("Password"), { target: { value: "a-password" } });
    fireEvent.click(screen.getByRole("button", { name: "Create patient account" }));

    await waitFor(() => expect(register).toHaveBeenCalledWith({
      fullName: "Taylor Patient",
      email: "taylor@example.com",
      password: "a-password",
      phoneNumber: null,
    }));
  });
});
