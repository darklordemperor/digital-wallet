{{/* Instead of frontend/nginx-upstreams.conf. A Service has one fixed address and passes connections on to the pods that
are ready, so nginx does not have to know them. With a canary, Traefik decides which version a request gets. */}}
{{- define "wallet.upstreams" -}}
upstream backend {
    server {{ if .Values.canary.enabled }}traefik:8000{{ else }}backend:8080{{ end }};
}
upstream notification {
    server notification:8090;
}
{{- end }}
