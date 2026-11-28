import { useEffect, useState } from "react";
import { Link, useParams } from "react-router-dom";
import { appointmentApi } from "../../api/appointmentApi";
import { doctorApi } from "../../api/doctorApi";
import ErrorMessage from "../../components/common/ErrorMessage";
import LoadingState from "../../components/common/LoadingState";
import PageHeader from "../../components/common/PageHeader";
import { getApiErrorMessage } from "../../utils/apiErrors";
import { formatTime, utcToday } from "../../utils/formatters";

export default function PatientDoctorDetailsPage() {
  const { doctorId } = useParams();
  const [doctor, setDoctor] = useState(null);
  const [schedules, setSchedules] = useState([]);
  const [slots, setSlots] = useState([]);
  const [date, setDate] = useState(utcToday());
  const [selectedTime, setSelectedTime] = useState("");
  const [reason, setReason] = useState("");
  const [loading, setLoading] = useState(true);
  const [slotsLoading, setSlotsLoading] = useState(false);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState("");
  const [booking, setBooking] = useState(null);

  useEffect(() => {
    let active = true;
    Promise.all([doctorApi.getById(doctorId), doctorApi.getSchedules(doctorId)])
      .then(([doctorProfile, weeklySchedules]) => {
        if (active) {
          setDoctor(doctorProfile);
          setSchedules(weeklySchedules ?? []);
        }
      })
      .catch((requestError) => { if (active) setError(getApiErrorMessage(requestError)); })
      .finally(() => { if (active) setLoading(false); });
    return () => { active = false; };
  }, [doctorId]);

  useEffect(() => {
    if (!date) return undefined;
    let active = true;
    setSlotsLoading(true);
    setSelectedTime("");
    doctorApi.getSlots(doctorId, date)
      .then((result) => { if (active) setSlots(result ?? []); })
      .catch((requestError) => { if (active) setError(getApiErrorMessage(requestError)); })
      .finally(() => { if (active) setSlotsLoading(false); });
    return () => { active = false; };
  }, [date, doctorId]);

  async function bookAppointment(event) {
    event.preventDefault();
    if (!selectedTime) {
      setError("Choose an available appointment time.");
      return;
    }
    setError("");
    setSubmitting(true);
    try {
      const result = await appointmentApi.book({
        doctorId: Number(doctorId),
        appointmentDate: date,
        startTime: selectedTime,
        reason: reason.trim() || null,
      });
      setBooking(result);
      setSelectedTime("");
      setReason("");
      setSlots((current) => current.filter((slot) => slot.startTime !== selectedTime));
    } catch (requestError) {
      setError(getApiErrorMessage(requestError, "We could not book this slot. Please select another time."));
    } finally {
      setSubmitting(false);
    }
  }

  if (loading) return <LoadingState label="Loading doctor details..." />;

  return (
    <>
      <PageHeader title={doctor?.fullName ?? "Doctor details"} description="Review the weekly schedule and choose an available slot." />
      <ErrorMessage>{error}</ErrorMessage>
      {booking && <div className="alert alert-success" role="status">
        Appointment #{booking.id} is booked for {booking.appointmentDate} at {formatTime(booking.startTime)}.
        <Link className="alert-link" to="/patient/appointments">View appointments</Link>
      </div>}
      {doctor && <section className="profile-hero panel">
        <span className="avatar avatar-large">{doctor.fullName?.replace(/^Dr\.?\s*/i, "").slice(0, 1)}</span>
        <div className="profile-hero-main">
          <span className="eyebrow">{doctor.specialization}</span>
          <h2>{doctor.fullName}</h2>
          <p>{doctor.qualification || "Care team"} · {doctor.experienceYears} years of experience</p>
        </div>
        <div className="profile-fee"><small>Consultation fee</small><strong>${Number(doctor.consultationFee).toFixed(2)}</strong></div>
      </section>}
      <div className="two-column-layout">
        <section className="panel">
          <div className="panel-heading"><div><h2>Weekly schedule</h2><p>Regular clinic hours</p></div></div>
          {schedules.length ? <ul className="schedule-list">{schedules.map((schedule) => (
            <li key={schedule.id}><strong>{schedule.dayOfWeek}</strong><span>{formatTime(schedule.startTime)} – {formatTime(schedule.endTime)}</span><small>{schedule.slotDurationMinutes} minute slots</small></li>
          ))}</ul> : <p className="inline-empty">No active weekly schedule is listed.</p>}
        </section>
        <section className="panel">
          <div className="panel-heading"><div><h2>Book a visit</h2><p>Times are shown according to the clinic’s configured schedule.</p></div></div>
          <form onSubmit={bookAppointment}>
            <label className="form-field" htmlFor="appointment-date"><span>Choose a date</span><input id="appointment-date" min={utcToday()} type="date" value={date} onChange={(event) => setDate(event.target.value)} required /></label>
            {slotsLoading ? <LoadingState label="Checking availability..." /> : slots.length ? (
              <div className="slot-grid" aria-label="Available appointment times">
                {slots.map((slot) => <button
                  aria-pressed={selectedTime === slot.startTime}
                  className={`slot-button ${selectedTime === slot.startTime ? "slot-selected" : ""}`}
                  key={slot.startTime}
                  onClick={() => setSelectedTime(slot.startTime)}
                  type="button"
                >{formatTime(slot.startTime)}</button>)}
              </div>
            ) : <p className="inline-empty">No appointment times are available on this date.</p>}
            <label className="form-field field-spaced" htmlFor="appointment-reason"><span>Reason for visit <small>(optional)</small></span><textarea id="appointment-reason" maxLength="1000" rows="3" value={reason} onChange={(event) => setReason(event.target.value)} /></label>
            <button className="button button-primary button-wide" disabled={submitting || slotsLoading || !slots.length} type="submit">{submitting ? "Booking..." : "Confirm appointment"}</button>
          </form>
        </section>
      </div>
    </>
  );
}
