from __future__ import annotations

import argparse
from datetime import datetime
from pathlib import Path

import pandas as pd

from pipeline_utils import (
    configure_logging,
    ensure_directories,
    ensure_required_columns,
    get_logger,
    infer_risk_level,
    load_config,
    normalize_date_text,
    normalize_datetime_text,
    read_csv,
    split_multi_value,
    stable_code,
    write_csv,
)


def build_parser() -> argparse.ArgumentParser:
    parser = argparse.ArgumentParser(description="清洗公募基金原始 CSV 并生成可导入数据")
    parser.add_argument("--config", default="config.yaml", help="配置文件路径")
    return parser


def build_company_dimension(
    selected_df: pd.DataFrame,
    company_aum_df: pd.DataFrame,
    fallback_company_name: str,
) -> tuple[pd.DataFrame, dict[str, str]]:
    company_names = {fallback_company_name}
    company_meta: dict[str, dict[str, str | int | None]] = {}

    if "所属公司" in selected_df.columns:
        for value in selected_df["所属公司"].dropna().astype(str):
            if value.strip():
                company_names.add(value.strip())

    if not company_aum_df.empty and "基金公司" in company_aum_df.columns:
        for _, row in company_aum_df.iterrows():
            name = str(row.get("基金公司", "")).strip()
            if not name:
                continue
            company_names.add(name)
            company_meta[name] = {
                "company_short_name": name.replace("基金管理有限公司", "").replace("基金管理", "")[:64],
            }

    if not company_names:
        company_names.add(fallback_company_name)

    company_rows = []
    mapping = {}
    for name in sorted(company_names):
        company_code = stable_code("FC", name)
        mapping[name] = company_code
        short_name = company_meta.get(name, {}).get("company_short_name") or name[:64]
        company_rows.append(
            {
                "company_code": company_code,
                "company_name": name,
                "company_short_name": short_name,
                "status": 1,
            }
        )
    return pd.DataFrame(company_rows), mapping


def build_manager_dimension(selected_df: pd.DataFrame, fallback_intro: str) -> tuple[pd.DataFrame, pd.DataFrame]:
    manager_rows: list[dict[str, str | int | None]] = []
    relation_rows: list[dict[str, str | int | None]] = []
    seen_manager_codes: set[str] = set()

    for _, row in selected_df.iterrows():
        fund_code = str(row["基金代码"]).zfill(6)
        manager_names = split_multi_value(row.get("基金经理"))
        company_name = str(row.get("所属公司", "")).strip()
        inception_date = normalize_datetime_text(row.get("成立日期")) or normalize_datetime_text(datetime.now())
        for manager_name in manager_names:
            manager_code = stable_code("FM", f"{manager_name}|{company_name}")
            if manager_code not in seen_manager_codes:
                manager_rows.append(
                    {
                        "manager_code": manager_code,
                        "manager_name": manager_name,
                        "qualification_date": None,
                        "introduction": fallback_intro,
                        "status": 1,
                    }
                )
                seen_manager_codes.add(manager_code)
            relation_rows.append(
                {
                    "fund_code": fund_code,
                    "manager_code": manager_code,
                    "start_date": inception_date,
                    "end_date": None,
                    "current_flag": 1,
                }
            )

    managers_df = pd.DataFrame(manager_rows).drop_duplicates(subset=["manager_code"], keep="first")
    rel_df = pd.DataFrame(relation_rows).drop_duplicates(
        subset=["fund_code", "manager_code", "start_date"], keep="first"
    )
    return managers_df, rel_df


def build_fund_dimension(
    selected_df: pd.DataFrame,
    company_code_by_name: dict[str, str],
    fallback_company_name: str,
    currency_type: str,
    risk_level_mapping: dict[str, int],
    fallback_fund_type: str,
) -> pd.DataFrame:
    fund_rows = []
    fallback_company_code = company_code_by_name.get(fallback_company_name, stable_code("FC", fallback_company_name))
    for _, row in selected_df.iterrows():
        fund_code = str(row["基金代码"]).zfill(6)
        fund_name = str(row["基金简称"]).strip()
        fund_type = str(row.get("fund_type") or fallback_fund_type).strip() or fallback_fund_type
        company_name = str(row.get("所属公司", "")).strip() or fallback_company_name
        company_code = company_code_by_name.get(company_name, fallback_company_code)
        inception_date = normalize_datetime_text(row.get("成立日期"))
        latest_nav = pd.to_numeric(pd.Series([row.get("单位净值")]), errors="coerce").iloc[0]
        fund_rows.append(
            {
                "fund_code": fund_code,
                "fund_name": fund_name,
                "fund_type": fund_type,
                "risk_level": infer_risk_level(fund_type, risk_level_mapping),
                "company_code": company_code,
                "inception_date": inception_date,
                "currency_type": currency_type,
                "latest_nav": round(float(latest_nav), 6) if pd.notna(latest_nav) else None,
                "status": 1,
            }
        )

    funds_df = pd.DataFrame(fund_rows)
    funds_df = funds_df.drop_duplicates(subset=["fund_code"], keep="first")
    funds_df = funds_df[funds_df["fund_name"].notna() & funds_df["fund_type"].notna()]
    return funds_df


def build_nav_fact(nav_raw_df: pd.DataFrame, sample_fund_codes: set[str], nav_days: int) -> pd.DataFrame:
    if nav_raw_df.empty:
        return pd.DataFrame(
            columns=["fund_code", "nav_date", "nav", "accumulated_nav", "daily_growth_rate"]
        )

    ensure_required_columns(
        nav_raw_df,
        ["fund_code", "nav_date", "unit_nav", "accum_nav", "daily_growth_rate"],
        "fund_nav_history_raw.csv",
    )

    cutoff = pd.Timestamp(datetime.now() - pd.Timedelta(days=nav_days))
    nav_df = nav_raw_df.copy()
    nav_df["fund_code"] = nav_df["fund_code"].astype(str).str.zfill(6)
    nav_df = nav_df[nav_df["fund_code"].isin(sample_fund_codes)]
    nav_df["nav_date"] = pd.to_datetime(nav_df["nav_date"], errors="coerce")
    nav_df["nav"] = pd.to_numeric(nav_df["unit_nav"], errors="coerce")
    nav_df["accumulated_nav"] = pd.to_numeric(nav_df["accum_nav"], errors="coerce")
    nav_df["daily_growth_rate"] = pd.to_numeric(nav_df["daily_growth_rate"], errors="coerce")
    nav_df = nav_df[
        nav_df["nav_date"].notna()
        & nav_df["nav"].notna()
        & (nav_df["nav"] > 0)
        & (nav_df["nav_date"] >= cutoff)
    ]
    nav_df["nav_date"] = nav_df["nav_date"].dt.strftime("%Y-%m-%d %H:%M:%S")
    nav_df = nav_df[["fund_code", "nav_date", "nav", "accumulated_nav", "daily_growth_rate"]]
    nav_df = nav_df.drop_duplicates(subset=["fund_code", "nav_date"], keep="last")
    return nav_df.sort_values(["fund_code", "nav_date"]).reset_index(drop=True)


def build_tag_dimensions(funds_df: pd.DataFrame) -> tuple[pd.DataFrame, pd.DataFrame]:
    tag_rows = []
    rel_rows = []
    seen_tags: set[str] = set()
    for _, row in funds_df.iterrows():
        fund_type = str(row["fund_type"]).strip()
        tag_code = stable_code("FT", fund_type)
        if tag_code not in seen_tags:
            tag_rows.append(
                {
                    "tag_code": tag_code,
                    "tag_name": fund_type,
                    "tag_type": "基金类型",
                }
            )
            seen_tags.add(tag_code)
        rel_rows.append({"fund_code": row["fund_code"], "tag_code": tag_code})

    tag_df = pd.DataFrame(tag_rows).drop_duplicates(subset=["tag_code"], keep="first")
    rel_df = pd.DataFrame(rel_rows).drop_duplicates(subset=["fund_code", "tag_code"], keep="first")
    return tag_df, rel_df


def main() -> None:
    args = build_parser().parse_args()
    config = load_config(args.config)
    configure_logging()
    logger = get_logger("clean_fund_data")
    paths = ensure_directories(config)

    selected_path = paths["raw_dir"] / "selected_funds_raw.csv"
    manager_path = paths["raw_dir"] / "ak_fund_manager_raw.csv"
    company_path = paths["raw_dir"] / "ak_fund_company_aum_raw.csv"
    nav_path = paths["raw_dir"] / "fund_nav_history_raw.csv"

    selected_df = read_csv(selected_path)
    manager_raw_df = read_csv(manager_path) if manager_path.exists() else pd.DataFrame()
    company_aum_df = read_csv(company_path) if company_path.exists() else pd.DataFrame()
    nav_raw_df = read_csv(nav_path) if nav_path.exists() else pd.DataFrame()

    ensure_required_columns(selected_df, ["基金代码", "基金简称"], "selected_funds_raw.csv")

    if not manager_raw_df.empty and "现任基金代码" in manager_raw_df.columns:
        selected_df["基金代码"] = selected_df["基金代码"].astype(str).str.zfill(6)
        manager_pairs = []
        for _, row in manager_raw_df.iterrows():
            manager_name = str(row.get("姓名", "")).strip()
            company_name = str(row.get("所属公司", "")).strip()
            for fund_code in split_multi_value(row.get("现任基金代码")):
                manager_pairs.append(
                    {
                        "基金代码": fund_code.zfill(6),
                        "基金经理": manager_name,
                        "所属公司": company_name,
                    }
                )
        manager_map_df = pd.DataFrame(manager_pairs)
        if not manager_map_df.empty:
            manager_map_df = (
                manager_map_df.groupby("基金代码", as_index=False)
                .agg(
                    {
                        "基金经理": lambda values: "、".join(sorted({value for value in values if value})),
                        "所属公司": lambda values: next((value for value in values if value), ""),
                    }
                )
            )
            selected_df = selected_df.merge(manager_map_df, on="基金代码", how="left", suffixes=("", "_mgr"))
            if "基金经理_mgr" in selected_df.columns:
                if "基金经理" in selected_df.columns:
                    selected_df["基金经理"] = selected_df["基金经理"].fillna(selected_df["基金经理_mgr"])
                else:
                    selected_df["基金经理"] = selected_df["基金经理_mgr"]
            if "所属公司_mgr" in selected_df.columns:
                if "所属公司" in selected_df.columns:
                    selected_df["所属公司"] = selected_df["所属公司"].fillna(selected_df["所属公司_mgr"])
                else:
                    selected_df["所属公司"] = selected_df["所属公司_mgr"]

    fallback_company_name = config["defaults"]["fallback_company_name"]
    company_df, company_code_by_name = build_company_dimension(
        selected_df=selected_df,
        company_aum_df=company_aum_df,
        fallback_company_name=fallback_company_name,
    )
    managers_df, manager_rel_df = build_manager_dimension(
        selected_df=selected_df,
        fallback_intro=config["defaults"]["fallback_manager_intro"],
    )
    funds_df = build_fund_dimension(
        selected_df=selected_df,
        company_code_by_name=company_code_by_name,
        fallback_company_name=fallback_company_name,
        currency_type=config["defaults"]["currency_type"],
        risk_level_mapping=config["risk_level_mapping"],
        fallback_fund_type=config["defaults"]["fallback_fund_type"],
    )
    nav_df = build_nav_fact(
        nav_raw_df=nav_raw_df,
        sample_fund_codes=set(funds_df["fund_code"].tolist()),
        nav_days=int(config["collection"]["nav_days"]),
    )
    tag_df, tag_rel_df = build_tag_dimensions(funds_df)

    write_csv(company_df, paths["clean_dir"] / "fund_company_clean.csv")
    write_csv(managers_df, paths["clean_dir"] / "fund_manager_clean.csv")
    write_csv(funds_df, paths["clean_dir"] / "fund_clean.csv")
    write_csv(manager_rel_df, paths["clean_dir"] / "fund_manager_rel_clean.csv")
    write_csv(nav_df, paths["clean_dir"] / "fund_nav_clean.csv")
    write_csv(tag_df, paths["clean_dir"] / "fund_tag_clean.csv")
    write_csv(tag_rel_df, paths["clean_dir"] / "fund_tag_rel_clean.csv")

    logger.info("清洗完成，输出目录: %s", paths["clean_dir"])
    logger.info("基金公司: %s 条", len(company_df))
    logger.info("基金经理: %s 条", len(managers_df))
    logger.info("基金基础信息: %s 条", len(funds_df))
    logger.info("基金净值: %s 条", len(nav_df))


if __name__ == "__main__":
    main()
