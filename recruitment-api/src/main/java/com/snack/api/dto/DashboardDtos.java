package com.snack.api.dto;

import java.math.BigDecimal;

/**
 * 仪表盘接口返回对象。
 */
public final class DashboardDtos {

    private DashboardDtos() {
    }

    public static class OverviewDto {
        private Long totalJobs;
        private Integer cityCount;
        private Integer companyCount;
        private BigDecimal avgSalary;
        private BigDecimal maxSalary;
        private Long validSalaryJobs;

        public Long getTotalJobs() {
            return totalJobs;
        }

        public void setTotalJobs(Long totalJobs) {
            this.totalJobs = totalJobs;
        }

        public Integer getCityCount() {
            return cityCount;
        }

        public void setCityCount(Integer cityCount) {
            this.cityCount = cityCount;
        }

        public Integer getCompanyCount() {
            return companyCount;
        }

        public void setCompanyCount(Integer companyCount) {
            this.companyCount = companyCount;
        }

        public BigDecimal getAvgSalary() {
            return avgSalary;
        }

        public void setAvgSalary(BigDecimal avgSalary) {
            this.avgSalary = avgSalary;
        }

        public BigDecimal getMaxSalary() {
            return maxSalary;
        }

        public void setMaxSalary(BigDecimal maxSalary) {
            this.maxSalary = maxSalary;
        }

        public Long getValidSalaryJobs() {
            return validSalaryJobs;
        }

        public void setValidSalaryJobs(Long validSalaryJobs) {
            this.validSalaryJobs = validSalaryJobs;
        }
    }

    public static class CitySalaryDto {
        private Integer rankNo;
        private String city;
        private Long jobCount;
        private BigDecimal avgSalary;
        private BigDecimal avgMinSalary;
        private BigDecimal avgMaxSalary;

        public Integer getRankNo() {
            return rankNo;
        }

        public void setRankNo(Integer rankNo) {
            this.rankNo = rankNo;
        }

        public String getCity() {
            return city;
        }

        public void setCity(String city) {
            this.city = city;
        }

        public Long getJobCount() {
            return jobCount;
        }

        public void setJobCount(Long jobCount) {
            this.jobCount = jobCount;
        }

        public BigDecimal getAvgSalary() {
            return avgSalary;
        }

        public void setAvgSalary(BigDecimal avgSalary) {
            this.avgSalary = avgSalary;
        }

        public BigDecimal getAvgMinSalary() {
            return avgMinSalary;
        }

        public void setAvgMinSalary(BigDecimal avgMinSalary) {
            this.avgMinSalary = avgMinSalary;
        }

        public BigDecimal getAvgMaxSalary() {
            return avgMaxSalary;
        }

        public void setAvgMaxSalary(BigDecimal avgMaxSalary) {
            this.avgMaxSalary = avgMaxSalary;
        }
    }

    public static class EducationDistDto {
        private String education;
        private Long jobCount;
        private BigDecimal ratio;
        private BigDecimal avgSalary;

        public String getEducation() {
            return education;
        }

        public void setEducation(String education) {
            this.education = education;
        }

        public Long getJobCount() {
            return jobCount;
        }

        public void setJobCount(Long jobCount) {
            this.jobCount = jobCount;
        }

        public BigDecimal getRatio() {
            return ratio;
        }

        public void setRatio(BigDecimal ratio) {
            this.ratio = ratio;
        }

        public BigDecimal getAvgSalary() {
            return avgSalary;
        }

        public void setAvgSalary(BigDecimal avgSalary) {
            this.avgSalary = avgSalary;
        }
    }

    public static class ExperienceSalaryDto {
        private String experience;
        private Long jobCount;
        private BigDecimal avgSalary;
        private Integer sortOrder;

        public String getExperience() {
            return experience;
        }

        public void setExperience(String experience) {
            this.experience = experience;
        }

        public Long getJobCount() {
            return jobCount;
        }

        public void setJobCount(Long jobCount) {
            this.jobCount = jobCount;
        }

        public BigDecimal getAvgSalary() {
            return avgSalary;
        }

        public void setAvgSalary(BigDecimal avgSalary) {
            this.avgSalary = avgSalary;
        }

        public Integer getSortOrder() {
            return sortOrder;
        }

        public void setSortOrder(Integer sortOrder) {
            this.sortOrder = sortOrder;
        }
    }

    public static class IndustryDistDto {
        private Integer rankNo;
        private String industry;
        private Long jobCount;
        private BigDecimal avgSalary;

        public Integer getRankNo() {
            return rankNo;
        }

        public void setRankNo(Integer rankNo) {
            this.rankNo = rankNo;
        }

        public String getIndustry() {
            return industry;
        }

        public void setIndustry(String industry) {
            this.industry = industry;
        }

        public Long getJobCount() {
            return jobCount;
        }

        public void setJobCount(Long jobCount) {
            this.jobCount = jobCount;
        }

        public BigDecimal getAvgSalary() {
            return avgSalary;
        }

        public void setAvgSalary(BigDecimal avgSalary) {
            this.avgSalary = avgSalary;
        }
    }

    public static class SkillFreqDto {
        private Integer rankNo;
        private String skill;
        private Long jobCount;

        public Integer getRankNo() {
            return rankNo;
        }

        public void setRankNo(Integer rankNo) {
            this.rankNo = rankNo;
        }

        public String getSkill() {
            return skill;
        }

        public void setSkill(String skill) {
            this.skill = skill;
        }

        public Long getJobCount() {
            return jobCount;
        }

        public void setJobCount(Long jobCount) {
            this.jobCount = jobCount;
        }
    }

    public static class SalaryDistDto {
        private String bucket;
        private Integer bucketOrder;
        private Long jobCount;

        public String getBucket() {
            return bucket;
        }

        public void setBucket(String bucket) {
            this.bucket = bucket;
        }

        public Integer getBucketOrder() {
            return bucketOrder;
        }

        public void setBucketOrder(Integer bucketOrder) {
            this.bucketOrder = bucketOrder;
        }

        public Long getJobCount() {
            return jobCount;
        }

        public void setJobCount(Long jobCount) {
            this.jobCount = jobCount;
        }
    }

    public static class ProvinceSalaryDto {
        private Integer rankNo;
        private String province;
        private Long jobCount;
        private BigDecimal avgSalary;
        private BigDecimal avgMinSalary;
        private BigDecimal avgMaxSalary;
        private Integer cityCount;

        public Integer getRankNo() {
            return rankNo;
        }

        public void setRankNo(Integer rankNo) {
            this.rankNo = rankNo;
        }

        public String getProvince() {
            return province;
        }

        public void setProvince(String province) {
            this.province = province;
        }

        public Long getJobCount() {
            return jobCount;
        }

        public void setJobCount(Long jobCount) {
            this.jobCount = jobCount;
        }

        public BigDecimal getAvgSalary() {
            return avgSalary;
        }

        public void setAvgSalary(BigDecimal avgSalary) {
            this.avgSalary = avgSalary;
        }

        public BigDecimal getAvgMinSalary() {
            return avgMinSalary;
        }

        public void setAvgMinSalary(BigDecimal avgMinSalary) {
            this.avgMinSalary = avgMinSalary;
        }

        public BigDecimal getAvgMaxSalary() {
            return avgMaxSalary;
        }

        public void setAvgMaxSalary(BigDecimal avgMaxSalary) {
            this.avgMaxSalary = avgMaxSalary;
        }

        public Integer getCityCount() {
            return cityCount;
        }

        public void setCityCount(Integer cityCount) {
            this.cityCount = cityCount;
        }
    }

    public static class JobDto {
        private String jobId;
        private String title;
        private String company;
        private String province;
        private String city;
        private String district;
        private String salaryRaw;
        private BigDecimal salaryMin;
        private BigDecimal salaryMax;
        private BigDecimal salaryAvg;
        private String education;
        private String experience;
        private String industry;
        private String companyType;
        private String companySize;
        private String skills;
        private String publishTime;

        public String getJobId() {
            return jobId;
        }

        public void setJobId(String jobId) {
            this.jobId = jobId;
        }

        public String getTitle() {
            return title;
        }

        public void setTitle(String title) {
            this.title = title;
        }

        public String getCompany() {
            return company;
        }

        public void setCompany(String company) {
            this.company = company;
        }

        public String getProvince() {
            return province;
        }

        public void setProvince(String province) {
            this.province = province;
        }

        public String getCity() {
            return city;
        }

        public void setCity(String city) {
            this.city = city;
        }

        public String getDistrict() {
            return district;
        }

        public void setDistrict(String district) {
            this.district = district;
        }

        public String getSalaryRaw() {
            return salaryRaw;
        }

        public void setSalaryRaw(String salaryRaw) {
            this.salaryRaw = salaryRaw;
        }

        public BigDecimal getSalaryMin() {
            return salaryMin;
        }

        public void setSalaryMin(BigDecimal salaryMin) {
            this.salaryMin = salaryMin;
        }

        public BigDecimal getSalaryMax() {
            return salaryMax;
        }

        public void setSalaryMax(BigDecimal salaryMax) {
            this.salaryMax = salaryMax;
        }

        public BigDecimal getSalaryAvg() {
            return salaryAvg;
        }

        public void setSalaryAvg(BigDecimal salaryAvg) {
            this.salaryAvg = salaryAvg;
        }

        public String getEducation() {
            return education;
        }

        public void setEducation(String education) {
            this.education = education;
        }

        public String getExperience() {
            return experience;
        }

        public void setExperience(String experience) {
            this.experience = experience;
        }

        public String getIndustry() {
            return industry;
        }

        public void setIndustry(String industry) {
            this.industry = industry;
        }

        public String getCompanyType() {
            return companyType;
        }

        public void setCompanyType(String companyType) {
            this.companyType = companyType;
        }

        public String getCompanySize() {
            return companySize;
        }

        public void setCompanySize(String companySize) {
            this.companySize = companySize;
        }

        public String getSkills() {
            return skills;
        }

        public void setSkills(String skills) {
            this.skills = skills;
        }

        public String getPublishTime() {
            return publishTime;
        }

        public void setPublishTime(String publishTime) {
            this.publishTime = publishTime;
        }
    }
}
