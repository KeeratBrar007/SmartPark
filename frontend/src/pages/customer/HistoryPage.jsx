import { useState } from "react";
import { customerApi } from "../../api/services";
import { useApi } from "../../hooks/useApi";
import { Badge, Empty, ErrorBanner, Loading, PageHeader, Pagination } from "../../components/ui";
import { dateTime, duration, label, money } from "../../utils/format";

export default function HistoryPage() {
  const [page, setPage] = useState(0);
  const { data, error, loading } = useApi(() => customerApi.sessions({ page, size: 20 }), [page]);
  return (
    <>
      <PageHeader title="Parking History" />
      <ErrorBanner error={error} />
      <div className="card">
        {loading && !data && <Loading />}
        {data && data.content.length === 0 && <Empty>No visits yet for the vehicles on your account.</Empty>}
        {data && data.content.length > 0 && (
          <div className="table-wrap">
            <table>
              <thead>
                <tr>
                  <th>Ticket</th>
                  <th>Vehicle</th>
                  <th>Slot</th>
                  <th>Entry</th>
                  <th>Exit</th>
                  <th>Duration</th>
                  <th>Paid</th>
                  <th>Status</th>
                </tr>
              </thead>
              <tbody>
                {data.content.map((s) => (
                  <tr key={s.id}>
                    <td>{s.ticketNumber}</td>
                    <td>
                      <strong>{s.plateNumber}</strong>
                    </td>
                    <td>{s.slotCode}</td>
                    <td>{dateTime(s.entryTime)}</td>
                    <td>{dateTime(s.exitTime)}</td>
                    <td>{duration(s.entryTime, s.exitTime)}</td>
                    <td>{s.payment ? `${money(s.payment.amount)} · ${label(s.payment.method)}` : "—"}</td>
                    <td>
                      <Badge value={s.status} />
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
        <Pagination page={data} onPage={setPage} />
      </div>
    </>
  );
}
