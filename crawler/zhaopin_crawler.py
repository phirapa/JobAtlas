#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
Python Selenium 招聘数据采集脚本（智联招聘搜索页）。

说明：
- 只负责产出标准 JSON Lines（字段与 data/sample/jobs.jsonl 一致），后端 / ETL / API 全部为 Java。
- 招聘网站存在登录、验证码、动态渲染和反爬策略，选择器可能失效；脚本已做多选择器兜底、
  失败重试、同岗位去重和随机延时。若线上反爬严格，建议直接用样例数据打通链路演示，
  或使用 --no-headless 手动完成验证后再采集。

用法：
    pip install -r requirements.txt
    python zhaopin_crawler.py --cities 北京,上海 --keyword Java开发工程师 --pages 2 --no-headless
    python zhaopin_crawler.py --output ../data/raw/jobs.jsonl

输出字段：
    job_id, title, company, city, district, salary_raw, education, experience,
    company_type, company_size, industry, skills, welfare, publish_time, source_url, crawl_date
"""

import argparse
import hashlib
import json
import random
import re
import time
from datetime import date
from pathlib import Path

from bs4 import BeautifulSoup
from selenium import webdriver
from selenium.common.exceptions import TimeoutException, WebDriverException
from selenium.webdriver.chrome.options import Options
from selenium.webdriver.common.by import By
from selenium.webdriver.support import expected_conditions as EC
from selenium.webdriver.support.ui import WebDriverWait

CITY_CODES = {
    "全国": "489",
    "北京": "530",
    "上海": "538",
    "广州": "763",
    "深圳": "765",
    "杭州": "653",
    "成都": "801",
    "武汉": "736",
    "南京": "635",
    "西安": "854",
    "苏州": "639",
    "天津": "531",
    "重庆": "551",
    "郑州": "719",
    "长沙": "749",
    "青岛": "702",
    "合肥": "664",
    "厦门": "682",
}

SKILL_KEYWORDS = [
    "Java", "Spring Boot", "Spring Cloud", "MyBatis", "MySQL", "Redis", "Kafka", "Hadoop", "Hive",
    "Spark", "Spark SQL", "Flink", "Scala", "Python", "Django", "Flask", "JavaScript", "TypeScript",
    "Vue", "React", "HTML5", "CSS3", "Node.js", "Linux", "Docker", "Kubernetes", "Shell", "Git",
    "Selenium", "PyTorch", "TensorFlow", "机器学习", "深度学习", "NLP", "推荐系统", "数据建模",
    "ETL", "SQL", "数据分析", "数据清洗", "统计学", "Tableau", "Excel", "微服务", "Nginx", "CI/CD",
]

EDUCATION_KEYWORDS = ["学历不限", "中专/中技", "大专", "本科", "硕士", "博士", "不限"]
EXPERIENCE_KEYWORDS = ["经验不限", "应届生", "1年以内", "1-3年", "3-5年", "5-10年", "10年以上", "不限"]

CARD_SELECTORS = [
    "div.joblist-box__item",
    "div.joblist-box__iteminfo",
    "div.positionlist div.item",
    "div[class*='joblist'] div[class*='item']",
    "div[class*='job-card']",
]

TITLE_SELECTORS = [
    "a.iteminfo__line1__jobname",
    "a[class*='jobname']",
    "a[href*='jobdetail']",
    "a[href*='jobs.zhaopin']",
    "a[class*='job-title']",
]
COMPANY_SELECTORS = [
    ".iteminfo__line2__com__name",
    "a[class*='company']",
    "[class*='company-name']",
    "[class*='companyName']",
]
SALARY_SELECTORS = [".iteminfo__line1__salary", "[class*='salary']"]
ADDRESS_SELECTORS = [".iteminfo__line2__jobinfo__addr", "[class*='jobinfo__addr']", "[class*='address']"]
DEMAND_SELECTORS = [".iteminfo__line2__jobinfo__demand", "[class*='jobinfo__demand']", "[class*='demand']"]

SALARY_PATTERN = re.compile(r"(\d+(?:\.\d+)?\s*[-~]\s*\d+(?:\.\d+)?\s*[kK千万]\s*(?:·\s*\d+\s*薪)?|\d+(?:\.\d+)?\s*[-~]\s*\d+(?:\.\d+)?\s*万/年|面议)")


def first_text(element, selectors):
    for selector in selectors:
        node = element.select_one(selector)
        if node and node.get_text(strip=True):
            return node.get_text(" ", strip=True)
    return ""


def first_attr(element, selectors, attr="href"):
    for selector in selectors:
        node = element.select_one(selector)
        if node and node.get(attr):
            return node.get(attr)
    return ""


def normalize_url(href):
    if not href:
        return ""
    if href.startswith("//"):
        return "https:" + href
    if href.startswith("/"):
        return "https://www.zhaopin.com" + href
    return href


def extract_salary(card_text):
    match = SALARY_PATTERN.search(card_text)
    if match:
        return match.group(1).replace(" ", "")
    if "面议" in card_text:
        return "面议"
    return ""


def extract_token(text, candidates):
    for token in candidates:
        if token in text:
            return token
    return ""


def extract_skills(title):
    lowered = title.lower()
    result = []
    for skill in SKILL_KEYWORDS:
        if skill.lower() in lowered and skill not in result:
            result.append(skill)
    return list(dict.fromkeys(result))


def build_driver(headless):
    options = Options()
    if headless:
        options.add_argument("--headless=new")
    options.add_argument("--window-size=1440,900")
    options.add_argument("--disable-gpu")
    options.add_argument("--no-sandbox")
    options.add_argument("--disable-dev-shm-usage")
    options.add_argument("--lang=zh-CN")
    options.add_argument("--disable-blink-features=AutomationControlled")
    options.add_argument(
        "user-agent=Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 "
        "(KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"
    )
    options.add_experimental_option("excludeSwitches", ["enable-automation"])
    options.add_experimental_option("useAutomationExtension", False)
    driver = webdriver.Chrome(options=options)
    try:
        driver.execute_cdp_cmd(
            "Page.addScriptToEvaluateOnNewDocument",
            {"source": "Object.defineProperty(navigator, 'webdriver', {get: () => undefined})"},
        )
    except WebDriverException:
        pass
    return driver


def looks_like_captcha(html):
    markers = ["安全验证", "验证码", "滑动验证", "captcha", "security-check", "访问过于频繁"]
    return any(marker in html for marker in markers)


def fetch_page(driver, url, wait_seconds, retries):
    last_error = None
    for attempt in range(1, retries + 1):
        try:
            driver.get(url)
            try:
                WebDriverWait(driver, wait_seconds).until(
                    lambda d: d.find_elements(By.CSS_SELECTOR, ", ".join(CARD_SELECTORS))
                )
            except TimeoutException:
                pass
            html = driver.page_source
            if looks_like_captcha(html):
                print("[警告] 页面疑似触发安全验证/验证码，第 {} 次尝试：{}".format(attempt, url))
                if not driver.find_elements(By.CSS_SELECTOR, "input[type=password]"):
                    time.sleep(3 + attempt * 2)
                    continue
            return html
        except WebDriverException as exc:
            last_error = exc
            print("[警告] 页面加载失败（第 {} 次）：{}".format(attempt, exc.msg or str(exc)))
            time.sleep(2 + attempt * 2)
    if last_error:
        raise last_error
    return ""


def parse_cards(html, city, crawl_date):
    soup = BeautifulSoup(html, "html.parser")
    cards = []
    for selector in CARD_SELECTORS:
        cards = soup.select(selector)
        if cards:
            break
    if not cards:
        print("[警告] 未匹配到岗位卡片，招聘页面结构可能已变化，当前城市：{}".format(city))
        return []

    records = []
    for card in cards:
        title = first_text(card, TITLE_SELECTORS)
        if not title:
            continue
        company = first_text(card, COMPANY_SELECTORS)
        card_text = card.get_text(" ", strip=True)
        salary = first_text(card, SALARY_SELECTORS) or extract_salary(card_text)
        salary = salary.replace(" ", "")
        address = first_text(card, ADDRESS_SELECTORS)
        demand = first_text(card, DEMAND_SELECTORS)
        if not address:
            match = re.search(r"([\u4e00-\u9fa5]{2,8})[·\-]([\u4e00-\u9fa5]{2,10})", card_text)
            if match:
                address = match.group(1)
        parts = [part for part in re.split(r"[·\-/]", address) if part]
        city_value = parts[0] if parts else city
        district = parts[1] if len(parts) > 1 else ""
        education = extract_token(demand or card_text, EDUCATION_KEYWORDS)
        experience = extract_token(demand or card_text, EXPERIENCE_KEYWORDS)
        job_url = normalize_url(first_attr(card, TITLE_SELECTORS))
        if not job_url:
            job_url = "https://sou.zhaopin.com/?city={}&kw={}".format(city, title)
        job_id = "ZP" + hashlib.md5((job_url + "|" + title + "|" + company + "|" + city_value).encode("utf-8")).hexdigest()[:12].upper()
        skills = extract_skills(title + " " + card_text[:80])
        records.append({
            "job_id": job_id,
            "title": title,
            "company": company,
            "city": city_value,
            "district": district,
            "salary_raw": salary,
            "education": education,
            "experience": experience,
            "company_type": "",
            "company_size": "",
            "industry": "",
            "skills": ",".join(skills),
            "welfare": "",
            "publish_time": "",
            "source_url": job_url,
            "crawl_date": crawl_date,
        })
    return records


def main():
    parser = argparse.ArgumentParser(description="智联招聘 Selenium 爬虫（输出 JSON Lines）")
    parser.add_argument("--cities", default="北京,上海,广州,深圳,杭州,成都", help="城市列表，逗号分隔")
    parser.add_argument("--keyword", default="Java开发工程师", help="搜索关键词")
    parser.add_argument("--pages", type=int, default=2, help="每个城市采集页数")
    parser.add_argument("--output", default=str(Path(__file__).resolve().parent.parent / "data" / "raw" / "jobs.jsonl"),
                        help="输出 JSONL 文件路径")
    parser.add_argument("--delay", type=float, default=2.0, help="请求间基础延时（秒）")
    parser.add_argument("--wait", type=float, default=6.0, help="等待页面元素超时（秒）")
    parser.add_argument("--retries", type=int, default=3, help="单页重试次数")
    parser.add_argument("--no-headless", action="store_true", help="显示浏览器窗口，便于手动处理验证码")
    args = parser.parse_args()

    cities = [city.strip() for city in args.cities.split(",") if city.strip() in CITY_CODES]
    if not cities:
        print("没有可用的城市，请检查 --cities 参数，可选：" + ", ".join(CITY_CODES.keys()))
        return

    output = Path(args.output)
    output.parent.mkdir(parents=True, exist_ok=True)
    crawl_date = date.today().isoformat()
    seen = set()
    total = 0

    driver = build_driver(headless=not args.no_headless)
    try:
        with output.open("w", encoding="utf-8") as fh:
            for city in cities:
                city_code = CITY_CODES[city]
                for page in range(1, args.pages + 1):
                    url = "https://sou.zhaopin.com/?jl={}&kw={}&p={}".format(city_code, args.keyword, page)
                    print("[采集] {} 第 {} 页 -> {}".format(city, page, url))
                    try:
                        html = fetch_page(driver, url, args.wait, args.retries)
                    except Exception as exc:
                        print("[跳过] 页面采集失败：{}".format(exc))
                        continue
                    records = parse_cards(html, city, crawl_date)
                    new_count = 0
                    for record in records:
                        if record["job_id"] in seen:
                            continue
                        seen.add(record["job_id"])
                        fh.write(json.dumps(record, ensure_ascii=False) + "\n")
                        fh.flush()
                        total += 1
                        new_count += 1
                    print("[采集] {} 第 {} 页解析 {} 条，新增 {} 条，累计 {} 条".format(city, page, len(records), new_count, total))
                    time.sleep(random.uniform(args.delay, args.delay + 1.5))
    finally:
        driver.quit()

    print("采集完成，共 {} 条，输出：{}".format(total, output))
    if total == 0:
        print("未采集到数据：可能触发反爬或页面结构变化。可先使用 data/sample/jobs.jsonl 运行流水线演示。")


if __name__ == "__main__":
    main()
