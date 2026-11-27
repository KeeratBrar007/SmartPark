import { useState } from "react";
import { parkingApi } from "../../api/services";
import { useApi } from "../../hooks/useApi";
import { Badge, Empty, ErrorBanner, Loading, PageHeader, Pagination } from "../../components/ui";
import { dateTime, label, money } from "../../utils/format";

export default function PaymentsPage() {
  const [page, setPage] = useState(0);
  const { data, error, loading } = useApi(() => parkingApi.payments({ page, size: 20 }), [page]);
  const pageTotal = data?.content.reduce((sum, p) => sum + (p.status === "SUCCESS" ? Number(p.amount) : 0), 0) ?? 0;

  return (
    <>
      <PageHeader title="Transactions & Payments">
        {data && <span className="muted">This page: {money(pageTotal)}</span>}
      </PageHeader>
      <ErrorBanner error={error} />
      <div className="card">
        {loading && !data && <Loading />}
        {data && data.content.length === 0 && <Empty>No payments yet. Payments are recorded when a vehicle exits.</Empty>}
        {data && data.content.length > 0 && (
          <div className="table-wrap">
            <table>
              <thead>
                <tr>
                  <th>Payment</th>
                  <th>Ticket</th>
                  <th>Vehicle</th>
                  <th>Hours</th>
                  <th>Rate</th>
                  <th>Amount</th>
                  <th>Method</th>
                  <th>Status</th>
                  <th>Paid at</th>
                </tr>
              </thead>
              <tbody>
                {data.content.map((p) => (
                  <tr key={p.id}>
                    <td>PAY-{p.id}</td>
                    <td>{p.ticketNumber}</td>
                    <td>
                      <strong>{p.plateNumber}</strong>
                    </td>
                    <td>{p.billedHours}</td>
                    <td>{money(p.hourlyRate)}</td>
                    <td>
                      <strong>{money(p.amount)}</strong>
                    </td>
                    <td>{label(p.method)}</td>
                    <td>
                      <Badge value={p.status} />
                    </td>
                    <td>{dateTime(p.paidAt)}</td>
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
