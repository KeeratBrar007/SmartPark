import { useState } from "react";
import { adminApi, parkingApi } from "../../api/services";
import { useApi } from "../../hooks/useApi";
import { useToast } from "../../components/Toast";
import { ErrorBanner, Loading, PageHeader } from "../../components/ui";
import { TYPE_ICON, dateTime, label, money } from "../../utils/format";

function TariffRow({ tariff, onSaved }) {
  const notify = useToast();
  const [value, setValue] = useState(String(tariff.hourlyRate));
  const [error, setError] = useState(null);
  const [busy, setBusy] = useState(false);
  const dirty = Number(value) !== Number(tariff.hourlyRate);

  async function save() {
    setBusy(true);
    setError(null);
    try {
      await adminApi.updateTariff(tariff.vehicleType, Number(value));
      notify(`${label(tariff.vehicleType)} rate set to ${money(value)}/h`);
      onSaved();
    } catch (err) {
      setError(err.fieldErrors?.hourlyRate || err.message);
    } finally {
      setBusy(false);
    }
  }

  return (
    <tr>
      <td>
        {TYPE_ICON[tariff.vehicleType]} <strong>{label(tariff.vehicleType)}</strong>
      </td>
      <td>
        <div className="inline-input">
          <span>₹</span>
          <input type="number" min="1" step="0.5" value={value} onChange={(e) => setValue(e.target.value)} />
          <span className="muted">/ hour</span>
        </div>
        {error && <small className="field-error">{error}</small>}
      </td>
      <td className="muted">{dateTime(tariff.updatedAt)}</td>
      <td>
        <button className="btn btn-primary btn-sm" disabled={!dirty || busy || !value} onClick={save}>
          {busy ? "Saving…" : "Save"}
        </button>
      </td>
    </tr>
  );
}

export default function TariffsPage() {
  const { data, error, loading, reload } = useApi(() => parkingApi.tariffs(), []);
  return (
    <>
      <PageHeader title="Tariffs" />
      <p className="muted page-note">
        Every started hour is charged, with a minimum of one hour. A new rate applies to exits processed after you save
        it; payments already recorded keep the rate they were billed at.
      </p>
      <ErrorBanner error={error} />
      <div className="card">
        {loading && !data && <Loading />}
        {data && (
          <div className="table-wrap">
            <table>
              <thead>
                <tr>
                  <th>Vehicle type</th>
                  <th>Hourly rate</th>
                  <th>Last changed</th>
                  <th />
                </tr>
              </thead>
              <tbody>
                {data.map((t) => (
                  <TariffRow key={`${t.vehicleType}-${t.updatedAt}`} tariff={t} onSaved={() => reload(true)} />
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>
    </>
  );
}
