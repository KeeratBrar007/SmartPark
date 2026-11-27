import { useMemo, useState } from "react";
import { adminApi, parkingApi } from "../../api/services";
import { useApi } from "../../hooks/useApi";
import { useAuth } from "../../auth/AuthContext";
import { useToast } from "../../components/Toast";
import Modal, { ConfirmModal } from "../../components/Modal";
import { Empty, ErrorBanner, Field, Loading, PageHeader } from "../../components/ui";
import { TYPE_ICON, VEHICLE_TYPES, duration, label } from "../../utils/format";

const STATUS_CLASS = { AVAILABLE: "free", OCCUPIED: "occupied", OUT_OF_SERVICE: "disabled" };

function SlotForm({ slot, staff, onClose, onSaved }) {
  const notify = useToast();
  const [form, setForm] = useState({
    code: slot?.code || "",
    zone: slot?.zone || "",
    slotType: slot?.slotType || "CAR",
    staffId: slot?.staffId ? String(slot.staffId) : "",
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
    const body = { zone: form.zone, slotType: form.slotType, staffId: form.staffId ? Number(form.staffId) : null };
    try {
      if (slot) await adminApi.updateSlot(slot.id, body);
      else await adminApi.createSlot({ ...body, code: form.code });
      notify(slot ? `Slot ${slot.code} updated` : `Slot ${form.code.toUpperCase()} created`);
      onSaved();
    } catch (err) {
      setError(err);
      setFieldErrors(err.fieldErrors || {});
    } finally {
      setBusy(false);
    }
  }

  return (
    <Modal title={slot ? `Edit slot ${slot.code}` : "Add slot"} onClose={onClose}>
      <form onSubmit={submit} noValidate>
        <ErrorBanner error={Object.keys(fieldErrors).length ? null : error} />
        {!slot && (
          <Field label="Code" error={fieldErrors.code} hint="e.g. A-05 (letters, digits, dashes)">
            <input value={form.code} onChange={set("code")} required />
          </Field>
        )}
        <Field label="Zone / block" error={fieldErrors.zone}>
          <input value={form.zone} onChange={set("zone")} required placeholder="Block A" />
        </Field>
        <Field label="Vehicle type" error={fieldErrors.slotType}>
          <select value={form.slotType} onChange={set("slotType")}>
            {VEHICLE_TYPES.map((t) => (
              <option key={t} value={t}>
                {label(t)}
              </option>
            ))}
          </select>
        </Field>
        <Field label="Assigned staff">
          <select value={form.staffId} onChange={set("staffId")}>
            <option value="">— None —</option>
            {(staff || []).map((s) => (
              <option key={s.id} value={s.id}>
                {s.name} ({label(s.position)})
              </option>
            ))}
          </select>
        </Field>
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

function SlotDetails({ slot, isAdmin, onClose, onEdit, onChanged }) {
  const notify = useToast();
  const [error, setError] = useState(null);
  const [confirmDelete, setConfirmDelete] = useState(false);
  const [busy, setBusy] = useState(false);

  async function run(fn, message) {
    setBusy(true);
    setError(null);
    try {
      await fn();
      notify(message);
      onChanged();
    } catch (err) {
      setError(err);
      setConfirmDelete(false);
    } finally {
      setBusy(false);
    }
  }

  if (confirmDelete) {
    return (
      <ConfirmModal
        title={`Delete slot ${slot.code}?`}
        message="Slots with parking history cannot be deleted; mark them out of service instead."
        danger
        busy={busy}
        confirmLabel="Delete"
        onClose={() => setConfirmDelete(false)}
        onConfirm={() => run(() => adminApi.deleteSlot(slot.id), `Slot ${slot.code} deleted`)}
      />
    );
  }

  return (
    <Modal title={`Slot ${slot.code}`} onClose={onClose}>
      <div className="modal-body">
        <ErrorBanner error={error} />
        <div className="ticket compact">
          <div className="ticket-row">
            <span>Zone</span>
            <span>{slot.zone}</span>
          </div>
          <div className="ticket-row">
            <span>Type</span>
            <span>
              {TYPE_ICON[slot.slotType]} {label(slot.slotType)}
            </span>
          </div>
          <div className="ticket-row">
            <span>Status</span>
            <span>{label(slot.status)}</span>
          </div>
          <div className="ticket-row">
            <span>Staff</span>
            <span>{slot.staffName || "—"}</span>
          </div>
          {slot.currentPlate && (
            <>
              <div className="ticket-row">
                <span>Vehicle</span>
                <strong>{slot.currentPlate}</strong>
              </div>
              <div className="ticket-row">
                <span>Ticket</span>
                <span>
                  {slot.currentTicket} · {duration(slot.occupiedSince)}
                </span>
              </div>
            </>
          )}
        </div>
        {isAdmin && (
          <div className="form-actions wrap">
            <button className="btn btn-danger btn-sm" onClick={() => setConfirmDelete(true)} disabled={busy}>
              Delete
            </button>
            {slot.status === "AVAILABLE" && (
              <button
                className="btn btn-ghost btn-sm"
                disabled={busy}
                onClick={() => run(() => adminApi.setSlotStatus(slot.id, "OUT_OF_SERVICE"), `${slot.code} is out of service`)}
              >
                Mark out of service
              </button>
            )}
            {slot.status === "OUT_OF_SERVICE" && (
              <button
                className="btn btn-success btn-sm"
                disabled={busy}
                onClick={() => run(() => adminApi.setSlotStatus(slot.id, "AVAILABLE"), `${slot.code} is available`)}
              >
                Put back in service
              </button>
            )}
            <button className="btn btn-primary btn-sm" onClick={onEdit} disabled={busy}>
              Edit
            </button>
          </div>
        )}
        {!isAdmin && <p className="muted small">Occupancy changes automatically with vehicle entry and exit.</p>}
      </div>
    </Modal>
  );
}

export default function SlotsPage() {
  const { user } = useAuth();
  const isAdmin = user.role === "ADMIN";
  const { data: slots, error, loading, reload } = useApi(() => parkingApi.slots(), [], { pollMs: 15000 });
  const staff = useApi(() => (isAdmin ? adminApi.staff() : Promise.resolve([])), [isAdmin]);
  const [typeFilter, setTypeFilter] = useState("");
  const [selected, setSelected] = useState(null);
  const [editing, setEditing] = useState(null); // null | "new" | slot

  const zones = useMemo(() => {
    const filtered = (slots || []).filter((s) => !typeFilter || s.slotType === typeFilter);
    return filtered.reduce((acc, s) => {
      (acc[s.zone] ||= []).push(s);
      return acc;
    }, {});
  }, [slots, typeFilter]);

  const changed = () => {
    setSelected(null);
    setEditing(null);
    reload(true);
    if (isAdmin) staff.reload(true);
  };

  return (
    <>
      <PageHeader title="Parking Slots">
        <div className="legend">
          <span className="legend-item">
            <span className="dot dot-green" /> Free
          </span>
          <span className="legend-item">
            <span className="dot dot-red" /> Occupied
          </span>
          <span className="legend-item">
            <span className="dot dot-grey" /> Out of service
          </span>
        </div>
        <select className="filter" value={typeFilter} onChange={(e) => setTypeFilter(e.target.value)}>
          <option value="">All types</option>
          {VEHICLE_TYPES.map((t) => (
            <option key={t} value={t}>
              {label(t)}
            </option>
          ))}
        </select>
        {isAdmin && (
          <button className="btn btn-primary" onClick={() => setEditing("new")}>
            + Add Slot
          </button>
        )}
      </PageHeader>
      <ErrorBanner error={error} />
      {loading && !slots && <Loading />}
      {slots && Object.keys(zones).length === 0 && <Empty>No slots match.</Empty>}
      {Object.entries(zones).map(([zone, list]) => (
        <section key={zone} className="zone">
          <h3 className="zone-title">{zone}</h3>
          <div className="slots-grid">
            {list.map((s) => (
              <button key={s.id} className={`slot ${STATUS_CLASS[s.status]}`} onClick={() => setSelected(s)}>
                <div className="slot-id">{s.code}</div>
                <div className="slot-loc">
                  {TYPE_ICON[s.slotType]} {label(s.slotType)}
                </div>
                <div className="slot-plate">{s.currentPlate || " "}</div>
                <span className="slot-status">{label(s.status)}</span>
              </button>
            ))}
          </div>
        </section>
      ))}

      {selected && !editing && (
        <SlotDetails
          slot={selected}
          isAdmin={isAdmin}
          onClose={() => setSelected(null)}
          onEdit={() => setEditing(selected)}
          onChanged={changed}
        />
      )}
      {editing && (
        <SlotForm
          slot={editing === "new" ? null : editing}
          staff={staff.data}
          onClose={() => setEditing(null)}
          onSaved={changed}
        />
      )}
    </>
  );
}
