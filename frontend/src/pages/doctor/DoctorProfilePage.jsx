import { useEffect, useState } from "react";
import { doctorApi } from "../../api/doctorApi";
import ErrorMessage from "../../components/common/ErrorMessage";
import FormField from "../../components/common/FormField";
import LoadingState from "../../components/common/LoadingState";
import PageHeader from "../../components/common/PageHeader";
import { useAuth } from "../../context/AuthContext";
import { getApiErrorMessage } from "../../utils/apiErrors";

export default function DoctorProfilePage() {
  const { user, updateUser } = useAuth();
  const [doctor, setDoctor] = useState(null);
  const [values, setValues] = useState({ fullName: "", phoneNumber: "", specialization: "", qualification: "" });
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState("");
  const [success, setSuccess] = useState("");

  useEffect(() => {
    doctorApi.getMe().then((result) => {
      setDoctor(result);
      setValues({
        fullName: result.fullName ?? "",
        phoneNumber: user?.phoneNumber ?? "",
        specialization: result.specialization ?? "",
        qualification: result.qualification ?? "",
      });
    }).catch((requestError) => setError(getApiErrorMessage(requestError)))
      .finally(() => setLoading(false));
  }, [user?.phoneNumber]);

  async function submit(event) {
    event.preventDefault();
    setError("");
    setSuccess("");
    setSaving(true);
    try {
      const updated = await doctorApi.updateMe({ ...values, phoneNumber: values.phoneNumber || null });
      setDoctor(updated);
      updateUser({ fullName: updated.fullName, phoneNumber: values.phoneNumber || null });
      setSuccess("Your doctor profile has been updated.");
    } catch (requestError) {
      setError(getApiErrorMessage(requestError));
    } finally {
      setSaving(false);
    }
  }

  if (loading) return <LoadingState label="Loading your profile..." />;

  return (
    <>
      <PageHeader title="My doctor profile" description="Keep your professional information current." />
      <ErrorMessage>{error}</ErrorMessage>
      {success && <div className="alert alert-success" role="status">{success}</div>}
      {doctor && <section className="panel form-panel">
        <div className="profile-summary"><span className="avatar avatar-large">{doctor.fullName?.slice(0, 1)}</span><div><h2>{doctor.fullName}</h2><p>{user?.email} · {doctor.specialization}</p></div></div>
        <form className="form-grid" onSubmit={submit}>
          <FormField id="doctor-full-name" label="Full name" maxLength={120} required value={values.fullName} onChange={(event) => setValues({ ...values, fullName: event.target.value })} />
          <FormField id="doctor-phone" label="Phone number" maxLength={20} value={values.phoneNumber} onChange={(event) => setValues({ ...values, phoneNumber: event.target.value })} />
          <FormField id="doctor-specialization" label="Specialization" maxLength={120} required value={values.specialization} onChange={(event) => setValues({ ...values, specialization: event.target.value })} />
          <FormField id="doctor-qualification" label="Qualification" maxLength={200} value={values.qualification} onChange={(event) => setValues({ ...values, qualification: event.target.value })} />
          <div className="form-actions form-field-wide"><button className="button button-primary" disabled={saving} type="submit">{saving ? "Saving..." : "Save profile"}</button></div>
        </form>
      </section>}
    </>
  );
}
