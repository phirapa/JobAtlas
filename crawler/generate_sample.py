#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
生成与爬虫输出同结构的样例招聘数据（JSON Lines），用于在反爬受限或无网络时打通完整链路。

用法：
    python generate_sample.py --count 520
    python generate_sample.py --count 520 --output ../data/sample/jobs.jsonl --crawl-date 2026-12-20
"""

import argparse
import hashlib
import json
import random
from datetime import date, timedelta
from pathlib import Path

CITIES = [
    ("北京", ["朝阳区", "海淀区", "昌平区", "丰台区"], 1.15),
    ("上海", ["浦东新区", "闵行区", "徐汇区", "静安区"], 1.12),
    ("深圳", ["南山区", "福田区", "宝安区", "龙岗区"], 1.10),
    ("杭州", ["余杭区", "滨江区", "西湖区", "拱墅区"], 1.02),
    ("广州", ["天河区", "海珠区", "番禺区", "黄埔区"], 0.98),
    ("成都", ["高新区", "武侯区", "锦江区", "双流区"], 0.86),
    ("武汉", ["洪山区", "东湖高新区", "江汉区", "武昌区"], 0.84),
    ("南京", ["雨花台区", "鼓楼区", "建邺区", "江宁区"], 0.90),
    ("西安", ["雁塔区", "高新区", "碑林区", "未央区"], 0.78),
    ("苏州", ["工业园区", "高新区", "吴中区", "姑苏区"], 0.92),
    ("天津", ["和平区", "河西区", "南开区", "滨海新区"], 0.95),
    ("重庆", ["渝北区", "江北区", "南岸区", "九龙坡区"], 0.88),
    ("长沙", ["岳麓区", "芙蓉区", "雨花区", "天心区"], 0.85),
    ("郑州", ["金水区", "郑东新区", "高新区", "二七区"], 0.82),
    ("青岛", ["市南区", "崂山区", "黄岛区", "城阳区"], 0.86),
    ("合肥", ["蜀山区", "高新区", "包河区", "庐阳区"], 0.82),
    ("厦门", ["思明区", "湖里区", "集美区", "海沧区"], 0.88),
    ("济南", ["历下区", "高新区", "市中区", "槐荫区"], 0.82),
    ("大连", ["高新园区", "中山区", "沙河口区", "甘井子区"], 0.85),
    ("沈阳", ["和平区", "浑南区", "铁西区", "沈河区"], 0.80),
    ("昆明", ["五华区", "盘龙区", "官渡区", "西山区"], 0.78),
    ("贵阳", ["观山湖区", "南明区", "云岩区", "花溪区"], 0.76),
    ("南宁", ["青秀区", "良庆区", "西乡塘区", "江南区"], 0.76),
    ("福州", ["鼓楼区", "台江区", "仓山区", "晋安区"], 0.82),
    ("石家庄", ["长安区", "裕华区", "高新区", "桥西区"], 0.78),
    ("太原", ["小店区", "迎泽区", "杏花岭区", "万柏林区"], 0.76),
    ("哈尔滨", ["南岗区", "道里区", "松北区", "香坊区"], 0.74),
    ("长春", ["朝阳区", "南关区", "高新区", "净月区"], 0.74),
    ("南昌", ["红谷滩区", "东湖区", "青山湖区", "高新区"], 0.78),
    ("海口", ["龙华区", "美兰区", "秀英区", "琼山区"], 0.75),
    ("兰州", ["城关区", "七里河区", "安宁区", "西固区"], 0.72),
    ("乌鲁木齐", ["天山区", "沙依巴克区", "新市区", "水磨沟区"], 0.76),
    ("呼和浩特", ["赛罕区", "新城区", "回民区", "玉泉区"], 0.72),
    ("银川", ["金凤区", "兴庆区", "西夏区", "贺兰县"], 0.70),
    ("西宁", ["城西区", "城东区", "城中区", "城北区"], 0.70),
    ("拉萨", ["城关区", "堆龙德庆区", "达孜区", "林周县"], 0.72),
]

ROLE_TEMPLATES = [
    ("Java开发工程师", ["Java", "Spring Boot", "MySQL", "Redis", "MyBatis", "微服务"], 12.0),
    ("大数据开发工程师", ["Hadoop", "Spark", "Hive", "Flink", "Kafka", "Scala"], 15.0),
    ("后端开发工程师", ["Java", "Spring Cloud", "MySQL", "Redis", "Docker", "Linux"], 13.0),
    ("前端开发工程师", ["JavaScript", "Vue", "React", "TypeScript", "HTML5", "CSS3"], 11.0),
    ("Python开发工程师", ["Python", "Django", "Flask", "MySQL", "Redis", "Linux"], 11.5),
    ("数据分析师", ["SQL", "Python", "Excel", "Tableau", "统计学", "数据清洗"], 10.5),
    ("数据仓库工程师", ["Hive", "Spark SQL", "Kafka", "Hadoop", "数据建模", "ETL"], 14.0),
    ("算法工程师", ["Python", "PyTorch", "机器学习", "深度学习", "NLP", "推荐系统"], 18.0),
    ("测试开发工程师", ["Python", "Selenium", "接口测试", "MySQL", "Linux", "自动化测试"], 10.0),
    ("运维开发工程师", ["Linux", "Docker", "Kubernetes", "Shell", "Prometheus", "CI/CD"], 11.5),
    ("全栈开发工程师", ["Java", "Vue", "MySQL", "Spring Boot", "Redis", "Nginx"], 12.5),
    ("实施工程师", ["Linux", "MySQL", "SQL", "网络基础", "客户沟通"], 7.5),
    ("产品经理", ["需求分析", "原型设计", "数据分析", "Axure", "项目管理"], 11.0),
    ("UI设计师", ["Figma", "Sketch", "交互设计", "视觉设计", "HTML/CSS"], 8.5),
]

COMPANY_PREFIXES = ["星河", "云启", "数智", "领航", "极光", "蓝海", "华创", "聚力", "远航", "智联",
                    "天穹", "新程", "博远", "恒瑞", "腾飞", "初见", "万象", "凌云", "沐光", "启明"]
COMPANY_SUFFIXES = ["科技有限公司", "信息技术有限公司", "网络科技有限公司", "数据科技有限公司",
                    "软件有限公司", "互联网有限公司", "智能科技有限公司", "电子商务有限公司"]
INDUSTRIES = ["互联网", "企业服务", "金融科技", "电子商务", "人工智能", "大数据", "教育培训",
              "医疗健康", "智能制造", "文娱传媒", "物流供应链", "通信"]
COMPANY_TYPES = ["民营公司", "民营公司", "民营公司", "上市公司", "已上市", "合资", "外资", "国企", "创业公司"]
COMPANY_SIZES = ["20-99人", "100-499人", "500-999人", "1000-9999人", "10000人以上"]
EDUCATIONS = [("本科", 45), ("大专", 25), ("硕士", 14), ("不限", 12), ("中专/高中", 3), ("博士", 1)]
EXPERIENCES = [("3-5年", 30), ("1-3年", 28), ("不限", 18), ("5-10年", 14), ("1年以内", 7), ("10年以上", 3)]
WELFARE = ["五险一金", "五险一金,带薪年假", "六险一金,定期体检", "五险一金,年终奖,节日福利",
           "五险一金,餐补,弹性工作", "六险一金,股票期权,带薪年假"]


def weighted_choice(rng, pairs):
    total = sum(weight for _, weight in pairs)
    point = rng.uniform(0, total)
    current = 0
    for value, weight in pairs:
        current += weight
        if point <= current:
            return value
    return pairs[-1][0]


def salary_text(rng, base, city_factor):
    """按岗位基准薪资生成多种写法的原始薪资文本。"""
    avg = max(3.0, rng.gauss(base * city_factor, base * 0.22))
    low = round(max(2.0, avg * rng.uniform(0.72, 0.88)), 1)
    high = round(max(low + 1.0, avg * rng.uniform(1.12, 1.32)), 1)
    style = rng.random()
    if style < 0.05:
        return "面议"
    if style < 0.52:
        return "{}k-{}k".format(int(round(low)), int(round(high)))
    if style < 0.72:
        low_wan = round(low / 10.0, 1)
        high_wan = round(high / 10.0, 1)
        return "{}-{}万".format(low_wan, high_wan)
    if style < 0.82:
        return "{}千-{}万".format(int(round(low)), round(high / 10.0, 1))
    if style < 0.92:
        return "{}-{}万/年".format(int(round(low * 12 / 10)), int(round(high * 12 / 10)))
    return "{}-{}K·13薪".format(int(round(low)), int(round(high)))


def generate(count, crawl_date, seed):
    rng = random.Random(seed)
    records = []
    city_pairs = [(city, weight) for city, _, weight in CITIES]
    start_day = date.fromisoformat(crawl_date)
    for index in range(count):
        city = weighted_choice(rng, city_pairs)
        city_factor = next(f for c, _, f in CITIES if c == city)
        districts = next(d for c, d, _ in CITIES if c == city)
        role, skill_pool, base = rng.choice(ROLE_TEMPLATES)
        title_suffix = rng.choice(["", "", "（急招）", "（双休）", "（五险一金）", "（高薪）", "（应届可投）"])
        title = role + title_suffix
        company = rng.choice(COMPANY_PREFIXES) + rng.choice(COMPANY_PREFIXES[:8]) + rng.choice(COMPANY_SUFFIXES)
        if rng.random() < 0.35:
            company = rng.choice(COMPANY_PREFIXES) + rng.choice(COMPANY_SUFFIXES)
        city_name = city + ("市" if rng.random() < 0.15 else "")
        salary = salary_text(rng, base, city_factor)
        education = weighted_choice(rng, [(e, w) for e, w in EDUCATIONS])
        experience = weighted_choice(rng, [(e, w) for e, w in EXPERIENCES])
        skill_count = rng.randint(2, min(5, len(skill_pool)))
        skills = rng.sample(skill_pool, skill_count)
        if rng.random() < 0.25:
            skills.append(rng.choice(["Git", "Linux", "Docker", "GitHub"]))
            skills = list(dict.fromkeys(skills))
        publish = start_day - timedelta(days=rng.randint(0, 20))
        source_url = "https://sou.zhaopin.com/job/detail/{}-{}".format(index + 100000, rng.randint(1000, 9999))
        job_id = "ZP" + hashlib.md5(source_url.encode("utf-8")).hexdigest()[:12].upper()
        record = {
            "job_id": job_id,
            "title": title,
            "company": company,
            "city": city_name,
            "district": rng.choice(districts),
            "salary_raw": salary,
            "education": education,
            "experience": experience,
            "company_type": rng.choice(COMPANY_TYPES),
            "company_size": rng.choice(COMPANY_SIZES),
            "industry": rng.choice(INDUSTRIES),
            "skills": ",".join(skills),
            "welfare": rng.choice(WELFARE),
            "publish_time": publish.isoformat(),
            "source_url": source_url,
            "crawl_date": crawl_date,
        }
        records.append(record)
    return records


def main():
    parser = argparse.ArgumentParser(description="生成招聘岗位样例数据（JSON Lines）")
    parser.add_argument("--count", type=int, default=520, help="生成条数，默认 520")
    parser.add_argument("--crawl-date", default=date.today().isoformat(), help="crawl_date，默认今天")
    parser.add_argument("--seed", type=int, default=20261220, help="随机种子，保证结果可复现")
    parser.add_argument("--output", default=str(Path(__file__).resolve().parent.parent / "data" / "sample" / "jobs.jsonl"),
                        help="输出文件路径")
    args = parser.parse_args()

    output = Path(args.output)
    output.parent.mkdir(parents=True, exist_ok=True)
    records = generate(args.count, args.crawl_date, args.seed)
    with output.open("w", encoding="utf-8") as fh:
        for record in records:
            fh.write(json.dumps(record, ensure_ascii=False) + "\n")
    print("已生成 {} 条样例数据：{}".format(len(records), output))


if __name__ == "__main__":
    main()
