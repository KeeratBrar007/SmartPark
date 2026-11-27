import { useEffect, useState } from "react";
import { adminApi } from "../../api/services";
import { useApi } from "../../hooks/useApi";
import { useAuth } from "../../auth/AuthContext";
import { useToast } from "../../components/Toast";
import Modal, { ConfirmModal } from "../../components/Modal";
import { Badge, Empty, ErrorBanner, Field, Loading, PageHeader, Pagination } from "../../components/ui";
import { date, label } from "../../utils/format";

function CreateAdminModal({ onClose, onCreated }) {
  const notify = useToast();
  const [form, setForm] = useState({ name: "", email: "", phone: "", password: "" });
  const [fieldErrors, setFieldErrors] = useState({});
  const [error, setError] = useState(null);
  const [busy, setBusy] = useState(false);
  const set = (k) => (e) => setForm((f) => ({ ...f, [k]: e.target.value }));

  async function submit(e) {
    e.preventDefault();
    setBusy(true);
    setError(null);
    setFieldErrors({});
    try {
      const u = await adminApi.createAdmin(form);
      notify(`Administrator ${u.email} created`);
      onCreated();
    } catch (err) {
      setError(err);
      setFieldErrors(err.fieldErrors || {});
    } finally {
      setBusy(false);
    }
  }

  return (
    <Modal title="Add administrator" onClose={onClose}>
      <form onSubmit={submit} noValidate autoComplete="off">
        <ErrorBanner error={Object.keys(fieldErrors).length ? null : error} />
        <Field label="Name" error={fieldErrors.name}>
          <input value={form.name} onChange={set("name")} required />
        </Field>
        <Field label="Email" error={fieldErrors.email}>
          <input type="email" value={form.email} onChange={set("email")} required />
        </Field>
        <Field label="Phone" error={fieldErrors.phone}>
          <input value={form.phone} onChange={set("phone")} required />
        </Field>
        <Field label="Temporary password" error={fieldErrors.password} hint="10+ characters, a letter and a digit">
          <input type="password" value={form.password} onChange={set("password")} required autoComplete="new-password" />
        </Field>
        <div className="form-actions">
          <button type="button" className="btn btn-ghost" onClick={onClose}>
            Cancel
          </button>
          <button className="btn btn-primary" disabled={busy}>
            {busy ? "Creating…" : "Create admin"}
          </button>
        </div>
      </form>
    </Modal>
  );
}

export default function UsersPage() {
  const { user: me } = useAuth();
  const notify = useToast();
  const [role, setRole] = useState("");
  const [status, setStatus] = useState("");
  const [page, setPage] = useState(0);
  const { data, error, loading, reload } = useApi(() => adminApi.users({ role, status, page, size: 20 }), [role, status, page]);
  const [confirm, setConfirm] = useState(null);
  const [creating, setCreating] = useState(false);
  const [busy, setBusy] = useState(false);
  const [actionError, setActionError] = useState(null);

  useEffect(() => setPage(0), [role, status]);

  async function applyStatus() {
    setBusy(true);
    setActionError(null);
    try {
      await adminApi.setUserStatus(confirm.user.id, confirm.status);
      notify(`${confirm.user.name} is now ${label(confirm.status).toLowerCase()}`);
      reload(true);
    } catch (err) {
      setActionError(err);
    } finally {
      setBusy(false);
      setConfirm(null);
    }
  }

  return (
    <>
      <PageHeader title="User Management">
        <select className="filter" value={role} onChange={(e) => setRole(e.target.value)}>
          <option value="">All roles</option>
          {["CUSTOMER", "OPERATOR", "ADMIN"].map((r) => (
            <option key={r} value={r}>
              {label(r)}
            </option>
          ))}
        </select>
        <select className="filter" value={status} onChange={(e) => setStatus(e.target.value)}>
          <option value="">Any status</option>
          {["ACTIVE", "PENDING_APPROVAL", "SUSPENDED", "REJECTED"].map((s) => (
            <option key={s} value={s}>
              {label(s)}
            </option>
          ))}
        </select>
        <button className="btn btn-primary" onClick={() => setCreating(true)}>
          + Add Admin
        </button>
      </PageHeader>
      <ErrorBanner error={error || actionError} />
      <div className="card">
        {loading && !data && <Loading />}
        {data && data.content.length === 0 && <Empty>No users match.</Empty>}
        {data && data.content.length > 0 && (
          <div className="table-wrap">
            <table>
              <thead>
                <tr>
                  <th>Name</th>
                  <th>Email</th>
                  <th>Phone</th>
                  <th>Role</th>
                  <th>Status</th>
                  <th>Joined</th>
                  <th />
                </tr>
              </thead>
              <tbody>
                {data.content.map((u) => (
                  <tr key={u.id}>
                    <td>
                      <strong>{u.name}</strong>
                      {u.id === me.id && <span className="muted"> (you)</span>}
                    </td>
                    <td>{u.email}</td>
                    <td>{u.phone}</td>
                    <td>{label(u.role)}</td>
                    <td>
                      <Badge value={u.accountStatus} />
                    </td>
                    <td>{date(u.createdAt)}</td>
                    <td className="actions">
                      {u.id !== me.id && u.accountStatus === "ACTIVE" && (
                        <button className="btn btn-danger btn-sm" onClick={() => setConfirm({ user: u, status: "SUSPENDED" })}>
                          Suspend
                        </button>
                      )}
                      {u.id !== me.id && u.accountStatus === "SUSPENDED" && (
                        <button className="btn btn-success btn-sm" onClick={() => setConfirm({ user: u, status: "ACTIVE" })}>
                          Activate
                        </button>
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
      {confirm && (
        <ConfirmModal
          title={confirm.status === "SUSPENDED" ? `Suspend ${confirm.user.name}?` : `Activate ${confirm.user.name}?`}
          message={
            confirm.status === "SUSPENDED"
              ? "They are signed out immediately and cannot sign in until reactivated."
              : "They will be able to sign in again with their existing password."
          }
          danger={confirm.status === "SUSPENDED"}
          busy={busy}
          onClose={() => setConfirm(null)}
          onConfirm={applyStatus}
        />
      )}
      {creating && (
        <CreateAdminModal
          onClose={() => setCreating(false)}
          onCreated={() => {
            setCreating(false);
            reload(true);
          }}
        />
      )}
    </>
  );
}
