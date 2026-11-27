import { label } from "../utils/format";

/** Text/select input with the backend's field error shown underneath. */
export function Field({ label: text, error, children, hint }) {
  return (
    <div className={`form-group${error ? " has-error" : ""}`}>
      <label>{text}</label>
      {children}
      {hint && !error && <small className="hint">{hint}</small>}
      {error && <small className="field-error">{error}</small>}
    </div>
  );
}

export function ErrorBanner({ error }) {
  if (!error) return null;
  return <div className="alert alert-danger">{error.message || String(error)}</div>;
}

export function Loading({ text = "Loading…" }) {
  return <div className="empty muted">{text}</div>;
}

export function Empty({ children }) {
  return <div className="empty muted">{children}</div>;
}

const BADGE = {
  ACTIVE: "badge-success",
  AVAILABLE: "badge-success",
  SUCCESS: "badge-success",
  APPROVED: "badge-success",
  COMPLETED: "badge-info",
  OCCUPIED: "badge-danger",
  PENDING: "badge-warn",
  PENDING_APPROVAL: "badge-warn",
  OUT_OF_SERVICE: "badge-muted",
  SUSPENDED: "badge-danger",
  REJECTED: "badge-danger",
  FAILED: "badge-danger",
};

export function Badge({ value }) {
  return <span className={`badge ${BADGE[value] || "badge-muted"}`}>{label(value)}</span>;
}

export function Pagination({ page, onPage }) {
  if (!page || page.totalPages <= 1) return null;
  return (
    <div className="pagination">
      <button className="btn btn-ghost btn-sm" disabled={page.page === 0} onClick={() => onPage(page.page - 1)}>
        ← Prev
      </button>
      <span className="muted">
        Page {page.page + 1} of {page.totalPages} · {page.totalElements} total
      </span>
      <button
        className="btn btn-ghost btn-sm"
        disabled={page.page + 1 >= page.totalPages}
        onClick={() => onPage(page.page + 1)}
      >
        Next →
      </button>
    </div>
  );
}

export function StatCard({ icon, label: text, value, tone = "blue" }) {
  return (
    <div className={`stat-card stat-${tone}`}>
      <div className="stat-icon">{icon}</div>
      <div>
        <p className="stat-label">{text}</p>
        <h3>{value}</h3>
      </div>
    </div>
  );
}

export function PageHeader({ title, children }) {
  return (
    <div className="page-header">
      <h2>{title}</h2>
      {children && <div className="page-actions">{children}</div>}
    </div>
  );
}
