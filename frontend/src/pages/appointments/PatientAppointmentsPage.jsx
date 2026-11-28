import { useCallback, useEffect, useState } from "react";
import { Link } from "react-router-dom";
import { appointmentApi } from "../../api/appointmentApi";
import DataTable from "../../components/common/DataTable";
import ErrorMessage from "../../components/common/ErrorMessage";
import LoadingState from "../../components/common/LoadingState";
import PageHeader from "../../components/common/PageHeader";
import StatusBadge from "../../components/common/StatusBadge";
import { getApiErrorMessage } from "../../utils/apiErrors";
import { formatDate, formatTime, isFutureAppointment, utcToday } from "../../utils/formatters";

export default function PatientAppointmentsPage() {
  const [appointments, setAppointments] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const [cancellingId, setCancellingId] = useState(null);

  const load = useCallback(async () => {
    setLoading(true);
    setError("");
    try {
      const page = await appointmentApi.getMine({ page: 0, size: 100, sort: "appointmentDate,desc" });
      setAppointments(page?.content ?? []);
    } catch (requestError) {
      setError(getApiErrorMessage(requestError));
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => { void load(); }, [load]);

  async function cancel(appointment) {
    if (!window.confirm(`Cancel appointment #${appointment.id}?`)) return;
    setCancellingId(appointment.id);
    setError("");
    try {
      const updated = await appointmentApi.cancel(appointment.id);
      setAppointments((current) => current.map((item) => item.id === updated.id ? updated : item));
    } catch (requestError) {
      setError(getApiErrorMessage(requestError));
    } finally {
      setCancellingId(null);
    }
  }

  const columns = [
    { key: "id", label: "Visit" , render: (item) => <strong>#{item.id}</strong> },
    { key: "appointmentDate", label: "Date", render: (item) => formatDate(item.appointmentDate) },
    { key: "startTime", label: "Time", render: (item) => `${formatTime(item.startTime)} – ${formatTime(item.endTime)}` },
    { key: "doctorId", label: "Doctor", render: (item) => `Doctor #${item.doctorId}` },
    { key: "status", label: "Status", render: (item) => <StatusBadge status={item.status} /> },
    { key: "actions", label: "", render: (item) => item.status === "BOOKED" && isFutureAppointment(item)
      ? <button className="button button-danger button-small" disabled={cancellingId === item.id} onClick={() => void cancel(item)} type="button">{cancellingId === item.id ? "Cancelling..." : "Cancel"}</button>
      : item.status === "CHECKED_IN" && item.appointmentDate === utcToday()
        ? <Link className="text-link" to="/patient/queue">View queue</Link>
        : "—" },
  ];

  return (
    <>
      <PageHeader title="My appointments" description="Review upcoming and past visits. You can cancel eligible future bookings." action={<Link className="button button-primary" to="/patient/doctors">Book a visit</Link>} />
      <ErrorMessage>{error}</ErrorMessage>
      <section className="panel">
        {loading ? <LoadingState label="Loading your appointments..." /> : (
          <DataTable columns={columns} rows={appointments} emptyTitle="No appointments yet" />
        )}
      </section>
    </>
  );
}
