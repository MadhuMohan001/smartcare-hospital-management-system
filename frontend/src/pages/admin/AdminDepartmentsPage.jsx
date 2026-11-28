import { useEffect, useState } from "react";
import { departmentApi } from "../../api/departmentApi";
import DataTable from "../../components/common/DataTable";
import ErrorMessage from "../../components/common/ErrorMessage";
import FormField from "../../components/common/FormField";
import LoadingState from "../../components/common/LoadingState";
import PageHeader from "../../components/common/PageHeader";
import { getApiErrorMessage } from "../../utils/apiErrors";

const blank = { name: "", description: "" };

export default function AdminDepartmentsPage() {
  const [departments, setDepartments] = useState([]);
  const [values, setValues] = useState(blank);
  const [editingId, setEditingId] = useState(null);
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState("");
  const [success, setSuccess] = useState("");

  async function load() {
    try {
      setDepartments(await departmentApi.list());
      setError("");
    } catch (requestError) {
      setError(getApiErrorMessage(requestError));
    } finally {
      setLoading(false);
    }
  }

  useEffect(() => { void load(); }, []);

  function edit(department) {
    setEditingId(department.id);
    setValues({ name: department.name, description: department.description ?? "" });
  }

  async function submit(event) {
    event.preventDefault();
    setSaving(true);
    setError("");
    setSuccess("");
    try {
      if (editingId) {
        await departmentApi.update(editingId, values);
        setSuccess("Department updated.");
      } else {
        await departmentApi.create(values);
        setSuccess("Department created.");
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

  async function deactivate(department) {
    if (!window.confirm(`Deactivate ${department.name}?`)) return;
    try {
      await departmentApi.deactivate(department.id);
      await load();
    } catch (requestError) {
      setError(getApiErrorMessage(requestError));
    }
  }

  const columns = [
    { key: "name", label: "Department" },
    { key: "description", label: "Description" },
    { key: "actions", label: "", render: (department) => <div className="table-actions"><button className="text-button" onClick={() => edit(department)} type="button">Edit</button><button className="text-button text-danger" onClick={() => void deactivate(department)} type="button">Deactivate</button></div> },
  ];

  return (
    <>
      <PageHeader title="Departments" description="Maintain the active departments available for doctor profiles and booking." />
      <ErrorMessage>{error}</ErrorMessage>
      {success && <div className="alert alert-success" role="status">{success}</div>}
      <div className="two-column-layout">
        <section className="panel">
          <div className="panel-heading"><div><h2>{editingId ? "Edit department" : "Add department"}</h2><p>Department names must be unique.</p></div></div>
          <form className="stack-form" onSubmit={submit}>
            <FormField id="department-name" label="Name" maxLength={100} required value={values.name} onChange={(event) => setValues({ ...values, name: event.target.value })} />
            <label className="form-field" htmlFor="department-description"><span>Description</span><textarea id="department-description" maxLength="1000" rows="4" value={values.description} onChange={(event) => setValues({ ...values, description: event.target.value })} /></label>
            <div className="form-actions"><button className="button button-primary" disabled={saving} type="submit">{saving ? "Saving..." : editingId ? "Save department" : "Create department"}</button>{editingId && <button className="button button-quiet" onClick={() => { setEditingId(null); setValues(blank); }} type="button">Cancel edit</button>}</div>
          </form>
        </section>
        <section className="panel">
          <div className="panel-heading"><div><h2>Active departments</h2><p>{departments.length} currently listed</p></div></div>
          {loading ? <LoadingState label="Loading departments..." /> : <DataTable columns={columns} rows={departments} emptyTitle="No departments found" />}
        </section>
      </div>
    </>
  );
}
