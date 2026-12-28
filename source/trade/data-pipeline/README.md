# data-pipeline

`data-pipeline` 用于给 `robo-advisor-system` 采集、清洗并导入公募基金数据。

设计原则：

1. 优先使用 AKShare 作为主数据源
2. Tushare 作为可选补充数据源，从 `config.yaml` 读取 token
3. 先输出原始 CSV，再输出清洗后的 CSV，最后导入 MySQL
4. 默认只做小规模采集：100 只基金、最近 365 天净值
5. 导入过程尽量幂等，重复执行不会因唯一键重复直接失败

---

## 目录说明

```text
data-pipeline/
├── config.yaml
├── requirements.txt
├── fetch_fund_data.py
├── clean_fund_data.py
├── import_to_mysql.py
├── run_pipeline.py
├── pipeline_utils.py
└── README.md
```

运行后会自动生成：

```text
data-pipeline/output/
├── raw/
└── clean/
```

---

## 依赖安装

建议使用独立虚拟环境：

```powershell
Set-Location D:\CodexWorkSpace\robo-advisor-system
python -m venv .venv
.\.venv\Scripts\Activate.ps1
pip install -r .\data-pipeline\requirements.txt
```

需要安装的 Python 包：

1. `akshare`
2. `pandas`
3. `PyYAML`
4. `SQLAlchemy`
5. `PyMySQL`
6. `tushare`

说明：

1. `tushare` 是可选依赖，但已放进 `requirements.txt`
2. 如果 `config.yaml` 中 `tushare.token` 为空，脚本会自动跳过 Tushare

---

## 配置说明

编辑 [config.yaml](/D:/CodexWorkSpace/robo-advisor-system/data-pipeline/config.yaml:1)：

```yaml
collection:
  sample_size: 100
  nav_days: 365

mysql:
  host: localhost
  port: 3306
  database: robo_advisor
  username: root
  password: ""

tushare:
  enabled: true
  token: ""
```

关键配置项：

1. `collection.sample_size`
   - 默认采集 100 只基金
2. `collection.nav_days`
   - 默认采集最近 365 天净值
3. `mysql.*`
   - 配置 MySQL 连接
4. `tushare.token`
   - 可选；留空则自动跳过 Tushare

---

## 运行方式

## 1. 只抓取原始数据

```powershell
Set-Location D:\CodexWorkSpace\robo-advisor-system
python .\data-pipeline\fetch_fund_data.py --config .\data-pipeline\config.yaml
```

输出目录：

```text
data-pipeline/output/raw/
```

典型文件包括：

1. `ak_fund_daily_raw.csv`
2. `ak_fund_manager_raw.csv`
3. `ak_fund_company_aum_raw.csv`
4. `ak_fund_scale_open_raw.csv`
5. `selected_funds_raw.csv`
6. `fund_nav_history_raw.csv`
7. `ts_fund_basic_raw.csv`（仅在配置了 Tushare token 时出现）

## 2. 清洗原始数据

```powershell
Set-Location D:\CodexWorkSpace\robo-advisor-system
python .\data-pipeline\clean_fund_data.py --config .\data-pipeline\config.yaml
```

清洗内容：

1. 去重
2. 必填字段校验
3. 日期格式统一
4. 数值字段标准化
5. 风险等级推断
6. 生成基金公司、基金经理、基金、净值、标签等标准化 CSV

输出目录：

```text
data-pipeline/output/clean/
```

典型文件包括：

1. `fund_company_clean.csv`
2. `fund_manager_clean.csv`
3. `fund_clean.csv`
4. `fund_manager_rel_clean.csv`
5. `fund_nav_clean.csv`
6. `fund_tag_clean.csv`
7. `fund_tag_rel_clean.csv`

## 3. 导入 MySQL

```powershell
Set-Location D:\CodexWorkSpace\robo-advisor-system
python .\data-pipeline\import_to_mysql.py --config .\data-pipeline\config.yaml
```

导入规则：

1. `fund_company` 按 `company_code` 幂等 upsert
2. `fund_manager` 按 `manager_code` 幂等 upsert
3. `fund` 按 `fund_code` 幂等 upsert
4. `fund_manager_rel` 按唯一键幂等 upsert
5. `fund_nav` 按 `(fund_id, nav_date)` 幂等 upsert
6. `fund_tag`、`fund_tag_rel` 也按唯一键幂等 upsert

## 4. 一键执行完整流程

```powershell
Set-Location D:\CodexWorkSpace\robo-advisor-system
python .\data-pipeline\run_pipeline.py --config .\data-pipeline\config.yaml
```

执行顺序：

1. `fetch_fund_data.py`
2. `clean_fund_data.py`
3. `import_to_mysql.py`

---

## 数据字段与现有后端表的映射

该工具链只对接当前 Spring Boot 项目已有基金表，不修改业务代码，也不修改 Flyway：

1. `fund_company`
2. `fund_manager`
3. `fund`
4. `fund_manager_rel`
5. `fund_nav`
6. `fund_tag`
7. `fund_tag_rel`

说明：

1. 公司编码、经理编码、标签编码由脚本稳定生成
2. 风险等级根据基金类型用简单规则推断
3. 若部分基金缺少公司信息，会回退到 `AKShare自动归集公司`

---

## 常见问题

### 1. Tushare 没有 token 怎么办

可以直接留空：

```yaml
tushare:
  enabled: true
  token: ""
```

脚本会自动跳过 Tushare，只使用 AKShare。

### 2. `Public Key Retrieval is not allowed`

这是 MySQL JDBC 或客户端连接参数问题。  
当前 Python 导入使用 `PyMySQL + SQLAlchemy`，不走 Spring Boot JDBC，不需要额外加 `allowPublicKeyRetrieval=true`。  
只要 `host / port / username / password / database` 正确即可。

### 3. 重复导入会不会报错

不会直接因唯一键重复而中断。导入脚本尽量采用 `ON DUPLICATE KEY UPDATE` 做幂等处理。

### 4. 为什么要先 CSV 再导入

因为这样更方便：

1. 检查原始数据质量
2. 人工审阅清洗结果
3. 重跑导入而不必再次抓取

---

## 推荐执行顺序

```powershell
Set-Location D:\CodexWorkSpace\robo-advisor-system
python .\data-pipeline\fetch_fund_data.py --config .\data-pipeline\config.yaml
python .\data-pipeline\clean_fund_data.py --config .\data-pipeline\config.yaml
python .\data-pipeline\import_to_mysql.py --config .\data-pipeline\config.yaml
```

如果只是快速跑通，也可以直接：

```powershell
Set-Location D:\CodexWorkSpace\robo-advisor-system
python .\data-pipeline\run_pipeline.py --config .\data-pipeline\config.yaml
```
