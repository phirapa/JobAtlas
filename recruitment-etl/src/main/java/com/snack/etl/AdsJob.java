package com.snack.etl;

import com.snack.common.util.ProvinceResolver;
import com.snack.etl.config.JobConfig;
import com.snack.etl.util.MySqlSupport;
import com.snack.etl.util.SparkSupport;
import org.apache.hadoop.fs.FileSystem;
import org.apache.hadoop.fs.Path;
import org.apache.spark.sql.Dataset;
import org.apache.spark.sql.Row;
import org.apache.spark.sql.SaveMode;
import org.apache.spark.sql.SparkSession;
import org.apache.spark.sql.api.java.UDF1;
import org.apache.spark.sql.types.DataTypes;
import org.apache.spark.sql.types.StructType;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.util.Properties;

/**
 * DWS + MapReduce 技能热度 -> ADS -> MySQL 服务层。
 * 支持同名 dt 重跑幂等（先删 MySQL 对应 dt 数据再写入）。
 */
public class AdsJob {

    private static final String[] MYSQL_TABLES = {
            "ads_overview", "ads_city_salary", "ads_education_dist", "ads_experience_salary",
            "ads_industry_dist", "ads_skill_freq", "ads_salary_dist",
            "ads_province_salary", "ads_job_detail"
    };

    public static void main(String[] args) {
        JobConfig config = JobConfig.parse(args);
        String dt = config.getDt();

        SparkSession spark = null;
        try {
            spark = SparkSupport.createSpark("Recruitment_ADS_Sync_Job");
            SparkSupport.executeClasspathDdl(spark, "/hive_ddl.sql");

            long dwdCount = spark.sql("SELECT COUNT(1) FROM recruitment_dw.dwd_job_detail WHERE dt = '" + dt + "'")
                    .first().getLong(0);
            if (dwdCount == 0) {
                throw new IllegalStateException("DWD 层 dt=" + dt + " 无数据，请先执行 DwdEtlJob");
            }

            buildSkillFreq(spark, config);
            buildAds(spark, dt);

            MySqlSupport.initSchema(config);
            for (String table : MYSQL_TABLES) {
                syncToMySql(spark, config, table);
            }
            System.out.println("========== ADS 同步 MySQL 完成，dt=" + dt + " ==========");
        } catch (Exception e) {
            e.printStackTrace();
            System.err.println("ADS 作业失败：" + e.getMessage());
            System.exit(1);
        } finally {
            if (spark != null) {
                spark.stop();
            }
        }
    }

    /**
     * 技能热度优先读取原生 MapReduce 输出（skill \t count），不存在时用 Spark SQL 兜底。
     */
    private static void buildSkillFreq(SparkSession spark, JobConfig config) {
        String dt = config.getDt();
        boolean useMr = false;
        try {
            Path mrPath = new Path(config.getMrOutputPath());
            FileSystem fs = mrPath.getFileSystem(spark.sparkContext().hadoopConfiguration());
            useMr = fs.exists(mrPath) && fs.getFileStatus(mrPath).isDirectory();
        } catch (Exception e) {
            System.out.println("[WARN] 检查 MapReduce 输出路径失败，改用 Spark SQL 统计技能热度：" + e.getMessage());
        }

        if (useMr) {
            System.out.println("[SKILL] 读取 MapReduce 输出：" + config.getMrOutputPath());
            StructType schema = new StructType()
                    .add("skill", DataTypes.StringType, true)
                    .add("job_count", DataTypes.LongType, true);
            Dataset<Row> mr = spark.read()
                    .schema(schema)
                    .option("sep", "\t")
                    .csv(config.getMrOutputPath())
                    .filter("skill IS NOT NULL AND trim(skill) <> '' AND job_count IS NOT NULL");
            mr.createOrReplaceTempView("tmp_mr_skill");
            spark.sql("INSERT OVERWRITE TABLE recruitment_dw.dws_skill_freq PARTITION (dt = '" + dt + "') "
                    + "SELECT trim(skill) AS skill, SUM(job_count) AS job_count "
                    + "FROM tmp_mr_skill GROUP BY trim(skill)");
        } else {
            System.out.println("[SKILL] 未找到 MapReduce 输出，使用 Spark SQL 兜底统计技能热度");
            spark.sql("INSERT OVERWRITE TABLE recruitment_dw.dws_skill_freq PARTITION (dt = '" + dt + "') "
                    + "SELECT trim(skill) AS skill, COUNT(1) AS job_count "
                    + "FROM recruitment_dw.dwd_job_detail "
                    + "LATERAL VIEW explode(split(skills, '[,，;；/|]')) t AS skill "
                    + "WHERE dt = '" + dt + "' AND skills IS NOT NULL "
                    + "  AND length(trim(skill)) > 0 AND length(trim(skill)) <= 50 "
                    + "GROUP BY trim(skill)");
        }

        spark.sql("INSERT OVERWRITE TABLE recruitment_dw.ads_skill_freq PARTITION (dt = '" + dt + "') "
                + "SELECT rank_no, skill, job_count FROM ( "
                + "  SELECT CAST(ROW_NUMBER() OVER (ORDER BY job_count DESC, skill ASC) AS INT) AS rank_no, skill, job_count "
                + "  FROM (SELECT skill, SUM(job_count) AS job_count FROM recruitment_dw.dws_skill_freq "
                + "        WHERE dt = '" + dt + "' GROUP BY skill) s "
                + ") ranked ORDER BY rank_no LIMIT 100");
    }

    private static void buildAds(SparkSession spark, String dt) {
        spark.udf().register("province_of", (UDF1<String, String>) ProvinceResolver::resolve, DataTypes.StringType);

        spark.sql("INSERT OVERWRITE TABLE recruitment_dw.ads_overview PARTITION (dt = '" + dt + "') "
                + "SELECT COUNT(1) AS total_jobs, "
                + "  CAST(COUNT(DISTINCT city) AS INT) AS city_count, "
                + "  CAST(COUNT(DISTINCT company) AS INT) AS company_count, "
                + "  ROUND(AVG(salary_avg), 2) AS avg_salary, "
                + "  ROUND(MAX(salary_avg), 2) AS max_salary, "
                + "  COUNT(salary_avg) AS valid_salary_jobs "
                + "FROM recruitment_dw.dwd_job_detail WHERE dt = '" + dt + "'");

        spark.sql("INSERT OVERWRITE TABLE recruitment_dw.ads_city_salary PARTITION (dt = '" + dt + "') "
                + "SELECT CAST(ROW_NUMBER() OVER (ORDER BY job_count DESC, avg_salary DESC, city ASC) AS INT) AS rank_no, "
                + "  city, job_count, avg_salary, avg_min_salary, avg_max_salary "
                + "FROM recruitment_dw.dws_city_salary WHERE dt = '" + dt + "'");

        spark.sql("INSERT OVERWRITE TABLE recruitment_dw.ads_education_dist PARTITION (dt = '" + dt + "') "
                + "SELECT education, job_count, "
                + "  ROUND(job_count * 100.0 / SUM(job_count) OVER (), 2) AS ratio, "
                + "  avg_salary "
                + "FROM recruitment_dw.dws_education_salary WHERE dt = '" + dt + "'");

        spark.sql("INSERT OVERWRITE TABLE recruitment_dw.ads_experience_salary PARTITION (dt = '" + dt + "') "
                + "SELECT experience, job_count, avg_salary, "
                + "  CASE experience "
                + "    WHEN '不限' THEN 0 WHEN '1年以内' THEN 1 WHEN '1-3年' THEN 2 "
                + "    WHEN '3-5年' THEN 3 WHEN '5-10年' THEN 4 WHEN '10年以上' THEN 5 ELSE 9 "
                + "  END AS sort_order "
                + "FROM recruitment_dw.dws_experience_salary WHERE dt = '" + dt + "'");

        spark.sql("INSERT OVERWRITE TABLE recruitment_dw.ads_industry_dist PARTITION (dt = '" + dt + "') "
                + "SELECT CAST(ROW_NUMBER() OVER (ORDER BY job_count DESC, avg_salary DESC, industry ASC) AS INT) AS rank_no, "
                + "  industry, job_count, avg_salary "
                + "FROM recruitment_dw.dws_industry_salary WHERE dt = '" + dt + "'");

        spark.sql("INSERT OVERWRITE TABLE recruitment_dw.ads_salary_dist PARTITION (dt = '" + dt + "') "
                + "SELECT bucket, bucket_order, job_count "
                + "FROM recruitment_dw.dws_salary_bucket WHERE dt = '" + dt + "'");

        spark.sql("INSERT OVERWRITE TABLE recruitment_dw.ads_province_salary PARTITION (dt = '" + dt + "') "
                + "SELECT CAST(ROW_NUMBER() OVER (ORDER BY job_count DESC, avg_salary DESC, province ASC) AS INT) AS rank_no, "
                + "  province, job_count, avg_salary, avg_min_salary, avg_max_salary, city_count "
                + "FROM recruitment_dw.dws_province_salary WHERE dt = '" + dt + "'");

        spark.sql("INSERT OVERWRITE TABLE recruitment_dw.ads_job_detail PARTITION (dt = '" + dt + "') "
                + "SELECT job_id, title, company, province_of(city) AS province, city, district, "
                + "  salary_raw, salary_min, salary_max, salary_avg, education, experience, "
                + "  industry, company_type, company_size, skills, publish_time "
                + "FROM recruitment_dw.dwd_job_detail WHERE dt = '" + dt + "'");

        System.out.println("[ADS] Hive ADS 表构建完成（含省级分布与岗位明细）");
    }

    private static void syncToMySql(SparkSession spark, JobConfig config, String table) throws Exception {
        String dt = config.getDt();
        Dataset<Row> df = spark.table("recruitment_dw." + table)
                .filter("dt = '" + dt + "'")
                .coalesce(1);
        long count = df.count();

        try (Connection conn = DriverManager.getConnection(config.getMysqlDbUrl(), config.getMysqlUser(), config.getMysqlPassword());
             PreparedStatement ps = conn.prepareStatement("DELETE FROM " + table + " WHERE dt = ?")) {
            ps.setString(1, dt);
            ps.executeUpdate();
        }

        if (count > 0) {
            Properties props = new Properties();
            props.setProperty("user", config.getMysqlUser());
            props.setProperty("password", config.getMysqlPassword());
            props.setProperty("driver", "com.mysql.cj.jdbc.Driver");
            df.write()
                    .mode(SaveMode.Append)
                    .jdbc(config.getMysqlDbUrl(), table, props);
        }
        System.out.println("[ADS->MySQL] " + table + " dt=" + dt + " rows=" + count);
    }
}
