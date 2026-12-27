#!/usr/bin/env bash
# 一键启动脚本（在 Linux 虚拟机上执行）
# 启动顺序：HDFS -> YARN -> MySQL -> Hive Metastore -> 离线流水线 -> API
# 用法：export MYSQL_PASSWORD='你的MySQL密码' && bash scripts/start_all.sh [dt] [本地原始数据文件]
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
ROOT_DIR="$(cd "$SCRIPT_DIR/.." && pwd)"
source "$SCRIPT_DIR/env.sh"

LOG_DIR="$ROOT_DIR/logs"
mkdir -p "$LOG_DIR"

# 等待端口就绪：wait_port <端口> <超时秒数> <服务名>
wait_port() {
  local port="$1" timeout="$2" name="$3" i=0
  while ! (echo > /dev/tcp/127.0.0.1/"$port") 2>/dev/null; do
    i=$((i + 1))
    if [ "$i" -ge "$timeout" ]; then
      echo "[错误] $name 启动超时（端口 $port 未监听）"
      exit 1
    fi
    sleep 1
  done
}

# 1. HDFS
echo "[1/6] 启动 HDFS"
start-dfs.sh
wait_port 9870 60 "HDFS NameNode"
hdfs dfsadmin -safemode wait

# 2. YARN（Spark 使用 yarn 模式提交）
echo "[2/6] 启动 YARN"
start-yarn.sh
wait_port 8088 60 "YARN ResourceManager"

# 3. MySQL
echo "[3/6] 启动 MySQL"
if ! (echo > /dev/tcp/127.0.0.1/"$MYSQL_PORT") 2>/dev/null; then
  sudo systemctl start mysqld 2>/dev/null || sudo systemctl start mysql 2>/dev/null || true
  wait_port "$MYSQL_PORT" 30 "MySQL"
fi

# 4. Hive Metastore（Spark 建表依赖 thrift://localhost:9083）
echo "[4/6] 启动 Hive Metastore"
if (echo > /dev/tcp/127.0.0.1/9083) 2>/dev/null; then
  echo "Hive Metastore 已在运行，跳过"
else
  nohup hive --service metastore > "$LOG_DIR/metastore.log" 2>&1 &
  wait_port 9083 60 "Hive Metastore"
fi

# 5. 离线流水线（不需要每次启动都跑的话，可注释掉本段）
echo "[5/6] 执行离线流水线"
if [ -z "${MYSQL_PASSWORD:-}" ]; then
  echo "[错误] 请先执行：export MYSQL_PASSWORD='你的MySQL密码'"
  exit 1
fi
bash "$SCRIPT_DIR/run_pipeline.sh" "$@"

# 6. 启动 API（后台运行，日志写入 logs/api.log）
echo "[6/6] 启动 API"
pkill -f "recruitment-api.jar" 2>/dev/null || true
sleep 1
nohup bash "$SCRIPT_DIR/run_api.sh" > "$LOG_DIR/api.log" 2>&1 &
wait_port "${SERVER_PORT:-8080}" 60 "API"

IP="$(hostname -I 2>/dev/null | awk '{print $1}')"
echo "全部启动完成，访问地址：http://${IP:-<虚拟机IP>}:${SERVER_PORT:-8080}/"
echo "API 日志：$LOG_DIR/api.log"
