-- 00_roles.sql: once per database server, by an administrator
CREATE ROLE reporter_owner    LOGIN;      -- owns every table and view; used by Flyway only
CREATE ROLE reporter_app      LOGIN;      -- the application's own tables: conversations, runs, tickets
CREATE ROLE reporter_ai       LOGIN;      -- reads the views in schema ai, nothing else
CREATE ROLE reporter_ai_basic LOGIN;      -- the same without the cost columns
CREATE ROLE shop_app          LOGIN;      -- the shop system: writes the business data. In development the sample data generator uses it

ALTER ROLE reporter_ai SET default_transaction_read_only = on;
ALTER ROLE reporter_ai SET statement_timeout = '5s';
ALTER ROLE reporter_ai SET temp_file_limit = '200MB';
ALTER ROLE reporter_ai SET track_activities = off;          -- other sessions cannot see the text of its queries
ALTER ROLE reporter_ai SET search_path = ai;
ALTER ROLE reporter_ai CONNECTION LIMIT 40;
ALTER ROLE reporter_ai_basic SET default_transaction_read_only = on;
ALTER ROLE reporter_ai_basic SET statement_timeout = '5s';
ALTER ROLE reporter_ai_basic SET temp_file_limit = '200MB';
ALTER ROLE reporter_ai_basic SET track_activities = off;
ALTER ROLE reporter_ai_basic SET search_path = ai;
ALTER ROLE reporter_ai_basic CONNECTION LIMIT 40;

CREATE DATABASE reporter OWNER reporter_owner;
\connect reporter
REVOKE TEMPORARY ON DATABASE reporter FROM PUBLIC;

-- Functions that everybody may call by default and that reach beyond the own query: change the card, stop the queries of
-- others, take locks that the application uses, write into the transaction log. The two report users lose them.
-- If more users work in this database (monitoring, backup), add them to the GRANT.
DO $$
DECLARE f regprocedure;
BEGIN
    FOR f IN SELECT oid FROM pg_proc
             WHERE pronamespace = 'pg_catalog'::regnamespace
               AND (proname IN ('set_config', 'pg_cancel_backend', 'pg_terminate_backend', 'pg_logical_emit_message')
                    OR proname LIKE '%advisory%') LOOP
        EXECUTE format('REVOKE EXECUTE ON FUNCTION %s FROM PUBLIC', f);
        EXECUTE format('GRANT EXECUTE ON FUNCTION %s TO reporter_owner, reporter_app, shop_app', f);
    END LOOP;
END $$;
