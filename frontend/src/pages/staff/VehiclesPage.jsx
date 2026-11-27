import { useEffect, useState } from "react";
import { adminApi, parkingApi } from "../../api/services";
import { useApi } from "../../hooks/useApi";
import { useAuth } from "../../auth/AuthContext";
import { useToast } from "../../components/Toast";
import { ConfirmModal } from "../../components/Modal";
import { Empty, ErrorBanner, Loading, PageHeader, Pagination } from "../../components/ui";
import { TYPE_ICON, date, label } from "../../utils/format";
import { useDebounced } from "../../hooks/useDebounced";

export default function VehiclesPage() {
  const { user } = useAuth();
  const notify = useToast();
  const [search, setSearch] = useState("");
  const [page, setPage] = useState(0);
  const q = useDebounced(search);
  const { data, error, loading, reload } = useApi(() => parkingApi.vehicles({ search: q, page, size: 20 }), [q, page]);
  const [deleting, setDeleting] = useState(null);
  const [busy, setBusy] = useState(false);
  const [actionError, setActionError] = useState(null);

  useEffect(() => setPage(0), [q]);

  async function remove() {
    setBusy(true);
    setActionError(null);
    try {
      await adminApi.deleteVehicle(deleting.id);
      notify(`Vehicle ${deleting.plateNumber} deleted`);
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
      <PageHeader title="Vehicles">
        <input className="filter" placeholder="Search plate, model or owner…" value={search} onChange={(e) => setSearch(e.target.value)} />
      </PageHeader>
      <ErrorBanner error={error || actionError} />
      <div className="card">
        {loading && !data && <Loading />}
        {data && data.content.length === 0 && <Empty>No vehicles found.</Empty>}
        {data && data.content.length > 0 && (
          <div className="table-wrap">
            <table>
              <thead>
                <tr>
                  <th>Plate</th>
                  <th>Model</th>
                  <th>Type</th>
                  <th>Owner</th>
                  <th>Phone</th>
                  <th>Account</th>
                  <th>Status</th>
                  <th>Since</th>
                  {user.role === "ADMIN" && <th />}
                </tr>
              </thead>
              <tbody>
                {data.content.map((v) => (
                  <tr key={v.id}>
                    <td>
                      <strong>{v.plateNumber}</strong>
                    </td>
                    <td>{v.model}</td>
                    <td>
                      {TYPE_ICON[v.vehicleType]} {label(v.vehicleType)}
                    </td>
                    <td>{v.ownerName}</td>
                    <td>{v.ownerPhone}</td>
                    <td>{v.ownerUserId ? <span className="badge badge-info">Registered</span> : <span className="muted">Walk-in</span>}</td>
                    <td>
                      {v.parked ? (
                        <span className="badge badge-danger">Parked</span>
                      ) : v.queuePosition ? (
                        <span className="badge badge-warn">Waiting #{v.queuePosition}</span>
                      ) : (
                        <span className="muted">Not parked</span>
                      )}
                    </td>
                    <td>{date(v.createdAt)}</td>
                    {user.role === "ADMIN" && (
                      <td>
                        <button className="btn btn-danger btn-sm" onClick={() => setDeleting(v)} disabled={v.parked}>
                          Delete
                        </button>
                      </td>
                    )}
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
        <Pagination page={data} onPage={setPage} />
      </div>
      {deleting && (
        <ConfirmModal
          title={`Delete ${deleting.plateNumber}?`}
          message="Only vehicles with no parking history can be deleted."
          danger
          busy={busy}
          confirmLabel="Delete"
          onClose={() => setDeleting(null)}
          onConfirm={remove}
        />
      )}
    </>
  );
}
