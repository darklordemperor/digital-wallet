# nginx reverse proxy

**English** · [ภาษาไทย](../../th/concepts/nginx-proxy.md) · [Languages](../../../README.md)

[README](../../../README.en.md#database-and-infrastructure) · [Guide](../concepts.md#database-and-infrastructure) · nginx and browser delivery

## How can the browser reach two Java applications through one address?

In the Compose app profile, port 8088 on the host reaches nginx on port 8080 inside the frontend container. nginx serves Angular files and chooses a service for API requests. The browser can keep using relative URLs.

```mermaid
flowchart TD
    N0["Browser on port 8088"] --> N1["nginx"]
    N1 --> N2["Notifications and mailbox"] --> N3["Notification service 8090"]
    N1 --> N4["Other API paths"] --> N5["Backend 8080"]
    N1 --> N6["Static files and page routes"] --> N7["Angular"]
```

## How the wallet implements it

[nginx.conf · L65–74](../../../frontend/nginx.conf#L65-L74)

```nginx
location ~ ^/api/v1/(?:notifications|mailbox)(?:/|$) {
    proxy_pass http://notification;
    error_page 502 504 = @notification_again;
}
location @notification_again {
    if ($upstream_bytes_sent !~ "^[0 ,:-]*$") {
        return 502;
    }
    proxy_pass http://notification;
}
```

The notification and mailbox location forwards matching paths to the notification upstream. It supplies the original host, forwarding information and a request ID. The live stream has [a more specific route](../../../frontend/nginx.conf#L64-L75).

[nginx.conf · L96–110](../../../frontend/nginx.conf#L96-L110)

```nginx
# REST API of the wallet. /actuator is intentionally not proxied.
location /api/ {
    proxy_pass http://backend;
    # An instance that is stopping refuses connections, and one that died does not answer. The request then goes to
    # another one. A POST that was already sent is never repeated: the client does that, with its Idempotency-Key.
    error_page 502 504 = @backend_again;
}
# nginx gives up when the list of instances changes while it waits for one that has just gone. Then it may ask again,
# but only if no instance has received a single byte of the request.
location @backend_again {
    if ($upstream_bytes_sent !~ "^[0 ,:-]*$") {
        return 502;
    }
    proxy_pass http://backend;
}
```

The wallet route forwards other API requests to the backend. Its prefix leaves the internal actuator endpoints outside this API proxy. The fallback checks whether nginx sent any request bytes upstream. If it did, the fallback returns 502 instead of replaying a payment that might already have reached the backend.

## What to check

Trace the request from [the frontend binding](../../../docker-compose.yml#L211-L221) through these locations. For a missing inbox update, check notification routing before looking for a wallet controller.

---

Previous · [Rolling updates and graceful shutdown](rolling-updates.md) · Next · [Service discovery and load balancing](nginx-balancing.md)
