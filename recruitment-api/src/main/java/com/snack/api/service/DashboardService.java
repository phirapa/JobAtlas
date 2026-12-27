package com.snack.api.service;

import com.snack.api.dto.DashboardDtos;
import com.snack.api.repository.DashboardRepository;
import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.List;
import java.util.regex.Pattern;

@Service
public class DashboardService {

    private static final Pattern DT_PATTERN = Pattern.compile("\\d{4}-\\d{2}-\\d{2}");

    private final DashboardRepository repository;

    public DashboardService(DashboardRepository repository) {
        this.repository = repository;
    }

    public List<String> getDates() {
        return repository.findDates();
    }

    public String resolveDt(String dt) {
        if (dt != null && DT_PATTERN.matcher(dt.trim()).matches()) {
            return dt.trim();
        }
        return repository.findLatestDt();
    }

    public DashboardDtos.OverviewDto getOverview(String dt) {
        return getOverview(dt, null, null);
    }

    public DashboardDtos.OverviewDto getOverview(String dt, String keyword, String province) {
        String resolved = resolveDt(dt);
        return resolved == null ? null : repository.findOverview(resolved, keyword, province);
    }

    public List<DashboardDtos.CitySalaryDto> getCitySalary(String dt, int limit) {
        return getCitySalary(dt, limit, null, null);
    }

    public List<DashboardDtos.CitySalaryDto> getCitySalary(String dt, int limit, String keyword, String province) {
        String resolved = resolveDt(dt);
        return resolved == null ? Collections.emptyList()
                : repository.findCitySalary(resolved, clamp(limit, 200), keyword, province);
    }

    public List<DashboardDtos.EducationDistDto> getEducationDist(String dt) {
        return getEducationDist(dt, null, null);
    }

    public List<DashboardDtos.EducationDistDto> getEducationDist(String dt, String keyword, String province) {
        String resolved = resolveDt(dt);
        return resolved == null ? Collections.emptyList()
                : repository.findEducationDist(resolved, keyword, province);
    }

    public List<DashboardDtos.ExperienceSalaryDto> getExperienceSalary(String dt) {
        return getExperienceSalary(dt, null, null);
    }

    public List<DashboardDtos.ExperienceSalaryDto> getExperienceSalary(String dt, String keyword, String province) {
        String resolved = resolveDt(dt);
        return resolved == null ? Collections.emptyList()
                : repository.findExperienceSalary(resolved, keyword, province);
    }

    public List<DashboardDtos.IndustryDistDto> getIndustryDist(String dt, int limit) {
        return getIndustryDist(dt, limit, null, null);
    }

    public List<DashboardDtos.IndustryDistDto> getIndustryDist(String dt, int limit, String keyword, String province) {
        String resolved = resolveDt(dt);
        return resolved == null ? Collections.emptyList()
                : repository.findIndustryDist(resolved, clamp(limit, 200), keyword, province);
    }

    public List<DashboardDtos.SkillFreqDto> getSkillFreq(String dt, int limit) {
        return getSkillFreq(dt, limit, null, null);
    }

    public List<DashboardDtos.SkillFreqDto> getSkillFreq(String dt, int limit, String keyword, String province) {
        String resolved = resolveDt(dt);
        return resolved == null ? Collections.emptyList()
                : repository.findSkillFreq(resolved, clamp(limit, 200), keyword, province);
    }

    public List<DashboardDtos.SalaryDistDto> getSalaryDist(String dt) {
        return getSalaryDist(dt, null, null);
    }

    public List<DashboardDtos.SalaryDistDto> getSalaryDist(String dt, String keyword, String province) {
        String resolved = resolveDt(dt);
        return resolved == null ? Collections.emptyList()
                : repository.findSalaryDist(resolved, keyword, province);
    }

    public List<DashboardDtos.ProvinceSalaryDto> getProvinceSalary(String dt, String keyword, String province) {
        String resolved = resolveDt(dt);
        return resolved == null ? Collections.emptyList()
                : repository.findProvinceSalary(resolved, keyword, province);
    }

    public List<DashboardDtos.JobDto> getJobs(String dt, String keyword, String province, int limit) {
        String resolved = resolveDt(dt);
        return resolved == null ? Collections.emptyList()
                : repository.findJobs(resolved, keyword, province, clamp(limit, 100));
    }

    private int clamp(int limit, int max) {
        if (limit <= 0) {
            return 15;
        }
        return Math.min(limit, max);
    }
}
