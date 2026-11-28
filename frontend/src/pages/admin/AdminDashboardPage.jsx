import { useEffect, useState } from "react";
import { Link } from "react-router-dom";
import { appointmentApi } from "../../api/appointmentApi";
import { departmentApi } from "../../api/departmentApi";
import { doctorApi } from "../../api/doctorApi";
import ErrorMessage from "../../components/common/ErrorMessage";
import LoadingState from "../../components/common/LoadingState";
import PageHeader from "../../components/common/PageHeader";
import { getApiErrorMessage } from "../../utils/apiErrors";

export default function AdminDashboardPage() {
  const [summary, setSummary] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");

  useEffect(() => {
    Promise.all([
      departmentApi.list(),
      doctorApi.list({ page: 0, size: 1 }),
      appointmentApi.getAll({ page: 0, size: 1 }),
    ]).then(([departments, doctors, appointments]) => {
      setSummary({
        departments: departments?.length ?? 0,
        doctors: doctors?.totalElements ?? doctors?.content?.length ?? 0,
        appointments: appointments?.totalElements ?? appointments?.content?.length ?? 0,
      });
    }).catch((requestError) => setError(getApiErrorMessage(requestError)))
      .finally(() => setLoading(false));
  }, []);

  if (loading) return <LoadingState label="Loading administration overview..." />;

  return (
    <>
      <PageHeader title="Administration" description="A clear overview of SmartCare’s clinical operations." />
      <ErrorMessage>{error}</ErrorMessage>
      <div className="stats-grid">
        <article className="stat-card"><span className="stat-label">Departments</span><strong>{summary?.departments ?? "—"}</strong><span className="stat-caption">Active departments</span></article>
        <article className="stat-card"><span className="stat-label">Doctors</span><strong>{summary?.doctors ?? "—"}</strong><span className="stat-caption">Doctor profiles</span></article>
        <article className="stat-card"><span className="stat-label">Appointments</span><strong>{summary?.appointments ?? "—"}</strong><span className="stat-caption">Recorded appointments</span></article>
      </div>
      <section className="panel">
        <div className="panel-heading"><div><h2>Operational workspaces</h2><p>Manage the resources and schedules behind patient care.</p></div></div>
        <div className="quick-links">
          <Link to="/admin/doctors"><span>01</span><strong>Doctor accounts</strong><small>Create and maintain doctor profiles</small></Link>
          <Link to="/admin/departments"><span>02</span><strong>Departments</strong><small>Manage active clinical departments</small></Link>
          <Link to="/admin/appointments"><span>03</span><strong>Appointments</strong><small>Monitor booking activity</small></Link>
          <Link to="/admin/queues"><span>04</span><strong>Queue monitor</strong><small>Read-only view of doctor queues</small></Link>
        </div>
      </section>
      <p className="form-note">Patient records can be looked up by patient ID. The backend does not currently expose an admin patient-list endpoint.</p>
    </>
  );
}
