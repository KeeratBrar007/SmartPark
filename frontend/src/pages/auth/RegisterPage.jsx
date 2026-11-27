import { useState } from "react";
import { Link, useNavigate } from "react-router-dom";
import { authApi } from "../../api/services";
import { homeFor, useAuth } from "../../auth/AuthContext";
import { ErrorBanner, Field } from "../../components/ui";
import { SHIFTS, label } from "../../utils/format";
import AuthShell from "./AuthShell";

const EMPTY = { name: "", email: "", phone: "", password: "", confirm: "", employeeId: "", shift: "MORNING" };

export default function RegisterPage() {
  const { acceptToken } = useAuth();
  const navigate = useNavigate();
  const [role, setRole] = useState("CUSTOMER");
  const [form, setForm] = useState(EMPTY);
  const [error, setError] = useState(null);
  const [fieldErrors, setFieldErrors] = useState({});
  const [busy, setBusy] = useState(false);
  const [pendingRef, setPendingRef] = useState(null);

  const set = (k) => (e) => setForm((f) => ({ ...f, [k]: e.target.value }));

  async function submit(e) {
    e.preventDefault();
    setError(null);
    setFieldErrors({});
    if (form.password !== form.confirm) {
      setFieldErrors({ confirm: "Passwords do not match" });
      return;
    }
    setBusy(true);
    try {
      const body = { name: form.name, email: form.email, phone: form.phone, password: form.password, role };
      if (role === "OPERATOR") Object.assign(body, { employeeId: form.employeeId, shift: form.shift });
      const res = await authApi.register(body);
      if (res.outcome === "ACTIVE") {
        acceptToken(res.accessToken, res.user);
        navigate(homeFor(res.user.role), { replace: true });
      } else {
        setPendingRef(res.registrationReference);
      }
    } catch (err) {
      setError(err);
      setFieldErrors(err.fieldErrors || {});
    } finally {
      setBusy(false);
    }
  }

  if (pendingRef) {
    return (
      <AuthShell title="Application submitted" subtitle="An administrator will review your operator account.">
        <div className="alert alert-warn">
          Save this reference now. It is shown <strong>only once</strong> and is the only way to check your status.
        </div>
        <div className="reference-box">
          <code>{pendingRef}</code>
          <button className="btn btn-ghost btn-sm" onClick={() => navigator.clipboard?.writeText(pendingRef)}>
            Copy
          </button>
        </div>
        <div className="form-actions">
          <Link className="btn btn-ghost" to={`/registration-status?reference=${encodeURIComponent(pendingRef)}`}>
            Check status
          </Link>
          <Link className="btn btn-primary" to="/login">
            Back to sign in
          </Link>
        </div>
      </AuthShell>
    );
  }

  return (
    <AuthShell
      title="Create an account"
      subtitle="Customers can start right away. Gate operators need admin approval."
      footer={
        <span>
          Already registered? <Link to="/login">Sign in</Link>
        </span>
      }
    >
      <div className="segmented">
        {["CUSTOMER", "OPERATOR"].map((r) => (
          <button key={r} type="button" className={role === r ? "active" : ""} onClick={() => setRole(r)}>
            {r === "CUSTOMER" ? "🚗 Customer" : "🚦 Gate operator"}
          </button>
        ))}
      </div>
      <form className="auth-form" onSubmit={submit} noValidate>
        <ErrorBanner error={Object.keys(fieldErrors).length ? null : error} />
        <Field label="Full name" error={fieldErrors.name}>
          <input value={form.name} onChange={set("name")} required maxLength={100} />
        </Field>
        <div className="form-row">
          <Field label="Email" error={fieldErrors.email}>
            <input type="email" value={form.email} onChange={set("email")} required autoComplete="email" />
          </Field>
          <Field label="Phone" error={fieldErrors.phone} hint="Permanent: it can't be changed later">
            <input value={form.phone} onChange={set("phone")} required placeholder="+919876543210" />
          </Field>
        </div>
        <div className="form-row">
          <Field label="Password" error={fieldErrors.password} hint="10+ characters, a letter and a digit">
            <input type="password" value={form.password} onChange={set("password")} required autoComplete="new-password" />
          </Field>
          <Field label="Confirm password" error={fieldErrors.confirm}>
            <input type="password" value={form.confirm} onChange={set("confirm")} required autoComplete="new-password" />
          </Field>
        </div>
        {role === "OPERATOR" && (
          <div className="form-row">
            <Field label="Employee ID" error={fieldErrors.employeeId}>
              <input value={form.employeeId} onChange={set("employeeId")} required placeholder="EMP-1024" />
            </Field>
            <Field label="Shift" error={fieldErrors.shift}>
              <select value={form.shift} onChange={set("shift")}>
                {SHIFTS.map((s) => (
                  <option key={s} value={s}>
                    {label(s)}
                  </option>
                ))}
              </select>
            </Field>
          </div>
        )}
        <button className="btn btn-primary btn-block" disabled={busy}>
          {busy ? "Submitting…" : role === "CUSTOMER" ? "Create account" : "Submit application"}
        </button>
      </form>
    </AuthShell>
  );
}
