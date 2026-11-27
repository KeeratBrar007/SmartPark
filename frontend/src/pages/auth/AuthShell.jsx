import { Link } from "react-router-dom";

export default function AuthShell({ title, subtitle, children, aside, footer }) {
  return (
    <div className="auth-page">
      <div className={`auth-wrap${aside ? " with-aside" : ""}`}>
        <div className="auth-card">
          <Link to="/login" className="auth-brand">
            <span className="logo-icon">🅿️</span> SmartPark
          </Link>
          <h1>{title}</h1>
          {subtitle && <p className="muted auth-sub">{subtitle}</p>}
          {children}
          {footer && <div className="auth-footer">{footer}</div>}
        </div>
        {aside && <div className="auth-aside">{aside}</div>}
      </div>
    </div>
  );
}
