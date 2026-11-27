import { useEffect, useMemo, useState } from "react";
import { parkingApi } from "../../api/services";
import { useApi } from "../../hooks/useApi";
import { useDebounced } from "../../hooks/useDebounced";
import { useToast } from "../../components/Toast";
import { ConfirmModal } from "../../components/Modal";
import { Empty, ErrorBanner, Field, PageHeader } from "../../components/ui";
import { TYPE_ICON, dateTime, duration, label } from "../../utils/format";
import ExitDialog from "./ExitDialog";

/** Free slots of one type, from the slot list. */
const freeOfType = (slots, type) => (slots || []).filter((s) => s.status === "AVAILABLE" && s.slotType === type);

/**
 * Entry: the gate keeper does NOT type vehicle details. They search the vehicles customers have registered,
 * pick one, and issue a ticket. If no slot is free (or others are already waiting) it joins the waiting list.
 */
function EntryCard({ slots, queue, refreshKey, onDone }) {
  const notify = useToast();
  const [search, setSearch] = useState("");
  const q = useDebounced(search);
  const list = useApi(() => parkingApi.selectableVehicles({ search: q, size: 8 }), [q, refreshKey]);
  const [picked, setPicked] = useState(null);
  const [slotId, setSlotId] = useState("");
  const [error, setError] = useState(null);
  const [busy, setBusy] = useState(false);
  const [result, setResult] = useState(null);

  // If the picked vehicle disappears from the list (parked elsewhere), clear it.
  useEffect(() => {
    if (picked && list.data && !list.data.content.some((v) => v.id === picked.id)) setPicked(null);
  }, [list.data, picked]);

  const free = useMemo(() => (picked ? freeOfType(slots, picked.vehicleType) : []), [slots, picked]);
  // Waiting vehicles of the same type have priority over a newcomer (the server enforces this too).
  const waitingOfType = picked ? (queue || []).filter((e) => e.vehicleType === picked.vehicleType) : [];
  const isFirstInLine = picked?.queuePosition === 1;
  const mustQueue = picked && !isFirstInLine && (waitingOfType.length > 0 || free.length === 0);
  const blocked = picked && picked.queuePosition > 1; // already waiting, but not first

  async function issue() {
    setBusy(true);
    setError(null);
    try {
      const res = await parkingApi.entry(picked.id, slotId ? Number(slotId) : null);
      setResult(res);
      notify(res.message, res.outcome === "PARKED" ? "success" : "warn");
      setPicked(null);
      setSlotId("");
      setSearch("");
      onDone();
    } catch (err) {
      setError(err);
    } finally {
      setBusy(false);
    }
  }

  return (
    <div className="card">
      <h3 className="card-title">🟢 Vehicle Entry</h3>
      <div className="form-group">
        <label>Find a registered vehicle</label>
        <input
          value={search}
          onChange={(e) => setSearch(e.target.value)}
          placeholder="Plate, owner name, phone or model"
          autoFocus
        />
        <small className="hint">Only vehicles customers have added in their SmartPark account appear here.</small>
      </div>

      <ErrorBanner error={list.error || error} />
      {list.data && list.data.content.length === 0 && (
        <Empty>{q ? "No registered vehicle matches." : "No registered vehicles waiting outside."}</Empty>
      )}
      {list.data && list.data.content.length > 0 && (
        <ul className="pick-list" role="listbox" aria-label="Registered vehicles">
          {list.data.content.map((v) => (
            <li key={v.id}>
              <button
                type="button"
                role="option"
                aria-selected={picked?.id === v.id}
                className={`pick-item${picked?.id === v.id ? " selected" : ""}`}
                onClick={() => {
                  setPicked(v);
                  setSlotId("");
                  setError(null);
                }}
              >
                <span className="pick-icon">{TYPE_ICON[v.vehicleType]}</span>
                <span className="pick-main">
                  <strong>{v.plateNumber}</strong>
                  <span className="muted small">
                    {v.model} · {label(v.vehicleType)}
                  </span>
                </span>
                <span className="pick-owner">
                  <span>{v.ownerName}</span>
                  <span className="muted small">{v.ownerPhone}</span>
                </span>
                {v.queuePosition && <span className="badge badge-warn">Waiting #{v.queuePosition}</span>}
              </button>
            </li>
          ))}
        </ul>
      )}
      {list.data && list.data.totalElements > list.data.content.length && (
        <p className="muted small">
          Showing {list.data.content.length} of {list.data.totalElements}. Type to narrow the list.
        </p>
      )}

      {picked && (
        <div className="picked-box">
          <div>
            Selected: <strong>{picked.plateNumber}</strong> · {picked.ownerName}
          </div>
          <Field label="Slot" hint={!mustQueue && free.length ? "Leave on automatic to take the first free slot" : undefined}>
            <select value={slotId} onChange={(e) => setSlotId(e.target.value)} disabled={!free.length || mustQueue}>
              <option value="">
                {free.length ? `Automatic (${free.length} free)` : `No free ${label(picked.vehicleType)} slot`}
              </option>
              {free.map((s) => (
                <option key={s.id} value={s.id}>
                  {s.code} · {s.zone}
                </option>
              ))}
            </select>
          </Field>
          {blocked && (
            <p className="alert alert-warn">
              Already #{picked.queuePosition} on the waiting list. Earlier {label(picked.vehicleType)} vehicles must be
              admitted first.
            </p>
          )}
          {!blocked && mustQueue && (
            <p className="alert alert-warn">
              {free.length === 0
                ? `All ${label(picked.vehicleType)} slots are taken.`
                : `${waitingOfType.length} ${label(picked.vehicleType)} vehicle(s) are already waiting and go first.`}{" "}
              This vehicle will join the priority waiting list.
            </p>
          )}
          <button className="btn btn-primary btn-block" onClick={issue} disabled={busy || blocked}>
            {busy ? "Working…" : mustQueue ? "Add to waiting list" : "Issue ticket"}
          </button>
        </div>
      )}

      {result?.session && (
        <div className="ticket issued">
          <div className="ticket-id">TICKET ISSUED</div>
          <h4>{result.session.ticketNumber}</h4>
          <div className="ticket-row">
            <span>Vehicle</span>
            <strong>{result.session.plateNumber}</strong>
          </div>
          <div className="ticket-row">
            <span>Slot</span>
            <strong>
              {result.session.slotCode} · {result.session.zone}
            </strong>
          </div>
          <div className="ticket-row">
            <span>Entry</span>
            <span>{dateTime(result.session.entryTime)}</span>
          </div>
        </div>
      )}
      {result?.queueEntry && (
        <div className="ticket queued">
          <div className="ticket-id">ADDED TO WAITING LIST</div>
          <h4>
            #{result.queueEntry.position} · {result.queueEntry.plateNumber}
          </h4>
          <p className="muted small">{result.message}</p>
        </div>
      )}
    </div>
  );
}

function ExitCard({ active, onExit }) {
  const [search, setSearch] = useState("");
  const q = search.replace(/[\s-]/g, "").toUpperCase();
  const list = (active || []).filter((s) => !q || s.plateNumber.includes(q) || s.ticketNumber.includes(q));

  return (
    <div className="card">
      <h3 className="card-title">🔴 Vehicle Exit</h3>
      <div className="form-group">
        <label>Find by plate or ticket</label>
        <input className="plate-input" value={search} onChange={(e) => setSearch(e.target.value)} placeholder="PB11AB…" />
      </div>
      {list.length === 0 ? (
        <Empty>{active?.length ? "No parked vehicle matches." : "No vehicles are parked right now."}</Empty>
      ) : (
        <ul className="exit-list">
          {list.map((s) => (
            <li key={s.id}>
              <div>
                <strong>{s.plateNumber}</strong> <span className="muted">· {s.slotCode}</span>
                <div className="muted small">
                  {s.ticketNumber} · {s.ownerName} · in for {duration(s.entryTime)}
                </div>
              </div>
              <button className="btn btn-success btn-sm" onClick={() => onExit(s)}>
                Exit
              </button>
            </li>
          ))}
        </ul>
      )}
    </div>
  );
}

/** Priority waiting list: first come, first served per vehicle type. Only #1 of a type can be admitted. */
function QueueCard({ queue, slots, onChanged }) {
  const notify = useToast();
  const [busyId, setBusyId] = useState(null);
  const [error, setError] = useState(null);
  const [removing, setRemoving] = useState(null);

  async function admit(entry) {
    setBusyId(entry.id);
    setError(null);
    try {
      const res = await parkingApi.admit(entry.id);
      notify(res.message, res.outcome === "PARKED" ? "success" : "warn");
      onChanged();
    } catch (err) {
      setError(err);
    } finally {
      setBusyId(null);
    }
  }

  async function remove() {
    setBusyId(removing.id);
    setError(null);
    try {
      await parkingApi.cancelQueue(removing.id);
      notify(`${removing.plateNumber} removed from the waiting list`);
      onChanged();
    } catch (err) {
      setError(err);
    } finally {
      setBusyId(null);
      setRemoving(null);
    }
  }

  return (
    <div className="card section">
      <div className="card-title-row">
        <h3 className="card-title">⏳ Priority Waiting List</h3>
        <span className="muted small">{queue?.length || 0} waiting</span>
      </div>
      <ErrorBanner error={error} />
      {!queue || queue.length === 0 ? (
        <Empty>Nobody is waiting. Vehicles land here automatically when every slot of their type is taken.</Empty>
      ) : (
        <div className="table-wrap">
          <table>
            <thead>
              <tr>
                <th>#</th>
                <th>Vehicle</th>
                <th>Owner</th>
                <th>Waiting since</th>
                <th>Free slots</th>
                <th />
              </tr>
            </thead>
            <tbody>
              {queue.map((e) => {
                const free = freeOfType(slots, e.vehicleType).length;
                const canAdmit = e.position === 1 && free > 0;
                return (
                  <tr key={e.id} className={canAdmit ? "row-ready" : ""}>
                    <td>
                      <span className="queue-pos">{e.position}</span>
                    </td>
                    <td>
                      {TYPE_ICON[e.vehicleType]} <strong>{e.plateNumber}</strong>
                      <div className="muted small">
                        {e.model} · {label(e.vehicleType)}
                      </div>
                    </td>
                    <td>
                      {e.ownerName}
                      <div className="muted small">{e.ownerPhone}</div>
                    </td>
                    <td>
                      {dateTime(e.requestedAt)}
                      <div className="muted small">{duration(e.requestedAt)} ago</div>
                    </td>
                    <td>{free ? <span className="badge badge-success">{free} free</span> : <span className="muted">Full</span>}</td>
                    <td className="actions">
                      <button
                        className="btn btn-success btn-sm"
                        disabled={!canAdmit || busyId === e.id}
                        title={e.position !== 1 ? "Earlier vehicles of this type go first" : !free ? "No free slot yet" : ""}
                        onClick={() => admit(e)}
                      >
                        Admit
                      </button>
                      <button className="btn btn-ghost btn-sm" disabled={busyId === e.id} onClick={() => setRemoving(e)}>
                        Remove
                      </button>
                    </td>
                  </tr>
                );
              })}
            </tbody>
          </table>
        </div>
      )}
      {removing && (
        <ConfirmModal
          title={`Remove ${removing.plateNumber} from the waiting list?`}
          message="Use this if the vehicle has left. Vehicles behind it move up."
          danger
          busy={busyId === removing.id}
          confirmLabel="Remove"
          onClose={() => setRemoving(null)}
          onConfirm={remove}
        />
      )}
    </div>
  );
}

export default function GatePage() {
  const slots = useApi(() => parkingApi.slots(), [], { pollMs: 15000 });
  const active = useApi(() => parkingApi.sessions({ status: "ACTIVE", size: 100 }), [], { pollMs: 15000 });
  const queue = useApi(() => parkingApi.queue(), [], { pollMs: 15000 });
  const [exiting, setExiting] = useState(null);
  const [refreshKey, setRefreshKey] = useState(0);

  const refresh = () => {
    slots.reload(true);
    active.reload(true);
    queue.reload(true);
    setRefreshKey((k) => k + 1);
  };

  return (
    <>
      <PageHeader title="Entry / Exit" />
      <ErrorBanner error={slots.error || active.error || queue.error} />
      <div className="dashboard-row section">
        <EntryCard slots={slots.data} queue={queue.data} refreshKey={refreshKey} onDone={refresh} />
        <ExitCard active={active.data?.content} onExit={setExiting} />
      </div>
      <QueueCard queue={queue.data} slots={slots.data} onChanged={refresh} />
      {exiting && <ExitDialog session={exiting} onClose={() => setExiting(null)} onDone={refresh} />}
    </>
  );
}
