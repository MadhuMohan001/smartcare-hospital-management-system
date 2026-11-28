import { useEffect, useState } from "react";
import { appointmentApi } from "../../api/appointmentApi";
import { doctorApi } from "../../api/doctorApi";
import DataTable from "../../components/common/DataTable";
import ErrorMessage from "../../components/common/ErrorMessage";
import LoadingState from "../../components/common/LoadingState";
import PageHeader from "../../components/common/PageHeader";
import StatusBadge from "../../components/common/StatusBadge";
import { getApiErrorMessage } from "../../utils/apiErrors";
import { formatDate, formatTime, utcToday } from "../../utils/formatters";

export default function DoctorAppointmentsPage() {
  const [appointments, setAppointments] = useState([]);
  const [date, setDate] = useState(utcToday());
  const [doctorId, setDoctorId] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");

  useEffect(() => {
    let active = true;
    doctorApi.getMe().then((doctor) => {
      if (active) setDoctorId(doctor.id);
    }).catch((requestError) => { if (active) { setError(getApiErrorMessage(requestError)); setLoading(false); } });
    return () => { active = false; };
  }, []);

  useEffect(() => {
    if (!doctorId) return undefined;
    let active = true;
    setLoading(true);
    appointmentApi.getForDoctor(doctorId, { date, page: 0, size: 100, sort: "appointmentDate,asc" })
      .then((page) => { if (active) setAppointments(page?.content ?? []); })
      .catch((requestError) => { if (active) setError(getApiErrorMessage(requestError)); })
      .finally(() => { if (active) setLoading(false); });
    return () => { active = false; };
  }, [date, doctorId]);

  const columns = [
    { key: "id", label: "Visit", render: (item) => <strong>#{item.id}</strong> },
    { key: "appointmentDate", label: "Date", render: (item) => formatDate(item.appointmentDate) },
    { key: "startTime", label: "Time", render: (item) => `${formatTime(item.startTime)} – ${formatTime(item.endTime)}` },
    { key: "status", label: "Status", render: (item) => <StatusBadge status={item.status} /> },
  ];

  return (
    <>
      <PageHeader title="Assigned appointments" description="Review visits assigned to your doctor profile." />
      <ErrorMessage>{error}</ErrorMessage>
      <div className="filter-bar compact-filter"><label className="form-field" htmlFor="doctor-appointment-date"><span>Appointment date</span><input id="doctor-appointment-date" type="date" value={date} onChange={(event) => setDate(event.target.value)} /></label></div>
      <section className="panel">{loading ? <LoadingState label="Loading appointments..." /> : <DataTable columns={columns} rows={appointments} emptyTitle="No appointments on this date" />}</section>
      <p className="form-note">Patient details are not shown here; the appointment API returns only a patient reference ID.</p>
    </>
  );
}
