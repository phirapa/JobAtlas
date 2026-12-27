#!/usr/bin/env bash
# 启动 Spring Boot API（同时托管 ECharts 静态大屏）
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
ROOT_DIR="$(cd "$SCRIPT_DIR/.." && pwd)"
source "$SCRIPT_DIR/env.sh"

API_JAR="${API_JAR:-$ROOT_DIR/recruitment-api/target/recruitment-api.jar}"
export SERVER_PORT="${SERVER_PORT:-8080}"

if [ ! -f "$API_JAR" ]; then
  echo "找不到 $API_JAR，请先在项目根目录执行：mvn clean package -DskipTests"
  exit 1
fi

echo "启动 API：http://<虚拟机IP>:${SERVER_PORT}/"
exec java -jar "$API_JAR"
