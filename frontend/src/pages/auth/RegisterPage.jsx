import { useState } from "react";
import { Link, useNavigate } from "react-router-dom";
import AuthLayout from "../../components/layout/AuthLayout";
import ErrorMessage from "../../components/common/ErrorMessage";
import FormField from "../../components/common/FormField";
import { useAuth } from "../../context/AuthContext";
import { getApiErrorMessage } from "../../utils/apiErrors";

const initialValues = { fullName: "", email: "", password: "", phoneNumber: "" };

export default function RegisterPage() {
  const { register } = useAuth();
  const navigate = useNavigate();
  const [values, setValues] = useState(initialValues);
  const [error, setError] = useState("");
  const [submitting, setSubmitting] = useState(false);

  function update(field, value) {
    setValues((current) => ({ ...current, [field]: value }));
  }

  async function handleSubmit(event) {
    event.preventDefault();
    setError("");
    setSubmitting(true);
    try {
      await register({
        ...values,
        fullName: values.fullName.trim(),
        email: values.email.trim(),
        phoneNumber: values.phoneNumber.trim() || null,
      });
      navigate("/login", { replace: true, state: { registered: true } });
    } catch (requestError) {
      setError(getApiErrorMessage(requestError, "Unable to create your account."));
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <AuthLayout
      title="Create your account"
      subtitle="Patient registration is quick, secure, and free."
      footer={<>Already registered? <Link to="/login">Sign in</Link></>}
    >
      <form className="stack-form" onSubmit={handleSubmit}>
        <ErrorMessage>{error}</ErrorMessage>
        <FormField
          autoComplete="name"
          id="register-name"
          label="Full name"
          maxLength={120}
          onChange={(event) => update("fullName", event.target.value)}
          required
          value={values.fullName}
        />
        <FormField
          autoComplete="email"
          id="register-email"
          label="Email address"
          maxLength={254}
          onChange={(event) => update("email", event.target.value)}
          required
          type="email"
          value={values.email}
        />
        <FormField
          autoComplete="new-password"
          id="register-password"
          label="Password"
          maxLength={255}
          onChange={(event) => update("password", event.target.value)}
          required
          type="password"
          value={values.password}
        />
        <FormField
          autoComplete="tel"
          id="register-phone"
          label="Phone number (optional)"
          maxLength={20}
          onChange={(event) => update("phoneNumber", event.target.value)}
          pattern="[+0-9().\s-]*"
          value={values.phoneNumber}
        />
        <p className="form-note">Patient access is assigned automatically. Registration cannot create doctor or admin accounts.</p>
        <button className="button button-primary button-wide" disabled={submitting} type="submit">
          {submitting ? "Creating account..." : "Create patient account"}
        </button>
      </form>
    </AuthLayout>
  );
}
