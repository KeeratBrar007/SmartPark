import { useEffect, useState } from "react";
import { adminApi } from "../../api/services";
import { useApi } from "../../hooks/useApi";
import { useToast } from "../../components/Toast";
import Modal, { ConfirmModal } from "../../components/Modal";
import { Badge, Empty, ErrorBanner, Field, Loading, PageHeader, Pagination } from "../../components/ui";
import { dateTime, label } from "../../utils/format";

export default function RequestsPage() {
  const notify = useToast();
  const [status, setStatus] = useState("PENDING_APPROVAL");
  const [page, setPage] = useState(0);
  const { data, error, loading, reload } = useApi(() => adminApi.requests({ status, page, size: 20 }), [status, page]);
  const [approving, setApproving] = useState(null);
  const [rejecting, setRejecting] = useState(null);
  const [reason, setReason] = useState("");
  const [busy, setBusy] = useState(false);
  const [actionError, setActionError] = useState(null);

  useEffect(() => setPage(0), [status]);

  async function act(fn, message) {
    setBusy(true);
    setActionError(null);
    try {
      await fn();
      notify(message);
      reload(true);
    } catch (err) {
      setActionError(err);
    } finally {
      setBusy(false);
      setApproving(null);
      setRejecting(null);
      setReason("");
    }
  }

  return (
    <>
      <PageHeader title="Operator Requests">
        <div className="segmented small">
          {[
            ["PENDING_APPROVAL", "Pending"],
            ["APPROVED", "Approved"],
            ["REJECTED", "Rejected"],
            ["", "All"],
          ].map(([v, t]) => (
            <button key={v} className={status === v ? "active" : ""} onClick={() => setStatus(v)}>
              {t}
            </button>
          ))}
        </div>
      </PageHeader>
      <ErrorBanner error={error || actionError} />
      <div className="card">
        {loading && !data && <Loading />}
        {data && data.content.length === 0 && <Empty>No requests here.</Empty>}
        {data && data.content.length > 0 && (
          <div className="table-wrap">
            <table>
              <thead>
                <tr>
                  <th>Applicant</th>
                  <th>Employee ID</th>
                  <th>Shift</th>
                  <th>Submitted</th>
                  <th>Status</th>
                  <th>Reviewed</th>
                  <th />
                </tr>
              </thead>
              <tbody>
                {data.content.map((r) => (
                  <tr key={r.id}>
                    <td>
                      <strong>{r.applicantName}</strong>
                      <div className="muted small">
                        {r.applicantEmail} · {r.applicantPhone}
                      </div>
                    </td>
                    <td>{r.employeeId || "—"}</td>
                    <td>{label(r.shift)}</td>
                    <td>{dateTime(r.submittedAt)}</td>
                    <td>
                      <Badge value={r.status} />
                    </td>
                    <td>
                      {r.reviewedAt ? (
                        <>
                          {dateTime(r.reviewedAt)}
                          <div className="muted small">by {r.reviewedByName}</div>
                          {r.rejectionReason && <div className="muted small">“{r.rejectionReason}”</div>}
                        </>
                      ) : (
                        "—"
                      )}
                    </td>
                    <td className="actions">
                      {r.status === "PENDING_APPROVAL" && (
                        <>
                          <button className="btn btn-success btn-sm" onClick={() => setApproving(r)}>
                            Approve
                          </button>
                          <button className="btn btn-danger btn-sm" onClick={() => setRejecting(r)}>
                            Reject
                          </button>
                        </>
                      )}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
        <Pagination page={data} onPage={setPage} />
      </div>

      {approving && (
        <ConfirmModal
          title={`Approve ${approving.applicantName}?`}
          message="They get gate-operator access (vehicle entry/exit, tickets, payments) and can sign in right away."
          confirmLabel="Approve"
          busy={busy}
          onClose={() => setApproving(null)}
          onConfirm={() => act(() => adminApi.approve(approving.id), `${approving.applicantName} approved`)}
        />
      )}
      {rejecting && (
        <Modal title={`Reject ${rejecting.applicantName}?`} onClose={() => setRejecting(null)}>
          <form
            onSubmit={(e) => {
              e.preventDefault();
              act(() => adminApi.reject(rejecting.id, reason), `${rejecting.applicantName} rejected`);
            }}
          >
            <Field label="Reason (optional, shown to the applicant)">
              <textarea rows={3} maxLength={500} value={reason} onChange={(e) => setReason(e.target.value)} />
            </Field>
            <div className="form-actions">
              <button type="button" className="btn btn-ghost" onClick={() => setRejecting(null)}>
                Cancel
              </button>
              <button className="btn btn-danger" disabled={busy}>
                {busy ? "Rejecting…" : "Reject"}
              </button>
            </div>
          </form>
        </Modal>
      )}
    </>
  );
}
