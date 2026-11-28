import { useState } from "react";
import { Link, useLocation, useNavigate } from "react-router-dom";
import AuthLayout from "../../components/layout/AuthLayout";
import ErrorMessage from "../../components/common/ErrorMessage";
import FormField from "../../components/common/FormField";
import { useAuth } from "../../context/AuthContext";
import { getApiErrorMessage } from "../../utils/apiErrors";
import { homeForRole } from "../../routes/RoleBasedRoute";

export default function LoginPage() {
  const { login } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const [values, setValues] = useState({ email: "", password: "" });
  const [error, setError] = useState("");
  const [submitting, setSubmitting] = useState(false);

  async function handleSubmit(event) {
    event.preventDefault();
    setError("");
    setSubmitting(true);
    try {
      const user = await login({ email: values.email.trim(), password: values.password });
      navigate(location.state?.from || homeForRole(user.role), { replace: true });
    } catch (requestError) {
      setError(getApiErrorMessage(requestError, "Unable to sign in. Check your credentials and try again."));
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <AuthLayout
      title="Welcome back"
      subtitle="Sign in to continue to your SmartCare workspace."
      footer={<>New to SmartCare? <Link to="/register">Create a patient account</Link></>}
    >
      <form className="stack-form" onSubmit={handleSubmit}>
        <ErrorMessage>{error}</ErrorMessage>
        <FormField
          autoComplete="email"
          id="login-email"
          label="Email address"
          maxLength={254}
          onChange={(event) => setValues({ ...values, email: event.target.value })}
          placeholder="you@example.com"
          required
          type="email"
          value={values.email}
        />
        <FormField
          autoComplete="current-password"
          id="login-password"
          label="Password"
          onChange={(event) => setValues({ ...values, password: event.target.value })}
          required
          type="password"
          value={values.password}
        />
        <button className="button button-primary button-wide" disabled={submitting} type="submit">
          {submitting ? "Signing in..." : "Sign in"}
        </button>
      </form>
    </AuthLayout>
  );
}
