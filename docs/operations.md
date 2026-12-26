# Operations: what to try, and what to learn from it

Every part below is optional and has its own Compose file or script. The numbers come from one computer (12 CPUs, Docker
Desktop) on 2026-12-24, with six clients sending transfers without a pause. "Lost" means: the client got `201`, and the
transfer is not in the database afterwards.

## Dead letters

After three failed attempts a consumer moves an event to `<topic>.DLT` and goes on with the next one.

```powershell
.\scripts\dead-letters.ps1                                                     # what is waiting, and why
.\scripts\dead-letters.ps1 -Action Replay -Topic wallet.notification.requested # after the cause is fixed
.\scripts\dead-letters.ps1 -Action Skip                                        # never again
```

A replay sends an event to its topic once, even if several groups failed. The groups that had handled it recognise the
event id. Contents are never shown, because they can be personal. Try it: rename the table
`notification.notifications` for ten seconds and make a transfer.

## Backups that are proven

```powershell
docker compose -f docker-compose.yml -f docker-compose.backup.yml up -d --wait
docker compose -f docker-compose.yml -f docker-compose.backup.yml logs backup
```

Every six hours both databases are saved, restored into a separate PostgreSQL inside the backup container, and checked:
every balance must match its ledger. Only then does the file get its name. A backup of a database with one wrong balance
was refused in the test. The alert `BackupTooOld` counts only proven backups, so it also notices a job that runs but
saves nothing useful.

A backup every six hours can lose six hours. `docker-compose.pitr.yml` brings that down to about a minute, the second
server below to nothing.

## A second PostgreSQL server

```powershell
docker compose -f docker-compose.yml -f docker-compose.replica.yml --profile app up -d --build
.\scripts\postgres-replica.ps1                    # who is the primary, how far is the follower behind
.\scripts\postgres-replica.ps1 -Action Failover   # the follower takes over
.\scripts\postgres-replica.ps1 -Action Rejoin     # the old primary becomes the follower
```

The follower replays the log of the primary. The backend knows both addresses and uses the one that accepts writes.

| What happened | No transfer for | Lost |
|---|---|---|
| Planned: primary stopped, then failover | 2.5 s | 0 of 1,524 |
| Primary killed, asynchronous | 5.5 s | 0 of 1,054 |
| Primary killed, synchronous | 6.8 s | 0 of 1,276 |
| Network to the follower gone for 2 s, then primary killed, asynchronous | 11.9 s | **158 of 1,110** |
| The same, synchronous (`-Action Sync`) | 7.7 s and 9.3 s | 0 of 1,717 and 0 of 994 |

The times include the seconds until somebody runs the script, here about one. The lesson is in the fourth line:
asynchronous copies are almost always complete, but not when the network and the primary fail together. Synchronous ones
are, and in return no payment is possible while the follower is away.

- **Two primaries** are the real danger: both would accept different payments. So a server that finds the other one as
  primary does not start, and `Failover` stops the old one first.
- **Why no automatic failover?** With two servers, neither can tell a dead partner from a broken network. That needs a
  third voter; Patroni and the Kubernetes operators bring one.
- **Rejoin** uses `pg_rewind`, which copies only what differs. It needs the log since the last common checkpoint. If that
  is gone, `-Copy` copies everything.

## Monthly partitions

`ledger_entries` and `audit_logs` only grow. Migration `V25` splits them by month (UTC). `PartitionJob` creates the
next three months in advance; a row without a month goes to the default partition and raises `PartitionMissing`.

```sql
SELECT relid, pg_size_pretty(pg_total_relation_size(relid)) FROM pg_partition_tree('ledger.ledger_entries') WHERE isleaf;
EXPLAIN SELECT sum(amount) FROM ledger.ledger_entries WHERE created_at >= '2026-12-01Z' AND created_at < '2027-01-01Z';
```

A query with a time range opens only its months. One without a time (all entries of a wallet) opens all of them, so do
not partition a table that is mostly read that way. The price is the unique constraint: it has to contain `created_at`,
so the database no longer refuses a second row with the same place in the audit chain. The verification of the chain
counts the rows instead.

`V25` copies both tables while they are locked. That is fine here. A large table is attached as one old partition
instead.

## Old audit months in object storage

`docker-compose.archive.yml` adds a storage server with the S3 API. Every night `AuditArchiveJob` takes each month older
than `AUDIT_ARCHIVE_KEEP_MONTHS` (12) out of `audit.audit_logs`:

1. Check every row's hash and write the rows to a compressed file, one JSON object per line.
2. Upload it under its own SHA-256 as the name, with object lock: nobody can delete it for `AUDIT_ARCHIVE_RETENTION`
   (5 years), not even with our access key.
3. Download it again and check it like a stranger's file.
4. In one transaction: detach the partition, compare the number of rows, record the month in `audit.audit_archives`,
   drop the partition.

A crash before step 4 loses nothing; the next run starts again. `DETACH` needs the table for itself for a moment, so it
gives up after 200 ms instead of making transfers wait. Dropping a partition returns the space at once; `DELETE` would
leave it to autovacuum, and the trigger forbids it for sealed rows anyway.

```bash
GET /api/v1/admin/audit-archives                        # which months
GET /api/v1/admin/audit-archives/2025-11?entityId=...   # reads and checks the whole file, then filters
```

- Reading is slower: the file has no index, so one row costs as much as all. 40,000 rows took 3 seconds the first time.
  Tools like Parquet with Athena or DuckDB read only the columns they need.
- The hash chain continues over the gap. The entry in `audit_archives` has the last hash of the month and is signed with
  the key of the chain, so deleted rows cannot be passed off as archived (`ARCHIVE_SEAL_MISMATCH`). The hourly
  verification does not read the files. Reading one does.
- The storage is one container on the same disk here. A real one is in another place, or is copied there.
- `ledger_entries` stays in the database: the history and the balance check of every wallet read all of it. To move old
  entries, each wallet first needs an opening balance per month.
- Backups: a restore from before the move brings the partition back, and the next run moves it
  again under the same name. The files are not part of `docker-compose.backup.yml`.

## Debezium instead of the outbox publisher

```powershell
docker compose -f docker-compose.yml -f docker-compose.cdc.yml --profile app up -d --build
```

Debezium reads new outbox rows from PostgreSQL's log and sends the same messages to the same topics.

| | Application (default) | Debezium |
|---|---|---|
| From writing an event to a consumer having handled it, median | 37 ms | 93 to 99 ms |
| 95% within | 66 ms | 142 to 157 ms |
| More to run | nothing | Kafka Connect: about 575 MB of memory |
| While it is down | events wait in the table | events wait, and PostgreSQL keeps its log until the disk is full |

Changing from Debezium to the application under load: 8,070 events, each sent exactly once. Killing Debezium for eight
seconds: nothing lost, 684 of 16,049 events sent twice and handled once.

So here the application is the better choice: it wakes its publisher at once, while Debezium waits for the log. Debezium
is worth it when several applications have an outbox, when the application may not be changed, or when other systems
need the changes of ordinary tables.

## Kubernetes

```powershell
go install sigs.k8s.io/kind@v0.33.0
.\scripts\k8s.ps1 -Set SPRING_PROFILES_ACTIVE=dev   # http://localhost:8098, about two minutes
kubectl --context kind-wallet -n wallet get pods -o wide --watch
.\scripts\k8s.ps1 -Action Down
```

The manifests are a Helm chart: `infra/helm/wallet/templates` explains each setting, `values.yaml` has what may differ
between environments. Under load:

| What happened | Failed requests | Lost |
|---|---|---|
| New version of all three applications | 0 of 6,967 | 0 |
| A backend pod killed | 0 of 1,472 | 0 |
| A node drained, with Kafka and Redis on it | 0 of 6,433 | 0 |

- **`preStop`.** Kubernetes takes a pod out of the Service and stops it at the same moment. Waiting five seconds lets
  every node hear about it first. Docker Compose has nothing like that: one of about 5,000 requests hit an instance in
  the millisecond in which it closed, and got a `502`.
- **Pods restart a few times at the first start**, because the databases are not ready. Nobody has to define an order.
- **The disks of kind belong to one node.** After the drain, Kafka waited for its node to return, and the events waited in
  the outbox. All were delivered afterwards. Cloud disks move to another node.
- **`KAFKA_PORT`.** Kubernetes sets such variables for every Service, and the Kafka image reads them as settings. That is
  why `enableServiceLinks` is off.
- **NetworkPolicy.** The frontend cannot reach the database, although both are in the same cluster.

## Releases through Git (Argo CD)

```powershell
.\scripts\gitops.ps1 -Action Up                      # cluster, Argo CD, first release: about six minutes
.\scripts\gitops.ps1 -Action Release -App backend    # new image, new tag in Git
.\scripts\gitops.ps1 -Action Rollback                # git revert
.\scripts\gitops.ps1 -Action Status
```

Nobody runs `kubectl apply`. Argo CD compares the cluster with a repository all the time and makes the cluster follow.
The repository (`.gitops/`) has the chart and, in `environments/local.yaml`, the tag of each image. So `git log` is the
list of releases, and who may release is who may push.

| Tried, with transfers running | Result |
|---|---|
| One frontend removed and a NetworkPolicy deleted by hand | both back after 2 seconds |
| Release of the backend | 70 s until all pods were new |
| `git revert` | 66 s until all pods were old again |
| Both together | 9,678 transfers, none failed or lost |
| A tag that does not exist | the new pod never became ready, the old ones went on; revert |

- **Every image has its own tag** (commit and time). With `latest`, going back in Git would change nothing.
- **Git has no secrets.** `wallet-keys` is created by `scripts/k8s.ps1`, and the project in Argo CD may not touch secrets.
  Real clusters use External Secrets or Sealed Secrets.
- **Git goes back, the database does not.** Flyway has no way back, so every migration has to suit the previous version as
  well (`AGENTS.md`). That is what makes the revert possible.
- **The repository is separate from this one**, as usual: otherwise every release would start CI again, and developers
  could release by merging code. Here it lives on a small Git server in the cluster. For GitHub, change `repoURL` in
  `infra/gitops/application.yaml` and push there.
- **Settings outside of Git stay unnoticed**: Argo CD only watches what it created. `backend-extra` is such a case.

### Canary: a new version for a few users first

`scripts/gitops.ps1` turns this on (`canary.enabled`). Argo Rollouts gives a new version of the backend 10% of the
users for a minute, then 50%, then everybody. Meanwhile it asks Prometheus every 15 seconds whether the new version
answers with more errors (over 1 in 100 more) or more slowly (over 5 in 100 more take longer than 500 ms) than the old
one at the same moment. Two bad answers, and everybody is back on the old version.

| Tried, with transfers running | Result |
|---|---|
| Good version | 10% after 38 s, everybody after 200 s; 5,713 transfers, none failed or lost |
| 300 browsers at 10% | 30 got the new version, and each stayed on its version |
| Errors only when several people pay at once (wrong isolation level) | health checks fine; back to the old version 48 s after the first users; 58 answers were 503 and succeeded when repeated, none of 1,079 lost |
| Cannot write to the database | never ready, so no user got it |
| Every query 0.3 s slower | never ready, so no user got it |
| Prometheus cannot be reached | back to the old version: no measurement, no release |

- **Compared with the old version, not with a fixed value.** If the database is slow, both are, and going back helps nobody.
- **Git still has the bad version afterwards**, and Argo CD shows "Degraded". Somebody has to revert it.
- **Traefik splits the traffic** by a cookie, so a user stays on one version. It needs the right to read all secrets in
  the namespace, and only nginx may connect to it. That is the price of this setup.
- **Two versions work on one database** for minutes. Migrations have to suit both (`AGENTS.md`). A canary does not protect
  against a bad migration: that hits everybody at once.
- **Few requests, little to measure.** Without traffic the release waits for a person. For real use, take longer steps.

## Transfers to another bank

No transaction spans two banks. So the module `interbank` works in steps (a saga), and each step can be repeated:

1. In one transaction: take the money out of the wallet and store the transfer as `PENDING`. The user has an answer.
2. A job sends the order with the id of the transfer. The other bank does the same id only once, so asking again is safe.
3. Paid: `COMPLETED`. Refused: put the money back, `REFUNDED`.
4. No answer: ask again after 5 s, 10 s, 20 s and so on. After `OTHER_BANK_GIVE_UP_AFTER`, ask the other bank to cancel.

**Silence is not a refusal.** The bank may have paid just before the line broke. The money goes back only after the other
bank has said that it did not pay and will not. Until then the transfer stays open, for hours if need be
(`BankTransferStuck`).

The callback `POST /api/v1/webhooks/bank-transfers` is only a hint to ask now. It carries no result, so a forged one
does no harm. Every hour the job compares yesterday's payments with the other bank's list, which finds what neither side
noticed (`BankReconciliationDifferences`).

`infra/other-bank/server.mjs` plays the other bank. The last four digits of the account choose what it does:

| Account | The other bank | Result |
|---|---|---|
| ...0001 | refuses | money returned |
| ...0002 | pays, answers after 8 s | arrived |
| ...0003 | pays, then cuts the line | arrived |
| ...0004 | pays after 3 s and reports it twice | arrived |
| ...0005 | never decides | returned after the time limit |
| ...0006 | pays 1.00 less than ordered | arrived; the comparison finds it |
| any other | pays at once | arrived |

Tried with two backends, every order sent twice at the same moment: 240 transfers while the other bank was down for 15 s,
and 240 while each backend was killed once. No transfer was lost, doubled or left open, every balance was right, and the
lists of both banks agreed.

- **Switch it on after the rollout.** An older version does not know these ledger entries, and its reconciliation would
  raise an alert. In Kubernetes `OTHER_BANK_URL` is not set, so it is off there.
- **Risk rules do not see these transfers**, because they create no outbox event. The daily limit does count them.
- **One bank, no fee, no name of the recipient.** A real one goes through a national network (ITMX, PromptPay).

## Locks on wallets

A transfer locks both wallets with `FOR NO KEY UPDATE`. Two transfers of the same wallet still wait for each other. A row
that only refers to the wallet (a risk alert, a daily summary) does not: its foreign key needs to know only that the
wallet will not disappear. `WalletLockIntegrationTest` shows both. Measurements: [k6/RESULTS.md](../k6/RESULTS.md).
