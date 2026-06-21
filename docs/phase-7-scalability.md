# Phase 7 — Horizontal Scalability

Turns the single-instance design into one that scales out, and fills in the storage + push
seams. **Implemented and verified** (backend compiles, 8/8 tests pass with the refactors).

## 1. Redis pub/sub WebSocket relay (implemented)

The single-instance STOMP broker can't deliver an event produced on node A to a client connected
to node B. The fix is a fan-out seam every publisher already goes through:

```
MessageService / typing / presence / calls
        │  EventBroadcaster.broadcast(dest, event)
        ├── LocalEventBroadcaster   (app.ws.relay=local, default) → this node's broker
        └── RedisEventBroadcaster   (app.ws.relay=redis)
                 publish → Redis channel "chat:relay"
                 every node's subscriber → its own broker  (exactly once per node)
```

- New: `EventBroadcaster` port, `LocalEventBroadcaster`, `RedisEventBroadcaster` (+ `RedisRelayConfig`).
- `StompChatEventPublisher`, `ChatWebSocketController` (typing) and `PresenceEventListener`
  (presence) were refactored to publish through the broadcaster — **one seam, all event types**.
- Toggle with `WS_RELAY=redis` (Compose sets it by default). **No controller or frontend change.**

Now you can run N backend replicas behind a load balancer; sticky sessions are only needed for
the SockJS handshake, and message delivery is correct across the fleet.

## 2. S3 / S3-compatible storage (implemented)

`S3StorageService` implements the existing `StorageService` port, activated by
`app.storage.backend=s3`. Works with AWS S3 or MinIO (endpoint override + path-style addressing).
Callers are untouched — still opaque keys + `publicUrl(key)`.

```
STORAGE_BACKEND=s3  S3_BUCKET=…  S3_REGION=…  S3_ACCESS_KEY=…  S3_SECRET_KEY=…
S3_ENDPOINT=https://minio.local   # blank for AWS
S3_PUBLIC_URL=https://cdn.example.com
```

## 3. Push notification architecture (implemented)

`PushNotificationService` port + `LogPushNotificationService` (default) +
`FirebasePushNotificationService` (documented FCM stub, `app.push.provider=firebase`).
`NotificationDispatcher` runs **async** on every sent message and pushes to members who are
**offline** (online users already get the live WS event) — checked via Redis presence.

## 4. Roadmap (documented, not auto-applied)

### Message-table partitioning
At hundreds of millions of rows, range-partition `messages` by `id` (monthly/quarterly) — the
`(conversation_id, id DESC)` access pattern partitions cleanly. Forward path (online, non-destructive):
```sql
-- 1. create partitioned twin, 2. attach/backfill ranges, 3. swap names in a txn.
CREATE TABLE messages_p (LIKE messages INCLUDING ALL) PARTITION BY RANGE (id);
CREATE TABLE messages_p_0 PARTITION OF messages_p FOR VALUES FROM (1) TO (100000000);
CREATE TABLE messages_p_1 PARTITION OF messages_p FOR VALUES FROM (100000000) TO (200000000);
-- backfill in batches, then ALTER TABLE … RENAME within a transaction.
```

### Read-replica routing
Send heavy reads (history, search) to replicas via a routing `DataSource`
(`AbstractRoutingDataSource` keyed by `@Transactional(readOnly=true)`), writes to the primary.

### Connection scale (100k+ sockets)
Move from the in-memory simple broker to a real STOMP broker (RabbitMQ/ActiveMQ relay) once a
single JVM's socket budget is exceeded; the `EventBroadcaster` + destination model already
isolates this change. Tune Tomcat/Undertow connector threads and OS file-descriptor limits.

### Observability
Actuator is on the classpath. Add Micrometer + Prometheus, distributed tracing (OTel), and
structured JSON logs; export per-conversation fan-out and WS connection-count metrics.

### Rate limiting
Replace the per-instance `RateLimitInterceptor` with a Redis token bucket (Bucket4j +
`lettuce`) so limits are global across the fleet — same interceptor seam.
