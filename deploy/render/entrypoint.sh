#!/usr/bin/env bash
set -euo pipefail
cd /app
: "${SPRING_DATA_REDIS_HOST:?Set the private Render Key Value host}"
: "${JWT_SECRET:?Missing JWT_SECRET}" "${JWT_SECRET_REFRESH:?Missing JWT_SECRET_REFRESH}"
: "${INTERNAL_SERVICE_CREDENTIAL:?Missing shared service credential}"
: "${TF_PEER_HOST:?Set the other service hostname without scheme or path}"
[[ "$INTERNAL_SERVICE_CREDENTIAL" =~ ^[[:xdigit:]]{64,128}$ && "$TF_PEER_HOST" =~ ^[a-zA-Z0-9.-]+$ ]]

export SPRING_PROFILES_ACTIVE=dev,render
export SPRING_CONFIG_ADDITIONAL_LOCATION="file:/app/application-render.yml,file:/app/$TF_SERVICE.yml"
export ADMIN_BASE_URL=http://127.0.0.1:18081 WORKFLOW_EVENT_URL=http://127.0.0.1:18081
umask 077
if [[ -x /app/service ]]; then
  : "${TF_PG_HOST:?Missing PostgreSQL host}" "${TF_PG_USER:?Missing PostgreSQL user}"
  : "${TF_PG_PASSWORD:?Missing PostgreSQL password}"
  export TF_PG_DATABASE="tf_${TF_SERVICE}"
  SPRING_CONFIG_ADDITIONAL_LOCATION+=",file:/app/postgres.yml"
  if [[ "$TF_SERVICE" == admin ]]; then
    : "${TF_TENANT_KEY:?Missing base64-encoded tenant key}"
    printf '%s' "$TF_TENANT_KEY" | base64 -d > /app/data/tenant-datasource.key
    unset TF_TENANT_KEY
    [[ $(wc -c < /app/data/tenant-datasource.key) -eq 32 ]]
    SPRING_CONFIG_ADDITIONAL_LOCATION+=",file:/app/postgres-admin.yml"
  fi
fi
if [[ "$TF_SERVICE" == admin ]]; then
  : "${RENDER_ADMIN_PASSWORD:?Set RENDER_ADMIN_PASSWORD in Render Environment}"
  hash=$(printf '%s\n' "$RENDER_ADMIN_PASSWORD" | htpasswd -niBC 10 admin | cut -d: -f2)
  [[ "$hash" == '$2y$'* ]]
  export RENDER_PASSWORD_HASH="{bcrypt}$hash"
  unset RENDER_ADMIN_PASSWORD
fi

# 免费 Web 实例只能通过公网 HTTPS 互访。对端休眠时，按请求解析域名。
export DNS_SERVER
DNS_SERVER=$(awk '/^nameserver/ { print $2; exit }' /etc/resolv.conf)
envsubst '${PORT} ${DNS_SERVER} ${TF_PEER_HOST} ${INTERNAL_SERVICE_CREDENTIAL} ${TF_SERVICE}' \
  < nginx.conf.template > /tmp/nginx.conf
nginx -t -c /tmp/nginx.conf

if [[ -x /app/service ]]; then
  /app/service -Xmx192m &
else
  java -XX:ActiveProcessorCount=2 -XX:+UseSerialGC -XX:NewRatio=4 -XX:TieredStopAtLevel=1 \
    -Xms64m -Xmx144m -Xss512k -XX:MaxMetaspaceSize=206m -XX:ReservedCodeCacheSize=32m \
    -XX:MaxDirectMemorySize=20m -XX:+ExitOnOutOfMemoryError -jar /app/service.jar &
fi
app=$!
nginx -c /tmp/nginx.conf -g 'daemon off;' &
proxy=$!
stop() {
  kill "$app" "$proxy" 2>/dev/null || true
  wait || true
}
trap stop EXIT
trap 'exit 0' TERM INT
wait -n
exit 1
