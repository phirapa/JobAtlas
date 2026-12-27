#!/usr/bin/env bash
# 一键离线流水线：上传 HDFS -> Spark ODS/DWD/DWS -> MapReduce 技能词频 -> Spark ADS -> MySQL
# 用法：bash scripts/run_pipeline.sh [dt] [本地原始数据文件]
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
ROOT_DIR="$(cd "$SCRIPT_DIR/.." && pwd)"
source "$SCRIPT_DIR/env.sh"

DT="${1:-$(date +%F)}"
INPUT_FILE="${2:-$ROOT_DIR/data/sample/jobs.jsonl}"
ETL_JAR="${ETL_JAR:-$ROOT_DIR/recruitment-etl/target/recruitment-etl.jar}"

if [ ! -f "$ETL_JAR" ]; then
  echo "找不到 $ETL_JAR，请先在项目根目录执行：mvn clean package -DskipTests"
  exit 1
fi
if [ ! -f "$INPUT_FILE" ]; then
  echo "找不到输入文件：$INPUT_FILE"
  exit 1
fi

HDFS_INPUT="${HDFS_RAW_BASE}/dt=${DT}/jobs.jsonl"
MR_OUTPUT="${MR_OUTPUT_BASE}/dt=${DT}"

echo "[1/4] 上传原始数据到 HDFS：$HDFS_INPUT"
hdfs dfs -mkdir -p "${HDFS_RAW_BASE}/dt=${DT}"
hdfs dfs -put -f "$INPUT_FILE" "$HDFS_INPUT"

echo "[2/4] Spark SQL：ODS -> DWD -> DWS"
spark-submit --master "$SPARK_MASTER" --deploy-mode "$SPARK_DEPLOY_MODE" \
  --class com.snack.etl.DwdEtlJob "$ETL_JAR" \
  --dt "$DT" --input "$HDFS_INPUT"

echo "[3/4] Hadoop MapReduce：技能词频统计"
hadoop jar "$ETL_JAR" com.snack.etl.mr.SkillWordCountJob "$HDFS_INPUT" "$MR_OUTPUT"

echo "[4/4] Spark SQL：MapReduce 结果 + DWS -> ADS -> MySQL"
spark-submit --master "$SPARK_MASTER" --deploy-mode "$SPARK_DEPLOY_MODE" \
  --class com.snack.etl.AdsJob "$ETL_JAR" \
  --dt "$DT" --mr-output "$MR_OUTPUT"

echo "流水线完成，日期：$DT"
echo "启动 API：bash scripts/run_api.sh"
