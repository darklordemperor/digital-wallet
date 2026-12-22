-- W3C traceparent of the request that wrote the outbox row, so the asynchronous Kafka publish and the
-- consumers continue the same distributed trace instead of starting a new one. NULL when tracing is off.
ALTER TABLE outbox_events ADD COLUMN trace_parent VARCHAR(64);
