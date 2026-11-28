import { useCallback, useEffect, useState } from "react";
import { doctorApi } from "../../api/doctorApi";
import { queueApi } from "../../api/queueApi";
import ErrorMessage from "../../components/common/ErrorMessage";
import LoadingState from "../../components/common/LoadingState";
import PageHeader from "../../components/common/PageHeader";
import StatusBadge from "../../components/common/StatusBadge";
import { useQueueUpdates } from "../../hooks/useQueueUpdates";
import { getApiErrorMessage } from "../../utils/apiErrors";
import { utcToday } from "../../utils/formatters";

export default function DoctorQueuePage() {
  const [doctor, setDoctor] = useState(null);
  const [queue, setQueue] = useState([]);
  const [date, setDate] = useState(utcToday());
  const [loading, setLoading] = useState(true);
  const [busy, setBusy] = useState("");
  const [error, setError] = useState("");

  useEffect(() => {
    doctorApi.getMe().then(setDoctor)
      .catch((requestError) => { setError(getApiErrorMessage(requestError)); setLoading(false); });
  }, []);

  const loadQueue = useCallback(async () => {
    if (!doctor?.id) return;
    try {
      const result = await queueApi.getForDoctor(doctor.id, date);
      setQueue(result ?? []);
      setError("");
    } catch (requestError) {
      setError(getApiErrorMessage(requestError));
    } finally {
      setLoading(false);
    }
  }, [doctor?.id, date]);

  useEffect(() => { if (doctor?.id) { setLoading(true); void loadQueue(); } }, [doctor?.id, date, loadQueue]);

  const connectionState = useQueueUpdates(
    doctor?.id ? `/topic/queues/${doctor.id}` : null,
    () => { void loadQueue(); },
    Boolean(doctor?.id),
  );

  async function performAction(entry, action) {
    const key = `${entry.id}:${action}`;
    setBusy(key);
    setError("");
    try {
      if (action === "priority") await queueApi.updatePriority(entry.id, entry.priority === 1 ? 0 : 1);
      else await queueApi[action](entry.id);
      await loadQueue();
    } catch (requestError) {
      setError(getApiErrorMessage(requestError));
    } finally {
      setBusy("");
    }
  }

  async function callNext() {
    setBusy("call-next");
    setError("");
    try {
      await queueApi.callNext(doctor.id);
      await loadQueue();
    } catch (requestError) {
      setError(getApiErrorMessage(requestError));
    } finally {
      setBusy("");
    }
  }

  if (loading && !queue.length) return <LoadingState label="Loading today’s queue..." />;

  return (
    <>
      <PageHeader title="Daily queue" description="Queue entries are shown without patient identifiers. Use the controls to advance care." action={<button className="button button-primary" disabled={!doctor || busy === "call-next"} onClick={() => void callNext()} type="button">{busy === "call-next" ? "Calling..." : "Call next patient"}</button>} />
      <ErrorMessage>{error}</ErrorMessage>
      <div className={`connection-indicator connection-${connectionState}`} role="status"><span /> Live updates: {connectionState}</div>
      <div className="filter-bar compact-filter"><label className="form-field" htmlFor="doctor-queue-date"><span>Queue date</span><input id="doctor-queue-date" type="date" value={date} onChange={(event) => setDate(event.target.value)} /></label></div>
      <section className="queue-grid">
        {queue.map((entry) => (
          <article className="queue-card panel" key={entry.id}>
            <div className="queue-card-top"><div><span className="card-kicker">QUEUE NUMBER</span><strong className="queue-number">#{entry.queueNumber}</strong></div><StatusBadge status={entry.status} /></div>
            <div className="queue-meta"><span>Position <strong>{entry.position ? `#${entry.position}` : "—"}</strong></span><span>{entry.priority === 1 ? <strong className="priority-label">Emergency priority</strong> : "Standard priority"}</span></div>
            <div className="queue-actions">
              {entry.status === "WAITING" && <button className="button button-secondary button-small" disabled={Boolean(busy)} onClick={() => void performAction(entry, "call")} type="button">Call</button>}
              {entry.status === "CALLED" && <button className="button button-primary button-small" disabled={Boolean(busy)} onClick={() => void performAction(entry, "start")} type="button">Start consultation</button>}
              {entry.status === "IN_PROGRESS" && <button className="button button-primary button-small" disabled={Boolean(busy)} onClick={() => void performAction(entry, "complete")} type="button">Complete</button>}
              {entry.status === "WAITING" && <button className="button button-quiet button-small" disabled={Boolean(busy)} onClick={() => void performAction(entry, "priority")} type="button">{entry.priority === 1 ? "Remove emergency" : "Mark emergency"}</button>}
            </div>
          </article>
        ))}
        {!queue.length && !loading && <div className="panel"><p className="inline-empty">No active queue entries for this date.</p></div>}
      </section>
    </>
  );
}
