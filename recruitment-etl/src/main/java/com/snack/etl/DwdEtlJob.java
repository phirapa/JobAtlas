package com.snack.etl;

import com.snack.common.util.ProvinceResolver;
import com.snack.common.util.SalaryParser;
import com.snack.etl.config.JobConfig;
import com.snack.etl.util.SparkSupport;
import org.apache.hadoop.fs.FileSystem;
import org.apache.hadoop.fs.Path;
import org.apache.spark.sql.Dataset;
import org.apache.spark.sql.Row;
import org.apache.spark.sql.SparkSession;
import org.apache.spark.sql.api.java.UDF1;
import org.apache.spark.sql.types.DataTypes;
import org.apache.spark.sql.types.StructField;
import org.apache.spark.sql.types.StructType;

/**
 * ODS -> DWD -> DWS 离线数仓作业。
 * 输入：HDFS 上的原始岗位 JSON Lines
 * 输出：Hive 数仓 recruitment_dw 的 ODS / DWD / DWS 分区表
 */
public class DwdEtlJob {

    private static final String[] RAW_FIELDS = {
            "job_id", "title", "company", "city", "district", "salary_raw",
            "education", "experience", "company_type", "company_size", "industry",
            "skills", "welfare", "publish_time", "source_url", "crawl_date"
    };

    public static void main(String[] args) {
        JobConfig config = JobConfig.parse(args);
        String dt = config.getDt();

        SparkSession spark = null;
        try {
            spark = SparkSupport.createSpark("Recruitment_ODS_DWD_DWS_Job");
            checkInputExists(spark, config.getInputPath());
            SparkSupport.executeClasspathDdl(spark, "/hive_ddl.sql");

            loadOds(spark, config);
            buildDwd(spark, dt);
            buildDws(spark, dt);

            long dwdCount = countByDt(spark, "dwd_job_detail", dt);
            long cityCount = countByDt(spark, "dws_city_salary", dt);
            System.out.println("========== DWD/DWS 完成 ==========");
            System.out.println("dt=" + dt + ", dwd_job_detail=" + dwdCount + " 行, dws_city_salary=" + cityCount + " 行");
        } catch (Exception e) {
            e.printStackTrace();
            System.err.println("DWD/DWS 作业失败：" + e.getMessage());
            System.exit(1);
        } finally {
            if (spark != null) {
                spark.stop();
            }
        }
    }

    private static void checkInputExists(SparkSession spark, String inputPath) throws Exception {
        Path path = new Path(inputPath);
        FileSystem fs = path.getFileSystem(spark.sparkContext().hadoopConfiguration());
        if (!fs.exists(path)) {
            throw new IllegalArgumentException("原始数据路径不存在：" + inputPath + "，请先上传爬虫数据到 HDFS");
        }
    }

    private static StructType rawSchema() {
        StructField[] fields = new StructField[RAW_FIELDS.length];
        for (int i = 0; i < RAW_FIELDS.length; i++) {
            fields[i] = DataTypes.createStructField(RAW_FIELDS[i], DataTypes.StringType, true);
        }
        return new StructType(fields);
    }

    private static void loadOds(SparkSession spark, JobConfig config) {
        Dataset<Row> rawDf = spark.read()
                .schema(rawSchema())
                .json(config.getInputPath());
        rawDf.createOrReplaceTempView("tmp_raw_jobs");

        String sql = "INSERT OVERWRITE TABLE recruitment_dw.ods_job_raw PARTITION (dt = '" + config.getDt() + "') "
                + "SELECT " + String.join(", ", RAW_FIELDS) + " FROM tmp_raw_jobs";
        spark.sql(sql);

        long count = spark.sql("SELECT COUNT(1) FROM recruitment_dw.ods_job_raw WHERE dt = '" + config.getDt() + "'")
                .first().getLong(0);
        System.out.println("[ODS] ods_job_raw dt=" + config.getDt() + " rows=" + count);
    }

    private static void buildDwd(SparkSession spark, String dt) {
        spark.udf().register("salary_min", (UDF1<String, Double>) SalaryParser::min, DataTypes.DoubleType);
        spark.udf().register("salary_max", (UDF1<String, Double>) SalaryParser::max, DataTypes.DoubleType);
        spark.udf().register("salary_avg", (UDF1<String, Double>) SalaryParser::avg, DataTypes.DoubleType);

        String sql = "INSERT OVERWRITE TABLE recruitment_dw.dwd_job_detail PARTITION (dt = '" + dt + "') "
                + "SELECT "
                + "  trim(job_id) AS job_id, "
                + "  trim(title) AS title, "
                + "  trim(company) AS company, "
                + "  CASE WHEN trim(city) LIKE '%市' THEN substr(trim(city), 1, length(trim(city)) - 1) ELSE trim(city) END AS city, "
                + "  trim(district) AS district, "
                + "  trim(salary_raw) AS salary_raw, "
                + "  salary_min(salary_raw) AS salary_min, "
                + "  salary_max(salary_raw) AS salary_max, "
                + "  salary_avg(salary_raw) AS salary_avg, "
                + "  CASE "
                + "    WHEN education IS NULL OR trim(education) IN ('学历不限', '不限', '') THEN '不限' "
                + "    WHEN trim(education) IN ('大专', '专科', '统招大专') THEN '大专' "
                + "    WHEN trim(education) IN ('本科', '统招本科') THEN '本科' "
                + "    WHEN trim(education) IN ('硕士', '研究生', '统招硕士') THEN '硕士' "
                + "    WHEN trim(education) = '博士' THEN '博士' "
                + "    WHEN trim(education) IN ('中专', '中技', '高中') THEN '中专/高中' "
                + "    ELSE '其他' "
                + "  END AS education, "
                + "  CASE "
                + "    WHEN experience IS NULL OR trim(experience) IN ('经验不限', '不限', '') THEN '不限' "
                + "    WHEN trim(experience) IN ('1年以内', '应届生', '在校生') THEN '1年以内' "
                + "    WHEN trim(experience) IN ('1-3年', '1年-3年') THEN '1-3年' "
                + "    WHEN trim(experience) IN ('3-5年', '3年-5年') THEN '3-5年' "
                + "    WHEN trim(experience) IN ('5-10年', '5年-10年') THEN '5-10年' "
                + "    WHEN trim(experience) IN ('10年以上', '10年及以上') THEN '10年以上' "
                + "    ELSE '其他' "
                + "  END AS experience, "
                + "  CASE WHEN company_type IS NULL OR trim(company_type) = '' THEN '其他' ELSE trim(company_type) END AS company_type, "
                + "  trim(company_size) AS company_size, "
                + "  CASE WHEN industry IS NULL OR trim(industry) = '' THEN '其他' ELSE trim(industry) END AS industry, "
                + "  trim(skills) AS skills, "
                + "  trim(welfare) AS welfare, "
                + "  trim(publish_time) AS publish_time, "
                + "  trim(source_url) AS source_url, "
                + "  trim(crawl_date) AS crawl_date "
                + "FROM ( "
                + "  SELECT *, ROW_NUMBER() OVER (PARTITION BY trim(job_id) ORDER BY crawl_date DESC, publish_time DESC) AS rn "
                + "  FROM recruitment_dw.ods_job_raw "
                + "  WHERE dt = '" + dt + "' AND job_id IS NOT NULL AND trim(job_id) <> '' "
                + ") t "
                + "WHERE rn = 1 AND title IS NOT NULL AND trim(title) <> '' AND city IS NOT NULL AND trim(city) <> ''";
        spark.sql(sql);

        System.out.println("[DWD] dwd_job_detail dt=" + dt + " rows=" + countByDt(spark, "dwd_job_detail", dt));
    }

    private static void buildDws(SparkSession spark, String dt) {
        spark.udf().register("province_of", (UDF1<String, String>) ProvinceResolver::resolve, DataTypes.StringType);

        spark.sql("INSERT OVERWRITE TABLE recruitment_dw.dws_city_salary PARTITION (dt = '" + dt + "') "
                + "SELECT city, COUNT(1) AS job_count, "
                + "  ROUND(AVG(salary_avg), 2) AS avg_salary, "
                + "  ROUND(AVG(salary_min), 2) AS avg_min_salary, "
                + "  ROUND(AVG(salary_max), 2) AS avg_max_salary "
                + "FROM recruitment_dw.dwd_job_detail WHERE dt = '" + dt + "' GROUP BY city");

        spark.sql("INSERT OVERWRITE TABLE recruitment_dw.dws_education_salary PARTITION (dt = '" + dt + "') "
                + "SELECT education, COUNT(1) AS job_count, ROUND(AVG(salary_avg), 2) AS avg_salary "
                + "FROM recruitment_dw.dwd_job_detail WHERE dt = '" + dt + "' GROUP BY education");

        spark.sql("INSERT OVERWRITE TABLE recruitment_dw.dws_experience_salary PARTITION (dt = '" + dt + "') "
                + "SELECT experience, COUNT(1) AS job_count, ROUND(AVG(salary_avg), 2) AS avg_salary "
                + "FROM recruitment_dw.dwd_job_detail WHERE dt = '" + dt + "' GROUP BY experience");

        spark.sql("INSERT OVERWRITE TABLE recruitment_dw.dws_industry_salary PARTITION (dt = '" + dt + "') "
                + "SELECT industry, COUNT(1) AS job_count, ROUND(AVG(salary_avg), 2) AS avg_salary "
                + "FROM recruitment_dw.dwd_job_detail WHERE dt = '" + dt + "' GROUP BY industry");

        spark.sql("INSERT OVERWRITE TABLE recruitment_dw.dws_salary_bucket PARTITION (dt = '" + dt + "') "
                + "SELECT bucket, bucket_order, COUNT(1) AS job_count FROM ( "
                + "  SELECT "
                + "    CASE "
                + "      WHEN salary_avg < 5 THEN '5K以下' "
                + "      WHEN salary_avg < 10 THEN '5-10K' "
                + "      WHEN salary_avg < 15 THEN '10-15K' "
                + "      WHEN salary_avg < 20 THEN '15-20K' "
                + "      WHEN salary_avg < 30 THEN '20-30K' "
                + "      WHEN salary_avg < 50 THEN '30-50K' "
                + "      ELSE '50K以上' "
                + "    END AS bucket, "
                + "    CASE "
                + "      WHEN salary_avg < 5 THEN 1 WHEN salary_avg < 10 THEN 2 WHEN salary_avg < 15 THEN 3 "
                + "      WHEN salary_avg < 20 THEN 4 WHEN salary_avg < 30 THEN 5 WHEN salary_avg < 50 THEN 6 ELSE 7 "
                + "    END AS bucket_order "
                + "  FROM recruitment_dw.dwd_job_detail "
                + "  WHERE dt = '" + dt + "' AND salary_avg IS NOT NULL "
                + ") t GROUP BY bucket, bucket_order");

        spark.sql("INSERT OVERWRITE TABLE recruitment_dw.dws_province_salary PARTITION (dt = '" + dt + "') "
                + "SELECT province, COUNT(1) AS job_count, "
                + "  ROUND(AVG(salary_avg), 2) AS avg_salary, "
                + "  ROUND(AVG(salary_min), 2) AS avg_min_salary, "
                + "  ROUND(AVG(salary_max), 2) AS avg_max_salary, "
                + "  CAST(COUNT(DISTINCT city) AS INT) AS city_count "
                + "FROM ( "
                + "  SELECT city, salary_avg, salary_min, salary_max, province_of(city) AS province "
                + "  FROM recruitment_dw.dwd_job_detail WHERE dt = '" + dt + "' "
                + ") t GROUP BY province");

        System.out.println("[DWS] 汇总完成：city / education / experience / industry / salary_bucket / province");
    }

    private static long countByDt(SparkSession spark, String table, String dt) {
        return spark.sql("SELECT COUNT(1) FROM recruitment_dw." + table + " WHERE dt = '" + dt + "'")
                .first().getLong(0);
    }
}
