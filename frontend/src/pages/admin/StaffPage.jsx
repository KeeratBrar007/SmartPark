import { useState } from "react";
import { adminApi } from "../../api/services";
import { useApi } from "../../hooks/useApi";
import { useToast } from "../../components/Toast";
import Modal, { ConfirmModal } from "../../components/Modal";
import { Empty, ErrorBanner, Field, Loading, PageHeader } from "../../components/ui";
import { STAFF_POSITIONS, label } from "../../utils/format";

function StaffForm({ member, onClose, onSaved }) {
  const notify = useToast();
  const [form, setForm] = useState({
    name: member?.name || "",
    position: member?.position || "ATTENDANT",
    phone: member?.phone || "",
    active: member ? member.active : true,
  });
  const [fieldErrors, setFieldErrors] = useState({});
  const [error, setError] = useState(null);
  const [busy, setBusy] = useState(false);
  const set = (k) => (e) => setForm((f) => ({ ...f, [k]: e.target.value }));

  async function submit(e) {
    e.preventDefault();
    setBusy(true);
    setError(null);
    setFieldErrors({});
    const body = { ...form, phone: form.phone.trim() || null };
    try {
      if (member) await adminApi.updateStaff(member.id, body);
      else await adminApi.createStaff(body);
      notify(member ? "Staff member updated" : "Staff member added");
      onSaved();
    } catch (err) {
      setError(err);
      setFieldErrors(err.fieldErrors || {});
    } finally {
      setBusy(false);
    }
  }

  return (
    <Modal title={member ? "Edit staff member" : "Add staff member"} onClose={onClose}>
      <form onSubmit={submit} noValidate>
        <ErrorBanner error={Object.keys(fieldErrors).length ? null : error} />
        <Field label="Name" error={fieldErrors.name}>
          <input value={form.name} onChange={set("name")} required />
        </Field>
        <Field label="Position" error={fieldErrors.position}>
          <select value={form.position} onChange={set("position")}>
            {STAFF_POSITIONS.map((p) => (
              <option key={p} value={p}>
                {label(p)}
              </option>
            ))}
          </select>
        </Field>
        <Field label="Phone (optional)" error={fieldErrors.phone}>
          <input value={form.phone} onChange={set("phone")} placeholder="+919876543210" />
        </Field>
        <label className="checkbox">
          <input type="checkbox" checked={form.active} onChange={(e) => setForm((f) => ({ ...f, active: e.target.checked }))} />
          Currently working here
        </label>
        <div className="form-actions">
          <button type="button" className="btn btn-ghost" onClick={onClose}>
            Cancel
          </button>
          <button className="btn btn-primary" disabled={busy}>
            {busy ? "Saving…" : "Save"}
          </button>
        </div>
      </form>
    </Modal>
  );
}

export default function StaffPage() {
  const notify = useToast();
  const { data, error, loading, reload } = useApi(() => adminApi.staff(), []);
  const [editing, setEditing] = useState(null); // null | "new" | member
  const [deleting, setDeleting] = useState(null);
  const [busy, setBusy] = useState(false);
  const [actionError, setActionError] = useState(null);

  async function remove() {
    setBusy(true);
    setActionError(null);
    try {
      await adminApi.deleteStaff(deleting.id);
      notify(`${deleting.name} removed`);
      reload(true);
    } catch (err) {
      setActionError(err);
    } finally {
      setBusy(false);
      setDeleting(null);
    }
  }

  return (
    <>
      <PageHeader title="Staff">
        <button className="btn btn-primary" onClick={() => setEditing("new")}>
          + Add Staff
        </button>
      </PageHeader>
      <p className="muted page-note">
        The facility roster. Slots can be assigned to staff members. Gate operators who sign in to the system are managed
        under Users and Operator Requests.
      </p>
      <ErrorBanner error={error || actionError} />
      <div className="card">
        {loading && !data && <Loading />}
        {data && data.length === 0 && <Empty>No staff yet.</Empty>}
        {data && data.length > 0 && (
          <div className="table-wrap">
            <table>
              <thead>
                <tr>
                  <th>S.No</th>
                  <th>Name</th>
                  <th>Position</th>
                  <th>Phone</th>
                  <th>Slots</th>
                  <th>Status</th>
                  <th />
                </tr>
              </thead>
              <tbody>
                {data.map((s, i) => (
                  <tr key={s.id}>
                    <td>{i + 1}</td>
                    <td>
                      <strong>{s.name}</strong>
                    </td>
                    <td>{label(s.position)}</td>
                    <td>{s.phone || "—"}</td>
                    <td>{s.assignedSlots}</td>
                    <td>{s.active ? <span className="badge badge-success">Active</span> : <span className="badge badge-muted">Inactive</span>}</td>
                    <td className="actions">
                      <button className="btn btn-ghost btn-sm" onClick={() => setEditing(s)}>
                        Edit
                      </button>
                      <button className="btn btn-danger btn-sm" onClick={() => setDeleting(s)}>
                        Delete
                      </button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>
      {editing && (
        <StaffForm
          member={editing === "new" ? null : editing}
          onClose={() => setEditing(null)}
          onSaved={() => {
            setEditing(null);
            reload(true);
          }}
        />
      )}
      {deleting && (
        <ConfirmModal
          title={`Remove ${deleting.name}?`}
          message={
            deleting.assignedSlots
              ? `${deleting.assignedSlots} slot(s) assigned to them will become unassigned.`
              : "This removes them from the roster."
          }
          danger
          busy={busy}
          confirmLabel="Remove"
          onClose={() => setDeleting(null)}
          onConfirm={remove}
        />
      )}
    </>
  );
}
