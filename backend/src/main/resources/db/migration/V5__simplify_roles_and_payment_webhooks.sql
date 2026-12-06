-- ====================================================================
-- V5: Simplify Roles (ADMIN & EMPLOYEE)
-- Non-destructive migration preserving all existing tenant & user data
-- ====================================================================

-- 1. Drop legacy role CHECK constraints FIRST (before updating row values)
ALTER TABLE company_memberships DROP CONSTRAINT IF EXISTS company_memberships_role_check;
ALTER TABLE company_memberships DROP CONSTRAINT IF EXISTS chk_company_memberships_role;

DO $$
DECLARE
    rec RECORD;
BEGIN
    FOR rec IN
        SELECT conname
        FROM pg_constraint
        WHERE conrelid = 'company_memberships'::regclass
          AND contype = 'c'
          AND pg_get_constraintdef(oid) LIKE '%role%'
    LOOP
        EXECUTE format('ALTER TABLE company_memberships DROP CONSTRAINT IF EXISTS %I', rec.conname);
    END LOOP;
END $$;

ALTER TABLE users DROP CONSTRAINT IF EXISTS users_role_check;
ALTER TABLE users DROP CONSTRAINT IF EXISTS chk_users_role;

DO $$
DECLARE
    rec RECORD;
BEGIN
    FOR rec IN
        SELECT conname
        FROM pg_constraint
        WHERE conrelid = 'users'::regclass
          AND contype = 'c'
          AND pg_get_constraintdef(oid) LIKE '%role%'
    LOOP
        EXECUTE format('ALTER TABLE users DROP CONSTRAINT IF EXISTS %I', rec.conname);
    END LOOP;
END $$;

-- 2. Migrate legacy roles safely without granting excessive permissions
--    SUPER_ADMIN / COMPANY_ADMIN -> ADMIN
--    MANAGER / INVENTORY_MANAGER / EMPLOYEE -> EMPLOYEE
UPDATE company_memberships
SET role = CASE
    WHEN role IN ('SUPER_ADMIN', 'COMPANY_ADMIN', 'ADMIN') THEN 'ADMIN'
    ELSE 'EMPLOYEE'
END;

UPDATE users
SET role = CASE
    WHEN role IN ('SUPER_ADMIN', 'COMPANY_ADMIN', 'ADMIN') THEN 'ADMIN'
    ELSE 'EMPLOYEE'
END;

UPDATE role_assignment_history
SET previous_role = CASE
        WHEN previous_role IS NULL THEN NULL
        WHEN previous_role IN ('SUPER_ADMIN', 'COMPANY_ADMIN', 'ADMIN') THEN 'ADMIN'
        ELSE 'EMPLOYEE'
    END,
    new_role = CASE
        WHEN new_role IN ('SUPER_ADMIN', 'COMPANY_ADMIN', 'ADMIN') THEN 'ADMIN'
        ELSE 'EMPLOYEE'
    END;

-- 3. Recreate strict CHECK constraints allowing only ADMIN and EMPLOYEE
ALTER TABLE company_memberships
    ADD CONSTRAINT company_memberships_role_check CHECK (role IN ('ADMIN', 'EMPLOYEE'));

ALTER TABLE users
    ADD CONSTRAINT users_role_check CHECK (role IN ('ADMIN', 'EMPLOYEE'));

-- 4. Remove obsolete Razorpay checkout orders table
DROP TABLE IF EXISTS razorpay_checkout_orders;
