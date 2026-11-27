import { useState } from "react";
import { Link } from "react-router-dom";
import { authApi } from "../../api/services";
import { ErrorBanner, Field } from "../../components/ui";
import AuthShell from "./AuthShell";

/**
 * Developer-only, one-time creation of the FIRST admin. Not linked from the UI on purpose.
 * The bootstrap secret is typed here at runtime and sent in a header; it is never stored in the frontend.
 * Choosing this page proves nothing: the server checks the secret.
 */
export default function AdminBootstrapPage() {
  const [form, setForm] = useState({ secret: "", name: "", email: "", phone: "", password: "" });
  const [error, setError] = useState(null);
  const [fieldErrors, setFieldErrors] = useState({});
  const [done, setDone] = useState(null);
  const [busy, setBusy] = useState(false);
  const set = (k) => (e) => setForm((f) => ({ ...f, [k]: e.target.value }));

  async function submit(e) {
    e.preventDefault();
    setBusy(true);
    setError(null);
    setFieldErrors({});
    try {
      const { secret, ...body } = form;
      setDone(await authApi.bootstrapAdmin(secret, body));
      setForm((f) => ({ ...f, secret: "", password: "" }));
    } catch (err) {
      setError(err);
      setFieldErrors(err.fieldErrors || {});
    } finally {
      setBusy(false);
    }
  }

  if (done) {
    return (
      <AuthShell title="Admin created" subtitle={`${done.name} (${done.email}) is now the first administrator.`}>
        <div className="alert alert-warn">
          Now remove <code>ADMIN_BOOTSTRAP_SECRET</code> from the backend environment and restart it. The endpoint is
          already closed for good, but the secret should not stay around.
        </div>
        <Link className="btn btn-primary btn-block" to="/login">
          Sign in
        </Link>
      </AuthShell>
    );
  }

  return (
    <AuthShell
      title="First admin setup"
      subtitle="Developer only. Works once, and only when the backend has ADMIN_BOOTSTRAP_SECRET set."
      footer={<Link to="/login">Back to sign in</Link>}
    >
      <form className="auth-form" onSubmit={submit} autoComplete="off">
        <ErrorBanner error={error} />
        <Field label="Bootstrap secret">
          <input type="password" value={form.secret} onChange={set("secret")} required autoComplete="off" />
        </Field>
        <Field label="Name" error={fieldErrors.name}>
          <input value={form.name} onChange={set("name")} required />
        </Field>
        <Field label="Email" error={fieldErrors.email}>
          <input type="email" value={form.email} onChange={set("email")} required />
        </Field>
        <Field label="Phone" error={fieldErrors.phone}>
          <input value={form.phone} onChange={set("phone")} required placeholder="+919876543210" />
        </Field>
        <Field label="Password" error={fieldErrors.password} hint="10+ characters, a letter and a digit">
          <input type="password" value={form.password} onChange={set("password")} required autoComplete="new-password" />
        </Field>
        <button className="btn btn-primary btn-block" disabled={busy}>
          {busy ? "Creating…" : "Create admin"}
        </button>
      </form>
    </AuthShell>
  );
}
