import { useState } from "react";
import { doctorApi } from "../../api/doctorApi";
import { queueApi } from "../../api/queueApi";
import DataTable from "../../components/common/DataTable";
import ErrorMessage from "../../components/common/ErrorMessage";
import FormField from "../../components/common/FormField";
import LoadingState from "../../components/common/LoadingState";
import PageHeader from "../../components/common/PageHeader";
import StatusBadge from "../../components/common/StatusBadge";
import { getApiErrorMessage } from "../../utils/apiErrors";
import { formatDate, utcToday } from "../../utils/formatters";

export default function AdminQueuesPage() {
  const [doctorId, setDoctorId] = useState("");
  const [date, setDate] = useState(utcToday());
  const [queue, setQueue] = useState([]);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState("");

  async function lookup(event) {
    event.preventDefault();
    setLoading(true);
    setError("");
    try {
      await doctorApi.getById(doctorId);
      setQueue(await queueApi.getForDoctor(doctorId, date));
    } catch (requestError) {
      setQueue([]);
      setError(getApiErrorMessage(requestError));
    } finally {
      setLoading(false);
    }
  }

  const columns = [
    { key: "queueNumber", label: "Queue number", render: (entry) => <strong>#{entry.queueNumber}</strong> },
    { key: "queueDate", label: "Date", render: (entry) => formatDate(entry.queueDate) },
    { key: "position", label: "Position", render: (entry) => entry.position ? `#${entry.position}` : "—" },
    { key: "status", label: "Status", render: (entry) => <StatusBadge status={entry.status} /> },
    { key: "priority", label: "Priority", render: (entry) => entry.priority === 1 ? "Emergency" : "Standard" },
  ];

  return (
    <>
      <PageHeader title="Queue monitoring" description="Read-only queue monitoring. The API does not expose patient or appointment identifiers here." />
      <ErrorMessage>{error}</ErrorMessage>
      <section className="panel">
        <form className="inline-form" onSubmit={lookup}>
          <FormField id="queue-doctor-id" label="Doctor ID" min="1" required type="number" value={doctorId} onChange={(event) => setDoctorId(event.target.value)} />
          <FormField id="queue-date" label="Queue date" required type="date" value={date} onChange={(event) => setDate(event.target.value)} />
          <button className="button button-primary" disabled={loading} type="submit">{loading ? "Loading..." : "View queue"}</button>
        </form>
      </section>
      {loading ? <section className="panel"><LoadingState label="Loading queue..." /></section> : queue.length > 0 && <section className="panel"><DataTable columns={columns} rows={queue} emptyTitle="No active queue entries" /></section>}
    </>
  );
}
