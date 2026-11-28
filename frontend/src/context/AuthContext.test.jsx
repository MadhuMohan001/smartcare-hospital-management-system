import { fireEvent, render, screen } from "@testing-library/react";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { AuthProvider, useAuth } from "./AuthContext";
import { authApi } from "../api/authApi";

vi.mock("../api/authApi", () => ({
  authApi: { login: vi.fn(), register: vi.fn() },
}));

function AuthProbe() {
  const { user, login, logout } = useAuth();
  return (
    <div>
      <span>{user?.fullName ?? "Signed out"}</span>
      <button onClick={() => void login({ email: "patient@example.com", password: "private" })}>Login</button>
      <button onClick={logout}>Logout</button>
    </div>
  );
}

function token() {
  return `header.${btoa(JSON.stringify({ exp: Math.floor(Date.now() / 1000) + 600 }))}.signature`;
}

describe("AuthContext", () => {
  beforeEach(() => {
    authApi.login.mockReset();
  });

  it("stores the token and safe user after login and clears it on logout", async () => {
    authApi.login.mockResolvedValue({
      accessToken: token(),
      user: { id: 8, fullName: "Jordan Lee", role: "ROLE_PATIENT" },
    });
    render(<AuthProvider><AuthProbe /></AuthProvider>);

    fireEvent.click(screen.getByRole("button", { name: "Login" }));
    expect(await screen.findByText("Jordan Lee")).toBeInTheDocument();
    expect(sessionStorage.getItem("smartcare.session")).toContain("accessToken");

    fireEvent.click(screen.getByRole("button", { name: "Logout" }));
    expect(screen.getByText("Signed out")).toBeInTheDocument();
    expect(sessionStorage.getItem("smartcare.session")).toBeNull();
  });
});
