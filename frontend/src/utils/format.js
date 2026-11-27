const inr = new Intl.NumberFormat("en-IN", { style: "currency", currency: "INR", minimumFractionDigits: 2 });

export const money = (v) => (v === null || v === undefined ? "—" : inr.format(Number(v)));

export const dateTime = (iso) =>
  iso ? new Date(iso).toLocaleString("en-IN", { dateStyle: "medium", timeStyle: "short" }) : "—";

export const date = (iso) => (iso ? new Date(iso).toLocaleDateString("en-IN", { dateStyle: "medium" }) : "—");

/** "2h 05m" between two ISO instants (or until now). */
export function duration(fromIso, toIso) {
  if (!fromIso) return "—";
  const ms = Math.max(0, (toIso ? new Date(toIso) : new Date()) - new Date(fromIso));
  const mins = Math.floor(ms / 60000);
  const h = Math.floor(mins / 60);
  const m = mins % 60;
  return h ? `${h}h ${String(m).padStart(2, "0")}m` : `${m}m`;
}

const ACRONYMS = new Set(["SUV", "UPI"]);

/** OUT_OF_SERVICE -> "Out of service", SUV -> "SUV" */
export const label = (v) => {
  if (!v) return "—";
  if (ACRONYMS.has(v)) return v;
  return v.charAt(0) + v.slice(1).toLowerCase().replaceAll("_", " ");
};

/** Format a stored plate (PB11AB1234) for display. Kept simple: the backend stores letters and digits only. */
export const plate = (p) => p || "—";

export const VEHICLE_TYPES = ["CAR", "BIKE", "SUV", "TRUCK"];
export const PAYMENT_METHODS = ["CASH", "CARD", "UPI"];
export const STAFF_POSITIONS = ["MANAGER", "ATTENDANT", "SECURITY", "CASHIER"];
export const SHIFTS = ["MORNING", "EVENING", "NIGHT"];

export const TYPE_ICON = { CAR: "🚗", BIKE: "🏍️", SUV: "🚙", TRUCK: "🚚" };
