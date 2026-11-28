import { useState } from "react";
import { NavLink, Outlet } from "react-router-dom";
import { useAuth } from "../../context/AuthContext";

const navigation = {
  ROLE_PATIENT: [
    ["Dashboard", "/patient/dashboard", "⌂"],
    ["My profile", "/patient/profile", "○"],
    ["Find a doctor", "/patient/doctors", "＋"],
    ["Appointments", "/patient/appointments", "▤"],
    ["My queue", "/patient/queue", "◷"],
  ],
  ROLE_DOCTOR: [
    ["Dashboard", "/doctor/dashboard", "⌂"],
    ["My profile", "/doctor/profile", "○"],
    ["Appointments", "/doctor/appointments", "▤"],
    ["Daily queue", "/doctor/queue", "◷"],
    ["My schedule", "/doctor/schedule", "◫"],
  ],
  ROLE_ADMIN: [
    ["Dashboard", "/admin/dashboard", "⌂"],
    ["Patients", "/admin/patients", "○"],
    ["Doctors", "/admin/doctors", "＋"],
    ["Departments", "/admin/departments", "▦"],
    ["Appointments", "/admin/appointments", "▤"],
    ["Queues", "/admin/queues", "◷"],
  ],
};

function roleLabel(role) {
  return role?.replace("ROLE_", "").toLowerCase().replace(/^\w/, (letter) => letter.toUpperCase()) ?? "User";
}

export default function DashboardLayout() {
  const { user, logout } = useAuth();
  const [menuOpen, setMenuOpen] = useState(false);
  const links = navigation[user?.role] ?? [];

  return (
    <div className="app-shell">
      <aside className={`sidebar ${menuOpen ? "sidebar-open" : ""}`}>
        <NavLink className="brand" to="/" onClick={() => setMenuOpen(false)}>
          <span className="brand-mark">S</span>
          <span>SmartCare<small>CARE, CONNECTED</small></span>
        </NavLink>
        <p className="nav-section-label">WORKSPACE</p>
        <nav className="side-nav" aria-label="Main navigation">
          {links.map(([label, path, icon]) => (
            <NavLink
              key={path}
              to={path}
              className={({ isActive }) => `nav-link ${isActive ? "nav-link-active" : ""}`}
              onClick={() => setMenuOpen(false)}
            >
              <span className="nav-icon" aria-hidden="true">{icon}</span>{label}
            </NavLink>
          ))}
        </nav>
        <div className="sidebar-note">
          <span className="pulse-dot" />
          <span>Care that keeps moving</span>
        </div>
      </aside>

      <div className="main-column">
        <header className="topbar">
          <button
            aria-label="Toggle navigation"
            className="mobile-menu-button"
            onClick={() => setMenuOpen((open) => !open)}
            type="button"
          >
            ☰
          </button>
          <div className="topbar-spacer" />
          <div className="user-chip">
            <span className="avatar">{user?.fullName?.slice(0, 1)?.toUpperCase() ?? "U"}</span>
            <span className="user-details"><strong>{user?.fullName}</strong><small>{roleLabel(user?.role)}</small></span>
          </div>
          <button className="button button-quiet logout-button" onClick={logout} type="button">Log out</button>
        </header>
        <main className="main-content"><Outlet /></main>
      </div>
      {menuOpen && <button className="sidebar-scrim" aria-label="Close navigation" onClick={() => setMenuOpen(false)} type="button" />}
    </div>
  );
}
