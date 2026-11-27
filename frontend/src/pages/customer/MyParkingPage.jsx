import { useState } from "react";
import { customerApi, publicApi } from "../../api/services";
import { useApi } from "../../hooks/useApi";
import { useAuth } from "../../auth/AuthContext";
import { useToast } from "../../components/Toast";
import Modal, { ConfirmModal } from "../../components/Modal";
import { Empty, ErrorBanner, Field, Loading, PageHeader, StatCard } from "../../components/ui";
import { TYPE_ICON, VEHICLE_TYPES, dateTime, duration, label, money } from "../../utils/format";

function AddVehicleModal({ onClose, onAdded }) {
  const notify = useToast();
  const [form, setForm] = useState({ plateNumber: "", model: "", vehicleType: "CAR" });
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
      const v = await customerApi.addVehicle(form);
      notify(`${v.plateNumber} added to your account`);
      onAdded();
    } catch (err) {
      setError(err);
      setFieldErrors(err.fieldErrors || {});
    } finally {
      setBusy(false);
    }
  }

  return (
    <Modal title="Add a vehicle" onClose={onClose}>
      <form onSubmit={submit} noValidate>
        <div className="alert alert-warn">
          The plate is linked to your account <strong>permanently</strong>. Check it carefully: once the vehicle has
          been used at the gate it can't be removed or moved to another account.
        </div>
        <ErrorBanner error={Object.keys(fieldErrors).length ? null : error} />
        <Field label="Plate number" error={fieldErrors.plateNumber}>
          <input className="plate-input" value={form.plateNumber} onChange={set("plateNumber")} placeholder="PB 11 AB 1234" required />
        </Field>
        <Field label="Model" error={fieldErrors.model}>
          <input value={form.model} onChange={set("model")} placeholder="Hyundai Creta" required />
        </Field>
        <Field label="Type" error={fieldErrors.vehicleType}>
          <select value={form.vehicleType} onChange={set("vehicleType")}>
            {VEHICLE_TYPES.map((t) => (
              <option key={t} value={t}>
                {label(t)}
              </option>
            ))}
          </select>
        </Field>
        <div className="form-actions">
          <button type="button" className="btn btn-ghost" onClick={onClose}>
            Cancel
          </button>
          <button className="btn btn-primary" disabled={busy}>
            {busy ? "Adding…" : "Add vehicle"}
          </button>
        </div>
      </form>
    </Modal>
  );
}

export default function MyParkingPage() {
  const { user } = useAuth();
  const notify = useToast();
  const vehicles = useApi(() => customerApi.vehicles(), [], { pollMs: 30000 });
  const active = useApi(() => customerApi.sessions({ size: 20 }), [], { pollMs: 30000 });
  const availability = useApi(() => publicApi.availability(), [], { pollMs: 30000 });
  const [adding, setAdding] = useState(false);
  const [removing, setRemoving] = useState(null);
  const [busy, setBusy] = useState(false);
  const [actionError, setActionError] = useState(null);

  const parkedNow = (active.data?.content || []).filter((s) => s.status === "ACTIVE");

  async function remove() {
    setBusy(true);
    setActionError(null);
    try {
      await customerApi.removeVehicle(removing.id);
      notify(`${removing.plateNumber} removed from your account`);
      vehicles.reload(true);
    } catch (err) {
      setActionError(err);
    } finally {
      setBusy(false);
      setRemoving(null);
    }
  }

  return (
    <>
      <PageHeader title={`Hi, ${user.name.split(" ")[0]}`}>
        <button className="btn btn-primary" onClick={() => setAdding(true)}>
          + Add Vehicle
        </button>
      </PageHeader>

      <div className="stats-grid">
        <StatCard icon="🚗" label="My Vehicles" value={vehicles.data?.length ?? "…"} />
        <StatCard icon="🅿️" label="Parked Now" value={parkedNow.length} tone={parkedNow.length ? "red" : "green"} />
        <StatCard icon="⏳" label="On Waiting List" value={(vehicles.data || []).filter((v) => v.queuePosition).length} />
        <StatCard icon="✅" label="Free Slots (facility)" value={availability.data?.totalAvailable ?? "…"} tone="green" />
      </div>

      <ErrorBanner error={vehicles.error || active.error || actionError} />

      {parkedNow.length > 0 && (
        <div className="card section">
          <h3 className="card-title">Currently parked</h3>
          <div className="tickets-grid">
            {parkedNow.map((s) => (
              <div key={s.id} className="ticket is-active">
                <div className="ticket-id">TICKET</div>
                <h4>{s.ticketNumber}</h4>
                <div className="ticket-row">
                  <span>Vehicle</span>
                  <strong>{s.plateNumber}</strong>
                </div>
                <div className="ticket-row">
                  <span>Slot</span>
                  <strong>
                    {s.slotCode} · {s.zone}
                  </strong>
                </div>
                <div className="ticket-row">
                  <span>Since</span>
                  <span>
                    {dateTime(s.entryTime)} ({duration(s.entryTime)})
                  </span>
                </div>
              </div>
            ))}
          </div>
        </div>
      )}

      <div className="card section">
        <h3 className="card-title">My vehicles</h3>
        {vehicles.loading && !vehicles.data && <Loading />}
        {vehicles.data?.length === 0 && (
          <Empty>Add your vehicle so the gate can recognise it by plate and your visits show up in your history.</Empty>
        )}
        {vehicles.data?.length > 0 && (
          <div className="table-wrap">
            <table>
              <thead>
                <tr>
                  <th>Plate</th>
                  <th>Model</th>
                  <th>Type</th>
                  <th>Status</th>
                  <th />
                </tr>
              </thead>
              <tbody>
                {vehicles.data.map((v) => (
                  <tr key={v.id}>
                    <td>
                      <strong>{v.plateNumber}</strong>
                    </td>
                    <td>{v.model}</td>
                    <td>
                      {TYPE_ICON[v.vehicleType]} {label(v.vehicleType)}
                    </td>
                    <td>
                      {v.parked ? (
                        <span className="badge badge-danger">Parked</span>
                      ) : v.queuePosition ? (
                        <span className="badge badge-warn">Waiting list #{v.queuePosition}</span>
                      ) : (
                        <span className="muted">Not parked</span>
                      )}
                    </td>
                    <td className="actions">
                      <button
                        className="btn btn-ghost btn-sm"
                        disabled={v.parked || !!v.queuePosition}
                        title="Only vehicles that have never been used can be removed"
                        onClick={() => setRemoving(v)}
                      >
                        Remove
                      </button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>

      {availability.data && (
        <div className="card section">
          <h3 className="card-title">Rates & availability</h3>
          <div className="rate-grid">
            {availability.data.byType.map((t) => (
              <div key={t.vehicleType} className="rate-card">
                <div className="rate-icon">{TYPE_ICON[t.vehicleType]}</div>
                <strong>{label(t.vehicleType)}</strong>
                <span>{t.hourlyRate ? `${money(t.hourlyRate)}/h` : "—"}</span>
                <span className="muted small">
                  {t.available} of {t.total} free
                </span>
              </div>
            ))}
          </div>
        </div>
      )}

      {adding && (
        <AddVehicleModal
          onClose={() => setAdding(false)}
          onAdded={() => {
            setAdding(false);
            vehicles.reload(true);
          }}
        />
      )}
      {removing && (
        <ConfirmModal
          title={`Remove ${removing.plateNumber}?`}
          message="Only a vehicle that has never been used at the gate can be removed (for example, to fix a typo)."
          busy={busy}
          confirmLabel="Remove"
          danger
          onClose={() => setRemoving(null)}
          onConfirm={remove}
        />
      )}
    </>
  );
}
