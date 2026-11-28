import { useState } from "react";
import { patientApi } from "../../api/patientApi";
import ErrorMessage from "../../components/common/ErrorMessage";
import FormField from "../../components/common/FormField";
import PageHeader from "../../components/common/PageHeader";
import { getApiErrorMessage } from "../../utils/apiErrors";
import { formatDate } from "../../utils/formatters";

export default function AdminPatientsPage() {
  const [patientId, setPatientId] = useState("");
  const [patient, setPatient] = useState(null);
  const [values, setValues] = useState(null);
  const [error, setError] = useState("");
  const [loading, setLoading] = useState(false);
  const [saving, setSaving] = useState(false);
  const [success, setSuccess] = useState("");

  async function lookup(event) {
    event.preventDefault();
    setError("");
    setSuccess("");
    setLoading(true);
    try {
      const result = await patientApi.getById(patientId);
      setPatient(result);
      setValues({
        dateOfBirth: result.dateOfBirth ?? "",
        gender: result.gender ?? "",
        address: result.address ?? "",
        emergencyContact: result.emergencyContact ?? "",
      });
    } catch (requestError) {
      setPatient(null);
      setValues(null);
      setError(getApiErrorMessage(requestError));
    } finally {
      setLoading(false);
    }
  }

  async function update(event) {
    event.preventDefault();
    setSaving(true);
    setError("");
    setSuccess("");
    try {
      const result = await patientApi.updateById(patient.id, {
        ...values,
        dateOfBirth: values.dateOfBirth || null,
        gender: values.gender || null,
        address: values.address || null,
        emergencyContact: values.emergencyContact || null,
      });
      setPatient(result);
      setSuccess("Patient profile updated.");
    } catch (requestError) {
      setError(getApiErrorMessage(requestError));
    } finally {
      setSaving(false);
    }
  }

  async function deactivate() {
    if (!window.confirm(`Deactivate ${patient.fullName}’s account?`)) return;
    try {
      await patientApi.deactivate(patient.id);
      setSuccess("Patient account deactivated.");
    } catch (requestError) {
      setError(getApiErrorMessage(requestError));
    }
  }

  return (
    <>
      <PageHeader title="Patient records" description="Look up and manage a patient using the ID from an authorized workflow." />
      <ErrorMessage>{error}</ErrorMessage>
      {success && <div className="alert alert-success" role="status">{success}</div>}
      <section className="panel lookup-panel">
        <form className="inline-form" onSubmit={lookup}>
          <FormField id="patient-id" label="Patient ID" min="1" required type="number" value={patientId} onChange={(event) => setPatientId(event.target.value)} />
          <button className="button button-primary" disabled={loading} type="submit">{loading ? "Looking up..." : "Find patient"}</button>
        </form>
      </section>
      {patient && values && <section className="panel form-panel">
        <div className="profile-summary"><span className="avatar avatar-large">{patient.fullName?.slice(0, 1)}</span><div><h2>{patient.fullName}</h2><p>Patient #{patient.id} · {patient.email}</p><small>Phone: {patient.phoneNumber || "Not provided"}</small></div></div>
        <form className="form-grid" onSubmit={update}>
          <FormField id="admin-patient-dob" label="Date of birth" type="date" value={values.dateOfBirth} onChange={(event) => setValues({ ...values, dateOfBirth: event.target.value })} />
          <FormField id="admin-patient-gender" label="Gender" maxLength={32} value={values.gender} onChange={(event) => setValues({ ...values, gender: event.target.value })} />
          <FormField id="admin-patient-emergency" label="Emergency contact" maxLength={100} value={values.emergencyContact} onChange={(event) => setValues({ ...values, emergencyContact: event.target.value })} />
          <label className="form-field form-field-wide" htmlFor="admin-patient-address"><span>Address</span><textarea id="admin-patient-address" rows="3" maxLength="1000" value={values.address} onChange={(event) => setValues({ ...values, address: event.target.value })} /></label>
          <div className="form-actions form-field-wide"><button className="button button-primary" disabled={saving} type="submit">{saving ? "Saving..." : "Update patient"}</button><button className="button button-danger" onClick={() => void deactivate()} type="button">Deactivate account</button></div>
        </form>
        <p className="form-note">Date of birth: {formatDate(patient.dateOfBirth)}. Patient list/search is not available in the backend API.</p>
      </section>}
    </>
  );
}
