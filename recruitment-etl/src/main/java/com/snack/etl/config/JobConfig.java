package com.snack.etl.config;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * 作业配置：优先命令行参数，其次环境变量。
 * 敏感信息（MySQL 密码）只从参数或环境变量读取，不写死在代码里。
 */
public class JobConfig {

    private static final Pattern DT_PATTERN = Pattern.compile("\\d{4}-\\d{2}-\\d{2}");
    private static final Pattern DB_PATTERN = Pattern.compile("[A-Za-z0-9_]+");

    private final String dt;
    private final String inputPath;
    private final String mrOutputPath;
    private final String mysqlHost;
    private final int mysqlPort;
    private final String mysqlDb;
    private final String mysqlUser;
    private final String mysqlPassword;

    private JobConfig(String dt, String inputPath, String mrOutputPath, String mysqlHost, int mysqlPort,
                      String mysqlDb, String mysqlUser, String mysqlPassword) {
        this.dt = dt;
        this.inputPath = inputPath;
        this.mrOutputPath = mrOutputPath;
        this.mysqlHost = mysqlHost;
        this.mysqlPort = mysqlPort;
        this.mysqlDb = mysqlDb;
        this.mysqlUser = mysqlUser;
        this.mysqlPassword = mysqlPassword;
    }

    public static JobConfig parse(String[] args) {
        Map<String, String> argMap = parseArgs(args);

        String dt = argMap.get("dt");
        if (dt == null || dt.trim().isEmpty()) {
            dt = LocalDate.now(ZoneId.of("Asia/Shanghai")).toString();
        }
        dt = dt.trim();
        if (!DT_PATTERN.matcher(dt).matches()) {
            throw new IllegalArgumentException("dt 格式必须为 yyyy-MM-dd，当前值：" + dt);
        }

        String rawBase = env("HDFS_RAW_BASE", "/recruitment/raw");
        String inputPath = argMap.containsKey("input") ? argMap.get("input") : rawBase + "/dt=" + dt + "/jobs.jsonl";

        String mrBase = env("MR_OUTPUT_BASE", "/recruitment/mr/skill_freq");
        String mrOutputPath = argMap.containsKey("mr-output") ? argMap.get("mr-output") : mrBase + "/dt=" + dt;

        String mysqlHost = value(argMap, "mysql-host", env("MYSQL_HOST", "localhost"));
        int mysqlPort;
        try {
            mysqlPort = Integer.parseInt(value(argMap, "mysql-port", env("MYSQL_PORT", "3306")));
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("MYSQL_PORT 必须是数字");
        }
        String mysqlDb = value(argMap, "mysql-db", env("MYSQL_DB", "recruitment_db"));
        if (!DB_PATTERN.matcher(mysqlDb).matches()) {
            throw new IllegalArgumentException("数据库名只允许字母、数字和下划线：" + mysqlDb);
        }
        String mysqlUser = value(argMap, "mysql-user", env("MYSQL_USER", "root"));

        String mysqlPassword;
        if (argMap.containsKey("mysql-password")) {
            mysqlPassword = argMap.get("mysql-password");
        } else {
            mysqlPassword = System.getenv("MYSQL_PASSWORD");
            if (mysqlPassword == null) {
                throw new IllegalStateException("未配置 MySQL 密码：请设置环境变量 MYSQL_PASSWORD，或传入 --mysql-password（允许空字符串）");
            }
        }

        return new JobConfig(dt, inputPath, mrOutputPath, mysqlHost, mysqlPort, mysqlDb, mysqlUser, mysqlPassword);
    }

    private static Map<String, String> parseArgs(String[] args) {
        Map<String, String> map = new HashMap<String, String>();
        if (args == null) {
            return map;
        }
        for (int i = 0; i < args.length; i++) {
            String arg = args[i];
            if (!arg.startsWith("--")) {
                continue;
            }
            String body = arg.substring(2);
            int eq = body.indexOf('=');
            if (eq >= 0) {
                map.put(body.substring(0, eq), body.substring(eq + 1));
            } else if (i + 1 < args.length && !args[i + 1].startsWith("--")) {
                map.put(body, args[++i]);
            } else {
                map.put(body, "");
            }
        }
        return map;
    }

    private static String value(Map<String, String> argMap, String key, String defaultVal) {
        if (argMap.containsKey(key)) {
            return argMap.get(key);
        }
        return defaultVal;
    }

    private static String env(String key, String defaultVal) {
        String value = System.getenv(key);
        return value == null || value.trim().isEmpty() ? defaultVal : value.trim();
    }

    public String getDt() {
        return dt;
    }

    public String getInputPath() {
        return inputPath;
    }

    public String getMrOutputPath() {
        return mrOutputPath;
    }

    public String getMysqlHost() {
        return mysqlHost;
    }

    public int getMysqlPort() {
        return mysqlPort;
    }

    public String getMysqlDb() {
        return mysqlDb;
    }

    public String getMysqlUser() {
        return mysqlUser;
    }

    public String getMysqlPassword() {
        return mysqlPassword;
    }

    public String getMysqlServerUrl() {
        return "jdbc:mysql://" + mysqlHost + ":" + mysqlPort
                + "/?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Asia/Shanghai&characterEncoding=utf8";
    }

    public String getMysqlDbUrl() {
        return "jdbc:mysql://" + mysqlHost + ":" + mysqlPort + "/" + mysqlDb
                + "?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Asia/Shanghai&characterEncoding=utf8&rewriteBatchedStatements=true";
    }
}
