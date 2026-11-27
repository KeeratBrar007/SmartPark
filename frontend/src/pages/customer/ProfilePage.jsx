import { useEffect, useState } from "react";
import { customerApi } from "../../api/services";
import { useApi } from "../../hooks/useApi";
import { useToast } from "../../components/Toast";
import { useAuth } from "../../auth/AuthContext";
import { ErrorBanner, Field, Loading, PageHeader } from "../../components/ui";
import { date } from "../../utils/format";

export default function ProfilePage() {
  const notify = useToast();
  const { updateUser } = useAuth();
  const { data, error, loading, setData } = useApi(() => customerApi.profile(), []);
  const [form, setForm] = useState({ name: "" });
  const [fieldErrors, setFieldErrors] = useState({});
  const [saveError, setSaveError] = useState(null);
  const [busy, setBusy] = useState(false);

  useEffect(() => {
    if (data) setForm({ name: data.name });
  }, [data]);

  async function submit(e) {
    e.preventDefault();
    setBusy(true);
    setSaveError(null);
    setFieldErrors({});
    try {
      const saved = await customerApi.updateProfile(form.name);
      setData(saved);
      updateUser({ name: saved.name });
      notify("Profile saved");
    } catch (err) {
      setSaveError(err);
      setFieldErrors(err.fieldErrors || {});
    } finally {
      setBusy(false);
    }
  }

  if (loading && !data) return <Loading />;

  return (
    <>
      <PageHeader title="Profile" />
      <ErrorBanner error={error} />
      {data && (
        <div className="card narrow">
          <form className="plain-form" onSubmit={submit} noValidate>
            <ErrorBanner error={Object.keys(fieldErrors).length ? null : saveError} />
            <Field label="Email">
              <input value={data.email} disabled />
            </Field>
            <Field label="Name" error={fieldErrors.name}>
              <input value={form.name} onChange={(e) => setForm((f) => ({ ...f, name: e.target.value }))} required />
            </Field>
            <Field label="Phone" hint="Your phone number is permanent and is the contact shown on your vehicles.">
              <input value={data.phone} disabled />
            </Field>
            <p className="muted small">Member since {date(data.createdAt)}</p>
            <div className="form-actions">
              <button className="btn btn-primary" disabled={busy}>
                {busy ? "Saving…" : "Save changes"}
              </button>
            </div>
          </form>
        </div>
      )}
    </>
  );
}
