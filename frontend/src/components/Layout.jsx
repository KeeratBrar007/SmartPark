import { useState } from "react";
import { NavLink, Outlet, useLocation, useNavigate } from "react-router-dom";
import { useAuth } from "../auth/AuthContext";
import { label } from "../utils/format";

const NAV = [
  { to: "/dashboard", icon: "📊", text: "Dashboard", roles: ["OPERATOR", "ADMIN"] },
  { to: "/gate", icon: "🚦", text: "Entry / Exit", roles: ["OPERATOR", "ADMIN"] },
  { to: "/slots", icon: "🅿️", text: "Parking Slots", roles: ["OPERATOR", "ADMIN"] },
  { to: "/tickets", icon: "🎫", text: "Tickets", roles: ["OPERATOR", "ADMIN"] },
  { to: "/vehicles", icon: "🚗", text: "Vehicles", roles: ["OPERATOR", "ADMIN"] },
  { to: "/payments", icon: "💳", text: "Payments", roles: ["OPERATOR", "ADMIN"] },
  { section: "Administration", roles: ["ADMIN"] },
  { to: "/admin/users", icon: "👥", text: "Users", roles: ["ADMIN"] },
  { to: "/admin/requests", icon: "📝", text: "Operator Requests", roles: ["ADMIN"] },
  { to: "/admin/staff", icon: "👔", text: "Staff", roles: ["ADMIN"] },
  { to: "/admin/tariffs", icon: "💰", text: "Tariffs", roles: ["ADMIN"] },
  { to: "/admin/audit", icon: "🧾", text: "Audit Log", roles: ["ADMIN"] },
  { to: "/my", icon: "🏠", text: "My Parking", roles: ["CUSTOMER"] },
  { to: "/my/history", icon: "🕘", text: "History", roles: ["CUSTOMER"] },
  { to: "/my/profile", icon: "👤", text: "Profile", roles: ["CUSTOMER"] },
];

export default function Layout() {
  const { user, logout } = useAuth();
  const [open, setOpen] = useState(false);
  const navigate = useNavigate();
  const location = useLocation();
  const items = NAV.filter((n) => n.roles.includes(user.role));
  const current = items.find((n) => n.to && location.pathname === n.to) ||
    items.filter((n) => n.to && location.pathname.startsWith(n.to)).sort((a, b) => b.to.length - a.to.length)[0];

  return (
    <div className="app">
      <aside className={`sidebar${open ? " open" : ""}`}>
        <div className="sidebar-header">
          <span className="logo-icon">🅿️</span>
          <h2>SmartPark</h2>
        </div>
        <nav className="nav-menu">
          {items.map((n) =>
            n.section ? (
              <div key={n.section} className="nav-section">
                {n.section}
              </div>
            ) : (
              <NavLink
                key={n.to}
                to={n.to}
                end={n.to === "/my"}
                className={({ isActive }) => `nav-link${isActive ? " active" : ""}`}
                onClick={() => setOpen(false)}
              >
                <span>{n.icon}</span> {n.text}
              </NavLink>
            ),
          )}
        </nav>
      </aside>
      {open && <div className="sidebar-backdrop" onClick={() => setOpen(false)} />}

      <div className="main">
        <header className="navbar">
          <button className="menu-toggle" onClick={() => setOpen((o) => !o)} aria-label="Toggle menu">
            ☰
          </button>
          <h1>{current?.text || "SmartPark"}</h1>
          <div className="navbar-right">
            <div className="profile">
              <div className="avatar">{user.name?.charAt(0).toUpperCase()}</div>
              <div className="profile-text">
                <span className="profile-name">{user.name}</span>
                <span className="profile-role">{label(user.role)}</span>
              </div>
            </div>
            <button
              className="btn btn-ghost btn-sm"
              onClick={() => {
                logout();
                navigate("/login", { replace: true });
              }}
            >
              Log out
            </button>
          </div>
        </header>
        <main className="content">
          <Outlet />
        </main>
      </div>
    </div>
  );
}
