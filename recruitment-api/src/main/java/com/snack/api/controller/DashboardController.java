package com.snack.api.controller;

import com.snack.api.dto.DashboardDtos;
import com.snack.api.service.DashboardService;
import com.snack.common.api.ApiResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api")
public class DashboardController {

    private final DashboardService dashboardService;

    public DashboardController(DashboardService dashboardService) {
        this.dashboardService = dashboardService;
    }

    @GetMapping("/meta/dates")
    public ApiResult<List<String>> dates() {
        return ApiResult.ok(dashboardService.getDates());
    }

    @GetMapping("/overview")
    public ApiResult<DashboardDtos.OverviewDto> overview(
            @RequestParam(required = false) String dt,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String province) {
        return ApiResult.ok(dashboardService.getOverview(dt, keyword, province));
    }

    @GetMapping("/city-salary")
    public ApiResult<List<DashboardDtos.CitySalaryDto>> citySalary(
            @RequestParam(required = false) String dt,
            @RequestParam(defaultValue = "15") int limit,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String province) {
        return ApiResult.ok(dashboardService.getCitySalary(dt, limit, keyword, province));
    }

    @GetMapping("/province-dist")
    public ApiResult<List<DashboardDtos.ProvinceSalaryDto>> provinceDist(
            @RequestParam(required = false) String dt,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String province) {
        return ApiResult.ok(dashboardService.getProvinceSalary(dt, keyword, province));
    }

    @GetMapping("/jobs")
    public ApiResult<List<DashboardDtos.JobDto>> jobs(
            @RequestParam(required = false) String dt,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String province,
            @RequestParam(defaultValue = "12") int limit) {
        return ApiResult.ok(dashboardService.getJobs(dt, keyword, province, limit));
    }

    @GetMapping("/education-dist")
    public ApiResult<List<DashboardDtos.EducationDistDto>> educationDist(
            @RequestParam(required = false) String dt,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String province) {
        return ApiResult.ok(dashboardService.getEducationDist(dt, keyword, province));
    }

    @GetMapping("/experience-salary")
    public ApiResult<List<DashboardDtos.ExperienceSalaryDto>> experienceSalary(
            @RequestParam(required = false) String dt,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String province) {
        return ApiResult.ok(dashboardService.getExperienceSalary(dt, keyword, province));
    }

    @GetMapping("/industry-dist")
    public ApiResult<List<DashboardDtos.IndustryDistDto>> industryDist(
            @RequestParam(required = false) String dt,
            @RequestParam(defaultValue = "10") int limit,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String province) {
        return ApiResult.ok(dashboardService.getIndustryDist(dt, limit, keyword, province));
    }

    @GetMapping("/skill-freq")
    public ApiResult<List<DashboardDtos.SkillFreqDto>> skillFreq(
            @RequestParam(required = false) String dt,
            @RequestParam(defaultValue = "80") int limit,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String province) {
        return ApiResult.ok(dashboardService.getSkillFreq(dt, limit, keyword, province));
    }

    @GetMapping("/salary-dist")
    public ApiResult<List<DashboardDtos.SalaryDistDto>> salaryDist(
            @RequestParam(required = false) String dt,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String province) {
        return ApiResult.ok(dashboardService.getSalaryDist(dt, keyword, province));
    }
}
