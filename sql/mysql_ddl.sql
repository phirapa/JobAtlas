-- ============================================================
-- MySQL 在线服务层 DDL（ADS 结果表）
-- 说明：表结构同时被 ETL 作业自动初始化使用
-- ============================================================

CREATE DATABASE IF NOT EXISTS recruitment_db DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE recruitment_db;

CREATE TABLE IF NOT EXISTS ads_overview (
  dt                 VARCHAR(10) NOT NULL COMMENT '采集日期',
  total_jobs         BIGINT,
  city_count         INT,
  company_count      INT,
  avg_salary         DECIMAL(10, 2),
  max_salary         DECIMAL(10, 2),
  valid_salary_jobs  BIGINT,
  PRIMARY KEY (dt)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='总览指标';

CREATE TABLE IF NOT EXISTS ads_city_salary (
  dt              VARCHAR(10) NOT NULL,
  rank_no         INT,
  city            VARCHAR(64) NOT NULL,
  job_count       BIGINT,
  avg_salary      DECIMAL(10, 2),
  avg_min_salary  DECIMAL(10, 2),
  avg_max_salary  DECIMAL(10, 2),
  PRIMARY KEY (dt, city),
  KEY idx_city_rank (dt, rank_no)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='城市薪资排行';

CREATE TABLE IF NOT EXISTS ads_education_dist (
  dt          VARCHAR(10) NOT NULL,
  education   VARCHAR(32) NOT NULL,
  job_count   BIGINT,
  ratio       DECIMAL(5, 2),
  avg_salary  DECIMAL(10, 2),
  PRIMARY KEY (dt, education)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='学历分布';

CREATE TABLE IF NOT EXISTS ads_experience_salary (
  dt          VARCHAR(10) NOT NULL,
  experience  VARCHAR(32) NOT NULL,
  job_count   BIGINT,
  avg_salary  DECIMAL(10, 2),
  sort_order  INT,
  PRIMARY KEY (dt, experience)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='经验薪资分布';

CREATE TABLE IF NOT EXISTS ads_industry_dist (
  dt          VARCHAR(10) NOT NULL,
  rank_no     INT,
  industry    VARCHAR(64) NOT NULL,
  job_count   BIGINT,
  avg_salary  DECIMAL(10, 2),
  PRIMARY KEY (dt, industry)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='行业分布';

CREATE TABLE IF NOT EXISTS ads_skill_freq (
  dt         VARCHAR(10) NOT NULL,
  rank_no    INT,
  skill      VARCHAR(100) NOT NULL,
  job_count  BIGINT,
  PRIMARY KEY (dt, skill),
  KEY idx_skill_rank (dt, rank_no)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='技能热度（MapReduce 计算）';

CREATE TABLE IF NOT EXISTS ads_salary_dist (
  dt            VARCHAR(10) NOT NULL,
  bucket        VARCHAR(32) NOT NULL,
  bucket_order  INT,
  job_count     BIGINT,
  PRIMARY KEY (dt, bucket)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='薪资区间分布';

CREATE TABLE IF NOT EXISTS ads_province_salary (
  dt              VARCHAR(10) NOT NULL,
  rank_no         INT,
  province        VARCHAR(32) NOT NULL,
  job_count       BIGINT,
  avg_salary      DECIMAL(10, 2),
  avg_min_salary  DECIMAL(10, 2),
  avg_max_salary  DECIMAL(10, 2),
  city_count      INT,
  PRIMARY KEY (dt, province),
  KEY idx_province_rank (dt, rank_no)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='省级岗位分布与薪资';

CREATE TABLE IF NOT EXISTS ads_job_detail (
  dt             VARCHAR(10) NOT NULL,
  job_id         VARCHAR(64) NOT NULL,
  title          VARCHAR(200),
  company        VARCHAR(200),
  province       VARCHAR(32),
  city           VARCHAR(64),
  district       VARCHAR(64),
  salary_raw     VARCHAR(64),
  salary_min     DECIMAL(10, 2),
  salary_max     DECIMAL(10, 2),
  salary_avg     DECIMAL(10, 2),
  education      VARCHAR(32),
  experience     VARCHAR(32),
  industry       VARCHAR(64),
  company_type   VARCHAR(64),
  company_size   VARCHAR(32),
  skills         VARCHAR(500),
  publish_time   VARCHAR(32),
  PRIMARY KEY (dt, job_id),
  KEY idx_job_province (dt, province),
  KEY idx_job_city (dt, city),
  KEY idx_job_salary (dt, salary_avg)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='岗位明细（大屏搜索与省级分布联动）';
