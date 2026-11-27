-- Starter data for the facility (same idea as the original schema.sql sample data).
-- Runs once, automatically, right after V1. Edit or remove slots later from the admin screens.

INSERT INTO tariffs (vehicle_type, hourly_rate, updated_at) VALUES
    ('BIKE',  20.00,  now()),
    ('CAR',   50.00,  now()),
    ('SUV',   70.00,  now()),
    ('TRUCK', 120.00, now());

INSERT INTO staff_members (name, position, phone, active, created_at, updated_at) VALUES
    ('Alice Johnson', 'MANAGER',   '+919800000001', TRUE, now(), now()),
    ('Bob Smith',     'ATTENDANT', '+919800000002', TRUE, now(), now()),
    ('Carol White',   'SECURITY',  '+919800000003', TRUE, now(), now());

INSERT INTO parking_slots (code, zone, slot_type, status, staff_id, created_at, updated_at) VALUES
    ('A-01', 'Block A', 'CAR',   'AVAILABLE', 1, now(), now()),
    ('A-02', 'Block A', 'CAR',   'AVAILABLE', 1, now(), now()),
    ('A-03', 'Block A', 'CAR',   'AVAILABLE', 2, now(), now()),
    ('A-04', 'Block A', 'CAR',   'AVAILABLE', 2, now(), now()),
    ('B-01', 'Block B', 'SUV',   'AVAILABLE', 2, now(), now()),
    ('B-02', 'Block B', 'SUV',   'AVAILABLE', 3, now(), now()),
    ('B-03', 'Block B', 'CAR',   'AVAILABLE', 3, now(), now()),
    ('C-01', 'Block C', 'BIKE',  'AVAILABLE', 1, now(), now()),
    ('C-02', 'Block C', 'BIKE',  'AVAILABLE', 1, now(), now()),
    ('C-03', 'Block C', 'BIKE',  'AVAILABLE', 3, now(), now()),
    ('C-04', 'Block C', 'BIKE',  'AVAILABLE', 3, now(), now()),
    ('D-01', 'Block D', 'TRUCK', 'AVAILABLE', 2, now(), now());
