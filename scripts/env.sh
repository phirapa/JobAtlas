#!/usr/bin/env bash
# 虚拟机环境变量配置：按实际安装路径修改，或在外部提前 export 覆盖。
# 敏感信息（MYSQL_PASSWORD、DEEPSEEK_API_KEY）不要写进仓库，请在 shell 中 export。

export HADOOP_HOME="${HADOOP_HOME:-/opt/hadoop}"
export SPARK_HOME="${SPARK_HOME:-/opt/spark}"
export HIVE_HOME="${HIVE_HOME:-/opt/hive}"
export PATH="$HADOOP_HOME/bin:$SPARK_HOME/bin:$HIVE_HOME/bin:$PATH"

# HDFS 路径（不写 scheme，自动使用 core-site.xml 中的 fs.defaultFS）
export HDFS_RAW_BASE="${HDFS_RAW_BASE:-/recruitment/raw}"
export MR_OUTPUT_BASE="${MR_OUTPUT_BASE:-/recruitment/mr/skill_freq}"

# Hive Metastore（Spark 通过 hive-site.xml 或此地址访问）
export HIVE_METASTORE_URI="${HIVE_METASTORE_URI:-thrift://localhost:9083}"
export HIVE_WAREHOUSE_DIR="${HIVE_WAREHOUSE_DIR:-}"
# 如果 Spark 内置 Hive 2.3.9 客户端连接 Hive 3.1.3 Metastore 报版本问题，再放开下面两行（二选一）：
# export HIVE_METASTORE_VERSION="3.1.3"
# export HIVE_METASTORE_JARS="maven"            # 需要联网下载依赖
# export HIVE_METASTORE_JARS="path=/opt/hive/lib/*"  # 或直接指向虚拟机 Hive lib

# MySQL
export MYSQL_HOST="${MYSQL_HOST:-localhost}"
export MYSQL_PORT="${MYSQL_PORT:-3306}"
export MYSQL_DB="${MYSQL_DB:-recruitment_db}"
export MYSQL_USER="${MYSQL_USER:-root}"
if [ -z "${MYSQL_PASSWORD+x}" ]; then
  echo "[提示] 请先执行：export MYSQL_PASSWORD='你的MySQL密码'"
fi

# DeepSeek（不配置则自动降级为本地规则解读）
export DEEPSEEK_API_KEY="${DEEPSEEK_API_KEY:-}"
export DEEPSEEK_BASE_URL="${DEEPSEEK_BASE_URL:-https://api.deepseek.com}"
export DEEPSEEK_MODEL="${DEEPSEEK_MODEL:-deepseek-chat}"

# Spark 提交参数
export SPARK_MASTER="${SPARK_MASTER:-yarn}"
export SPARK_DEPLOY_MODE="${SPARK_DEPLOY_MODE:-client}"
