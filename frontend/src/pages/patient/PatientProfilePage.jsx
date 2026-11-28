import { useEffect, useState } from "react";
import PageHeader from "../../components/common/PageHeader";
import ErrorMessage from "../../components/common/ErrorMessage";
import FormField from "../../components/common/FormField";
import LoadingState from "../../components/common/LoadingState";
import { patientApi } from "../../api/patientApi";
import { getApiErrorMessage } from "../../utils/apiErrors";

const blankProfile = { dateOfBirth: "", gender: "", address: "", emergencyContact: "" };

export default function PatientProfilePage() {
  const [profile, setProfile] = useState(null);
  const [values, setValues] = useState(blankProfile);
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState("");
  const [success, setSuccess] = useState("");

  useEffect(() => {
    patientApi.getMe().then((result) => {
      setProfile(result);
      setValues({
        dateOfBirth: result.dateOfBirth ?? "",
        gender: result.gender ?? "",
        address: result.address ?? "",
        emergencyContact: result.emergencyContact ?? "",
      });
    }).catch((requestError) => setError(getApiErrorMessage(requestError)))
      .finally(() => setLoading(false));
  }, []);

  async function submit(event) {
    event.preventDefault();
    setError("");
    setSuccess("");
    setSaving(true);
    try {
      const result = await patientApi.updateMe({
        ...values,
        dateOfBirth: values.dateOfBirth || null,
        gender: values.gender || null,
        address: values.address || null,
        emergencyContact: values.emergencyContact || null,
      });
      setProfile(result);
      setSuccess("Your profile has been updated.");
    } catch (requestError) {
      setError(getApiErrorMessage(requestError));
    } finally {
      setSaving(false);
    }
  }

  if (loading) return <LoadingState label="Loading your profile..." />;

  return (
    <>
      <PageHeader title="My profile" description="Your personal information is visible only to you and authorized care staff." />
      <ErrorMessage>{error}</ErrorMessage>
      {success && <div className="alert alert-success" role="status">{success}</div>}
      {profile && <section className="panel form-panel">
        <div className="profile-summary"><span className="avatar avatar-large">{profile.fullName?.slice(0, 1)}</span><div><h2>{profile.fullName}</h2><p>{profile.email}</p></div></div>
        <form className="form-grid" onSubmit={submit}>
          <FormField id="profile-dob" label="Date of birth" type="date" value={values.dateOfBirth} onChange={(event) => setValues({ ...values, dateOfBirth: event.target.value })} />
          <FormField id="profile-gender" label="Gender" maxLength={32} value={values.gender} onChange={(event) => setValues({ ...values, gender: event.target.value })} />
          <FormField id="profile-phone" label="Phone number" value={profile.phoneNumber ?? "Not provided"} readOnly />
          <FormField id="profile-emergency" label="Emergency contact" maxLength={100} value={values.emergencyContact} onChange={(event) => setValues({ ...values, emergencyContact: event.target.value })} />
          <label className="form-field form-field-wide" htmlFor="profile-address"><span>Address</span><textarea id="profile-address" rows="3" maxLength="1000" value={values.address} onChange={(event) => setValues({ ...values, address: event.target.value })} /></label>
          <div className="form-actions form-field-wide"><button className="button button-primary" disabled={saving} type="submit">{saving ? "Saving..." : "Save profile"}</button></div>
        </form>
      </section>}
    </>
  );
}
