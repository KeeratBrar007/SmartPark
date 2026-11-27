import { useEffect, useState } from "react";
import { Link, useSearchParams } from "react-router-dom";
import { authApi } from "../../api/services";
import { Badge, ErrorBanner, Field } from "../../components/ui";
import { dateTime } from "../../utils/format";
import AuthShell from "./AuthShell";

export default function RegistrationStatusPage() {
  const [params] = useSearchParams();
  const [reference, setReference] = useState(params.get("reference") || "");
  const [result, setResult] = useState(null);
  const [error, setError] = useState(null);
  const [busy, setBusy] = useState(false);

  async function check(ref) {
    setBusy(true);
    setError(null);
    setResult(null);
    try {
      setResult(await authApi.registrationStatus(ref.trim()));
    } catch (err) {
      setError(err);
    } finally {
      setBusy(false);
    }
  }

  useEffect(() => {
    const initial = params.get("reference");
    if (initial) check(initial);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  return (
    <AuthShell
      title="Application status"
      subtitle="Paste the reference you received when you applied as an operator."
      footer={<Link to="/login">Back to sign in</Link>}
    >
      <form
        className="auth-form"
        onSubmit={(e) => {
          e.preventDefault();
          check(reference);
        }}
      >
        <ErrorBanner error={error} />
        <Field label="Registration reference">
          <input value={reference} onChange={(e) => setReference(e.target.value)} required maxLength={128} />
        </Field>
        <button className="btn btn-primary btn-block" disabled={busy || !reference.trim()}>
          {busy ? "Checking…" : "Check status"}
        </button>
      </form>
      {result && (
        <div className="card status-card">
          <div className="ticket-row">
            <span>Status</span>
            <Badge value={result.status} />
          </div>
          <div className="ticket-row">
            <span>Submitted</span>
            <span>{dateTime(result.submittedAt)}</span>
          </div>
          {result.reviewedAt && (
            <div className="ticket-row">
              <span>Reviewed</span>
              <span>{dateTime(result.reviewedAt)}</span>
            </div>
          )}
          <p className="status-message">{result.message}</p>
          {result.rejectionReason && <p className="muted">Reason: {result.rejectionReason}</p>}
        </div>
      )}
    </AuthShell>
  );
}
