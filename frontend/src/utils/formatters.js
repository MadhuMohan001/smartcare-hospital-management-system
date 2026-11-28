export function formatDate(value) {
  if (!value) return "—";
  const date = new Date(`${value}T00:00:00`);
  return Number.isNaN(date.getTime())
    ? value
    : new Intl.DateTimeFormat(undefined, { dateStyle: "medium" }).format(date);
}

export function formatTime(value) {
  if (!value) return "—";
  const [hours, minutes] = value.split(":");
  const date = new Date();
  date.setHours(Number(hours), Number(minutes), 0, 0);
  return Number.isNaN(date.getTime())
    ? value
    : new Intl.DateTimeFormat(undefined, { hour: "numeric", minute: "2-digit" }).format(date);
}

export function formatStatus(value) {
  return value
    ? value.toLowerCase().replaceAll("_", " ").replace(/\b\w/g, (letter) => letter.toUpperCase())
    : "Unknown";
}

export function utcToday() {
  return new Date().toISOString().slice(0, 10);
}

export function isFutureAppointment(appointment) {
  const dateTime = new Date(`${appointment.appointmentDate}T${appointment.startTime}Z`);
  return !Number.isNaN(dateTime.getTime()) && dateTime.getTime() > Date.now();
}
