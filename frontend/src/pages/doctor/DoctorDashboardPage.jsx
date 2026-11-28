import { useEffect, useState } from "react";
import { Link } from "react-router-dom";
import { appointmentApi } from "../../api/appointmentApi";
import { doctorApi } from "../../api/doctorApi";
import { queueApi } from "../../api/queueApi";
import ErrorMessage from "../../components/common/ErrorMessage";
import LoadingState from "../../components/common/LoadingState";
import PageHeader from "../../components/common/PageHeader";
import StatusBadge from "../../components/common/StatusBadge";
import { getApiErrorMessage } from "../../utils/apiErrors";
import { formatTime, utcToday } from "../../utils/formatters";

export default function DoctorDashboardPage() {
  const [data, setData] = useState(null);
  const [error, setError] = useState("");
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    let active = true;
    doctorApi.getMe().then(async (doctor) => {
      const [appointmentPage, queue] = await Promise.all([
        appointmentApi.getForDoctor(doctor.id, { date: utcToday(), page: 0, size: 50 }),
        queueApi.getForDoctor(doctor.id, utcToday()),
      ]);
      if (active) setData({ doctor, appointments: appointmentPage?.content ?? [], queue: queue ?? [] });
    }).catch((requestError) => { if (active) setError(getApiErrorMessage(requestError)); })
      .finally(() => { if (active) setLoading(false); });
    return () => { active = false; };
  }, []);

  if (loading) return <LoadingState label="Loading your practice overview..." />;

  return (
    <>
      <PageHeader title={`Welcome, ${data?.doctor?.fullName ?? "Doctor"}`} description="Your schedule and patient queue for today." action={<Link className="button button-primary" to="/doctor/queue">Open daily queue</Link>} />
      <ErrorMessage>{error}</ErrorMessage>
      <div className="stats-grid">
        <article className="stat-card"><span className="stat-label">Appointments today</span><strong>{data?.appointments.length ?? 0}</strong><span className="stat-caption">Scheduled visits</span></article>
        <article className="stat-card"><span className="stat-label">Active queue</span><strong>{data?.queue.length ?? 0}</strong><span className="stat-caption">Waiting, called, or in consultation</span></article>
        <article className="stat-card"><span className="stat-label">Specialty</span><strong className="stat-text">{data?.doctor?.specialization ?? "—"}</strong><span className="stat-caption">Your current profile</span></article>
      </div>
      <div className="two-column-layout">
        <section className="panel">
          <div className="panel-heading"><div><h2>Today’s appointments</h2><p>Appointment references and times</p></div><Link className="text-link" to="/doctor/appointments">View all</Link></div>
          {data?.appointments.length ? <ul className="simple-list">{data.appointments.slice(0, 5).map((appointment) => (
            <li key={appointment.id}><div><strong>Visit #{appointment.id}</strong><small>{formatTime(appointment.startTime)} – {formatTime(appointment.endTime)}</small></div><StatusBadge status={appointment.status} /></li>
          ))}</ul> : <p className="inline-empty">No appointments scheduled for today.</p>}
        </section>
        <section className="panel action-panel">
          <span className="eyebrow">YOUR WORKSPACE</span>
          <h2>Keep your practice up to date</h2>
          <p>Review appointments, manage clinic hours, and move patients through the queue.</p>
          <Link className="button button-secondary" to="/doctor/schedule">Manage weekly schedule</Link>
        </section>
      </div>
    </>
  );
}
