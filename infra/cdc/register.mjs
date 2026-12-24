// Creates or updates the connector that sends the outbox to Kafka.
const connector = 'http://connect:8083/connectors/wallet-outbox';
const config = {
  'connector.class': 'io.debezium.connector.postgresql.PostgresConnector',
  'database.hostname': 'postgres',
  'database.dbname': 'wallet',
  'database.user': 'wallet_cdc',
  'database.password': process.env.CDC_PASSWORD,
  'topic.prefix': 'wallet-cdc',
  'plugin.name': 'pgoutput',
  'slot.name': 'wallet_outbox',
  'publication.name': 'wallet_outbox',
  'publication.autocreate.mode': 'disabled',
  'table.include.list': 'shared.outbox_events',
  // Only what is in the log. Older events were sent by the application.
  'snapshot.mode': 'no_data',
  // Other tables fill the log too. This tells PostgreSQL regularly how much of it is no longer needed.
  'heartbeat.interval.ms': '10000',
  // Wait less for more changes: the default is 500 ms.
  'poll.interval.ms': '50',

  // One row becomes the same message that the application would send: topic, key, contents and headers.
  transforms: 'outbox',
  'transforms.outbox.type': 'io.debezium.transforms.outbox.EventRouter',
  'transforms.outbox.route.by.field': 'event_type',
  'transforms.outbox.route.topic.replacement': '${routedByValue}',
  'transforms.outbox.table.field.event.key': 'aggregate_id',
  'transforms.outbox.table.field.event.type': 'event_type',
  'transforms.outbox.table.fields.additional.placement': 'id:header:X-Event-Id,trace_parent:header:traceparent',
  // The heartbeat is not an outbox row.
  'transforms.outbox.predicate': 'isOutbox',
  predicates: 'isOutbox',
  'predicates.isOutbox.type': 'org.apache.kafka.connect.transforms.predicates.TopicNameMatches',
  'predicates.isOutbox.pattern': 'wallet-cdc\\.shared\\.outbox_events',
  'key.converter': 'org.apache.kafka.connect.storage.StringConverter',
  'value.converter': 'org.apache.kafka.connect.storage.StringConverter',
  'header.converter': 'org.apache.kafka.connect.storage.StringConverter',
  // Only once stored safely, and in order.
  'producer.override.acks': 'all',
};

const put = await fetch(`${connector}/config`, {
  method: 'PUT',
  headers: { 'Content-Type': 'application/json' },
  body: JSON.stringify(config),
});
if (!put.ok) throw new Error(`${put.status} ${await put.text()}`);
for (let i = 0; i < 60; i++) {
  const response = await fetch(`${connector}/status`);
  const status = response.ok ? await response.json() : {};
  const task = status.tasks?.[0];
  if (task?.state === 'RUNNING') {
    console.log('The connector is running');
    process.exit(0);
  }
  if (task?.state === 'FAILED') throw new Error(task.trace);
  await new Promise((resolve) => setTimeout(resolve, 1000));
}
throw new Error('The connector did not start');
