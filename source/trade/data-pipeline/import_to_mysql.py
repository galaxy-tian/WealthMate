from __future__ import annotations

import argparse

import pandas as pd
from sqlalchemy import create_engine, text

from pipeline_utils import build_mysql_url, configure_logging, ensure_directories, get_logger, load_config, read_csv


def build_parser() -> argparse.ArgumentParser:
    parser = argparse.ArgumentParser(description="将清洗后的基金 CSV 幂等导入 MySQL")
    parser.add_argument("--config", default="config.yaml", help="配置文件路径")
    return parser


def value_or_none(value):
    if value is None:
        return None
    if isinstance(value, float) and pd.isna(value):
        return None
    text_value = str(value).strip()
    return text_value if text_value != "" and text_value.lower() != "nan" else None


def read_clean_table(clean_dir, filename: str) -> pd.DataFrame:
    path = clean_dir / filename
    return read_csv(path) if path.exists() else pd.DataFrame()


def fetch_id(conn, table_name: str, key_column: str, key_value: str) -> int:
    row = conn.execute(
        text(f"SELECT id FROM {table_name} WHERE {key_column} = :key_value LIMIT 1"),
        {"key_value": key_value},
    ).fetchone()
    if row is None:
        raise ValueError(f"{table_name} 中未找到 {key_column}={key_value}")
    return int(row[0])


def upsert_company(conn, row: pd.Series) -> int:
    conn.execute(
        text(
            """
            INSERT INTO fund_company (company_code, company_name, company_short_name, status)
            VALUES (:company_code, :company_name, :company_short_name, :status)
            ON DUPLICATE KEY UPDATE
              company_name = VALUES(company_name),
              company_short_name = VALUES(company_short_name),
              status = VALUES(status),
              updated_at = CURRENT_TIMESTAMP
            """
        ),
        {
            "company_code": row["company_code"],
            "company_name": row["company_name"],
            "company_short_name": value_or_none(row.get("company_short_name")),
            "status": int(row.get("status", 1)),
        },
    )
    return fetch_id(conn, "fund_company", "company_code", row["company_code"])


def upsert_manager(conn, row: pd.Series) -> int:
    conn.execute(
        text(
            """
            INSERT INTO fund_manager (manager_code, manager_name, qualification_date, introduction, status)
            VALUES (:manager_code, :manager_name, :qualification_date, :introduction, :status)
            ON DUPLICATE KEY UPDATE
              manager_name = VALUES(manager_name),
              qualification_date = VALUES(qualification_date),
              introduction = VALUES(introduction),
              status = VALUES(status),
              updated_at = CURRENT_TIMESTAMP
            """
        ),
        {
            "manager_code": row["manager_code"],
            "manager_name": row["manager_name"],
            "qualification_date": value_or_none(row.get("qualification_date")),
            "introduction": value_or_none(row.get("introduction")),
            "status": int(row.get("status", 1)),
        },
    )
    return fetch_id(conn, "fund_manager", "manager_code", row["manager_code"])


def upsert_fund(conn, row: pd.Series, company_id: int) -> int:
    conn.execute(
        text(
            """
            INSERT INTO fund (
              fund_code, fund_name, fund_type, risk_level, company_id,
              inception_date, currency_type, latest_nav, status
            )
            VALUES (
              :fund_code, :fund_name, :fund_type, :risk_level, :company_id,
              :inception_date, :currency_type, :latest_nav, :status
            )
            ON DUPLICATE KEY UPDATE
              fund_name = VALUES(fund_name),
              fund_type = VALUES(fund_type),
              risk_level = VALUES(risk_level),
              company_id = VALUES(company_id),
              inception_date = VALUES(inception_date),
              currency_type = VALUES(currency_type),
              latest_nav = VALUES(latest_nav),
              status = VALUES(status),
              updated_at = CURRENT_TIMESTAMP
            """
        ),
        {
            "fund_code": row["fund_code"],
            "fund_name": row["fund_name"],
            "fund_type": row["fund_type"],
            "risk_level": int(row["risk_level"]),
            "company_id": company_id,
            "inception_date": value_or_none(row.get("inception_date")),
            "currency_type": row.get("currency_type", "CNY"),
            "latest_nav": float(row["latest_nav"]) if value_or_none(row.get("latest_nav")) else None,
            "status": int(row.get("status", 1)),
        },
    )
    return fetch_id(conn, "fund", "fund_code", row["fund_code"])


def upsert_fund_manager_rel(conn, fund_id: int, manager_id: int, row: pd.Series) -> None:
    conn.execute(
        text(
            """
            INSERT INTO fund_manager_rel (fund_id, manager_id, start_date, end_date, current_flag)
            VALUES (:fund_id, :manager_id, :start_date, :end_date, :current_flag)
            ON DUPLICATE KEY UPDATE
              end_date = VALUES(end_date),
              current_flag = VALUES(current_flag),
              updated_at = CURRENT_TIMESTAMP
            """
        ),
        {
            "fund_id": fund_id,
            "manager_id": manager_id,
            "start_date": value_or_none(row.get("start_date")),
            "end_date": value_or_none(row.get("end_date")),
            "current_flag": int(row.get("current_flag", 1)),
        },
    )


def upsert_fund_nav(conn, fund_id: int, row: pd.Series) -> None:
    conn.execute(
        text(
            """
            INSERT INTO fund_nav (fund_id, nav_date, nav, accumulated_nav, daily_growth_rate)
            VALUES (:fund_id, :nav_date, :nav, :accumulated_nav, :daily_growth_rate)
            ON DUPLICATE KEY UPDATE
              nav = VALUES(nav),
              accumulated_nav = VALUES(accumulated_nav),
              daily_growth_rate = VALUES(daily_growth_rate),
              updated_at = CURRENT_TIMESTAMP
            """
        ),
        {
            "fund_id": fund_id,
            "nav_date": row["nav_date"],
            "nav": float(row["nav"]),
            "accumulated_nav": float(row["accumulated_nav"]) if value_or_none(row.get("accumulated_nav")) else None,
            "daily_growth_rate": float(row["daily_growth_rate"]) if value_or_none(row.get("daily_growth_rate")) else None,
        },
    )


def upsert_tag(conn, row: pd.Series) -> int:
    conn.execute(
        text(
            """
            INSERT INTO fund_tag (tag_code, tag_name, tag_type)
            VALUES (:tag_code, :tag_name, :tag_type)
            ON DUPLICATE KEY UPDATE
              tag_name = VALUES(tag_name),
              tag_type = VALUES(tag_type),
              updated_at = CURRENT_TIMESTAMP
            """
        ),
        {
            "tag_code": row["tag_code"],
            "tag_name": row["tag_name"],
            "tag_type": value_or_none(row.get("tag_type")),
        },
    )
    return fetch_id(conn, "fund_tag", "tag_code", row["tag_code"])


def upsert_tag_rel(conn, fund_id: int, tag_id: int) -> None:
    conn.execute(
        text(
            """
            INSERT INTO fund_tag_rel (fund_id, tag_id)
            VALUES (:fund_id, :tag_id)
            ON DUPLICATE KEY UPDATE
              updated_at = CURRENT_TIMESTAMP
            """
        ),
        {"fund_id": fund_id, "tag_id": tag_id},
    )


def main() -> None:
    args = build_parser().parse_args()
    config = load_config(args.config)
    configure_logging()
    logger = get_logger("import_to_mysql")
    paths = ensure_directories(config)
    clean_dir = paths["clean_dir"]

    company_df = read_clean_table(clean_dir, "fund_company_clean.csv")
    manager_df = read_clean_table(clean_dir, "fund_manager_clean.csv")
    fund_df = read_clean_table(clean_dir, "fund_clean.csv")
    manager_rel_df = read_clean_table(clean_dir, "fund_manager_rel_clean.csv")
    nav_df = read_clean_table(clean_dir, "fund_nav_clean.csv")
    tag_df = read_clean_table(clean_dir, "fund_tag_clean.csv")
    tag_rel_df = read_clean_table(clean_dir, "fund_tag_rel_clean.csv")

    engine = create_engine(build_mysql_url(config), future=True)
    logger.info("开始导入 MySQL: %s", config["mysql"]["database"])
    with engine.begin() as conn:
        company_id_map: dict[str, int] = {}
        manager_id_map: dict[str, int] = {}
        fund_id_map: dict[str, int] = {}
        tag_id_map: dict[str, int] = {}

        for _, row in company_df.iterrows():
            company_id_map[row["company_code"]] = upsert_company(conn, row)

        for _, row in manager_df.iterrows():
            manager_id_map[row["manager_code"]] = upsert_manager(conn, row)

        for _, row in fund_df.iterrows():
            company_id = company_id_map[row["company_code"]]
            fund_id_map[row["fund_code"]] = upsert_fund(conn, row, company_id)

        for _, row in manager_rel_df.iterrows():
            fund_id = fund_id_map.get(row["fund_code"])
            manager_id = manager_id_map.get(row["manager_code"])
            if fund_id and manager_id:
                upsert_fund_manager_rel(conn, fund_id, manager_id, row)

        for _, row in nav_df.iterrows():
            fund_id = fund_id_map.get(row["fund_code"])
            if fund_id:
                upsert_fund_nav(conn, fund_id, row)

        for _, row in tag_df.iterrows():
            tag_id_map[row["tag_code"]] = upsert_tag(conn, row)

        for _, row in tag_rel_df.iterrows():
            fund_id = fund_id_map.get(row["fund_code"])
            tag_id = tag_id_map.get(row["tag_code"])
            if fund_id and tag_id:
                upsert_tag_rel(conn, fund_id, tag_id)

    logger.info("MySQL 导入完成")
    logger.info("基金公司: %s 条", len(company_df))
    logger.info("基金经理: %s 条", len(manager_df))
    logger.info("基金基础信息: %s 条", len(fund_df))
    logger.info("基金经理关联: %s 条", len(manager_rel_df))
    logger.info("基金净值: %s 条", len(nav_df))
    logger.info("基金标签: %s 条", len(tag_df))
    logger.info("基金标签关联: %s 条", len(tag_rel_df))


if __name__ == "__main__":
    main()

