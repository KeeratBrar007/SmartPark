import { Link } from "react-router-dom";
import { parkingApi } from "../../api/services";
import { useApi } from "../../hooks/useApi";
import { Badge, Empty, ErrorBanner, Loading, StatCard } from "../../components/ui";
import { TYPE_ICON, dateTime, label, money } from "../../utils/format";

export default function DashboardPage() {
  const { data: d, error, loading } = useApi(() => parkingApi.dashboard(), [], { pollMs: 15000 });

  if (loading && !d) return <Loading />;
  if (error && !d) return <ErrorBanner error={error} />;

  const usable = d.totalSlots - d.outOfService;
  const pct = usable ? Math.round((d.occupied / usable) * 100) : 0;

  return (
    <>
      <div className="stats-grid">
        <StatCard icon="🅿️" label="Total Slots" value={d.totalSlots} />
        <StatCard icon="✅" label="Available" value={d.available} tone="green" />
        <StatCard icon="🚫" label="Occupied" value={d.occupied} tone="red" />
        <StatCard icon="🚗" label="Vehicles Inside" value={d.activeSessions} />
        <StatCard icon="⏳" label="Waiting List" value={d.waiting} tone={d.waiting ? "red" : "green"} />
        <StatCard icon="💰" label="Revenue Today" value={money(d.revenueToday)} tone="green" />
        <StatCard icon="📈" label="Revenue (All Time)" value={money(d.revenueTotal)} />
      </div>

      <div className="dashboard-row">
        <div className="card">
          <h3 className="card-title">Slot Occupancy</h3>
          <div className="progress-wrap">
            <div className="progress-bar">
              <div className="progress-fill" style={{ width: pct + "%" }} />
            </div>
            <p className="muted">
              {pct}% occupied ({d.occupied} / {usable} in service)
              {d.outOfService > 0 && ` · ${d.outOfService} out of service`}
            </p>
          </div>
          <table className="table-compact">
            <thead>
              <tr>
                <th>Type</th>
                <th>Free</th>
                <th>Total</th>
                <th>Rate</th>
              </tr>
            </thead>
            <tbody>
              {d.byType.map((t) => (
                <tr key={t.vehicleType}>
                  <td>
                    {TYPE_ICON[t.vehicleType]} {label(t.vehicleType)}
                  </td>
                  <td>
                    <strong>{t.available}</strong>
                  </td>
                  <td>{t.total}</td>
                  <td>{t.hourlyRate ? `${money(t.hourlyRate)}/h` : "—"}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
        <div className="card">
          <div className="card-title-row">
            <h3 className="card-title">Recent Activity</h3>
            <Link to="/tickets" className="muted small">
              View all →
            </Link>
          </div>
          {d.recentSessions.length === 0 ? (
            <Empty>No vehicles yet. Record the first entry from the Entry / Exit screen.</Empty>
          ) : (
            <ul className="recent-list">
              {d.recentSessions.map((s) => (
                <li key={s.id}>
                  <span>
                    <strong>{s.plateNumber}</strong> · {s.model} · {s.slotCode}
                  </span>
                  <span className="recent-meta">
                    <Badge value={s.status} />
                    <span className="muted">{dateTime(s.entryTime)}</span>
                  </span>
                </li>
              ))}
            </ul>
          )}
        </div>
      </div>
      <p className="muted small refresh-note">Refreshes automatically every 15 seconds.</p>
    </>
  );
}
