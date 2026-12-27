package com.snack.etl.util;

import org.apache.spark.sql.SparkSession;

/**
 * SparkSession 构建与 Hive DDL 初始化。
 */
public final class SparkSupport {

    private SparkSupport() {
    }

    public static SparkSession createSpark(String appName) {
        SparkSession.Builder builder = SparkSession.builder()
                .appName(appName)
                .enableHiveSupport()
                .config("spark.sql.shuffle.partitions", "8")
                .config("spark.sql.session.timeZone", "Asia/Shanghai")
                .config("spark.ui.showConsoleProgress", "false");

        String metastoreUri = System.getenv("HIVE_METASTORE_URI");
        if (metastoreUri != null && !metastoreUri.trim().isEmpty()) {
            builder.config("spark.hadoop.hive.metastore.uris", metastoreUri.trim());
        }
        String metastoreVersion = System.getenv("HIVE_METASTORE_VERSION");
        if (metastoreVersion != null && !metastoreVersion.trim().isEmpty()) {
            builder.config("spark.sql.hive.metastore.version", metastoreVersion.trim());
            builder.config("spark.sql.hive.metastore.schema.verification", "false");
        }
        String metastoreJars = System.getenv("HIVE_METASTORE_JARS");
        if (metastoreJars != null && !metastoreJars.trim().isEmpty()) {
            builder.config("spark.sql.hive.metastore.jars", metastoreJars.trim());
        }
        String warehouseDir = System.getenv("HIVE_WAREHOUSE_DIR");
        if (warehouseDir != null && !warehouseDir.trim().isEmpty()) {
            builder.config("spark.sql.warehouse.dir", warehouseDir.trim());
        }
        return builder.getOrCreate();
    }

    /**
     * 执行 classpath 中的 DDL 脚本（如 hive_ddl.sql）。
     */
    public static void executeClasspathDdl(SparkSession spark, String resourcePath) {
        String script = SqlScripts.readResource(resourcePath);
        for (String stmt : SqlScripts.splitStatements(script)) {
            spark.sql(stmt);
        }
    }
}
