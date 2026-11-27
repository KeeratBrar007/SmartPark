import { useState } from "react";
import { adminApi } from "../../api/services";
import { useApi } from "../../hooks/useApi";
import { Empty, ErrorBanner, Loading, PageHeader, Pagination } from "../../components/ui";
import { dateTime, label } from "../../utils/format";

export default function AuditPage() {
  const [page, setPage] = useState(0);
  const { data, error, loading } = useApi(() => adminApi.auditLogs({ page, size: 50 }), [page]);
  return (
    <>
      <PageHeader title="Audit Log" />
      <p className="muted page-note">Append-only record of sensitive actions. Metadata holds ids and status names only.</p>
      <ErrorBanner error={error} />
      <div className="card">
        {loading && !data && <Loading />}
        {data && data.content.length === 0 && <Empty>Nothing recorded yet.</Empty>}
        {data && data.content.length > 0 && (
          <div className="table-wrap">
            <table>
              <thead>
                <tr>
                  <th>When</th>
                  <th>Who</th>
                  <th>Action</th>
                  <th>Target</th>
                  <th>Details</th>
                </tr>
              </thead>
              <tbody>
                {data.content.map((a) => (
                  <tr key={a.id}>
                    <td className="nowrap">{dateTime(a.occurredAt)}</td>
                    <td>{a.actorName || (a.actorId ? `#${a.actorId}` : <span className="muted">anonymous</span>)}</td>
                    <td>
                      <code>{label(a.action)}</code>
                    </td>
                    <td>{a.targetType ? `${label(a.targetType)}${a.targetId ? ` #${a.targetId}` : ""}` : "—"}</td>
                    <td className="muted small mono">{a.metadata || ""}</td>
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
