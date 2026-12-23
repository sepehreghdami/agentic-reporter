-- V2__lock.sql: who may see which rows
CREATE SCHEMA card;                                         -- the application may get a card here, nobody may read the secret
CREATE TABLE card.secret (value text NOT NULL);
INSERT INTO card.secret VALUES (encode(sha256(convert_to(gen_random_uuid()::text || gen_random_uuid()::text, 'UTF8')), 'hex'));

-- The signature of a text. It uses convert_to and not ::bytea, because ::bytea reads \055 as "-".
-- Two different texts would then have the same signature.
-- PARALLEL SAFE, here and below: PostgreSQL may use several processor cores for a ready-made report.
CREATE FUNCTION card.signature(payload text) RETURNS text
LANGUAGE sql STABLE PARALLEL SAFE SECURITY DEFINER SET search_path = pg_catalog, pg_temp
AS $$
    SELECT encode(sha256(convert_to(value || encode(sha256(convert_to(value || payload, 'UTF8')), 'hex'), 'UTF8')), 'hex')
    FROM card.secret
$$;
REVOKE EXECUTE ON FUNCTION card.signature(text) FROM PUBLIC;

-- Makes an access card that is valid for one minute. Only the application may call it. A text of any other form gives no card.
-- card = business : branches : first visible day : valid until : signature      such as  2:*:2024-10-13:1797919260:9f3c...
CREATE FUNCTION card.issue(payload text) RETURNS text
LANGUAGE sql STABLE SECURITY DEFINER SET search_path = pg_catalog, pg_temp
AS $$
    SELECT c || ':' || card.signature(c)
    FROM (SELECT payload || ':' || (extract(epoch FROM now())::bigint + 60) AS c) s
    WHERE payload ~ '^[0-9]+:([*]|[0-9]+(,[0-9]+)*):[0-9]{4}-[0-9]{2}-[0-9]{2}$'
$$;
REVOKE EXECUTE ON FUNCTION card.issue(text) FROM PUBLIC;
GRANT USAGE ON SCHEMA card TO reporter_app;
GRANT EXECUTE ON FUNCTION card.issue(text) TO reporter_app;

-- Returns one part of the card. A changed or expired card gives no value at all.
-- CASE fixes the order: the time is read only after the signature was right. With AND, PostgreSQL chooses the order itself.
CREATE FUNCTION card.part(n int) RETURNS text
LANGUAGE sql STABLE PARALLEL SAFE SECURITY DEFINER SET search_path = pg_catalog, pg_temp
AS $$
    SELECT CASE WHEN right(c, 64) = card.signature(left(c, -65))         -- the signature has 64 characters
                THEN CASE WHEN split_part(c, ':', 4)::bigint > extract(epoch FROM now())
                          THEN split_part(c, ':', n) END
           END
    FROM (SELECT current_setting('app.card', true) AS c) s
$$;
REVOKE EXECUTE ON FUNCTION card.part(int) FROM PUBLIC;

CREATE FUNCTION current_tenant() RETURNS bigint
LANGUAGE sql STABLE PARALLEL SAFE SECURITY DEFINER SET search_path = pg_catalog, pg_temp
AS $$ SELECT card.part(1)::bigint $$;

CREATE FUNCTION current_branches() RETURNS bigint[]         -- NULL: every branch of the business
LANGUAGE sql STABLE PARALLEL SAFE SECURITY DEFINER SET search_path = pg_catalog, pg_temp
AS $$ SELECT CASE WHEN card.part(2) = '*' THEN NULL ELSE string_to_array(card.part(2), ',')::bigint[] END $$;

CREATE FUNCTION first_visible_day() RETURNS date
LANGUAGE sql STABLE PARALLEL SAFE SECURITY DEFINER SET search_path = pg_catalog, pg_temp
AS $$ SELECT card.part(3)::date $$;

-- Row-level security. FORCE makes it apply to the owner of the tables too, and the views run with the owner's rights.
-- Without a valid card current_tenant() is NULL, and then no row passes.
-- So a later migration that changes business data must switch FORCE off and on again in the same transaction.
ALTER TABLE tenant ENABLE ROW LEVEL SECURITY;
ALTER TABLE tenant FORCE ROW LEVEL SECURITY;
CREATE POLICY own_business ON tenant USING (id = (SELECT current_tenant()));

ALTER TABLE branch ENABLE ROW LEVEL SECURITY;
ALTER TABLE branch FORCE ROW LEVEL SECURITY;
CREATE POLICY own_branches ON branch USING (
    tenant_id = (SELECT current_tenant())
    AND ((SELECT current_branches()) IS NULL OR id = ANY ((SELECT current_branches())::bigint[])));

DO $$
DECLARE t text;
BEGIN
    FOREACH t IN ARRAY ARRAY['user_branch_access', 'menu_category', 'product', 'employee', 'name_alias', 'customer',
                             'sales_order', 'order_item', 'payment', 'refund'] LOOP
        EXECUTE format('ALTER TABLE %I ENABLE ROW LEVEL SECURITY', t);
        EXECUTE format('ALTER TABLE %I FORCE ROW LEVEL SECURITY', t);
        EXECUTE format('CREATE POLICY own_business ON %I USING (tenant_id = (SELECT current_tenant()))', t);
    END LOOP;

    -- The ERP writes the business data with its own user. A second rule allows this user every row.
    FOREACH t IN ARRAY ARRAY['tenant', 'branch', 'user_branch_access', 'menu_category', 'product', 'employee', 'name_alias', 'customer',
                             'sales_order', 'order_item', 'payment', 'refund'] LOOP
        EXECUTE format('CREATE POLICY erp_all ON %I TO erp_app USING (true)', t);
        EXECUTE format('GRANT SELECT, INSERT, UPDATE, DELETE ON %I TO erp_app', t);
    END LOOP;
END $$;
GRANT SELECT, INSERT, UPDATE, DELETE ON app_user TO erp_app;
GRANT SELECT ON calendar_day TO erp_app;

-- The application finds the user, the business and the branches before a card exists.
CREATE POLICY app_reads ON tenant             FOR SELECT TO reporter_app USING (true);
CREATE POLICY app_reads ON branch             FOR SELECT TO reporter_app USING (true);
CREATE POLICY app_reads ON user_branch_access FOR SELECT TO reporter_app USING (true);
GRANT SELECT ON tenant, branch, app_user, user_branch_access TO reporter_app;
