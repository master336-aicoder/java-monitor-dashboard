#!/usr/bin/env bash
# =============================================================================
# Monitor Platform - Linux production deployment helper
#   usage: ./deploy.sh [backend|web|agent|all]
# Prerequisites: JDK 21, Maven 3.9+, Node 20+, Nginx, MySQL 8.0, systemd
# =============================================================================
set -euo pipefail

CODE_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
APP_HOME="${MONITOR_HOME:-/opt/monitor}"
JAR_NAME="monitor-bootstrap-1.0.0.jar"

log() { printf '\033[1;34m[deploy]\033[0m %s\n' "$*"; }

deploy_backend() {
  log "building backend (skipping tests)"
  (cd "$CODE_DIR" && mvn -B -q -DskipTests clean package)
  log "installing jar to $APP_HOME/lib"
  install -d "$APP_HOME/lib" "$APP_HOME/logs" "$APP_HOME/reports"
  install -m 0644 "$CODE_DIR/monitor-bootstrap/target/$JAR_NAME" "$APP_HOME/lib/$JAR_NAME"
  install -m 0644 "$CODE_DIR/deploy/scripts/monitor.service" /etc/systemd/system/monitor.service
  install -m 0644 "$CODE_DIR/deploy/scripts/monitor.env" "$APP_HOME/monitor.env"
  systemctl daemon-reload
  systemctl enable monitor
  systemctl restart monitor
  log "backend restarted: $(systemctl is-active monitor)"
}

deploy_web() {
  log "building frontend"
  (cd "$CODE_DIR/web" && npm install --no-audit --no-fund && npm run build)
  log "installing static files to $APP_HOME/web"
  rm -rf "$APP_HOME/web.new"
  cp -r "$CODE_DIR/web/dist" "$APP_HOME/web.new"
  rm -rf "$APP_HOME/web.old"
  [ -d "$APP_HOME/web" ] && mv "$APP_HOME/web" "$APP_HOME/web.old"
  mv "$APP_HOME/web.new" "$APP_HOME/web"
  install -m 0644 "$CODE_DIR/deploy/nginx/monitor.conf" /etc/nginx/conf.d/monitor.conf
  nginx -t
  systemctl reload nginx
  log "frontend published and nginx reloaded"
}

deploy_agent() {
  log "cross-compiling linux agent (amd64)"
  (cd "$CODE_DIR/agent" && CGO_ENABLED=0 GOOS=linux GOARCH=amd64 \
    go build -trimpath -ldflags "-s -w -X main.Version=1.0.0" -o "$APP_HOME/bin/monitor-agent" .)
  log "agent binary: $APP_HOME/bin/monitor-agent"
}

case "${1:-all}" in
  backend) deploy_backend ;;
  web)     deploy_web ;;
  agent)   deploy_agent ;;
  all)     deploy_backend; deploy_web; deploy_agent ;;
  *) echo "usage: $0 [backend|web|agent|all]"; exit 1 ;;
esac

log "done"