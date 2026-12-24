DO $$
BEGIN
    IF NOT EXISTS (SELECT FROM pg_roles WHERE rolname = 'wallet_metrics') THEN
        CREATE ROLE wallet_metrics LOGIN NOSUPERUSER NOCREATEDB NOCREATEROLE NOREPLICATION;
        COMMENT ON ROLE wallet_metrics IS 'Digital Wallet monitoring only';
    ELSIF NOT EXISTS (
        SELECT FROM pg_roles WHERE rolname = 'wallet_metrics'
        AND shobj_description(oid, 'pg_authid') = 'Digital Wallet monitoring only'
        AND NOT (rolsuper OR rolcreatedb OR rolcreaterole OR rolreplication OR rolbypassrls)
    ) THEN
        RAISE EXCEPTION 'Refusing to modify an existing unrelated or privileged role';
    END IF;
END $$;
-- DBNAME is the database psql is connected to: the wallet or the notification service.
GRANT CONNECT ON DATABASE :"DBNAME" TO wallet_metrics;
GRANT pg_monitor TO wallet_metrics;
ALTER ROLE wallet_metrics SET statement_timeout = '5s';
