# SmartPark API

Base URL `http://localhost:8080`. JSON everywhere. Authenticated calls send `Authorization: Bearer <accessToken>`.

Every error has the same shape:
```json
{ "timestamp": "...", "status": 409, "error": "Conflict", "code": "VEHICLE_ALREADY_PARKED",
  "message": "This vehicle is already parked inside", "path": "/api/parking/entry",
  "fieldErrors": { "plateNumber": "..." } }
```
`fieldErrors` only appears for validation failures (400 `VALIDATION_FAILED`). Paged lists return
`{ content, page, size, totalElements, totalPages }`; `size` is capped at 100.

## Public

| Method | Path | Notes |
|---|---|---|
| GET | `/api/health` | `{status:"UP"}` |
| GET | `/api/public/availability` | `{totalSlots, totalAvailable, byType:[{vehicleType,total,available,hourlyRate}]}`. Rate-limited |
| POST | `/api/auth/register` | `{name,email,password,phone,role:"CUSTOMER"\|"OPERATOR",employeeId?,shift?}` → **201** customer + token, **202** operator `{outcome:"PENDING_APPROVAL", registrationReference}` |
| POST | `/api/auth/login` | `{email,password}` → `{accessToken,tokenType,expiresInMs,user}` |
| GET | `/api/auth/registration-status?reference=…` | Status of one operator application |
| POST | `/api/auth/admin/bootstrap` | Header `X-Bootstrap-Secret`; body `{name,email,password,phone}`. One time only |
| GET | `/api/auth/me` | Any signed-in user |

Passwords: 10 to 72 bytes, at least one letter and one digit. Phones: 7 to 15 digits, optional `+`.

## Operator + Admin: `/api/parking/**`

| Method | Path | Body / params | Result |
|---|---|---|---|
| GET | `/dashboard` | | counts, revenue today/total, `byType`, 5 recent sessions |
| GET | `/slots` | | all slots with `currentPlate`, `currentTicket`, `occupiedSince` |
| GET | `/tariffs` | | `[{vehicleType,hourlyRate,updatedAt}]` |
| GET | `/vehicles/selectable` | `search?`, `page`, `size` | customer-registered vehicles that are not parked (gate picker), with `queuePosition` |
| POST | `/entry` | `{vehicleId, slotId?}` | **201** `{outcome:"PARKED", session}` or **202** `{outcome:"QUEUED", queueEntry}` when no slot is free or others of that type are waiting |
| GET | `/queue` | | waiting list in priority order, each with `position` within its type |
| POST | `/queue/{id}/admit` | `{slotId?}` | admit a waiting vehicle (must be #1 of its type and a slot free) → 201 |
| DELETE | `/queue/{id}` | | remove from the waiting list (vehicle left) |
| POST | `/exit` | `{plateNumber, paymentMethod:"CASH"\|"CARD"\|"UPI"}` | completed session with `payment` |
| GET | `/sessions` | `status?=ACTIVE\|COMPLETED`, `search?`, `page`, `size` | paged sessions (tickets) |
| GET | `/sessions/{id}/quote` | | fee if the car left now |
| GET | `/vehicles` | `search?`, `page`, `size` | paged vehicles with `parked` flag |
| GET | `/payments` | `page`, `size` | paged payments |

Plates are normalised: `"pb 11-ab 1234"` is stored as `PB11AB1234`.

Entry/exit error codes: `VEHICLE_NOT_REGISTERED`, `VEHICLE_ALREADY_PARKED`, `NOT_YOUR_TURN` (someone earlier in the
waiting list must go first), `NO_SLOT_AVAILABLE` (a waiting #1 retried while still full), `QUEUE_ENTRY_CLOSED`,
`SLOT_UNAVAILABLE`, `SLOT_TYPE_MISMATCH`,
`ACTIVE_SESSION_NOT_FOUND`, `TARIFF_MISSING`, `CONCURRENT_UPDATE` (safe to retry).

## Admin only: `/api/admin/**`

| Method | Path | Notes |
|---|---|---|
| GET | `/users?role&status&page&size` | |
| PATCH | `/users/{id}/status` | `{status:"ACTIVE"\|"SUSPENDED"}`. Not yourself, not pending accounts |
| POST | `/users/admins` | create another admin |
| GET | `/registration-requests?status&page&size` | operator applications (with `employeeId`, `shift`) |
| GET | `/registration-requests/{id}` | |
| PATCH | `/registration-requests/{id}/approve` | grants OPERATOR |
| PATCH | `/registration-requests/{id}/reject` | `{reason?}` |
| GET | `/audit-logs?page&size` | |
| POST | `/slots` | `{code, zone, slotType, staffId?}`. Starts AVAILABLE |
| PUT | `/slots/{id}` | `{zone, slotType, staffId?}`. Type is locked while occupied |
| PATCH | `/slots/{id}/status` | `{status:"AVAILABLE"\|"OUT_OF_SERVICE"}`. Not while occupied |
| DELETE | `/slots/{id}` | only if the slot never had a session (`SLOT_HAS_HISTORY`) |
| GET / POST | `/staff` | `{name, position:"MANAGER"\|"ATTENDANT"\|"SECURITY"\|"CASHIER", phone?, active?}` |
| PUT / DELETE | `/staff/{id}` | delete unassigns that person's slots first |
| PUT | `/tariffs/{BIKE\|CAR\|SUV\|TRUCK}` | `{hourlyRate}` |
| DELETE | `/vehicles/{id}` | only if no parking history |

## Customer only: `/api/customers/me/**`

The customer is always taken from the token; there is no customer id in any URL.

| Method | Path | Notes |
|---|---|---|
| GET / PUT | `/api/customers/me` | profile; PUT `{name}` only. The phone number is permanent (`PHONE_IMMUTABLE`) |
| GET / POST | `/api/customers/me/vehicles` | POST `{plateNumber, model, vehicleType}`. An existing plate → `PLATE_ALREADY_REGISTERED` |
| DELETE | `/api/customers/me/vehicles/{id}` | someone else's id → 404. Only never-used vehicles; otherwise `VEHICLE_HAS_HISTORY` (stays linked forever) |
| GET | `/api/customers/me/sessions?page&size` | own visits with payments |
