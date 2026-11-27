import { Navigate, Route, Routes } from "react-router-dom";
import { homeFor, useAuth } from "./auth/AuthContext";
import RequireRole from "./auth/RequireRole";
import Layout from "./components/Layout";

import LoginPage from "./pages/auth/LoginPage";
import RegisterPage from "./pages/auth/RegisterPage";
import RegistrationStatusPage from "./pages/auth/RegistrationStatusPage";
import AdminBootstrapPage from "./pages/auth/AdminBootstrapPage";

import DashboardPage from "./pages/staff/DashboardPage";
import GatePage from "./pages/staff/GatePage";
import SlotsPage from "./pages/staff/SlotsPage";
import TicketsPage from "./pages/staff/TicketsPage";
import VehiclesPage from "./pages/staff/VehiclesPage";
import PaymentsPage from "./pages/staff/PaymentsPage";

import UsersPage from "./pages/admin/UsersPage";
import RequestsPage from "./pages/admin/RequestsPage";
import StaffPage from "./pages/admin/StaffPage";
import TariffsPage from "./pages/admin/TariffsPage";
import AuditPage from "./pages/admin/AuditPage";

import MyParkingPage from "./pages/customer/MyParkingPage";
import HistoryPage from "./pages/customer/HistoryPage";
import ProfilePage from "./pages/customer/ProfilePage";

function Home() {
  const { user, ready } = useAuth();
  if (!ready) return null;
  return <Navigate to={user ? homeFor(user.role) : "/login"} replace />;
}

export default function App() {
  return (
    <Routes>
      <Route path="/login" element={<LoginPage />} />
      <Route path="/register" element={<RegisterPage />} />
      <Route path="/registration-status" element={<RegistrationStatusPage />} />
      <Route path="/setup-admin" element={<AdminBootstrapPage />} />

      <Route element={<RequireRole roles={["OPERATOR", "ADMIN"]} />}>
        <Route element={<Layout />}>
          <Route path="/dashboard" element={<DashboardPage />} />
          <Route path="/gate" element={<GatePage />} />
          <Route path="/slots" element={<SlotsPage />} />
          <Route path="/tickets" element={<TicketsPage />} />
          <Route path="/vehicles" element={<VehiclesPage />} />
          <Route path="/payments" element={<PaymentsPage />} />
        </Route>
      </Route>

      <Route element={<RequireRole roles={["ADMIN"]} />}>
        <Route element={<Layout />}>
          <Route path="/admin/users" element={<UsersPage />} />
          <Route path="/admin/requests" element={<RequestsPage />} />
          <Route path="/admin/staff" element={<StaffPage />} />
          <Route path="/admin/tariffs" element={<TariffsPage />} />
          <Route path="/admin/audit" element={<AuditPage />} />
        </Route>
      </Route>

      <Route element={<RequireRole roles={["CUSTOMER"]} />}>
        <Route element={<Layout />}>
          <Route path="/my" element={<MyParkingPage />} />
          <Route path="/my/history" element={<HistoryPage />} />
          <Route path="/my/profile" element={<ProfilePage />} />
        </Route>
      </Route>

      <Route path="*" element={<Home />} />
    </Routes>
  );
}
