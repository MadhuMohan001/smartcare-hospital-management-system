import { useEffect, useState } from "react";
import { doctorApi } from "../../api/doctorApi";
import DataTable from "../../components/common/DataTable";
import ErrorMessage from "../../components/common/ErrorMessage";
import FormField from "../../components/common/FormField";
import LoadingState from "../../components/common/LoadingState";
import PageHeader from "../../components/common/PageHeader";
import { getApiErrorMessage } from "../../utils/apiErrors";
import { formatTime } from "../../utils/formatters";

const blank = { dayOfWeek: "MONDAY", startTime: "09:00", endTime: "12:00", slotDurationMinutes: 30 };

export default function DoctorSchedulePage() {
  const [doctor, setDoctor] = useState(null);
  const [schedules, setSchedules] = useState([]);
  const [values, setValues] = useState(blank);
  const [editingId, setEditingId] = useState(null);
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState("");

  async function load() {
    try {
      const currentDoctor = doctor ?? await doctorApi.getMe();
      setDoctor(currentDoctor);
      setSchedules(await doctorApi.getSchedules(currentDoctor.id));
    } catch (requestError) {
      setError(getApiErrorMessage(requestError));
    } finally {
      setLoading(false);
    }
  }

  useEffect(() => { void load(); }, []);

  function edit(schedule) {
    setEditingId(schedule.id);
    setValues({
      dayOfWeek: schedule.dayOfWeek,
      startTime: schedule.startTime.slice(0, 5),
      endTime: schedule.endTime.slice(0, 5),
      slotDurationMinutes: schedule.slotDurationMinutes,
    });
  }

  async function submit(event) {
    event.preventDefault();
    setError("");
    setSaving(true);
    const payload = { ...values, startTime: `${values.startTime}:00`, endTime: `${values.endTime}:00`, slotDurationMinutes: Number(values.slotDurationMinutes) };
    try {
      if (editingId) await doctorApi.updateSchedule(editingId, payload);
      else await doctorApi.createSchedule(doctor.id, payload);
      setValues(blank);
      setEditingId(null);
      await load();
    } catch (requestError) {
      setError(getApiErrorMessage(requestError));
    } finally {
      setSaving(false);
    }
  }

  async function deactivate(scheduleId) {
    if (!window.confirm("Remove this weekly schedule?")) return;
    try {
      await doctorApi.deactivateSchedule(scheduleId);
      await load();
    } catch (requestError) {
      setError(getApiErrorMessage(requestError));
    }
  }

  const columns = [
    { key: "dayOfWeek", label: "Day" },
    { key: "startTime", label: "Clinic hours", render: (row) => `${formatTime(row.startTime)} – ${formatTime(row.endTime)}` },
    { key: "slotDurationMinutes", label: "Slot length", render: (row) => `${row.slotDurationMinutes} minutes` },
    { key: "actions", label: "", render: (row) => <div className="table-actions"><button className="text-button" onClick={() => edit(row)} type="button">Edit</button><button className="text-button text-danger" onClick={() => void deactivate(row.id)} type="button">Remove</button></div> },
  ];

  if (loading) return <LoadingState label="Loading your schedule..." />;

  return (
    <>
      <PageHeader title="Weekly schedule" description="Manage recurring clinic hours and appointment slot lengths." />
      <ErrorMessage>{error}</ErrorMessage>
      <div className="two-column-layout schedule-layout">
        <section className="panel">
          <div className="panel-heading"><div><h2>{editingId ? "Edit schedule" : "Add clinic hours"}</h2><p>Schedule windows cannot overlap.</p></div></div>
          <form className="stack-form" onSubmit={submit}>
            <label className="form-field" htmlFor="schedule-day"><span>Day of week</span><select id="schedule-day" value={values.dayOfWeek} onChange={(event) => setValues({ ...values, dayOfWeek: event.target.value })}>{["MONDAY", "TUESDAY", "WEDNESDAY", "THURSDAY", "FRIDAY", "SATURDAY", "SUNDAY"].map((day) => <option key={day}>{day}</option>)}</select></label>
            <FormField id="schedule-start" label="Start time" required type="time" value={values.startTime} onChange={(event) => setValues({ ...values, startTime: event.target.value })} />
            <FormField id="schedule-end" label="End time" required type="time" value={values.endTime} onChange={(event) => setValues({ ...values, endTime: event.target.value })} />
            <FormField id="schedule-duration" label="Slot duration (minutes)" min="1" max="1440" required type="number" value={values.slotDurationMinutes} onChange={(event) => setValues({ ...values, slotDurationMinutes: event.target.value })} />
            <div className="form-actions"><button className="button button-primary" disabled={saving} type="submit">{saving ? "Saving..." : editingId ? "Save changes" : "Add schedule"}</button>{editingId && <button className="button button-quiet" onClick={() => { setEditingId(null); setValues(blank); }} type="button">Discard</button>}</div>
          </form>
        </section>
        <section className="panel">
          <div className="panel-heading"><div><h2>Active schedules</h2><p>These hours determine bookable slots.</p></div></div>
          <DataTable columns={columns} rows={schedules} emptyTitle="No weekly schedules yet" />
        </section>
      </div>
    </>
  );
}
