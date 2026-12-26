# SPA fallback and browser caching

**English** · [ภาษาไทย](../../th/concepts/spa-routing.md) · [Languages](../../../README.md)

[README](../../../README.en.md#database-and-infrastructure) · [Guide](../concepts.md#database-and-infrastructure) · nginx and browser delivery

## Why does refreshing a Thai dashboard work while a missing JavaScript file returns 404?

A direct visit to a client-side route reaches nginx before Angular starts. nginx must return the right HTML shell so Angular can resolve the route. An asset request needs the actual file. Returning HTML in place of JavaScript would hide a broken deployment.

```mermaid
flowchart TD
    N0["Browser request"] --> N1["Path selection"]
    N1 --> N2["Thai page route"] --> N3["Thai index"]
    N1 --> N4["Other page route"] --> N5["Default index"]
    N1 --> N6["Asset"] --> N7["File or 404"]
```

## How the wallet implements it

[nginx.conf · L121–132](../../../frontend/nginx.conf#L121-L132)

```nginx
location ~* \.(?:js|css|woff2?|svg|png|ico)$ {
    try_files $uri =404;
}

# Thai build (Angular i18n, built with subPath "th"): its own index.html for client-side routes.
location /th/ {
    try_files $uri $uri/ /th/index.html;
}

location / {
    try_files $uri $uri/ /index.html;
}
```

The asset location checks for the file and returns 404 when missing. The Thai prefix falls back to its own index. The final location handles other page routes. Both can serve an existing file directly.

[nginx.conf · L6–10](../../../frontend/nginx.conf#L6-L10)

```nginx
map $uri $wallet_cache_control {
    default "no-store";
    ~^/api/ "";
    "~*-[a-z0-9_-]{8}\.(?:js|css|woff2?|svg|png)$" "public, max-age=31536000, immutable";
}
```

The map defaults to no-store and gives matching fingerprinted assets a long immutable lifetime. A changed bundle gets a new filename. API requests are excluded from this mapped cache header. This policy is separate from [monthly summary caching](caching.md).

## What to check

On the built frontend, compare the response for /history, /th/history and a missing .js file. Inspect Cache-Control on the HTML and on a real hashed JavaScript bundle. An old shell referencing a missing asset can break startup.

---

Previous · [Proxying Server-Sent Events](nginx-streaming.md) · Next · [Kafka brokers and KRaft controllers](kafka-kraft.md)
