import { useEffect, useState } from "react";
import { parkingApi } from "../../api/services";
import { useApi } from "../../hooks/useApi";
import { useDebounced } from "../../hooks/useDebounced";
import { Badge, Empty, ErrorBanner, Loading, PageHeader, Pagination } from "../../components/ui";
import { TYPE_ICON, dateTime, duration, money } from "../../utils/format";
import ExitDialog from "./ExitDialog";

const FILTERS = [
  { value: "", text: "All" },
  { value: "ACTIVE", text: "Parked now" },
  { value: "COMPLETED", text: "Completed" },
];

export default function TicketsPage() {
  const [status, setStatus] = useState("ACTIVE");
  const [search, setSearch] = useState("");
  const [page, setPage] = useState(0);
  const q = useDebounced(search);
  const { data, error, loading, reload } = useApi(
    () => parkingApi.sessions({ status, search: q, page, size: 24 }),
    [status, q, page],
  );
  const [exiting, setExiting] = useState(null);

  useEffect(() => setPage(0), [status, q]);

  return (
    <>
      <PageHeader title="Tickets">
        <div className="segmented small">
          {FILTERS.map((f) => (
            <button key={f.value} className={status === f.value ? "active" : ""} onClick={() => setStatus(f.value)}>
              {f.text}
            </button>
          ))}
        </div>
        <input className="filter" placeholder="Search plate or ticket…" value={search} onChange={(e) => setSearch(e.target.value)} />
      </PageHeader>
      <ErrorBanner error={error} />
      {loading && !data && <Loading />}
      {data && data.content.length === 0 && <Empty>No tickets found.</Empty>}
      <div className="tickets-grid">
        {data?.content.map((t) => (
          <div key={t.id} className={`ticket ${t.status === "ACTIVE" ? "is-active" : ""}`}>
            <div className="ticket-head">
              <span className="ticket-id">TICKET</span>
              <Badge value={t.status} />
            </div>
            <h4>{t.ticketNumber}</h4>
            <div className="ticket-row">
              <span>Vehicle</span>
              <span>
                {TYPE_ICON[t.vehicleType]} <strong>{t.plateNumber}</strong>
              </span>
            </div>
            <div className="ticket-row">
              <span>Owner</span>
              <span>{t.ownerName}</span>
            </div>
            <div className="ticket-row">
              <span>Slot</span>
              <span>
                <strong>{t.slotCode}</strong> · {t.zone}
              </span>
            </div>
            <div className="ticket-row">
              <span>Entry</span>
              <span>{dateTime(t.entryTime)}</span>
            </div>
            <div className="ticket-row">
              <span>{t.exitTime ? "Exit" : "Parked for"}</span>
              <span>{t.exitTime ? dateTime(t.exitTime) : duration(t.entryTime)}</span>
            </div>
            {t.payment && (
              <div className="ticket-row">
                <span>Paid</span>
                <strong>{money(t.payment.amount)}</strong>
              </div>
            )}
            {t.status === "ACTIVE" && (
              <button className="btn btn-success btn-sm btn-block" onClick={() => setExiting(t)}>
                Process exit
              </button>
            )}
          </div>
        ))}
      </div>
      <Pagination page={data} onPage={setPage} />
      {exiting && <ExitDialog session={exiting} onClose={() => setExiting(null)} onDone={() => reload(true)} />}
    </>
  );
}
