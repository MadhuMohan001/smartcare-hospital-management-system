import { useEffect, useState } from "react";
import { departmentApi } from "../../api/departmentApi";
import { doctorApi } from "../../api/doctorApi";
import DataTable from "../../components/common/DataTable";
import ErrorMessage from "../../components/common/ErrorMessage";
import FormField from "../../components/common/FormField";
import LoadingState from "../../components/common/LoadingState";
import PageHeader from "../../components/common/PageHeader";
import { getApiErrorMessage } from "../../utils/apiErrors";

const blank = {
  fullName: "", email: "", phoneNumber: "", departmentId: "", specialization: "",
  qualification: "", experienceYears: "0", consultationFee: "0.00", averageConsultationMinutes: "30",
  initialPassword: "",
};

export default function AdminDoctorsPage() {
  const [doctors, setDoctors] = useState([]);
  const [departments, setDepartments] = useState([]);
  const [values, setValues] = useState(blank);
  const [editingId, setEditingId] = useState(null);
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState("");
  const [success, setSuccess] = useState("");

  async function load() {
    setError("");
    try {
      const [doctorPage, departmentList] = await Promise.all([
        doctorApi.list({ page: 0, size: 100, sort: "id,asc" }),
        departmentApi.list(),
      ]);
      setDoctors(doctorPage?.content ?? []);
      setDepartments(departmentList ?? []);
    } catch (requestError) {
      setError(getApiErrorMessage(requestError));
    } finally {
      setLoading(false);
    }
  }

  useEffect(() => { void load(); }, []);

  function edit(doctor) {
    setEditingId(doctor.id);
    setValues({
      ...blank,
      fullName: doctor.fullName,
      email: "",
      departmentId: doctor.departmentId,
      specialization: doctor.specialization,
      qualification: doctor.qualification ?? "",
      experienceYears: String(doctor.experienceYears ?? 0),
      consultationFee: String(doctor.consultationFee ?? "0.00"),
      averageConsultationMinutes: String(doctor.averageConsultationMinutes ?? 30),
    });
  }

  function payload() {
    return {
      fullName: values.fullName.trim(),
      email: values.email.trim(),
      phoneNumber: values.phoneNumber.trim() || null,
      departmentId: Number(values.departmentId),
      specialization: values.specialization.trim(),
      qualification: values.qualification.trim() || null,
      experienceYears: Number(values.experienceYears),
      consultationFee: Number(values.consultationFee),
      averageConsultationMinutes: Number(values.averageConsultationMinutes),
    };
  }

  async function submit(event) {
    event.preventDefault();
    setError("");
    setSuccess("");
    setSaving(true);
    try {
      if (editingId) {
        await doctorApi.update(editingId, payload());
        setSuccess("Doctor profile updated.");
      } else {
        await doctorApi.create({ profile: payload(), initialPassword: values.initialPassword });
        setSuccess("Doctor account created. Share the temporary password securely with the doctor.");
      }
      setValues(blank);
      setEditingId(null);
      await load();
    } catch (requestError) {
      setError(getApiErrorMessage(requestError));
    } finally {
      setSaving(false);
    }
  }

  async function deactivate(doctor) {
    if (!window.confirm(`Deactivate ${doctor.fullName}’s doctor account?`)) return;
    try {
      await doctorApi.deactivate(doctor.id);
      await load();
    } catch (requestError) {
      setError(getApiErrorMessage(requestError));
    }
  }

  const columns = [
    { key: "fullName", label: "Doctor" },
    { key: "specialization", label: "Specialty" },
    { key: "departmentId", label: "Department" },
    { key: "consultationFee", label: "Fee", render: (doctor) => `$${Number(doctor.consultationFee).toFixed(2)}` },
    { key: "actions", label: "", render: (doctor) => <div className="table-actions"><button className="text-button" onClick={() => edit(doctor)} type="button">Edit</button>{doctor.available && <button className="text-button text-danger" onClick={() => void deactivate(doctor)} type="button">Deactivate</button>}</div> },
  ];

  return (
    <>
      <PageHeader title="Doctor accounts" description="Create and maintain doctor profiles. Only administrators can create doctor accounts." />
      <ErrorMessage>{error}</ErrorMessage>
      {success && <div className="alert alert-success" role="status">{success}</div>}
      <div className="two-column-layout">
        <section className="panel">
          <div className="panel-heading"><div><h2>{editingId ? "Edit doctor" : "Create doctor account"}</h2><p>New accounts receive the doctor role through the backend.</p></div></div>
          <form className="stack-form" onSubmit={submit}>
            <FormField id="admin-doctor-name" label="Full name" maxLength={120} required value={values.fullName} onChange={(event) => setValues({ ...values, fullName: event.target.value })} />
            <FormField id="admin-doctor-email" label={editingId ? "Account email (enter current or replacement)" : "Email address"} maxLength={254} required type="email" value={values.email} onChange={(event) => setValues({ ...values, email: event.target.value })} />
            {editingId && <p className="form-note">The doctor API response omits account email, so enter the existing email to keep it unchanged.</p>}
            <FormField id="admin-doctor-phone" label="Phone number" maxLength={20} value={values.phoneNumber} onChange={(event) => setValues({ ...values, phoneNumber: event.target.value })} />
            <label className="form-field" htmlFor="admin-doctor-department"><span>Department</span><select id="admin-doctor-department" required value={values.departmentId} onChange={(event) => setValues({ ...values, departmentId: event.target.value })}><option value="">Select a department</option>{departments.map((department) => <option key={department.id} value={department.id}>{department.name}</option>)}</select></label>
            <FormField id="admin-doctor-specialty" label="Specialization" maxLength={120} required value={values.specialization} onChange={(event) => setValues({ ...values, specialization: event.target.value })} />
            <FormField id="admin-doctor-qualification" label="Qualification" maxLength={200} value={values.qualification} onChange={(event) => setValues({ ...values, qualification: event.target.value })} />
            <div className="form-grid">
              <FormField id="admin-doctor-experience" label="Experience (years)" min="0" required type="number" value={values.experienceYears} onChange={(event) => setValues({ ...values, experienceYears: event.target.value })} />
              <FormField id="admin-doctor-fee" label="Consultation fee" min="0" required step="0.01" type="number" value={values.consultationFee} onChange={(event) => setValues({ ...values, consultationFee: event.target.value })} />
            </div>
            <FormField id="admin-doctor-duration" label="Average visit (minutes)" min="1" required type="number" value={values.averageConsultationMinutes} onChange={(event) => setValues({ ...values, averageConsultationMinutes: event.target.value })} />
            {!editingId && <FormField autoComplete="new-password" id="admin-doctor-password" label="Temporary password" minLength={8} required type="password" value={values.initialPassword} onChange={(event) => setValues({ ...values, initialPassword: event.target.value })} />}
            <div className="form-actions"><button className="button button-primary" disabled={saving} type="submit">{saving ? "Saving..." : editingId ? "Save doctor" : "Create doctor"}</button>{editingId && <button className="button button-quiet" onClick={() => { setEditingId(null); setValues(blank); }} type="button">Cancel edit</button>}</div>
          </form>
        </section>
        <section className="panel">
          <div className="panel-heading"><div><h2>Doctor directory</h2><p>Profiles currently available through the doctor API.</p></div></div>
          {loading ? <LoadingState label="Loading doctors..." /> : <DataTable columns={columns} rows={doctors} emptyTitle="No doctor profiles found" />}
        </section>
      </div>
    </>
  );
}
