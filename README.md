# JobAtlas · 招聘数据平台

基于 Hadoop 生态的招聘数据分析平台：Python Selenium 采集岗位数据 → HDFS 原始层 → Hive 离线数仓（ODS → DWD → DWS → ADS，ORC + `dt` 分区）→ Spark SQL / Hadoop MapReduce → MySQL 结果层 → Spring Boot API + ECharts 可视化大屏 + DeepSeek 智能问答（未配置 API Key 时自动降级为本地规则解读）。

![中国地图下钻](docs/images/map.png "中国地图下钻")

## 功能概览

- **数据采集**：`crawler/zhaopin_crawler.py` 采集智联招聘搜索页岗位信息，输出标准 JSON Lines；`crawler/generate_sample.py` 可离线生成同结构样例数据。
- **离线 ETL 流水线**（幂等重跑，同一天 `dt` 先删后插）：
  1. 上传原始数据到 HDFS：`/recruitment/raw/dt=<dt>/jobs.jsonl`
  2. Spark SQL：ODS → DWD → DWS（薪资解析、城市/省份维度派生、数据清洗）
  3. Hadoop MapReduce：技能词频统计
  4. Spark SQL：MapReduce 结果 + DWS 聚合写入 ADS，并导出到 MySQL
- **在线服务**：Spring Boot REST API 托管静态大屏，支持总览指标、城市/省级薪资排行、中国地图省级分布与下钻、学历/经验/行业/薪资区间分布、技能热度、关键词搜索联动、岗位明细、智能问答。

## 模块结构

```
Recruitment_Platform
├── pom.xml                 Maven 聚合工程
├── recruitment-common      公共工具（薪资解析、省份派生、统一返回体）
├── recruitment-etl         ETL 作业（Spark SQL 离线数仓 + MapReduce 技能词频）
├── recruitment-api         Spring Boot API + 内置 ECharts 大屏静态资源
├── crawler                 Python 采集脚本与样例数据生成器
├── scripts                 Linux 启动与流水线脚本
├── sql                     Hive / MySQL DDL
└── data/sample             样例数据（可用来自动生成演示数据）
```

## 技术栈

- Java 8、Maven（多模块）
- Hadoop 3.3.6（HDFS、YARN、MapReduce）
- Spark 3.5.4（Spark SQL，`yarn` / `client` 模式）
- Hive（Metastore 3.1.x，Thrift 9083）
- MySQL 8.0（ADS 结果表）
- Spring Boot 2.7.18、ECharts（前端静态资源全部内置，不依赖外部 CDN）
- Python 3 + Selenium + BeautifulSoup4

## 环境准备

Linux 虚拟机/单机集群需已安装并可用：HDFS、YARN、Hive、Spark、MySQL、Maven、JDK 8、Python 3（爬虫还需 Chrome 及对应 ChromeDriver）。

默认安装路径在 `scripts/env.sh` 中约定为 `/opt/hadoop`、`/opt/spark`、`/opt/hive`，如实际路径不同，请修改 `scripts/env.sh` 或提前 `export` 覆盖。下文以项目部署目录 `/opt/Recruitment_Platform` 为例，按实际路径替换即可。

### 配置项（全部通过环境变量注入）

| 变量                                     | 默认值                                          | 说明                               |
| -------------------------------------- | -------------------------------------------- | -------------------------------- |
| `MYSQL_HOST` / `MYSQL_PORT`            | `localhost` / `3306`                         | MySQL 地址                         |
| `MYSQL_DB`                             | `recruitment_db`                             | 业务库名                             |
| `MYSQL_USER`                           | `root`                                       | 建议使用专用业务账号 `recruitment`         |
| `MYSQL_PASSWORD`                       | 无                                            | **必须在 shell 中 export，禁止写进代码或仓库** |
| `DEEPSEEK_API_KEY`                     | 空                                            | 可选，不配置则问答自动降级为本地规则解读             |
| `DEEPSEEK_BASE_URL` / `DEEPSEEK_MODEL` | `https://api.deepseek.com` / `deepseek-chat` | DeepSeek 接口配置                    |
| `SERVER_PORT`                          | `8080`                                       | API 端口                           |
| `HIVE_METASTORE_URI`                   | `thrift://localhost:9083`                    | Hive Metastore 地址                |
| `SPARK_MASTER` / `SPARK_DEPLOY_MODE`   | `yarn` / `client`                            | Spark 提交参数                       |

> 注意：`scripts/env.sh` 中禁止写入空值赋值（如 `export MYSQL_PASSWORD=""`），否则会覆盖终端传入的环境变量，导致 API 拿到空密码而连接数据库失败。

## 特殊说明：新建 MySQL 专用用户

很多 Linux 发行版安装 MySQL 后，`root` 用户默认使用 `auth_socket` 认证插件：

- `auth_socket` 只允许操作系统 `root` 用户通过本地 socket 登录，`sudo mysql` 可以免密进入；
- 普通用户（如 `hadoop`）执行 `mysql -uroot -p` 会报 `ERROR 1698 (28000): Access denied for user 'root'@'localhost'`；
- Java API / ETL 通过 JDBC（TCP）连接时同样无法用 `root` 登录，会报 `Access denied for user 'root'@'localhost'`。

因此需要新建一个通过密码认证的专用业务用户。先使用 `sudo` 进入 MySQL：

```bash
sudo mysql
```

在 MySQL 中执行（请将 `你的强密码` 替换为自定义密码）：

```sql
CREATE DATABASE IF NOT EXISTS recruitment_db DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE USER IF NOT EXISTS 'recruitment'@'localhost' IDENTIFIED BY '你的强密码';
GRANT ALL PRIVILEGES ON recruitment_db.* TO 'recruitment'@'localhost';
FLUSH PRIVILEGES;
```

说明：

- 若需从其他机器访问 MySQL，可将 `'recruitment'@'localhost'` 改为 `'recruitment'@'%'`（请评估网络安全）。
- 数据库和用户需提前创建并授权；ADS 结果表由 ETL 首次运行时根据 `sql/mysql_ddl.sql` 自动建表（`CREATE TABLE IF NOT EXISTS`）。
- 之后所有启动命令都通过环境变量传入该账号：

```bash
export MYSQL_USER=recruitment
export MYSQL_PASSWORD='你的强密码'
```

## 编译打包

在项目根目录执行：

```bash
mvn clean package -DskipTests
```

产物：

- `recruitment-api/target/recruitment-api.jar`
- `recruitment-etl/target/recruitment-etl.jar`

## Linux 命令行启动步骤

以下按推荐顺序执行（与项目实际验证流程一致）。

### 1. 启动 HDFS 与 YARN

```bash
start-dfs.sh
start-yarn.sh
```

### 2. 启动 Hive Metastore

Spark 读写 Hive 表依赖 Metastore（9083 端口），必须先启动，否则会出现连接 `thrift://localhost:9083` 被拒绝的错误：

```bash
nohup hive --service metastore > /tmp/hive-metastore.log 2>&1 &
ss -lntp | grep 9083
```

确认 9083 端口已处于 LISTEN 状态。

### 3. 配置环境变量并启动 API

```bash
cd /opt/Recruitment_Platform
export MYSQL_USER=recruitment
export MYSQL_PASSWORD='你的强密码'
# 可选：启用 DeepSeek 智能问答
# export DEEPSEEK_API_KEY='sk-xxxxxxxx'
bash scripts/run_api.sh
```

启动后浏览器访问：`http://<虚拟机IP>:8080/`

> 首次部署（或专用 MySQL 账号下从未跑过流水线）时，MySQL 中还没有 `ads_overview` 等结果表，直接启动 API 查询会报 `Table 'recruitment_db.ads_overview' doesn't exist`。请先执行下面的第 4 步生成数据表。

### 4. 采集数据并执行离线流水线

```bash
cd /opt/Recruitment_Platform/crawler
pip3 install -r requirements.txt
python3 zhaopin_crawler.py --cities 北京,上海 --keyword Java开发工程师 --pages 2 --no-headless
cd ..
bash scripts/run_pipeline.sh $(date +%F) data/raw/jobs.jsonl
```

- 招聘网站存在登录/验证码/反爬策略，若采集受限，可直接使用内置样例数据打通链路：

```bash
bash scripts/run_pipeline.sh 2026-12-20 data/sample/jobs.jsonl
```

- `run_pipeline.sh` 参数：`bash scripts/run_pipeline.sh [dt] [本地原始数据文件]`，`dt` 缺省为当天日期，数据文件缺省为 `data/sample/jobs.jsonl`。
- 流水线完成后刷新大屏即可看到数据；同一天 `dt` 重复执行会幂等覆盖当天结果。

### 5. 一键启动（可选）

`scripts/start_all.sh` 会依次启动 HDFS → YARN → MySQL → Hive Metastore → 离线流水线 → API：

```bash
export MYSQL_USER=recruitment
export MYSQL_PASSWORD='你的强密码'
bash scripts/start_all.sh 2026-12-20 data/sample/jobs.jsonl
```

API 后台运行，日志位于 `logs/api.log`。

## API 一览

| 方法   | 路径                       | 说明                                                  |
| ---- | ------------------------ | --------------------------------------------------- |
| GET  | `/api/meta/dates`        | 可用数据日期列表                                            |
| GET  | `/api/overview`          | 总览指标（支持 `dt`、`keyword`、`province`）                  |
| GET  | `/api/city-salary`       | 城市薪资排行                                              |
| GET  | `/api/province-dist`     | 省级岗位分布与薪资                                           |
| GET  | `/api/jobs`              | 岗位明细                                                |
| GET  | `/api/education-dist`    | 学历分布                                                |
| GET  | `/api/experience-salary` | 经验薪资分布                                              |
| GET  | `/api/industry-dist`     | 行业分布                                                |
| GET  | `/api/skill-freq`        | 技能热度（MapReduce 计算）                                  |
| GET  | `/api/salary-dist`       | 薪资区间分布                                              |
| POST | `/api/qa/ask`            | 智能问答（请求体：`{"question": "...", "dt": "yyyy-MM-dd"}`） |

## 常见问题

1. **`ERROR 1698 (28000): Access denied for user 'root'@'localhost'`**：MySQL `root` 使用 `auth_socket`，按上文新建专用用户 `recruitment` 并通过环境变量传入。
2. **`Access denied for user 'recruitment'@'localhost' (using password: NO)`**：检查 shell 是否 `export MYSQL_PASSWORD`，并确认 `scripts/env.sh` 中没有空的 `MYSQL_PASSWORD` 赋值语句覆盖环境变量。
3. **Spark 报 `Connection refused` 访问 9083**：Hive Metastore 未启动，执行第 2 步。
4. **`Table 'recruitment_db.ads_overview' doesn't exist`**：尚未运行离线流水线或流水线失败，检查 `MYSQL_USER`/`MYSQL_PASSWORD` 后重新执行 `bash scripts/run_pipeline.sh`。
5. **页面样式/图表加载异常**：确认 `recruitment-api/target/recruitment-api.jar` 为最新打包产物，静态资源已内置在 jar 中。

## 安全约定

- 仓库不包含真实密码、API Key 或环境配置；`MYSQL_PASSWORD`、`DEEPSEEK_API_KEY` 仅通过环境变量传入。
- `.env`、`scripts/local.env`、`target/`、日志、本地原始数据目录均已加入 `.gitignore`。
- 开源或推送到远程仓库前，请再次确认没有误提交个人环境信息。

## 许可证

本项目采用 [MIT License](LICENSE) 开源。
