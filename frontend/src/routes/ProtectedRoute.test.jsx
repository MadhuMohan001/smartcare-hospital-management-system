import { render, screen } from "@testing-library/react";
import { MemoryRouter, Route, Routes } from "react-router-dom";
import { describe, expect, it } from "vitest";
import { AuthProvider } from "../context/AuthContext";
import { saveSession } from "../utils/session";
import ProtectedRoute from "./ProtectedRoute";
import RoleBasedRoute from "./RoleBasedRoute";

function renderRoutes() {
  return render(
    <MemoryRouter initialEntries={["/patient-only"]}>
      <AuthProvider>
        <Routes>
          <Route path="/login" element={<p>Login screen</p>} />
          <Route path="/patient/dashboard" element={<p>Patient home</p>} />
          <Route path="/doctor/dashboard" element={<p>Doctor home</p>} />
          <Route element={<ProtectedRoute />}>
            <Route element={<RoleBasedRoute roles={["ROLE_PATIENT"]} />}>
              <Route path="/patient-only" element={<p>Patient-only screen</p>} />
            </Route>
          </Route>
        </Routes>
      </AuthProvider>
    </MemoryRouter>,
  );
}

function makeSession(role) {
  const payload = btoa(JSON.stringify({ exp: Math.floor(Date.now() / 1000) + 600 }));
  saveSession({
    accessToken: `header.${payload}.signature`,
    user: { fullName: "Test User", role },
  });
}

describe("route protection", () => {
  it("redirects unauthenticated visitors to login", () => {
    renderRoutes();
    expect(screen.getByText("Login screen")).toBeInTheDocument();
  });

  it("redirects authenticated users away from routes for another role", () => {
    makeSession("ROLE_DOCTOR");
    renderRoutes();
    expect(screen.getByText("Doctor home")).toBeInTheDocument();
  });

  it("allows an authenticated user with the required role", () => {
    makeSession("ROLE_PATIENT");
    renderRoutes();
    expect(screen.getByText("Patient-only screen")).toBeInTheDocument();
  });
});
