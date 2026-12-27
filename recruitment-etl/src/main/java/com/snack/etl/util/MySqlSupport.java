package com.snack.etl.util;

import com.snack.etl.config.JobConfig;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Locale;

/**
 * 自动创建 MySQL 服务库与 ADS 结果表，方便流水线一键运行。
 */
public final class MySqlSupport {

    private MySqlSupport() {
    }

    public static void initSchema(JobConfig config) throws SQLException, ClassNotFoundException {
        Class.forName("com.mysql.cj.jdbc.Driver");

        String createDbSql = "CREATE DATABASE IF NOT EXISTS `" + config.getMysqlDb()
                + "` DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci";
        try (Connection conn = DriverManager.getConnection(config.getMysqlServerUrl(), config.getMysqlUser(), config.getMysqlPassword());
             Statement stmt = conn.createStatement()) {
            stmt.execute(createDbSql);
        }

        String ddl = SqlScripts.readResource("/mysql_ddl.sql");
        try (Connection conn = DriverManager.getConnection(config.getMysqlDbUrl(), config.getMysqlUser(), config.getMysqlPassword());
             Statement stmt = conn.createStatement()) {
            for (String sql : SqlScripts.splitStatements(ddl)) {
                String upper = sql.trim().toUpperCase(Locale.ROOT);
                if (upper.startsWith("CREATE DATABASE") || upper.startsWith("USE ")) {
                    continue;
                }
                stmt.execute(sql);
            }
        }
    }
}
