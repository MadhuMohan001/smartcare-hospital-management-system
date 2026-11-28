import { Navigate, Route, Routes } from "react-router-dom";
import DashboardLayout from "../components/layout/DashboardLayout";
import { useAuth } from "../context/AuthContext";
import LoginPage from "../pages/auth/LoginPage";
import RegisterPage from "../pages/auth/RegisterPage";
import AdminAppointmentsPage from "../pages/admin/AdminAppointmentsPage";
import AdminDashboardPage from "../pages/admin/AdminDashboardPage";
import AdminDepartmentsPage from "../pages/admin/AdminDepartmentsPage";
import AdminDoctorsPage from "../pages/admin/AdminDoctorsPage";
import AdminPatientsPage from "../pages/admin/AdminPatientsPage";
import AdminQueuesPage from "../pages/admin/AdminQueuesPage";
import PatientAppointmentsPage from "../pages/appointments/PatientAppointmentsPage";
import PatientDoctorDetailsPage from "../pages/appointments/PatientDoctorDetailsPage";
import DoctorAppointmentsPage from "../pages/doctor/DoctorAppointmentsPage";
import DoctorDashboardPage from "../pages/doctor/DoctorDashboardPage";
import DoctorProfilePage from "../pages/doctor/DoctorProfilePage";
import DoctorQueuePage from "../pages/doctor/DoctorQueuePage";
import DoctorSchedulePage from "../pages/doctor/DoctorSchedulePage";
import PatientDashboardPage from "../pages/patient/PatientDashboardPage";
import PatientDoctorsPage from "../pages/patient/PatientDoctorsPage";
import PatientProfilePage from "../pages/patient/PatientProfilePage";
import PatientQueuePage from "../pages/patient/PatientQueuePage";
import ProtectedRoute from "./ProtectedRoute";
import RoleBasedRoute, { homeForRole } from "./RoleBasedRoute";

function HomeRedirect() {
  const { user, isAuthenticated } = useAuth();
  return <Navigate to={isAuthenticated ? homeForRole(user?.role) : "/login"} replace />;
}

function PublicOnlyRoute({ children }) {
  const { user, isAuthenticated } = useAuth();
  return isAuthenticated ? <Navigate to={homeForRole(user?.role)} replace /> : children;
}

function RoleRoutes({ role, children }) {
  return (
    <Route element={<RoleBasedRoute roles={[role]} />}>
      <Route element={<DashboardLayout />}>{children}</Route>
    </Route>
  );
}

export default function AppRouter() {
  return (
    <Routes>
      <Route path="/" element={<HomeRedirect />} />
      <Route path="/login" element={<PublicOnlyRoute><LoginPage /></PublicOnlyRoute>} />
      <Route path="/register" element={<PublicOnlyRoute><RegisterPage /></PublicOnlyRoute>} />
      <Route element={<ProtectedRoute />}>
        {RoleRoutes("ROLE_PATIENT", <>
          <Route path="/patient/dashboard" element={<PatientDashboardPage />} />
          <Route path="/patient/profile" element={<PatientProfilePage />} />
          <Route path="/patient/doctors" element={<PatientDoctorsPage />} />
          <Route path="/patient/doctors/:doctorId" element={<PatientDoctorDetailsPage />} />
          <Route path="/patient/appointments" element={<PatientAppointmentsPage />} />
          <Route path="/patient/queue" element={<PatientQueuePage />} />
        </>)}
        {RoleRoutes("ROLE_DOCTOR", <>
          <Route path="/doctor/dashboard" element={<DoctorDashboardPage />} />
          <Route path="/doctor/profile" element={<DoctorProfilePage />} />
          <Route path="/doctor/appointments" element={<DoctorAppointmentsPage />} />
          <Route path="/doctor/queue" element={<DoctorQueuePage />} />
          <Route path="/doctor/schedule" element={<DoctorSchedulePage />} />
        </>)}
        {RoleRoutes("ROLE_ADMIN", <>
          <Route path="/admin/dashboard" element={<AdminDashboardPage />} />
          <Route path="/admin/patients" element={<AdminPatientsPage />} />
          <Route path="/admin/doctors" element={<AdminDoctorsPage />} />
          <Route path="/admin/departments" element={<AdminDepartmentsPage />} />
          <Route path="/admin/appointments" element={<AdminAppointmentsPage />} />
          <Route path="/admin/queues" element={<AdminQueuesPage />} />
        </>)}
      </Route>
      <Route path="*" element={<HomeRedirect />} />
    </Routes>
  );
}
