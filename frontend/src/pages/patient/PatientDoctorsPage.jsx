import { useEffect, useState } from "react";
import { Link } from "react-router-dom";
import { departmentApi } from "../../api/departmentApi";
import { doctorApi } from "../../api/doctorApi";
import DataTable from "../../components/common/DataTable";
import ErrorMessage from "../../components/common/ErrorMessage";
import FormField from "../../components/common/FormField";
import LoadingState from "../../components/common/LoadingState";
import PageHeader from "../../components/common/PageHeader";
import { getApiErrorMessage } from "../../utils/apiErrors";

export default function PatientDoctorsPage() {
  const [departments, setDepartments] = useState([]);
  const [doctors, setDoctors] = useState([]);
  const [filters, setFilters] = useState({ name: "", departmentId: "" });
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");

  async function loadDoctors(nextFilters = filters) {
    setLoading(true);
    setError("");
    try {
      const page = await doctorApi.search({
        name: nextFilters.name.trim() || undefined,
        departmentId: nextFilters.departmentId || undefined,
        page: 0,
        size: 50,
        sort: "id,asc",
      });
      setDoctors(page?.content ?? []);
    } catch (requestError) {
      setError(getApiErrorMessage(requestError));
    } finally {
      setLoading(false);
    }
  }

  useEffect(() => {
    departmentApi.list().then(setDepartments).catch((requestError) => setError(getApiErrorMessage(requestError)));
    void loadDoctors({ name: "", departmentId: "" });
  }, []);

  function search(event) {
    event.preventDefault();
    void loadDoctors();
  }

  const columns = [
    { key: "fullName", label: "Doctor" },
    { key: "specialization", label: "Specialty" },
    { key: "departmentId", label: "Department" },
    { key: "consultationFee", label: "Consultation fee", render: (doctor) => `$${Number(doctor.consultationFee).toFixed(2)}` },
    { key: "action", label: "", render: (doctor) => <Link className="text-link" to={`/patient/doctors/${doctor.id}`}>View availability →</Link> },
  ];

  return (
    <>
      <PageHeader title="Find a doctor" description="Browse available care teams and choose a time that works for you." />
      <ErrorMessage>{error}</ErrorMessage>
      <form className="filter-bar" onSubmit={search}>
        <FormField id="doctor-search" label="Doctor or specialty" value={filters.name} onChange={(event) => setFilters({ ...filters, name: event.target.value })} placeholder="Search by name" />
        <label className="form-field" htmlFor="doctor-department"><span>Department</span><select id="doctor-department" value={filters.departmentId} onChange={(event) => setFilters({ ...filters, departmentId: event.target.value })}><option value="">All departments</option>{departments.map((department) => <option key={department.id} value={department.id}>{department.name}</option>)}</select></label>
        <button className="button button-primary filter-action" type="submit">Search doctors</button>
      </form>
      <section className="panel">
        {loading ? <LoadingState label="Finding available doctors..." /> : (
          <DataTable columns={columns} rows={doctors} emptyTitle="No doctors found" />
        )}
      </section>
    </>
  );
}
