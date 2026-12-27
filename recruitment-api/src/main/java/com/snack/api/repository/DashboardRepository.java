package com.snack.api.repository;

import com.snack.api.dto.DashboardDtos;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Repository
public class DashboardRepository {

    private static final RowMapper<DashboardDtos.CitySalaryDto> CITY_MAPPER = (rs, rowNum) -> {
        DashboardDtos.CitySalaryDto dto = new DashboardDtos.CitySalaryDto();
        dto.setRankNo(rs.getInt("rank_no"));
        dto.setCity(rs.getString("city"));
        dto.setJobCount(rs.getLong("job_count"));
        dto.setAvgSalary(rs.getBigDecimal("avg_salary"));
        dto.setAvgMinSalary(rs.getBigDecimal("avg_min_salary"));
        dto.setAvgMaxSalary(rs.getBigDecimal("avg_max_salary"));
        return dto;
    };

    private static final RowMapper<DashboardDtos.ProvinceSalaryDto> PROVINCE_MAPPER = (rs, rowNum) -> {
        DashboardDtos.ProvinceSalaryDto dto = new DashboardDtos.ProvinceSalaryDto();
        dto.setRankNo(rs.getInt("rank_no"));
        dto.setProvince(rs.getString("province"));
        dto.setJobCount(rs.getLong("job_count"));
        dto.setAvgSalary(rs.getBigDecimal("avg_salary"));
        dto.setAvgMinSalary(rs.getBigDecimal("avg_min_salary"));
        dto.setAvgMaxSalary(rs.getBigDecimal("avg_max_salary"));
        dto.setCityCount(rs.getInt("city_count"));
        return dto;
    };

    private static final RowMapper<DashboardDtos.JobDto> JOB_MAPPER = (rs, rowNum) -> {
        DashboardDtos.JobDto dto = new DashboardDtos.JobDto();
        dto.setJobId(rs.getString("job_id"));
        dto.setTitle(rs.getString("title"));
        dto.setCompany(rs.getString("company"));
        dto.setProvince(rs.getString("province"));
        dto.setCity(rs.getString("city"));
        dto.setDistrict(rs.getString("district"));
        dto.setSalaryRaw(rs.getString("salary_raw"));
        dto.setSalaryMin(rs.getBigDecimal("salary_min"));
        dto.setSalaryMax(rs.getBigDecimal("salary_max"));
        dto.setSalaryAvg(rs.getBigDecimal("salary_avg"));
        dto.setEducation(rs.getString("education"));
        dto.setExperience(rs.getString("experience"));
        dto.setIndustry(rs.getString("industry"));
        dto.setCompanyType(rs.getString("company_type"));
        dto.setCompanySize(rs.getString("company_size"));
        dto.setSkills(rs.getString("skills"));
        dto.setPublishTime(rs.getString("publish_time"));
        return dto;
    };

    private final JdbcTemplate jdbcTemplate;

    public DashboardRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public List<String> findDates() {
        return jdbcTemplate.queryForList("SELECT dt FROM ads_overview ORDER BY dt DESC", String.class);
    }

    public String findLatestDt() {
        return jdbcTemplate.queryForObject("SELECT MAX(dt) FROM ads_overview", String.class);
    }

    public DashboardDtos.OverviewDto findOverview(String dt) {
        String sql = "SELECT total_jobs, city_count, company_count, avg_salary, max_salary, valid_salary_jobs "
                + "FROM ads_overview WHERE dt = ?";
        List<DashboardDtos.OverviewDto> list = jdbcTemplate.query(sql, (rs, rowNum) -> {
            DashboardDtos.OverviewDto dto = new DashboardDtos.OverviewDto();
            dto.setTotalJobs(rs.getLong("total_jobs"));
            dto.setCityCount(rs.getInt("city_count"));
            dto.setCompanyCount(rs.getInt("company_count"));
            dto.setAvgSalary(rs.getBigDecimal("avg_salary"));
            dto.setMaxSalary(rs.getBigDecimal("max_salary"));
            dto.setValidSalaryJobs(rs.getLong("valid_salary_jobs"));
            return dto;
        }, dt);
        return list.isEmpty() ? null : list.get(0);
    }

    public DashboardDtos.OverviewDto findOverview(String dt, String keyword, String province) {
        if (!hasFilter(keyword, province)) {
            return findOverview(dt);
        }
        StringBuilder sql = new StringBuilder(
                "SELECT COUNT(*) AS total_jobs, COUNT(DISTINCT city) AS city_count, "
                        + "COUNT(DISTINCT company) AS company_count, ROUND(AVG(salary_avg), 2) AS avg_salary, "
                        + "ROUND(MAX(salary_avg), 2) AS max_salary, COUNT(salary_avg) AS valid_salary_jobs "
                        + "FROM ads_job_detail WHERE dt = ?");
        List<Object> args = new ArrayList<Object>();
        args.add(dt);
        appendFilters(sql, args, keyword, province);
        List<DashboardDtos.OverviewDto> list = jdbcTemplate.query(sql.toString(), (rs, rowNum) -> {
            DashboardDtos.OverviewDto dto = new DashboardDtos.OverviewDto();
            dto.setTotalJobs(rs.getLong("total_jobs"));
            dto.setCityCount(rs.getInt("city_count"));
            dto.setCompanyCount(rs.getInt("company_count"));
            dto.setAvgSalary(rs.getBigDecimal("avg_salary"));
            dto.setMaxSalary(rs.getBigDecimal("max_salary"));
            dto.setValidSalaryJobs(rs.getLong("valid_salary_jobs"));
            return dto;
        }, args.toArray());
        return list.isEmpty() ? null : list.get(0);
    }

    public List<DashboardDtos.CitySalaryDto> findCitySalary(String dt, int limit) {
        String sql = "SELECT rank_no, city, job_count, avg_salary, avg_min_salary, avg_max_salary "
                + "FROM ads_city_salary WHERE dt = ? ORDER BY rank_no ASC LIMIT ?";
        return jdbcTemplate.query(sql, CITY_MAPPER, dt, limit);
    }

    public List<DashboardDtos.CitySalaryDto> findCitySalary(String dt, int limit, String keyword, String province) {
        if (!hasFilter(keyword, province)) {
            return findCitySalary(dt, limit);
        }
        StringBuilder sql = new StringBuilder(
                "SELECT 0 AS rank_no, city, COUNT(*) AS job_count, ROUND(AVG(salary_avg), 2) AS avg_salary, "
                        + "ROUND(AVG(salary_min), 2) AS avg_min_salary, ROUND(AVG(salary_max), 2) AS avg_max_salary "
                        + "FROM ads_job_detail WHERE dt = ?");
        List<Object> args = new ArrayList<Object>();
        args.add(dt);
        appendFilters(sql, args, keyword, province);
        sql.append(" GROUP BY city ORDER BY job_count DESC, avg_salary DESC, city ASC LIMIT ?");
        args.add(limit);
        List<DashboardDtos.CitySalaryDto> list = jdbcTemplate.query(sql.toString(), CITY_MAPPER, args.toArray());
        for (int i = 0; i < list.size(); i++) {
            list.get(i).setRankNo(i + 1);
        }
        return list;
    }

    public List<DashboardDtos.EducationDistDto> findEducationDist(String dt) {
        String sql = "SELECT education, job_count, ratio, avg_salary "
                + "FROM ads_education_dist WHERE dt = ? ORDER BY job_count DESC";
        return jdbcTemplate.query(sql, (rs, rowNum) -> {
            DashboardDtos.EducationDistDto dto = new DashboardDtos.EducationDistDto();
            dto.setEducation(rs.getString("education"));
            dto.setJobCount(rs.getLong("job_count"));
            dto.setRatio(rs.getBigDecimal("ratio"));
            dto.setAvgSalary(rs.getBigDecimal("avg_salary"));
            return dto;
        }, dt);
    }

    public List<DashboardDtos.EducationDistDto> findEducationDist(String dt, String keyword, String province) {
        if (!hasFilter(keyword, province)) {
            return findEducationDist(dt);
        }
        StringBuilder sql = new StringBuilder(
                "SELECT education, COUNT(*) AS job_count, ROUND(AVG(salary_avg), 2) AS avg_salary "
                        + "FROM ads_job_detail WHERE dt = ?");
        List<Object> args = new ArrayList<Object>();
        args.add(dt);
        appendFilters(sql, args, keyword, province);
        sql.append(" GROUP BY education ORDER BY job_count DESC");
        List<DashboardDtos.EducationDistDto> list = jdbcTemplate.query(sql.toString(), (rs, rowNum) -> {
            DashboardDtos.EducationDistDto dto = new DashboardDtos.EducationDistDto();
            dto.setEducation(rs.getString("education"));
            dto.setJobCount(rs.getLong("job_count"));
            dto.setAvgSalary(rs.getBigDecimal("avg_salary"));
            return dto;
        }, args.toArray());
        long total = 0;
        for (DashboardDtos.EducationDistDto dto : list) {
            total += dto.getJobCount() == null ? 0 : dto.getJobCount();
        }
        for (DashboardDtos.EducationDistDto dto : list) {
            if (total > 0 && dto.getJobCount() != null) {
                dto.setRatio(BigDecimal.valueOf(dto.getJobCount() * 100.0 / total)
                        .setScale(2, RoundingMode.HALF_UP));
            }
        }
        return list;
    }

    public List<DashboardDtos.ExperienceSalaryDto> findExperienceSalary(String dt) {
        String sql = "SELECT experience, job_count, avg_salary, sort_order "
                + "FROM ads_experience_salary WHERE dt = ? ORDER BY sort_order ASC, job_count DESC";
        return jdbcTemplate.query(sql, (rs, rowNum) -> {
            DashboardDtos.ExperienceSalaryDto dto = new DashboardDtos.ExperienceSalaryDto();
            dto.setExperience(rs.getString("experience"));
            dto.setJobCount(rs.getLong("job_count"));
            dto.setAvgSalary(rs.getBigDecimal("avg_salary"));
            dto.setSortOrder(rs.getInt("sort_order"));
            return dto;
        }, dt);
    }

    public List<DashboardDtos.ExperienceSalaryDto> findExperienceSalary(String dt, String keyword, String province) {
        if (!hasFilter(keyword, province)) {
            return findExperienceSalary(dt);
        }
        StringBuilder sql = new StringBuilder(
                "SELECT experience, COUNT(*) AS job_count, ROUND(AVG(salary_avg), 2) AS avg_salary, "
                        + "CASE experience WHEN '不限' THEN 0 WHEN '1年以内' THEN 1 WHEN '1-3年' THEN 2 "
                        + "WHEN '3-5年' THEN 3 WHEN '5-10年' THEN 4 WHEN '10年以上' THEN 5 ELSE 9 END AS sort_order "
                        + "FROM ads_job_detail WHERE dt = ?");
        List<Object> args = new ArrayList<Object>();
        args.add(dt);
        appendFilters(sql, args, keyword, province);
        sql.append(" GROUP BY experience ORDER BY sort_order ASC, job_count DESC");
        return jdbcTemplate.query(sql.toString(), (rs, rowNum) -> {
            DashboardDtos.ExperienceSalaryDto dto = new DashboardDtos.ExperienceSalaryDto();
            dto.setExperience(rs.getString("experience"));
            dto.setJobCount(rs.getLong("job_count"));
            dto.setAvgSalary(rs.getBigDecimal("avg_salary"));
            dto.setSortOrder(rs.getInt("sort_order"));
            return dto;
        }, args.toArray());
    }

    public List<DashboardDtos.IndustryDistDto> findIndustryDist(String dt, int limit) {
        String sql = "SELECT rank_no, industry, job_count, avg_salary "
                + "FROM ads_industry_dist WHERE dt = ? ORDER BY rank_no ASC LIMIT ?";
        return jdbcTemplate.query(sql, (rs, rowNum) -> {
            DashboardDtos.IndustryDistDto dto = new DashboardDtos.IndustryDistDto();
            dto.setRankNo(rs.getInt("rank_no"));
            dto.setIndustry(rs.getString("industry"));
            dto.setJobCount(rs.getLong("job_count"));
            dto.setAvgSalary(rs.getBigDecimal("avg_salary"));
            return dto;
        }, dt, limit);
    }

    public List<DashboardDtos.IndustryDistDto> findIndustryDist(String dt, int limit, String keyword, String province) {
        if (!hasFilter(keyword, province)) {
            return findIndustryDist(dt, limit);
        }
        StringBuilder sql = new StringBuilder(
                "SELECT 0 AS rank_no, industry, COUNT(*) AS job_count, ROUND(AVG(salary_avg), 2) AS avg_salary "
                        + "FROM ads_job_detail WHERE dt = ?");
        List<Object> args = new ArrayList<Object>();
        args.add(dt);
        appendFilters(sql, args, keyword, province);
        sql.append(" GROUP BY industry ORDER BY job_count DESC, avg_salary DESC, industry ASC LIMIT ?");
        args.add(limit);
        List<DashboardDtos.IndustryDistDto> list = jdbcTemplate.query(sql.toString(), (rs, rowNum) -> {
            DashboardDtos.IndustryDistDto dto = new DashboardDtos.IndustryDistDto();
            dto.setRankNo(rs.getInt("rank_no"));
            dto.setIndustry(rs.getString("industry"));
            dto.setJobCount(rs.getLong("job_count"));
            dto.setAvgSalary(rs.getBigDecimal("avg_salary"));
            return dto;
        }, args.toArray());
        for (int i = 0; i < list.size(); i++) {
            list.get(i).setRankNo(i + 1);
        }
        return list;
    }

    public List<DashboardDtos.SkillFreqDto> findSkillFreq(String dt, int limit) {
        String sql = "SELECT rank_no, skill, job_count FROM ads_skill_freq WHERE dt = ? ORDER BY rank_no ASC LIMIT ?";
        return jdbcTemplate.query(sql, (rs, rowNum) -> {
            DashboardDtos.SkillFreqDto dto = new DashboardDtos.SkillFreqDto();
            dto.setRankNo(rs.getInt("rank_no"));
            dto.setSkill(rs.getString("skill"));
            dto.setJobCount(rs.getLong("job_count"));
            return dto;
        }, dt, limit);
    }

    public List<DashboardDtos.SkillFreqDto> findSkillFreq(String dt, int limit, String keyword, String province) {
        if (!hasFilter(keyword, province)) {
            return findSkillFreq(dt, limit);
        }
        StringBuilder sql = new StringBuilder(
                "SELECT skills FROM ads_job_detail WHERE dt = ? AND skills IS NOT NULL AND skills <> ''");
        List<Object> args = new ArrayList<Object>();
        args.add(dt);
        appendFilters(sql, args, keyword, province);
        List<String> rows = jdbcTemplate.queryForList(sql.toString(), String.class, args.toArray());
        Map<String, Long> counts = new HashMap<String, Long>();
        for (String row : rows) {
            Set<String> seen = new HashSet<String>();
            for (String part : row.split("[,，;；/|]")) {
                String skill = part.trim();
                if (!skill.isEmpty() && skill.length() <= 50 && seen.add(skill)) {
                    Long old = counts.get(skill);
                    counts.put(skill, old == null ? 1L : old + 1L);
                }
            }
        }
        List<Map.Entry<String, Long>> entries = new ArrayList<Map.Entry<String, Long>>(counts.entrySet());
        Collections.sort(entries, (a, b) -> {
            int cmp = Long.compare(b.getValue(), a.getValue());
            return cmp != 0 ? cmp : a.getKey().compareTo(b.getKey());
        });
        int size = Math.min(limit, entries.size());
        List<DashboardDtos.SkillFreqDto> result = new ArrayList<DashboardDtos.SkillFreqDto>(size);
        for (int i = 0; i < size; i++) {
            DashboardDtos.SkillFreqDto dto = new DashboardDtos.SkillFreqDto();
            dto.setRankNo(i + 1);
            dto.setSkill(entries.get(i).getKey());
            dto.setJobCount(entries.get(i).getValue());
            result.add(dto);
        }
        return result;
    }

    public List<DashboardDtos.SalaryDistDto> findSalaryDist(String dt) {
        String sql = "SELECT bucket, bucket_order, job_count FROM ads_salary_dist WHERE dt = ? ORDER BY bucket_order ASC";
        return jdbcTemplate.query(sql, (rs, rowNum) -> {
            DashboardDtos.SalaryDistDto dto = new DashboardDtos.SalaryDistDto();
            dto.setBucket(rs.getString("bucket"));
            dto.setBucketOrder(rs.getInt("bucket_order"));
            dto.setJobCount(rs.getLong("job_count"));
            return dto;
        }, dt);
    }

    public List<DashboardDtos.SalaryDistDto> findSalaryDist(String dt, String keyword, String province) {
        if (!hasFilter(keyword, province)) {
            return findSalaryDist(dt);
        }
        StringBuilder sql = new StringBuilder(
                "SELECT bucket, bucket_order, COUNT(*) AS job_count FROM ( "
                        + "SELECT CASE WHEN salary_avg < 5 THEN '5K以下' WHEN salary_avg < 10 THEN '5-10K' "
                        + "WHEN salary_avg < 15 THEN '10-15K' WHEN salary_avg < 20 THEN '15-20K' "
                        + "WHEN salary_avg < 30 THEN '20-30K' WHEN salary_avg < 50 THEN '30-50K' ELSE '50K以上' END AS bucket, "
                        + "CASE WHEN salary_avg < 5 THEN 1 WHEN salary_avg < 10 THEN 2 WHEN salary_avg < 15 THEN 3 "
                        + "WHEN salary_avg < 20 THEN 4 WHEN salary_avg < 30 THEN 5 WHEN salary_avg < 50 THEN 6 ELSE 7 END AS bucket_order "
                        + "FROM ads_job_detail WHERE dt = ? AND salary_avg IS NOT NULL");
        List<Object> args = new ArrayList<Object>();
        args.add(dt);
        appendFilters(sql, args, keyword, province);
        sql.append(") t GROUP BY bucket, bucket_order ORDER BY bucket_order ASC");
        return jdbcTemplate.query(sql.toString(), (rs, rowNum) -> {
            DashboardDtos.SalaryDistDto dto = new DashboardDtos.SalaryDistDto();
            dto.setBucket(rs.getString("bucket"));
            dto.setBucketOrder(rs.getInt("bucket_order"));
            dto.setJobCount(rs.getLong("job_count"));
            return dto;
        }, args.toArray());
    }

    public List<DashboardDtos.ProvinceSalaryDto> findProvinceSalary(String dt, String keyword, String province) {
        if (!hasFilter(keyword, province)) {
            try {
                String sql = "SELECT rank_no, province, job_count, avg_salary, avg_min_salary, avg_max_salary, city_count "
                        + "FROM ads_province_salary WHERE dt = ? ORDER BY rank_no ASC, job_count DESC";
                List<DashboardDtos.ProvinceSalaryDto> list = jdbcTemplate.query(sql, PROVINCE_MAPPER, dt);
                if (!list.isEmpty()) {
                    return list;
                }
            } catch (DataAccessException e) {
                // 兼容尚未重新运行 ETL、未生成 ads_province_salary 表的环境，降级到明细表聚合
            }
        }
        try {
            StringBuilder sql = new StringBuilder(
                    "SELECT 0 AS rank_no, province, COUNT(*) AS job_count, ROUND(AVG(salary_avg), 2) AS avg_salary, "
                            + "ROUND(AVG(salary_min), 2) AS avg_min_salary, ROUND(AVG(salary_max), 2) AS avg_max_salary, "
                            + "COUNT(DISTINCT city) AS city_count FROM ads_job_detail WHERE dt = ?");
            List<Object> args = new ArrayList<Object>();
            args.add(dt);
            appendFilters(sql, args, keyword, province);
            sql.append(" GROUP BY province ORDER BY job_count DESC, avg_salary DESC, province ASC");
            List<DashboardDtos.ProvinceSalaryDto> list = jdbcTemplate.query(sql.toString(), PROVINCE_MAPPER, args.toArray());
            for (int i = 0; i < list.size(); i++) {
                list.get(i).setRankNo(i + 1);
            }
            return list;
        } catch (DataAccessException e) {
            return Collections.emptyList();
        }
    }

    public List<DashboardDtos.JobDto> findJobs(String dt, String keyword, String province, int limit) {
        StringBuilder sql = new StringBuilder(
                "SELECT job_id, title, company, province, city, district, salary_raw, salary_min, salary_max, "
                        + "salary_avg, education, experience, industry, company_type, company_size, skills, publish_time "
                        + "FROM ads_job_detail WHERE dt = ?");
        List<Object> args = new ArrayList<Object>();
        args.add(dt);
        appendFilters(sql, args, keyword, province);
        sql.append(" ORDER BY CASE WHEN salary_avg IS NULL THEN 1 ELSE 0 END, salary_avg DESC, publish_time DESC, job_id ASC LIMIT ?");
        args.add(limit);
        try {
            return jdbcTemplate.query(sql.toString(), JOB_MAPPER, args.toArray());
        } catch (DataAccessException e) {
            return Collections.emptyList();
        }
    }

    private static String clean(String value) {
        return value == null ? "" : value.trim();
    }

    private static boolean hasFilter(String keyword, String province) {
        return !clean(keyword).isEmpty() || !clean(province).isEmpty();
    }

    private static void appendFilters(StringBuilder sql, List<Object> args, String keyword, String province) {
        String kw = clean(keyword);
        String prov = clean(province);
        if (!kw.isEmpty()) {
            sql.append(" AND (title LIKE ? OR company LIKE ? OR skills LIKE ? OR industry LIKE ? OR city LIKE ? OR province LIKE ?)");
            String like = "%" + kw + "%";
            for (int i = 0; i < 6; i++) {
                args.add(like);
            }
        }
        if (!prov.isEmpty()) {
            sql.append(" AND province = ?");
            args.add(prov);
        }
    }
}
