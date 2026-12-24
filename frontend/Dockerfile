# syntax=docker/dockerfile:1

# ---- Build stage ----
FROM node:24-alpine AS build
WORKDIR /app
COPY package.json package-lock.json ./
RUN npm ci --no-audit --no-fund --ignore-scripts
COPY . .
RUN npm run build

# ---- Runtime stage: static files + reverse proxy to the backend ----
FROM nginx:1.29-alpine
# Pick up Alpine security fixes released after the base image was built (Trivy gate in verify-all -Security).
RUN apk upgrade --no-cache
COPY nginx.conf /etc/nginx/conf.d/default.conf
# On its own, because infra/k8s replaces it.
COPY nginx-upstreams.conf /etc/nginx/conf.d/upstreams.conf
COPY --from=build /app/dist/frontend/browser /usr/share/nginx/html
# Run without root: nginx only needs to write its cache and pid file, and listens above port 1024.
RUN touch /run/nginx.pid && chown -R nginx:nginx /var/cache/nginx /run/nginx.pid
USER nginx
EXPOSE 8080
# 127.0.0.1, not localhost: busybox resolves localhost to ::1 first and nginx listens on IPv4 only.
HEALTHCHECK --interval=10s --timeout=3s --retries=5 CMD wget -qO- http://127.0.0.1:8080/ > /dev/null || exit 1
