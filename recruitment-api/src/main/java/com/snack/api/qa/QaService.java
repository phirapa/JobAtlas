package com.snack.api.qa;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.snack.api.dto.DashboardDtos;
import com.snack.api.service.DashboardService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 智能问数：先按关键词路由到预置指标并查询 ADS 结果，再把数据交给 DeepSeek 解读；
 * 未配置 API Key 或调用失败时自动降级为本地模板解读，保证演示可用。
 */
@Service
public class QaService {

    private static final Logger log = LoggerFactory.getLogger(QaService.class);
    private static final int MAX_QUESTION_LENGTH = 500;
    private static final String SYSTEM_PROMPT =
            "你是招聘数据平台的智能分析助手。只能依据用户消息中提供的 JSON 指标数据回答问题，禁止编造数据。"
                    + "请用中文给出简洁、有条理的分析结论；涉及薪资时单位为 K/月，必要时给出 Top 3 排名。"
                    + "如果数据为空，请如实说明当前日期暂无该指标数据。";

    private final DashboardService dashboardService;
    private final DeepSeekClient deepSeekClient;
    private final ObjectMapper objectMapper;

    public QaService(DashboardService dashboardService, DeepSeekClient deepSeekClient, ObjectMapper objectMapper) {
        this.dashboardService = dashboardService;
        this.deepSeekClient = deepSeekClient;
        this.objectMapper = objectMapper;
    }

    public QaDtos.QaResponse ask(QaDtos.QaRequest request) {
        if (request == null || request.getQuestion() == null || request.getQuestion().trim().isEmpty()) {
            throw new IllegalArgumentException("问题不能为空");
        }
        String question = request.getQuestion().trim();
        if (question.length() > MAX_QUESTION_LENGTH) {
            throw new IllegalArgumentException("问题长度不能超过 " + MAX_QUESTION_LENGTH + " 字");
        }

        QaDtos.QaResponse response = new QaDtos.QaResponse();
        String dt = dashboardService.resolveDt(request.getDt());
        if (dt == null) {
            response.setAnswer("当前还没有分析结果，请先运行爬虫和 ETL 流水线。");
            response.setMetric("none");
            response.setSource("rule");
            return response;
        }

        List<DashboardDtos.CitySalaryDto> cities = dashboardService.getCitySalary(dt, 200);
        String focusCity = detectCity(question, cities);
        MetricType metric = route(question, focusCity);
        Map<String, Object> data = collectData(metric, dt, cities, focusCity);

        String answer = callDeepSeek(question, dt, data);
        if (answer != null) {
            response.setSource("deepseek");
        } else {
            answer = buildLocalAnswer(metric, dt, data);
            response.setSource("rule");
        }
        response.setAnswer(answer);
        response.setMetric(metric.name().toLowerCase(Locale.ROOT));
        response.setDt(dt);
        response.setData(data);
        return response;
    }

    private MetricType route(String question, String focusCity) {
        String q = question.toLowerCase(Locale.ROOT);
        if (containsAny(q, "技能", "技术栈", "热门技术", "会什么", "关键词", "skill")) {
            return MetricType.skill_freq;
        }
        if (containsAny(q, "学历", "本科", "大专", "硕士", "博士", "中专")) {
            return MetricType.education_dist;
        }
        if (containsAny(q, "经验", "工作年限", "应届", "3-5年", "1-3年", "5-10年", "10年以上")) {
            return MetricType.experience_salary;
        }
        if (containsAny(q, "行业")) {
            return MetricType.industry_dist;
        }
        if (containsAny(q, "省份", "省级", "哪个省", "地域分布", "地区分布")) {
            return MetricType.province_salary;
        }
        if (focusCity != null) {
            return MetricType.city_salary;
        }
        if (containsAny(q, "城市", "地区", "排行", "排名", "哪个地方", "哪里")) {
            return MetricType.city_salary;
        }
        if (containsAny(q, "区间", "分布", "薪资段", "薪酬段")) {
            return MetricType.salary_dist;
        }
        return MetricType.overview;
    }

    private String detectCity(String question, List<DashboardDtos.CitySalaryDto> cities) {
        for (DashboardDtos.CitySalaryDto city : cities) {
            if (city.getCity() != null && !city.getCity().isEmpty() && question.contains(city.getCity())) {
                return city.getCity();
            }
        }
        return null;
    }

    private Map<String, Object> collectData(MetricType metric, String dt,
                                            List<DashboardDtos.CitySalaryDto> cities, String focusCity) {
        Map<String, Object> data = new LinkedHashMap<String, Object>();
        data.put("dt", dt);
        data.put("metric", metric.name().toLowerCase(Locale.ROOT));
        switch (metric) {
            case city_salary:
                List<DashboardDtos.CitySalaryDto> topCities = cities.size() > 15 ? cities.subList(0, 15) : cities;
                data.put("cities", new ArrayList<DashboardDtos.CitySalaryDto>(topCities));
                if (focusCity != null) {
                    for (DashboardDtos.CitySalaryDto city : cities) {
                        if (focusCity.equals(city.getCity())) {
                            data.put("focusCity", city);
                            break;
                        }
                    }
                }
                break;
            case province_salary:
                List<DashboardDtos.ProvinceSalaryDto> provinces = dashboardService.getProvinceSalary(dt, null, null);
                List<DashboardDtos.ProvinceSalaryDto> topProvinces = provinces.size() > 15
                        ? provinces.subList(0, 15) : provinces;
                data.put("provinces", new ArrayList<DashboardDtos.ProvinceSalaryDto>(topProvinces));
                break;
            case education_dist:
                data.put("educationDist", dashboardService.getEducationDist(dt));
                break;
            case experience_salary:
                data.put("experienceSalary", dashboardService.getExperienceSalary(dt));
                break;
            case industry_dist:
                data.put("industryDist", dashboardService.getIndustryDist(dt, 20));
                break;
            case skill_freq:
                data.put("skillFreq", dashboardService.getSkillFreq(dt, 25));
                break;
            case salary_dist:
                data.put("salaryDist", dashboardService.getSalaryDist(dt));
                break;
            case overview:
            default:
                data.put("overview", dashboardService.getOverview(dt));
                break;
        }
        return data;
    }

    private String callDeepSeek(String question, String dt, Map<String, Object> data) {
        if (!deepSeekClient.isConfigured()) {
            return null;
        }
        try {
            String json = objectMapper.writeValueAsString(data);
            String userPrompt = "数据日期：" + dt + "\n用户问题：" + question + "\n指标数据(JSON)：\n" + json;
            return deepSeekClient.chat(SYSTEM_PROMPT, userPrompt).orElse(null);
        } catch (Exception e) {
            log.warn("构建 DeepSeek 请求失败，降级为本地规则解读：{}", e.getMessage());
            return null;
        }
    }

    @SuppressWarnings("unchecked")
    private String buildLocalAnswer(MetricType metric, String dt, Map<String, Object> data) {
        switch (metric) {
            case overview: {
                DashboardDtos.OverviewDto o = (DashboardDtos.OverviewDto) data.get("overview");
                if (o == null) {
                    return emptyAnswer(dt);
                }
                return "截至 " + dt + "，共采集 " + o.getTotalJobs() + " 个岗位，覆盖 " + o.getCityCount()
                        + " 个城市、" + o.getCompanyCount() + " 家企业，其中 " + o.getValidSalaryJobs()
                        + " 个岗位薪资可解析；整体平均月薪约 " + fmt(o.getAvgSalary()) + "K，单岗位最高平均月薪约 "
                        + fmt(o.getMaxSalary()) + "K。";
            }
            case city_salary: {
                DashboardDtos.CitySalaryDto focus = (DashboardDtos.CitySalaryDto) data.get("focusCity");
                if (focus != null) {
                    return "在 " + focus.getCity() + " 的 " + focus.getJobCount() + " 个岗位中，平均月薪约 "
                            + fmt(focus.getAvgSalary()) + "K（平均最低 " + fmt(focus.getAvgMinSalary())
                            + "K，平均最高 " + fmt(focus.getAvgMaxSalary()) + "K）。";
                }
                List<DashboardDtos.CitySalaryDto> cities =
                        (List<DashboardDtos.CitySalaryDto>) data.get("cities");
                if (cities == null || cities.isEmpty()) {
                    return emptyAnswer(dt);
                }
                DashboardDtos.CitySalaryDto mostJobs = cities.get(0);
                DashboardDtos.CitySalaryDto highest = cities.get(0);
                for (DashboardDtos.CitySalaryDto city : cities) {
                    if (city.getAvgSalary() != null
                            && (highest.getAvgSalary() == null || city.getAvgSalary().compareTo(highest.getAvgSalary()) > 0)) {
                        highest = city;
                    }
                }
                return "共有 " + cities.size() + " 个城市进入 Top 榜单。岗位数量最多的是 " + mostJobs.getCity()
                        + "（" + mostJobs.getJobCount() + " 个岗位）；平均月薪最高的是 " + highest.getCity()
                        + "（约 " + fmt(highest.getAvgSalary()) + "K）。";
            }
            case province_salary: {
                List<DashboardDtos.ProvinceSalaryDto> list =
                        (List<DashboardDtos.ProvinceSalaryDto>) data.get("provinces");
                if (list == null || list.isEmpty()) {
                    return emptyAnswer(dt);
                }
                DashboardDtos.ProvinceSalaryDto highest = list.get(0);
                for (DashboardDtos.ProvinceSalaryDto item : list) {
                    if (item.getAvgSalary() != null
                            && (highest.getAvgSalary() == null || item.getAvgSalary().compareTo(highest.getAvgSalary()) > 0)) {
                        highest = item;
                    }
                }
                StringBuilder sb = new StringBuilder("省级岗位分布：");
                int n = Math.min(3, list.size());
                for (int i = 0; i < n; i++) {
                    DashboardDtos.ProvinceSalaryDto d = list.get(i);
                    if (i > 0) {
                        sb.append("；");
                    }
                    sb.append(d.getProvince()).append(" ").append(d.getJobCount()).append(" 个岗位，平均 ")
                            .append(fmt(d.getAvgSalary())).append("K");
                }
                sb.append("。平均月薪最高的是 ").append(highest.getProvince())
                        .append("（约 ").append(fmt(highest.getAvgSalary())).append("K）。");
                return sb.toString();
            }
            case education_dist: {
                List<DashboardDtos.EducationDistDto> list =
                        (List<DashboardDtos.EducationDistDto>) data.get("educationDist");
                if (list == null || list.isEmpty()) {
                    return emptyAnswer(dt);
                }
                StringBuilder sb = new StringBuilder("学历分布：");
                int n = Math.min(4, list.size());
                for (int i = 0; i < n; i++) {
                    DashboardDtos.EducationDistDto d = list.get(i);
                    if (i > 0) {
                        sb.append("；");
                    }
                    sb.append(d.getEducation()).append(" ").append(fmt(d.getRatio())).append("%（")
                            .append(d.getJobCount()).append(" 个岗位，平均 ").append(fmt(d.getAvgSalary())).append("K）");
                }
                return sb.append("。").toString();
            }
            case experience_salary: {
                List<DashboardDtos.ExperienceSalaryDto> list =
                        (List<DashboardDtos.ExperienceSalaryDto>) data.get("experienceSalary");
                if (list == null || list.isEmpty()) {
                    return emptyAnswer(dt);
                }
                StringBuilder sb = new StringBuilder("不同经验要求对应的平均月薪：");
                for (int i = 0; i < list.size(); i++) {
                    DashboardDtos.ExperienceSalaryDto d = list.get(i);
                    if (i > 0) {
                        sb.append("；");
                    }
                    sb.append(d.getExperience()).append(" ").append(fmt(d.getAvgSalary())).append("K（")
                            .append(d.getJobCount()).append(" 个岗位）");
                }
                return sb.append("。").toString();
            }
            case industry_dist: {
                List<DashboardDtos.IndustryDistDto> list =
                        (List<DashboardDtos.IndustryDistDto>) data.get("industryDist");
                if (list == null || list.isEmpty()) {
                    return emptyAnswer(dt);
                }
                StringBuilder sb = new StringBuilder("招聘需求最多的行业：");
                int n = Math.min(3, list.size());
                for (int i = 0; i < n; i++) {
                    DashboardDtos.IndustryDistDto d = list.get(i);
                    if (i > 0) {
                        sb.append("；");
                    }
                    sb.append(d.getIndustry()).append("（").append(d.getJobCount()).append(" 个岗位，平均 ")
                            .append(fmt(d.getAvgSalary())).append("K）");
                }
                return sb.append("。").toString();
            }
            case skill_freq: {
                List<DashboardDtos.SkillFreqDto> list =
                        (List<DashboardDtos.SkillFreqDto>) data.get("skillFreq");
                if (list == null || list.isEmpty()) {
                    return emptyAnswer(dt);
                }
                StringBuilder sb = new StringBuilder("技能热度 Top 榜单：");
                int n = Math.min(5, list.size());
                for (int i = 0; i < n; i++) {
                    DashboardDtos.SkillFreqDto d = list.get(i);
                    if (i > 0) {
                        sb.append("、");
                    }
                    sb.append(d.getSkill()).append("（").append(d.getJobCount()).append(" 次）");
                }
                return sb.append("，这些技能在岗位描述中出现频率最高。").toString();
            }
            case salary_dist: {
                List<DashboardDtos.SalaryDistDto> list =
                        (List<DashboardDtos.SalaryDistDto>) data.get("salaryDist");
                if (list == null || list.isEmpty()) {
                    return emptyAnswer(dt);
                }
                DashboardDtos.SalaryDistDto peak = list.get(0);
                StringBuilder sb = new StringBuilder("薪资区间分布：");
                for (int i = 0; i < list.size(); i++) {
                    DashboardDtos.SalaryDistDto d = list.get(i);
                    if (i > 0) {
                        sb.append("；");
                    }
                    sb.append(d.getBucket()).append(" ").append(d.getJobCount()).append(" 个岗位");
                    if (d.getJobCount() != null && (peak.getJobCount() == null || d.getJobCount() > peak.getJobCount())) {
                        peak = d;
                    }
                }
                return sb.append("。岗位最集中的区间是 ").append(peak.getBucket()).append("。").toString();
            }
            default:
                return emptyAnswer(dt);
        }
    }

    private String emptyAnswer(String dt) {
        return "当前日期 " + dt + " 暂无该指标数据，请确认 ETL 作业已成功执行。";
    }

    private String fmt(BigDecimal value) {
        if (value == null) {
            return "—";
        }
        return value.setScale(1, RoundingMode.HALF_UP).toPlainString();
    }

    private boolean containsAny(String text, String... keywords) {
        for (String keyword : keywords) {
            if (text.contains(keyword.toLowerCase(Locale.ROOT))) {
                return true;
            }
        }
        return false;
    }

    private enum MetricType {
        overview, city_salary, province_salary, education_dist, experience_salary, industry_dist, skill_freq, salary_dist
    }
}
