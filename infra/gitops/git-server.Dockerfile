# The smallest Git server: read only, for Argo CD inside the cluster. Pushing goes through "kubectl exec", so whoever may
# push is whoever may run commands in the cluster.
FROM alpine:3.22
RUN apk add --no-cache git git-daemon && adduser -D -u 1000 git && mkdir /git && chown git /git
USER 1000
CMD ["sh", "-c", "[ -d /git/deploy.git ] || git init -q --bare -b main /git/deploy.git; exec git daemon --export-all --base-path=/git --reuseaddr"]
