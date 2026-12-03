#!/bin/sh
# 平台托管的 demo 单入口：同时拉起静态 SPA 服务与 Java runtime-service。
#
# 常驻机制：平台只托管 .cloudstudio 里的主 app（本脚本）。
# - node serve.mjs 前台等待；若它退出，脚本退出，平台按 restart=true 整体重启；
# - java runtime-service 放在监控循环里，崩溃后 3 秒自动拉起，不依赖平台对第二个 app 的重启能力；
# - 所有文件都在 /workspace 内，沙箱恢复后平台重建 app 时会重新执行本脚本。
set -u

PORT="${PORT:-3000}"
JAR="/workspace/backend/runtime-service/target/runtime-service-3.0.0-SNAPSHOT.jar"

cd /workspace/frontend || exit 1
PORT="$PORT" node serve.mjs &
NODE_PID=$!

cleanup() {
  kill "$NODE_PID" 2>/dev/null || true
  [ -n "${JAVA_PID:-}" ] && kill "$JAVA_PID" 2>/dev/null || true
}
trap cleanup TERM INT EXIT

(
  while true; do
    java -jar "$JAR" &
    JAVA_PID=$!
    wait "$JAVA_PID"
    echo "[ontology-admin] runtime-service exited, restarting in 3s..." >&2
    sleep 3
  done
) &
JAVA_LOOP_PID=$!

wait "$NODE_PID"
