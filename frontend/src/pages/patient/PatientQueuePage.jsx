import { useCallback, useEffect, useState } from "react";
import { appointmentApi } from "../../api/appointmentApi";
import { queueApi } from "../../api/queueApi";
import DataTable from "../../components/common/DataTable";
import ErrorMessage from "../../components/common/ErrorMessage";
import LoadingState from "../../components/common/LoadingState";
import PageHeader from "../../components/common/PageHeader";
import StatusBadge from "../../components/common/StatusBadge";
import { useQueueUpdates } from "../../hooks/useQueueUpdates";
import { getApiErrorMessage } from "../../utils/apiErrors";
import { formatDate, formatTime, utcToday } from "../../utils/formatters";

export default function PatientQueuePage() {
  const [queue, setQueue] = useState([]);
  const [appointments, setAppointments] = useState([]);
  const [loading, setLoading] = useState(true);
  const [checkingIn, setCheckingIn] = useState(null);
  const [error, setError] = useState("");

  const load = useCallback(async () => {
    try {
      const [entries, appointmentPage] = await Promise.all([
        queueApi.getMine(utcToday()),
        appointmentApi.getMine({ page: 0, size: 50, sort: "appointmentDate,asc" }),
      ]);
      setQueue(entries ?? []);
      setAppointments(appointmentPage?.content ?? []);
      setError("");
    } catch (requestError) {
      setError(getApiErrorMessage(requestError));
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => { void load(); }, [load]);
  const connectionState = useQueueUpdates("/user/queue/my", () => { void load(); });

  async function checkIn(appointmentId) {
    setCheckingIn(appointmentId);
    setError("");
    try {
      await queueApi.checkIn(appointmentId);
      await load();
    } catch (requestError) {
      setError(getApiErrorMessage(requestError));
    } finally {
      setCheckingIn(null);
    }
  }

  const eligible = appointments.filter((appointment) =>
    appointment.status === "BOOKED" && appointment.appointmentDate === utcToday());
  const columns = [
    { key: "queueNumber", label: "Queue number", render: (entry) => <strong>#{entry.queueNumber}</strong> },
    { key: "queueDate", label: "Date", render: (entry) => formatDate(entry.queueDate) },
    { key: "position", label: "Position", render: (entry) => entry.position ? `#${entry.position}` : "Complete" },
    { key: "status", label: "Status", render: (entry) => <StatusBadge status={entry.status} /> },
    { key: "priority", label: "Priority", render: (entry) => entry.priority === 1 ? <span className="priority-label">Emergency</span> : "Standard" },
    { key: "checkedInAt", label: "Checked in", render: (entry) => entry.checkedInAt ? new Date(`${entry.checkedInAt}Z`).toLocaleTimeString([], { hour: "numeric", minute: "2-digit" }) : "—" },
  ];

  return (
    <>
      <PageHeader title="My queue" description="Your personal queue status for today. Queue updates refresh in real time." />
      <ErrorMessage>{error}</ErrorMessage>
      <div className={`connection-indicator connection-${connectionState}`} role="status">
        <span /> Live updates: {connectionState}
      </div>
      {eligible.length > 0 && <section className="panel">
        <div className="panel-heading"><div><h2>Ready to check in?</h2><p>Check in only on the appointment date (UTC).</p></div></div>
        <div className="checkin-list">{eligible.map((appointment) => (
          <article className="checkin-item" key={appointment.id}>
            <div><strong>Appointment #{appointment.id}</strong><p>{formatDate(appointment.appointmentDate)} · {formatTime(appointment.startTime)}</p></div>
            <button className="button button-primary" disabled={checkingIn === appointment.id} onClick={() => void checkIn(appointment.id)} type="button">{checkingIn === appointment.id ? "Checking in..." : "Check in"}</button>
          </article>
        ))}</div>
      </section>}
      <section className="panel">
        <div className="panel-heading"><div><h2>Today’s queue</h2><p>Your entries only · {utcToday()}</p></div></div>
        {loading ? <LoadingState label="Loading your queue..." /> : <DataTable columns={columns} rows={queue} emptyTitle="You are not in a queue today" />}
      </section>
    </>
  );
}
