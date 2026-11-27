import { api, request } from "./client";

// One function per backend endpoint, grouped by area. See backend/docs/API.md.

export const authApi = {
  login: (email, password) => request("/api/auth/login", { method: "POST", body: { email, password }, auth: false }),
  register: (form) => request("/api/auth/register", { method: "POST", body: form, auth: false }),
  me: () => api.get("/api/auth/me"),
  registrationStatus: (reference) =>
    request("/api/auth/registration-status", { query: { reference }, auth: false }),
  // The secret goes in a header, typed by the developer at runtime. It is never stored in the bundle.
  bootstrapAdmin: (secret, form) =>
    request("/api/auth/admin/bootstrap", {
      method: "POST",
      body: form,
      auth: false,
      headers: { "X-Bootstrap-Secret": secret },
    }),
};

export const publicApi = {
  availability: () => request("/api/public/availability", { auth: false }),
};

export const parkingApi = {
  dashboard: () => api.get("/api/parking/dashboard"),
  slots: () => api.get("/api/parking/slots"),
  tariffs: () => api.get("/api/parking/tariffs"),
  // Gate keeper picks a customer-registered vehicle; the backend parks it or puts it on the waiting list.
  entry: (vehicleId, slotId) => api.post("/api/parking/entry", { vehicleId, slotId: slotId || undefined }),
  selectableVehicles: (params) => api.get("/api/parking/vehicles/selectable", params),
  queue: () => api.get("/api/parking/queue"),
  admit: (queueId, slotId) => api.post(`/api/parking/queue/${queueId}/admit`, { slotId: slotId || undefined }),
  cancelQueue: (queueId) => api.del(`/api/parking/queue/${queueId}`),
  exit: (plateNumber, paymentMethod) => api.post("/api/parking/exit", { plateNumber, paymentMethod }),
  sessions: (params) => api.get("/api/parking/sessions", params),
  quote: (sessionId) => api.get(`/api/parking/sessions/${sessionId}/quote`),
  vehicles: (params) => api.get("/api/parking/vehicles", params),
  payments: (params) => api.get("/api/parking/payments", params),
};

export const adminApi = {
  users: (params) => api.get("/api/admin/users", params),
  setUserStatus: (id, status) => api.patch(`/api/admin/users/${id}/status`, { status }),
  createAdmin: (form) => api.post("/api/admin/users/admins", form),
  requests: (params) => api.get("/api/admin/registration-requests", params),
  approve: (id) => api.patch(`/api/admin/registration-requests/${id}/approve`, {}),
  reject: (id, reason) => api.patch(`/api/admin/registration-requests/${id}/reject`, { reason }),
  auditLogs: (params) => api.get("/api/admin/audit-logs", params),
  createSlot: (body) => api.post("/api/admin/slots", body),
  updateSlot: (id, body) => api.put(`/api/admin/slots/${id}`, body),
  setSlotStatus: (id, status) => api.patch(`/api/admin/slots/${id}/status`, { status }),
  deleteSlot: (id) => api.del(`/api/admin/slots/${id}`),
  staff: () => api.get("/api/admin/staff"),
  createStaff: (body) => api.post("/api/admin/staff", body),
  updateStaff: (id, body) => api.put(`/api/admin/staff/${id}`, body),
  deleteStaff: (id) => api.del(`/api/admin/staff/${id}`),
  updateTariff: (type, hourlyRate) => api.put(`/api/admin/tariffs/${type}`, { hourlyRate }),
  deleteVehicle: (id) => api.del(`/api/admin/vehicles/${id}`),
};

export const customerApi = {
  profile: () => api.get("/api/customers/me"),
  updateProfile: (name) => api.put("/api/customers/me", { name }),
  vehicles: () => api.get("/api/customers/me/vehicles"),
  addVehicle: (body) => api.post("/api/customers/me/vehicles", body),
  removeVehicle: (id) => api.del(`/api/customers/me/vehicles/${id}`),
  sessions: (params) => api.get("/api/customers/me/sessions", params),
};
