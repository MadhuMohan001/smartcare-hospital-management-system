import { useEffect, useState } from "react";
import { Link } from "react-router-dom";
import PageHeader from "../../components/common/PageHeader";
import ErrorMessage from "../../components/common/ErrorMessage";
import LoadingState from "../../components/common/LoadingState";
import StatusBadge from "../../components/common/StatusBadge";
import { appointmentApi } from "../../api/appointmentApi";
import { patientApi } from "../../api/patientApi";
import { queueApi } from "../../api/queueApi";
import { getApiErrorMessage } from "../../utils/apiErrors";
import { formatDate, formatTime, utcToday } from "../../utils/formatters";

export default function PatientDashboardPage() {
  const [dashboard, setDashboard] = useState(null);
  const [error, setError] = useState("");
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    let active = true;
    Promise.all([
      patientApi.getMe(),
      appointmentApi.getMine({ page: 0, size: 50, sort: "appointmentDate,asc" }),
      queueApi.getMine(utcToday()),
    ]).then(([profile, appointmentsPage, queue]) => {
      if (active) {
        setDashboard({
          profile,
          appointments: appointmentsPage?.content ?? [],
          queue: queue ?? [],
        });
      }
    }).catch((requestError) => {
      if (active) setError(getApiErrorMessage(requestError));
    }).finally(() => {
      if (active) setLoading(false);
    });
    return () => { active = false; };
  }, []);

  if (loading) return <LoadingState label="Loading your care overview..." />;

  const upcoming = dashboard?.appointments
    .filter((appointment) => appointment.status === "BOOKED" && appointment.appointmentDate >= utcToday())
    .slice(0, 3) ?? [];

  return (
    <>
      <PageHeader title={`Good day, ${dashboard?.profile?.fullName?.split(" ")[0] ?? "there"}`}
        description="Here is a snapshot of your care and upcoming visits."
        action={<Link className="button button-primary" to="/patient/doctors">Book an appointment</Link>} />
      <ErrorMessage>{error}</ErrorMessage>
      <div className="stats-grid">
        <article className="stat-card"><span className="stat-label">Appointments</span><strong>{dashboard?.appointments.length ?? 0}</strong><span className="stat-caption">In your recent records</span></article>
        <article className="stat-card"><span className="stat-label">Upcoming visits</span><strong>{upcoming.length}</strong><span className="stat-caption">Scheduled and confirmed</span></article>
        <article className="stat-card"><span className="stat-label">Queue updates</span><strong>{dashboard?.queue.length ?? 0}</strong><span className="stat-caption">For today (UTC)</span></article>
      </div>
      <section className="panel">
        <div className="panel-heading">
          <div><h2>Upcoming appointments</h2><p>Your next scheduled visits</p></div>
          <Link className="text-link" to="/patient/appointments">View all</Link>
        </div>
        {upcoming.length ? (
          <div className="appointment-cards">
            {upcoming.map((appointment) => (
              <article className="appointment-card" key={appointment.id}>
                <div><span className="card-kicker">Appointment #{appointment.id}</span><h3>{formatDate(appointment.appointmentDate)}</h3><p>{formatTime(appointment.startTime)} – {formatTime(appointment.endTime)}</p></div>
                <StatusBadge status={appointment.status} />
              </article>
            ))}
          </div>
        ) : <p className="inline-empty">No upcoming appointments. Explore doctors to book a visit.</p>}
      </section>
      <section className="quick-links">
        <Link to="/patient/doctors"><span>01</span><strong>Find a doctor</strong><small>Explore specialties and availability</small></Link>
        <Link to="/patient/profile"><span>02</span><strong>Update your profile</strong><small>Keep your patient details current</small></Link>
        <Link to="/patient/queue"><span>03</span><strong>Check your queue</strong><small>See your personal queue status</small></Link>
      </section>
    </>
  );
}
