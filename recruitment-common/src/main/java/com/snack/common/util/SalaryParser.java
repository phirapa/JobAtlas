package com.snack.common.util;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 薪资文本解析器：统一输出月薪 K（千元/月）。
 * 支持 15k-25k、1.5-2.5万、8千-1.2万、20-30万/年、10k以上 等写法。
 */
public final class SalaryParser {

    private static final Pattern RANGE = Pattern.compile(
            "(\\d+(?:\\.\\d+)?)\\s*(k|千|万|元)?\\s*[-~—至]\\s*(\\d+(?:\\.\\d+)?)\\s*(k|千|万|元)?");
    private static final Pattern SINGLE = Pattern.compile("(\\d+(?:\\.\\d+)?)\\s*(k|千|万|元)?");
    private static final Pattern BONUS_SUFFIX = Pattern.compile("[·•]?\\d+薪");
    private static final Pattern YEAR_FLAG = Pattern.compile("/年|年薪|每年");

    private SalaryParser() {
    }

    public static SalaryRange parse(String raw) {
        if (raw == null) {
            return null;
        }
        String s = raw.trim().toLowerCase(Locale.ROOT)
                .replace(" ", "")
                .replace("\u00a0", "")
                .replace(",", "")
                .replace("，", "");
        if (s.isEmpty() || s.contains("面议") || s.contains("议")) {
            return null;
        }
        s = BONUS_SUFFIX.matcher(s).replaceAll("");
        boolean annual = YEAR_FLAG.matcher(s).find();
        s = s.replace("/年", "").replace("/月", "").replace("年薪", "").replace("每年", "");

        Matcher range = RANGE.matcher(s);
        if (range.find()) {
            String leftUnit = range.group(2);
            String rightUnit = range.group(4);
            if (leftUnit == null) {
                leftUnit = rightUnit;
            }
            if (rightUnit == null) {
                rightUnit = leftUnit;
            }
            Double min = toK(range.group(1), leftUnit, annual);
            Double max = toK(range.group(3), rightUnit, annual);
            if (min == null || max == null) {
                return null;
            }
            if (max < min) {
                Double tmp = min;
                min = max;
                max = tmp;
            }
            return build(min, max);
        }

        Matcher single = SINGLE.matcher(s);
        if (single.find()) {
            Double value = toK(single.group(1), single.group(2), annual);
            if (value == null) {
                return null;
            }
            return build(value, value);
        }
        return null;
    }

    public static Double min(String raw) {
        SalaryRange range = parse(raw);
        return range == null ? null : range.getMin();
    }

    public static Double max(String raw) {
        SalaryRange range = parse(raw);
        return range == null ? null : range.getMax();
    }

    public static Double avg(String raw) {
        SalaryRange range = parse(raw);
        return range == null ? null : range.getAvg();
    }

    private static Double toK(String number, String unit, boolean annual) {
        double value;
        try {
            value = Double.parseDouble(number);
        } catch (NumberFormatException e) {
            return null;
        }
        double factor;
        if (unit == null) {
            factor = 1.0; // 未写单位默认按 K 处理
        } else if ("k".equals(unit) || "千".equals(unit)) {
            factor = 1.0;
        } else if ("万".equals(unit)) {
            factor = 10.0;
        } else if ("元".equals(unit)) {
            factor = 0.001;
        } else {
            factor = 1.0;
        }
        double result = value * factor;
        if (annual) {
            result = result / 12.0;
        }
        return round2(result);
    }

    private static SalaryRange build(double min, double max) {
        if (min <= 0 || max <= 0 || min > 2000 || max > 2000) {
            return null;
        }
        return new SalaryRange(round2(min), round2(max), round2((min + max) / 2.0));
    }

    private static double round2(double value) {
        return Math.round(value * 100.0) / 100.0;
    }

    public static final class SalaryRange {
        private final Double min;
        private final Double max;
        private final Double avg;

        public SalaryRange(Double min, Double max, Double avg) {
            this.min = min;
            this.max = max;
            this.avg = avg;
        }

        public Double getMin() {
            return min;
        }

        public Double getMax() {
            return max;
        }

        public Double getAvg() {
            return avg;
        }
    }
}
