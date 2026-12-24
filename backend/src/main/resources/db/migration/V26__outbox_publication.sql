-- What Debezium may read from PostgreSQL's log when it sends the outbox (docker-compose.cdc.yml). Without it, this has
-- no effect and costs nothing.
--
-- With wallet.outbox.publisher=cdc the application writes published_at together with the event. So while instances with
-- both settings run, every event is sent by exactly one side.
CREATE PUBLICATION wallet_outbox FOR TABLE shared.outbox_events WHERE (published_at IS NOT NULL)
    WITH (publish = 'insert');
