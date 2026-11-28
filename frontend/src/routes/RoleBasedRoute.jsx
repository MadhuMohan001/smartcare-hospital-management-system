import { Navigate, Outlet } from "react-router-dom";
import { useAuth } from "../context/AuthContext";

export function homeForRole(role) {
  if (role === "ROLE_PATIENT") return "/patient/dashboard";
  if (role === "ROLE_DOCTOR") return "/doctor/dashboard";
  if (role === "ROLE_ADMIN") return "/admin/dashboard";
  return "/login";
}

export default function RoleBasedRoute({ roles }) {
  const { user } = useAuth();
  return roles.includes(user?.role)
    ? <Outlet />
    : <Navigate to={homeForRole(user?.role)} replace />;
}
