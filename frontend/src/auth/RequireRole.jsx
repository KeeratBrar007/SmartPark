import { Navigate, Outlet, useLocation } from "react-router-dom";
import { homeFor, useAuth } from "./AuthContext";

/** Route guard. UX only: it hides screens; the server enforces the real rules. */
export default function RequireRole({ roles }) {
  const { user, ready } = useAuth();
  const location = useLocation();
  if (!ready) return <div className="center-screen muted">Loading…</div>;
  if (!user) return <Navigate to="/login" replace state={{ from: location.pathname }} />;
  if (roles && !roles.includes(user.role)) return <Navigate to={homeFor(user.role)} replace />;
  return <Outlet />;
}
