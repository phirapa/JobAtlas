-- ============================================================
-- Hive 离线数仓 DDL：recruitment_dw
-- 分层：ODS（原始层） -> DWD（明细层） -> DWS（汇总层） -> ADS（应用层）
-- 所有表按 dt（采集日期 yyyy-MM-dd）分区，ORC 存储
-- ============================================================

CREATE DATABASE IF NOT EXISTS recruitment_dw;

-- ----------------------------
-- ODS：原始岗位数据（由 Spark 从 HDFS 原始 JSON 装载）
-- ----------------------------
CREATE TABLE IF NOT EXISTS recruitment_dw.ods_job_raw (
  job_id        STRING COMMENT '岗位唯一标识',
  title         STRING COMMENT '岗位名称',
  company       STRING COMMENT '公司名称',
  city          STRING COMMENT '城市',
  district      STRING COMMENT '区域',
  salary_raw    STRING COMMENT '原始薪资文本',
  education     STRING COMMENT '学历要求（原始）',
  experience    STRING COMMENT '经验要求（原始）',
  company_type  STRING COMMENT '公司性质',
  company_size  STRING COMMENT '公司规模',
  industry      STRING COMMENT '所属行业',
  skills        STRING COMMENT '技能标签，逗号分隔',
  welfare       STRING COMMENT '福利标签',
  publish_time  STRING COMMENT '发布时间',
  source_url    STRING COMMENT '来源链接',
  crawl_date    STRING COMMENT '采集日期'
)
PARTITIONED BY (dt STRING COMMENT '分区日期')
STORED AS ORC;

-- ----------------------------
-- DWD：清洗后的岗位明细（去重、标准化、薪资解析为 K/月）
-- ----------------------------
CREATE TABLE IF NOT EXISTS recruitment_dw.dwd_job_detail (
  job_id        STRING,
  title         STRING,
  company       STRING,
  city          STRING,
  district      STRING,
  salary_raw    STRING,
  salary_min    DOUBLE COMMENT '最低月薪(K)',
  salary_max    DOUBLE COMMENT '最高月薪(K)',
  salary_avg    DOUBLE COMMENT '平均月薪(K)',
  education     STRING COMMENT '学历（标准化）',
  experience    STRING COMMENT '经验（标准化）',
  company_type  STRING,
  company_size  STRING,
  industry      STRING,
  skills        STRING,
  welfare       STRING,
  publish_time  STRING,
  source_url    STRING,
  crawl_date    STRING
)
PARTITIONED BY (dt STRING)
STORED AS ORC;

-- ----------------------------
-- DWS：按维度汇总
-- ----------------------------
CREATE TABLE IF NOT EXISTS recruitment_dw.dws_city_salary (
  city            STRING,
  job_count       BIGINT,
  avg_salary      DOUBLE,
  avg_min_salary  DOUBLE,
  avg_max_salary  DOUBLE
)
PARTITIONED BY (dt STRING)
STORED AS ORC;

CREATE TABLE IF NOT EXISTS recruitment_dw.dws_education_salary (
  education   STRING,
  job_count   BIGINT,
  avg_salary  DOUBLE
)
PARTITIONED BY (dt STRING)
STORED AS ORC;

CREATE TABLE IF NOT EXISTS recruitment_dw.dws_experience_salary (
  experience  STRING,
  job_count   BIGINT,
  avg_salary  DOUBLE
)
PARTITIONED BY (dt STRING)
STORED AS ORC;

CREATE TABLE IF NOT EXISTS recruitment_dw.dws_industry_salary (
  industry    STRING,
  job_count   BIGINT,
  avg_salary  DOUBLE
)
PARTITIONED BY (dt STRING)
STORED AS ORC;

CREATE TABLE IF NOT EXISTS recruitment_dw.dws_salary_bucket (
  bucket        STRING,
  bucket_order  INT,
  job_count     BIGINT
)
PARTITIONED BY (dt STRING)
STORED AS ORC;

CREATE TABLE IF NOT EXISTS recruitment_dw.dws_skill_freq (
  skill      STRING,
  job_count  BIGINT
)
PARTITIONED BY (dt STRING)
STORED AS ORC;

CREATE TABLE IF NOT EXISTS recruitment_dw.dws_province_salary (
  province        STRING COMMENT '省份（短名）',
  job_count       BIGINT,
  avg_salary      DOUBLE,
  avg_min_salary  DOUBLE,
  avg_max_salary  DOUBLE,
  city_count      INT
)
PARTITIONED BY (dt STRING)
STORED AS ORC;

-- ----------------------------
-- ADS：面向应用的结果表（同步到 MySQL 供 API 查询）
-- ----------------------------
CREATE TABLE IF NOT EXISTS recruitment_dw.ads_overview (
  total_jobs         BIGINT,
  city_count         INT,
  company_count      INT,
  avg_salary         DOUBLE,
  max_salary         DOUBLE,
  valid_salary_jobs  BIGINT
)
PARTITIONED BY (dt STRING)
STORED AS ORC;

CREATE TABLE IF NOT EXISTS recruitment_dw.ads_city_salary (
  rank_no         INT,
  city            STRING,
  job_count       BIGINT,
  avg_salary      DOUBLE,
  avg_min_salary  DOUBLE,
  avg_max_salary  DOUBLE
)
PARTITIONED BY (dt STRING)
STORED AS ORC;

CREATE TABLE IF NOT EXISTS recruitment_dw.ads_education_dist (
  education   STRING,
  job_count   BIGINT,
  ratio       DOUBLE,
  avg_salary  DOUBLE
)
PARTITIONED BY (dt STRING)
STORED AS ORC;

CREATE TABLE IF NOT EXISTS recruitment_dw.ads_experience_salary (
  experience  STRING,
  job_count   BIGINT,
  avg_salary  DOUBLE,
  sort_order  INT
)
PARTITIONED BY (dt STRING)
STORED AS ORC;

CREATE TABLE IF NOT EXISTS recruitment_dw.ads_industry_dist (
  rank_no     INT,
  industry    STRING,
  job_count   BIGINT,
  avg_salary  DOUBLE
)
PARTITIONED BY (dt STRING)
STORED AS ORC;

CREATE TABLE IF NOT EXISTS recruitment_dw.ads_skill_freq (
  rank_no    INT,
  skill      STRING,
  job_count  BIGINT
)
PARTITIONED BY (dt STRING)
STORED AS ORC;

CREATE TABLE IF NOT EXISTS recruitment_dw.ads_salary_dist (
  bucket        STRING,
  bucket_order  INT,
  job_count     BIGINT
)
PARTITIONED BY (dt STRING)
STORED AS ORC;

CREATE TABLE IF NOT EXISTS recruitment_dw.ads_province_salary (
  rank_no         INT,
  province        STRING,
  job_count       BIGINT,
  avg_salary      DOUBLE,
  avg_min_salary  DOUBLE,
  avg_max_salary  DOUBLE,
  city_count      INT
)
PARTITIONED BY (dt STRING)
STORED AS ORC;

CREATE TABLE IF NOT EXISTS recruitment_dw.ads_job_detail (
  job_id        STRING,
  title         STRING,
  company       STRING,
  province      STRING,
  city          STRING,
  district      STRING,
  salary_raw    STRING,
  salary_min    DOUBLE,
  salary_max    DOUBLE,
  salary_avg    DOUBLE,
  education     STRING,
  experience    STRING,
  industry      STRING,
  company_type  STRING,
  company_size  STRING,
  skills        STRING,
  publish_time  STRING
)
PARTITIONED BY (dt STRING)
STORED AS ORC;
