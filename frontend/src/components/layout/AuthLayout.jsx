import { Link } from "react-router-dom";

export default function AuthLayout({ title, subtitle, children, footer }) {
  return (
    <main className="auth-page">
      <section className="auth-brand-panel">
        <div className="auth-brand">
          <span className="brand-mark">S</span>
          <span>SmartCare<small>CARE, CONNECTED</small></span>
        </div>
        <div className="auth-brand-copy">
          <span className="eyebrow eyebrow-light">HEALTHCARE, MADE HUMAN</span>
          <h1>Better care starts with a simpler connection.</h1>
          <p>Appointments, care teams, and your place in the queue — together in one calm space.</p>
        </div>
        <span className="auth-decoration decoration-one" />
        <span className="auth-decoration decoration-two" />
      </section>
      <section className="auth-form-panel">
        <Link className="auth-mobile-brand" to="/">SmartCare</Link>
        <div className="auth-card">
          <p className="eyebrow">WELCOME TO SMARTCARE</p>
          <h2>{title}</h2>
          <p className="muted">{subtitle}</p>
          {children}
          <div className="auth-footer">{footer}</div>
        </div>
      </section>
    </main>
  );
}
