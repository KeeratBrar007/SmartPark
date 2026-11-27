-- SmartPark initial schema. Flyway creates every table automatically on application start-up;
-- Hibernate only validates it (ddl-auto=validate).
-- No ON DELETE CASCADE anywhere: accounts, parking sessions, payments and audit history are never deleted
-- as a side effect of deleting something else.

-- ===================================================================== accounts

CREATE TABLE users (
    id              BIGSERIAL PRIMARY KEY,
    name            VARCHAR(100) NOT NULL,
    email           VARCHAR(254) NOT NULL,
    password_hash   VARCHAR(100) NOT NULL,
    granted_role    VARCHAR(20)  NOT NULL,
    account_status  VARCHAR(30)  NOT NULL,
    phone           VARCHAR(20)  NOT NULL,
    created_at      TIMESTAMPTZ  NOT NULL,
    updated_at      TIMESTAMPTZ  NOT NULL,
    CONSTRAINT uq_users_email UNIQUE (email),
    CONSTRAINT ck_users_email_lower CHECK (email = lower(email)),
    CONSTRAINT ck_users_role CHECK (granted_role IN ('CUSTOMER', 'OPERATOR', 'ADMIN')),
    CONSTRAINT ck_users_status CHECK (account_status IN ('ACTIVE', 'PENDING_APPROVAL', 'REJECTED', 'SUSPENDED'))
);
CREATE INDEX idx_users_role_status ON users (granted_role, account_status);
CREATE INDEX idx_users_created_at ON users (created_at DESC);

CREATE TABLE registration_requests (
    id                 BIGSERIAL PRIMARY KEY,
    user_id            BIGINT       NOT NULL REFERENCES users (id),
    requested_role     VARCHAR(20)  NOT NULL,
    status             VARCHAR(30)  NOT NULL,
    -- SHA-256 (hex) of the secret reference handed to the applicant; the raw reference is never stored.
    status_token_hash  VARCHAR(64)  NOT NULL,
    submitted_at       TIMESTAMPTZ  NOT NULL,
    reviewed_at        TIMESTAMPTZ,
    reviewed_by        BIGINT REFERENCES users (id),
    rejection_reason   VARCHAR(500),
    CONSTRAINT uq_reg_status_token UNIQUE (status_token_hash),
    -- Only operator (parking staff) accounts go through approval. ADMIN can never be requested.
    CONSTRAINT ck_reg_requested_role CHECK (requested_role IN ('OPERATOR')),
    CONSTRAINT ck_reg_status CHECK (status IN ('PENDING_APPROVAL', 'APPROVED', 'REJECTED')),
    CONSTRAINT ck_reg_review_consistency CHECK (
        (status = 'PENDING_APPROVAL' AND reviewed_at IS NULL AND reviewed_by IS NULL)
        OR (status <> 'PENDING_APPROVAL' AND reviewed_at IS NOT NULL AND reviewed_by IS NOT NULL))
);
CREATE UNIQUE INDEX uq_reg_one_pending_per_user ON registration_requests (user_id) WHERE status = 'PENDING_APPROVAL';
CREATE INDEX idx_reg_status_role ON registration_requests (status, requested_role, submitted_at DESC);

CREATE TABLE operator_profiles (
    id           BIGSERIAL PRIMARY KEY,
    user_id      BIGINT       NOT NULL REFERENCES users (id),
    employee_id  VARCHAR(50)  NOT NULL,
    shift        VARCHAR(20)  NOT NULL,
    created_at   TIMESTAMPTZ  NOT NULL,
    updated_at   TIMESTAMPTZ  NOT NULL,
    CONSTRAINT uq_operator_user UNIQUE (user_id),
    CONSTRAINT uq_operator_employee_id UNIQUE (employee_id),
    CONSTRAINT ck_operator_shift CHECK (shift IN ('MORNING', 'EVENING', 'NIGHT'))
);

-- ===================================================================== parking facility

-- Staff roster (people working at the facility). Not login accounts; slots can be assigned to them.
CREATE TABLE staff_members (
    id          BIGSERIAL PRIMARY KEY,
    name        VARCHAR(100) NOT NULL,
    position    VARCHAR(20)  NOT NULL,
    phone       VARCHAR(20),
    active      BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at  TIMESTAMPTZ  NOT NULL,
    updated_at  TIMESTAMPTZ  NOT NULL,
    CONSTRAINT ck_staff_position CHECK (position IN ('MANAGER', 'ATTENDANT', 'SECURITY', 'CASHIER'))
);

-- Hourly rate per vehicle type (replaces the hard-coded Rs 50/hour).
CREATE TABLE tariffs (
    vehicle_type  VARCHAR(10)   PRIMARY KEY,
    hourly_rate   NUMERIC(10,2) NOT NULL,
    updated_at    TIMESTAMPTZ   NOT NULL,
    updated_by    BIGINT REFERENCES users (id),
    CONSTRAINT ck_tariff_type CHECK (vehicle_type IN ('BIKE', 'CAR', 'SUV', 'TRUCK')),
    CONSTRAINT ck_tariff_rate CHECK (hourly_rate > 0)
);

CREATE TABLE parking_slots (
    id          BIGSERIAL PRIMARY KEY,
    code        VARCHAR(20)  NOT NULL,
    zone        VARCHAR(50)  NOT NULL,
    slot_type   VARCHAR(10)  NOT NULL,
    status      VARCHAR(20)  NOT NULL,
    staff_id    BIGINT REFERENCES staff_members (id),
    created_at  TIMESTAMPTZ  NOT NULL,
    updated_at  TIMESTAMPTZ  NOT NULL,
    CONSTRAINT uq_slots_code UNIQUE (code),
    CONSTRAINT ck_slots_code_upper CHECK (code = upper(code)),
    CONSTRAINT ck_slots_type CHECK (slot_type IN ('BIKE', 'CAR', 'SUV', 'TRUCK')),
    CONSTRAINT ck_slots_status CHECK (status IN ('AVAILABLE', 'OCCUPIED', 'OUT_OF_SERVICE'))
);
CREATE INDEX idx_slots_type_status ON parking_slots (slot_type, status);

CREATE TABLE vehicles (
    id             BIGSERIAL PRIMARY KEY,
    plate_number   VARCHAR(15)  NOT NULL,
    model          VARCHAR(100) NOT NULL,
    vehicle_type   VARCHAR(10)  NOT NULL,
    -- Registered customer who owns the vehicle; NULL for walk-in drivers recorded at the gate.
    owner_user_id  BIGINT REFERENCES users (id),
    owner_name     VARCHAR(100) NOT NULL,
    owner_phone    VARCHAR(20)  NOT NULL,
    created_at     TIMESTAMPTZ  NOT NULL,
    updated_at     TIMESTAMPTZ  NOT NULL,
    CONSTRAINT uq_vehicles_plate UNIQUE (plate_number),
    CONSTRAINT ck_vehicles_plate_format CHECK (plate_number ~ '^[A-Z0-9]{4,15}$'),
    CONSTRAINT ck_vehicles_type CHECK (vehicle_type IN ('BIKE', 'CAR', 'SUV', 'TRUCK'))
);
CREATE INDEX idx_vehicles_owner ON vehicles (owner_user_id);

CREATE SEQUENCE ticket_number_seq START WITH 1001;

-- One row per visit: replaces the old TICKET table plus VEHICLE.Arrival_Time / Exit_Time.
CREATE TABLE parking_sessions (
    id             BIGSERIAL PRIMARY KEY,
    ticket_number  VARCHAR(20)  NOT NULL,
    vehicle_id     BIGINT       NOT NULL REFERENCES vehicles (id),
    slot_id        BIGINT       NOT NULL REFERENCES parking_slots (id),
    entry_time     TIMESTAMPTZ  NOT NULL,
    exit_time      TIMESTAMPTZ,
    status         VARCHAR(20)  NOT NULL,
    entered_by     BIGINT       NOT NULL REFERENCES users (id),
    exited_by      BIGINT REFERENCES users (id),
    created_at     TIMESTAMPTZ  NOT NULL,
    updated_at     TIMESTAMPTZ  NOT NULL,
    CONSTRAINT uq_session_ticket UNIQUE (ticket_number),
    CONSTRAINT ck_session_status CHECK (status IN ('ACTIVE', 'COMPLETED')),
    CONSTRAINT ck_session_exit_consistency CHECK (
        (status = 'ACTIVE' AND exit_time IS NULL AND exited_by IS NULL)
        OR (status = 'COMPLETED' AND exit_time IS NOT NULL AND exited_by IS NOT NULL AND exit_time >= entry_time))
);
-- Double-parking protection enforced by the database, independent of application logic:
-- a vehicle can be inside only once, and a slot can hold only one live session.
CREATE UNIQUE INDEX uq_session_active_vehicle ON parking_sessions (vehicle_id) WHERE status = 'ACTIVE';
CREATE UNIQUE INDEX uq_session_active_slot ON parking_sessions (slot_id) WHERE status = 'ACTIVE';
CREATE INDEX idx_session_status_entry ON parking_sessions (status, entry_time DESC);
CREATE INDEX idx_session_vehicle ON parking_sessions (vehicle_id, entry_time DESC);

-- Replaces the old TRANSACTIONS + PAYMENT pair: exactly one payment per completed session.
CREATE TABLE payments (
    id            BIGSERIAL PRIMARY KEY,
    session_id    BIGINT        NOT NULL REFERENCES parking_sessions (id),
    amount        NUMERIC(10,2) NOT NULL,
    billed_hours  INTEGER       NOT NULL,
    hourly_rate   NUMERIC(10,2) NOT NULL,
    method        VARCHAR(10)   NOT NULL,
    status        VARCHAR(10)   NOT NULL,
    recorded_by   BIGINT        NOT NULL REFERENCES users (id),
    paid_at       TIMESTAMPTZ   NOT NULL,
    CONSTRAINT uq_payment_session UNIQUE (session_id),
    CONSTRAINT ck_payment_amount CHECK (amount >= 0),
    CONSTRAINT ck_payment_hours CHECK (billed_hours >= 1),
    CONSTRAINT ck_payment_rate CHECK (hourly_rate > 0),
    CONSTRAINT ck_payment_method CHECK (method IN ('CASH', 'CARD', 'UPI')),
    CONSTRAINT ck_payment_status CHECK (status IN ('SUCCESS', 'PENDING', 'FAILED'))
);
CREATE INDEX idx_payment_paid_at ON payments (paid_at DESC);

-- ===================================================================== audit + bootstrap

CREATE TABLE audit_logs (
    id           BIGSERIAL PRIMARY KEY,
    actor_id     BIGINT REFERENCES users (id),
    action       VARCHAR(60)  NOT NULL,
    target_type  VARCHAR(50),
    target_id    BIGINT,
    -- Safe metadata only (ids, status names). Never passwords, tokens or secrets.
    metadata     VARCHAR(1000),
    occurred_at  TIMESTAMPTZ  NOT NULL
);
CREATE INDEX idx_audit_occurred ON audit_logs (occurred_at DESC);
CREATE INDEX idx_audit_action ON audit_logs (action);
CREATE INDEX idx_audit_actor ON audit_logs (actor_id);

-- Single-row state that makes the first-admin bootstrap one-time and concurrency-safe
-- (the row is locked with SELECT ... FOR UPDATE during provisioning).
CREATE TABLE bootstrap_state (
    id                    INTEGER PRIMARY KEY,
    consumed              BOOLEAN     NOT NULL,
    consumed_at           TIMESTAMPTZ,
    consumed_by_user_id   BIGINT REFERENCES users (id),
    CONSTRAINT ck_bootstrap_single_row CHECK (id = 1)
);
INSERT INTO bootstrap_state (id, consumed) VALUES (1, FALSE);
