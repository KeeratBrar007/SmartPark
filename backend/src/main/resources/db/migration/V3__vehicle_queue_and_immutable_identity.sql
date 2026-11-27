-- V3: registered-vehicles-only gate flow, a priority waiting list, and permanent plate/owner/phone bindings.
-- V1 and V2 are never edited (Flyway checksums them); this migration only adds to them.

-- ===================================================================== permanent identity

-- A user's phone number is fixed at registration and can never change (enforced by the database itself,
-- so no code path, admin tool or manual UPDATE can change it).
CREATE FUNCTION forbid_user_phone_change() RETURNS trigger AS $$
BEGIN
    IF NEW.phone IS DISTINCT FROM OLD.phone THEN
        RAISE EXCEPTION 'ck_users_phone_immutable: a phone number cannot be changed after registration'
            USING ERRCODE = '23514';
    END IF;
    RETURN NEW;
END
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_users_phone_immutable
    BEFORE UPDATE OF phone ON users
    FOR EACH ROW EXECUTE FUNCTION forbid_user_phone_change();

-- A registered plate belongs to the same customer forever: plate, owner, owner phone and type never change.
CREATE FUNCTION forbid_vehicle_identity_change() RETURNS trigger AS $$
BEGIN
    IF NEW.plate_number IS DISTINCT FROM OLD.plate_number
        OR (OLD.owner_user_id IS NOT NULL AND NEW.owner_user_id IS DISTINCT FROM OLD.owner_user_id)
        OR NEW.owner_phone IS DISTINCT FROM OLD.owner_phone
        OR NEW.vehicle_type IS DISTINCT FROM OLD.vehicle_type THEN
        RAISE EXCEPTION 'ck_vehicles_identity_immutable: a registered vehicle''s plate, owner, phone and type cannot be changed'
            USING ERRCODE = '23514';
    END IF;
    RETURN NEW;
END
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_vehicles_identity_immutable
    BEFORE UPDATE ON vehicles
    FOR EACH ROW EXECUTE FUNCTION forbid_vehicle_identity_change();

-- From now on every vehicle must belong to a customer account (no more walk-ins typed in at the gate).
-- NOT VALID: older walk-in rows are kept for history but no new ones can be created.
ALTER TABLE vehicles ADD CONSTRAINT ck_vehicles_registered_owner CHECK (owner_user_id IS NOT NULL) NOT VALID;

-- ===================================================================== priority waiting list

-- When no slot of a vehicle's type is free, the vehicle waits here. First come, first served per type.
CREATE TABLE parking_queue (
    id            BIGSERIAL PRIMARY KEY,
    vehicle_id    BIGINT       NOT NULL REFERENCES vehicles (id),
    vehicle_type  VARCHAR(10)  NOT NULL,
    status        VARCHAR(20)  NOT NULL,
    requested_at  TIMESTAMPTZ  NOT NULL,
    requested_by  BIGINT       NOT NULL REFERENCES users (id),
    resolved_at   TIMESTAMPTZ,
    resolved_by   BIGINT REFERENCES users (id),
    session_id    BIGINT REFERENCES parking_sessions (id),
    CONSTRAINT ck_queue_type CHECK (vehicle_type IN ('BIKE', 'CAR', 'SUV', 'TRUCK')),
    CONSTRAINT ck_queue_status CHECK (status IN ('WAITING', 'ADMITTED', 'CANCELLED')),
    CONSTRAINT ck_queue_resolution CHECK (
        (status = 'WAITING' AND resolved_at IS NULL AND resolved_by IS NULL AND session_id IS NULL)
        OR (status = 'ADMITTED' AND resolved_at IS NOT NULL AND resolved_by IS NOT NULL AND session_id IS NOT NULL)
        OR (status = 'CANCELLED' AND resolved_at IS NOT NULL AND resolved_by IS NOT NULL AND session_id IS NULL))
);
-- A vehicle can be waiting only once at a time.
CREATE UNIQUE INDEX uq_queue_waiting_vehicle ON parking_queue (vehicle_id) WHERE status = 'WAITING';
CREATE INDEX idx_queue_waiting_order ON parking_queue (vehicle_type, requested_at, id) WHERE status = 'WAITING';
