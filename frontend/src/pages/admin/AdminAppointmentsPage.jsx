import { useEffect, useState } from "react";
import { appointmentApi } from "../../api/appointmentApi";
import DataTable from "../../components/common/DataTable";
import ErrorMessage from "../../components/common/ErrorMessage";
import LoadingState from "../../components/common/LoadingState";
import PageHeader from "../../components/common/PageHeader";
import StatusBadge from "../../components/common/StatusBadge";
import { getApiErrorMessage } from "../../utils/apiErrors";
import { formatDate, formatTime } from "../../utils/formatters";

const statuses = ["", "BOOKED", "CHECKED_IN", "IN_PROGRESS", "COMPLETED", "CANCELLED", "NO_SHOW"];

export default function AdminAppointmentsPage() {
  const [appointments, setAppointments] = useState([]);
  const [filters, setFilters] = useState({ date: "", status: "" });
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");

  async function load(nextFilters = filters) {
    setLoading(true);
    setError("");
    try {
      const page = await appointmentApi.getAll({
        date: nextFilters.date || undefined,
        status: nextFilters.status || undefined,
        page: 0,
        size: 100,
        sort: "appointmentDate,desc",
      });
      setAppointments(page?.content ?? []);
    } catch (requestError) {
      setError(getApiErrorMessage(requestError));
    } finally {
      setLoading(false);
    }
  }

  useEffect(() => { void load({ date: "", status: "" }); }, []);

  function submit(event) {
    event.preventDefault();
    void load();
  }

  const columns = [
    { key: "id", label: "Appointment", render: (item) => <strong>#{item.id}</strong> },
    { key: "appointmentDate", label: "Date", render: (item) => formatDate(item.appointmentDate) },
    { key: "startTime", label: "Time", render: (item) => `${formatTime(item.startTime)} – ${formatTime(item.endTime)}` },
    { key: "patientId", label: "Patient reference", render: (item) => `Patient #${item.patientId}` },
    { key: "doctorId", label: "Doctor reference", render: (item) => `Doctor #${item.doctorId}` },
    { key: "status", label: "Status", render: (item) => <StatusBadge status={item.status} /> },
  ];

  return (
    <>
      <PageHeader title="Appointment monitoring" description="Review appointment records using the backend’s supported filters." />
      <ErrorMessage>{error}</ErrorMessage>
      <form className="filter-bar" onSubmit={submit}>
        <label className="form-field" htmlFor="admin-appointment-date"><span>Date</span><input id="admin-appointment-date" type="date" value={filters.date} onChange={(event) => setFilters({ ...filters, date: event.target.value })} /></label>
        <label className="form-field" htmlFor="admin-appointment-status"><span>Status</span><select id="admin-appointment-status" value={filters.status} onChange={(event) => setFilters({ ...filters, status: event.target.value })}>{statuses.map((status) => <option key={status} value={status}>{status ? status.replaceAll("_", " ") : "All statuses"}</option>)}</select></label>
        <button className="button button-primary filter-action" type="submit">Apply filters</button>
      </form>
      <section className="panel">{loading ? <LoadingState label="Loading appointments..." /> : <DataTable columns={columns} rows={appointments} emptyTitle="No matching appointments" />}</section>
    </>
  );
}
