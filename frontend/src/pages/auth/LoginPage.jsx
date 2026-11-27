import { useState } from "react";
import { Link, Navigate, useLocation, useNavigate } from "react-router-dom";
import { homeFor, useAuth } from "../../auth/AuthContext";
import { publicApi } from "../../api/services";
import { useApi } from "../../hooks/useApi";
import { ErrorBanner, Field } from "../../components/ui";
import { money, TYPE_ICON, label } from "../../utils/format";
import AuthShell from "./AuthShell";

function Availability() {
  const { data, error } = useApi(() => publicApi.availability(), [], { pollMs: 30000 });
  if (error) return <p className="muted">Live availability is unavailable right now.</p>;
  if (!data) return <p className="muted">Loading availability…</p>;
  return (
    <>
      <h3>Live availability</h3>
      <p className="big-number">
        {data.totalAvailable}
        <span className="muted"> / {data.totalSlots} free</span>
      </p>
      <ul className="avail-list">
        {data.byType.map((t) => (
          <li key={t.vehicleType}>
            <span>
              {TYPE_ICON[t.vehicleType]} {label(t.vehicleType)}
            </span>
            <span>
              <strong>{t.available}</strong>
              <span className="muted"> / {t.total}</span>
            </span>
            <span className="muted">{t.hourlyRate ? `${money(t.hourlyRate)}/h` : ""}</span>
          </li>
        ))}
      </ul>
    </>
  );
}

export default function LoginPage() {
  const { user, ready, login } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [error, setError] = useState(null);
  const [busy, setBusy] = useState(false);

  if (ready && user) return <Navigate to={homeFor(user.role)} replace />;

  async function submit(e) {
    e.preventDefault();
    setBusy(true);
    setError(null);
    try {
      const u = await login(email, password);
      const from = location.state?.from;
      navigate(from && from !== "/login" ? from : homeFor(u.role), { replace: true });
    } catch (err) {
      setError(err);
    } finally {
      setBusy(false);
    }
  }

  return (
    <AuthShell
      title="Sign in"
      subtitle="Customers, gate operators and administrators all sign in here."
      aside={<Availability />}
      footer={
        <>
          <span>
            New here? <Link to="/register">Create an account</Link>
          </span>
          <span>
            <Link to="/registration-status">Check an operator application</Link>
          </span>
        </>
      }
    >
      <form className="auth-form" onSubmit={submit}>
        <ErrorBanner error={error} />
        <Field label="Email">
          <input type="email" autoComplete="email" value={email} onChange={(e) => setEmail(e.target.value)} required />
        </Field>
        <Field label="Password">
          <input
            type="password"
            autoComplete="current-password"
            value={password}
            onChange={(e) => setPassword(e.target.value)}
            required
          />
        </Field>
        <button className="btn btn-primary btn-block" disabled={busy}>
          {busy ? "Signing in…" : "Sign in"}
        </button>
      </form>
    </AuthShell>
  );
}
