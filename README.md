# SmartPark: Parking Management System

The Smart Parking Management System, rebuilt as:

| | Before | Now |
|---|---|---|
| Backend | Node.js + Express, raw SQL callbacks | **Spring Boot 4.1 · Java 21 · Spring Security (JWT) · Spring Data JPA** |
| Database | MySQL, `schema.sql` run by hand | **PostgreSQL. Flyway creates every table automatically on first start** |
| Frontend | One HTML page + `script.js` | **React 19 + Vite + React Router** |
| Auth | None (anyone could call every endpoint) | Login, roles, approval workflow, rate limiting, audit log (same model as MediSynth) |

```
smartpark/
├── backend/      Spring Boot API (structure mirrors medisynth-backend)
│   ├── src/main/java/com/personal/smartpark/
│   │   ├── DTO/  config/  controller/  exception/  model/  repo/  service/  validation/
│   └── src/main/resources/db/migration/   V1__initial_schema.sql, V2__seed_facility.sql
└── frontend/     React + Vite app
    └── src/  api/  auth/  components/  hooks/  pages/{auth,staff,admin,customer}/  utils/
```

---

## 1. Run it

You need **JDK 21**, **Node 20+**, and **PostgreSQL 14+** (or Docker).

### 1.1 Database (empty database only, no tables)

```bash
# Option A: your own PostgreSQL
createdb -U postgres smartpark
createdb -U postgres smartpark_test        # only for `./mvnw test` (the tests wipe it)

# Option B: Docker (creates both databases)
cd backend
export DB_PASSWORD='choose-a-password'
docker compose up -d
```

You do **not** run any SQL yourself. On start-up, Flyway applies
`V1__initial_schema.sql` (all 11 tables, constraints, indexes) and `V2__seed_facility.sql`
(tariffs, 3 staff members, 12 slots in Blocks A to D). It records what it ran in `flyway_schema_history`,
so each script runs exactly once. Later schema changes go in a new `V3__....sql`; never edit V1 or V2.

### 1.2 Backend

```bash
cd backend
cp .env.example .env
# edit .env:
#   DB_PASSWORD=...                       your postgres password
#   JWT_SECRET=$(openssl rand -base64 48)
#   ADMIN_BOOTSTRAP_SECRET=$(openssl rand -hex 32)   only until the first admin exists
./mvnw spring-boot:run          # Windows: mvnw.cmd spring-boot:run
```
API at <http://localhost:8080>. Health check: `GET /api/health`.
The app refuses to start without `DB_PASSWORD` and a valid `JWT_SECRET`, as MediSynth does.

### 1.3 Frontend

```bash
cd frontend
cp .env.example .env            # VITE_API_BASE_URL=http://localhost:8080
npm install
npm run dev                     # http://localhost:5173
```

### 1.4 First admin (one time)

1. With `ADMIN_BOOTSTRAP_SECRET` set in the backend `.env`, open <http://localhost:5173/setup-admin>.
2. Enter the secret and the admin's details. This works **once**; the endpoint then stays closed for good.
3. Remove `ADMIN_BOOTSTRAP_SECRET` from `.env` and restart the backend.

More admins are created from **Users → Add Admin**.

---

## 2. Roles and screens

| Role | How you get it | What you can do |
|---|---|---|
| **Customer** | Register: active immediately | Register own vehicles, see where they are parked or their waiting-list position, history, profile |
| **Operator** (gate staff) | Register as operator → admin approves | Dashboard, pick a registered vehicle to issue a ticket, priority waiting list, exit/payment, slot map, tickets, payments |
| **Admin** | Bootstrap, or created by another admin | Everything operators can do, plus users, operator approvals, staff roster, slots, tariffs, audit log |

The login page shows live, public availability per vehicle type (counts and rates only).

### Gate flow (V3)
1. **Customers register their vehicles** in the app (plate, model, type). Only those vehicles can enter.
2. **The gate keeper never types vehicle details.** On *Entry / Exit* they search the registered vehicles
   (by plate, owner name, phone or model), pick one, and press **Issue ticket**.
3. **No free slot of that type → priority waiting list.** The vehicle is added automatically (first come, first
   served per type). While anyone of a type is waiting, newcomers of that type queue behind them even if a slot
   frees up. Only **#1** can be admitted (**Admit** lights up when a slot of its type is free); **Remove** takes
   a vehicle that left off the list. Customers see "Waiting list #n" on their vehicles.

### Permanent identity (V3)
- **A plate belongs to one customer forever.** It can't be registered by anyone else, and its plate, type, owner
  and phone can't change. A vehicle can only be removed if it has *never* been used (a typo fix).
- **A user's phone number never changes** after registration. The profile screen only edits the name.
- Both rules are enforced by **database triggers**, not just the API, so even a manual SQL `UPDATE` is refused.

---

## 3. What changed from the original, and why

**Correctness**
- **Entry and exit are single transactions.** The Node version ran 4 to 6 separate queries with no transaction, so a
  failure part-way left a slot occupied with no ticket, or a ticket with no payment.
- **No double parking.** Two database unique indexes allow one active session per vehicle and one per slot.
  Slot allocation uses `SELECT … FOR UPDATE SKIP LOCKED`, so two gates at the same moment get different slots.
- **Slots can't be toggled by hand.** Clicking a slot used to flip `Is_Occupied` freely. Occupancy now changes only
  through entry/exit. Admins can only switch AVAILABLE ↔ OUT_OF_SERVICE, and never while a car is parked there.
- **Vehicles can come back.** `Vehicle_No` was the primary key, so a returning car hit a duplicate-key error. Visits now
  live in `parking_sessions`; the vehicle row is reused.
- **Fees come from the server.** Every started hour is billed (minimum 1 hour), at a **rate per vehicle type**
  (tariffs table, editable by admins) instead of a hard-coded ₹50. The client never sends an amount.
- **Slot type matching.** Bikes go to bike slots, trucks to truck slots.
- **No cascade deletes.** Deleting a user used to silently delete their vehicles, tickets and payments. Now, anything
  with history is kept: slots go out of service, and customers' vehicles are detached instead of deleted.

**Security (same as MediSynth):** BCrypt (strength 12), stateless HS256 JWT, role and account status reloaded from
the DB on every request (a suspended user is cut off immediately), rate limits on login, register, status check,
bootstrap and the public endpoint, one-time constant-time-checked admin bootstrap, an approval workflow with a secret
status reference (only its SHA-256 is stored), DTO-only binding (no mass assignment of role or status), IDOR-safe
`/me` endpoints, strict CORS (no wildcards), a single safe error format (no stack traces or SQL), and an audit log.

**Frontend:** React Router with role-based routes, a token held in `sessionStorage` (auto-logout on 401), field-level
validation errors from the API, toasts and confirm dialogs instead of `alert()` / `confirm()` / `prompt()`, a
fee-quote-then-exit dialog with a printable receipt, search and pagination, auto-refreshing dashboard and slot map,
and a mobile layout. The original design (colours, sidebar, slot tiles, ticket cards) is kept.

**Old → new mapping:** `USER` → `users` (role CUSTOMER) · `VEHICLE` → `vehicles` · `TICKET` + arrival/exit
times → `parking_sessions` · `TRANSACTIONS` + `PAYMENT` → `payments` · `STAFF` → `staff_members` ·
`PARKING_SLOT` → `parking_slots`.

---

## 4. Tests

```bash
cd backend
./mvnw test     # needs the smartpark_test database (see 1.1); it is wiped before every test
```
Covers: registration and approval, the bootstrap (wrong secret, once only), role boundaries, forged, expired and
tampered tokens, a token's role claim being ignored, IDOR between customers, the entry → quote → exit → payment
flow, double entry, a full vehicle type, slot type mismatch, **6 concurrent entries for 5 slots**, slot rules,
tariff changes, plus unit tests for the fee rules, JWT service and password policy.

## 5. Status: please read

- **Frontend:** bundled cleanly, and every screen was rendered in headless Chromium against a mocked API that
  returns the backend's response shapes (admin, operator and customer flows), with zero console errors.
  `npm install` was not run here, so do a first `npm run build` yourself.
- **Database:** both migrations were run against PostgreSQL 16, and the double-parking and exit constraints were
  checked directly.
- **Backend:** written to MediSynth's exact pom, structure and security classes, and every file parses. It has
  **not been compiled or run** here because Maven Central was not reachable from this environment. Run
  `./mvnw test` first; if anything fails, the likely causes are small API-name differences, as with MediSynth.
