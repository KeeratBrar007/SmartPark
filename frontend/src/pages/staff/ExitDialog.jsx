import { useEffect, useState } from "react";
import { parkingApi } from "../../api/services";
import Modal from "../../components/Modal";
import { ErrorBanner, Field, Loading } from "../../components/ui";
import { PAYMENT_METHODS, dateTime, duration, label, money } from "../../utils/format";

/** Shows the server-computed fee for an active session, then processes the exit. */
export default function ExitDialog({ session, onClose, onDone }) {
  const [quote, setQuote] = useState(null);
  const [method, setMethod] = useState("CASH");
  const [error, setError] = useState(null);
  const [busy, setBusy] = useState(false);
  const [receipt, setReceipt] = useState(null);

  useEffect(() => {
    parkingApi.quote(session.id).then(setQuote).catch(setError);
  }, [session.id]);

  async function confirm() {
    setBusy(true);
    setError(null);
    try {
      const res = await parkingApi.exit(session.plateNumber, method);
      setReceipt(res);
      onDone?.(res);
    } catch (err) {
      setError(err);
    } finally {
      setBusy(false);
    }
  }

  if (receipt) {
    const p = receipt.payment;
    return (
      <Modal title="Exit processed" onClose={onClose}>
        <div className="modal-body">
          <Receipt session={receipt} payment={p} />
          <div className="form-actions">
            <button className="btn btn-ghost" onClick={() => window.print()}>
              Print
            </button>
            <button className="btn btn-primary" onClick={onClose}>
              Done
            </button>
          </div>
        </div>
      </Modal>
    );
  }

  return (
    <Modal title={`Exit · ${session.plateNumber}`} onClose={onClose}>
      <div className="modal-body">
        <ErrorBanner error={error} />
        {!quote && !error && <Loading text="Calculating fee…" />}
        {quote && (
          <>
            <div className="ticket compact">
              <div className="ticket-row">
                <span>Ticket</span>
                <strong>{quote.ticketNumber}</strong>
              </div>
              <div className="ticket-row">
                <span>Slot</span>
                <span>{session.slotCode}</span>
              </div>
              <div className="ticket-row">
                <span>Entered</span>
                <span>{dateTime(quote.entryTime)}</span>
              </div>
              <div className="ticket-row">
                <span>Parked for</span>
                <span>{duration(quote.entryTime, quote.quotedAt)}</span>
              </div>
              <div className="ticket-row">
                <span>
                  {quote.billedHours} h × {money(quote.hourlyRate)}
                </span>
                <strong className="amount">{money(quote.amount)}</strong>
              </div>
            </div>
            <Field label="Payment method">
              <div className="segmented">
                {PAYMENT_METHODS.map((m) => (
                  <button key={m} type="button" className={method === m ? "active" : ""} onClick={() => setMethod(m)}>
                    {label(m)}
                  </button>
                ))}
              </div>
            </Field>
            <p className="muted small">The final amount is recalculated by the server at the moment of exit.</p>
          </>
        )}
        <div className="form-actions">
          <button className="btn btn-ghost" onClick={onClose} disabled={busy}>
            Cancel
          </button>
          <button className="btn btn-success" onClick={confirm} disabled={busy || !quote}>
            {busy ? "Processing…" : "Collect payment & exit"}
          </button>
        </div>
      </div>
    </Modal>
  );
}

export function Receipt({ session, payment }) {
  return (
    <div className="ticket receipt">
      <div className="ticket-id">RECEIPT</div>
      <h4>{session.ticketNumber}</h4>
      <div className="ticket-row">
        <span>Vehicle</span>
        <strong>{session.plateNumber}</strong>
      </div>
      <div className="ticket-row">
        <span>Slot</span>
        <span>{session.slotCode}</span>
      </div>
      <div className="ticket-row">
        <span>Entry</span>
        <span>{dateTime(session.entryTime)}</span>
      </div>
      <div className="ticket-row">
        <span>Exit</span>
        <span>{dateTime(session.exitTime)}</span>
      </div>
      {payment && (
        <>
          <div className="ticket-row">
            <span>Billed</span>
            <span>
              {payment.billedHours} h × {money(payment.hourlyRate)}
            </span>
          </div>
          <div className="ticket-row">
            <span>Paid ({label(payment.method)})</span>
            <strong className="amount">{money(payment.amount)}</strong>
          </div>
        </>
      )}
    </div>
  );
}
