-- V20__schema_per_module.sql
-- One schema per module, named like the module. A query now shows whose data it touches, and a module's tables can be
-- granted, dumped or moved to another database on their own. Data, indexes, constraints and foreign keys move with the
-- tables; only the catalog changes, so this is quick on any size.
-- Spring Batch's own tables and flyway_schema_history stay in public.

CREATE SCHEMA shared;
ALTER TABLE public.outbox_events SET SCHEMA shared;
ALTER TABLE public.processed_events SET SCHEMA shared;

CREATE SCHEMA audit;
ALTER TABLE public.audit_logs SET SCHEMA audit;
ALTER FUNCTION public.audit_logs_guard() SET SCHEMA audit;

CREATE SCHEMA ledger;
ALTER TABLE public.wallets SET SCHEMA ledger;
ALTER TABLE public.ledger_entries SET SCHEMA ledger;

CREATE SCHEMA identity;
ALTER TABLE public.users SET SCHEMA identity;
ALTER TABLE public.refresh_tokens SET SCHEMA identity;
ALTER TABLE public.user_totp SET SCHEMA identity;
ALTER TABLE public.totp_recovery_codes SET SCHEMA identity;
ALTER TABLE public.mfa_challenges SET SCHEMA identity;

CREATE SCHEMA notification;
ALTER TABLE public.notifications SET SCHEMA notification;
ALTER TABLE public.mock_emails SET SCHEMA notification;

CREATE SCHEMA recipient;
ALTER TABLE public.payment_aliases SET SCHEMA recipient;
ALTER TABLE public.saved_recipients SET SCHEMA recipient;

CREATE SCHEMA payment;
ALTER TABLE public.topups SET SCHEMA payment;
ALTER TABLE public.saved_cards SET SCHEMA payment;
ALTER TABLE public.card_topup_intents SET SCHEMA payment;
ALTER TABLE public.webhook_deliveries SET SCHEMA payment;

CREATE SCHEMA transfer;
ALTER TABLE public.transfers SET SCHEMA transfer;
ALTER TABLE public.transfer_reversals SET SCHEMA transfer;
ALTER TABLE public.transfer_otp_challenges SET SCHEMA transfer;
ALTER TABLE public.favorite_transfers SET SCHEMA transfer;

CREATE SCHEMA risk;
ALTER TABLE public.risk_alerts SET SCHEMA risk;

CREATE SCHEMA scheduling;
ALTER TABLE public.scheduled_transfers SET SCHEMA scheduling;

CREATE SCHEMA reporting;
ALTER TABLE public.daily_wallet_summaries SET SCHEMA reporting;
ALTER TABLE public.monthly_statements SET SCHEMA reporting;
