from __future__ import annotations

import argparse
import time
from datetime import datetime, timedelta
from pathlib import Path

import akshare as ak
import pandas as pd

from pipeline_utils import (
    configure_logging,
    ensure_directories,
    get_logger,
    load_config,
    write_csv,
)


def build_parser() -> argparse.ArgumentParser:
    parser = argparse.ArgumentParser(description="抓取公募基金原始数据并输出 CSV")
    parser.add_argument("--config", default="config.yaml", help="配置文件路径")
    return parser


def init_tushare_client(config: dict) -> tuple[object | None, str | None]:
    tushare_cfg = config.get("tushare", {})
    token = str(tushare_cfg.get("token", "")).strip()
    if not tushare_cfg.get("enabled", True) or not token:
        return None, None
    try:
        import tushare as ts

        return ts.pro_api(token), token
    except Exception:
        return None, token


def fetch_scale_frames(categories: list[str], logger) -> pd.DataFrame:
    frames: list[pd.DataFrame] = []
    for category in categories:
        logger.info("抓取 AKShare 基金规模数据: %s", category)
        df = ak.fund_scale_open_sina(symbol=category)
        df["fund_type"] = category
        frames.append(df)
    if not frames:
        return pd.DataFrame()
    merged = pd.concat(frames, ignore_index=True)
    merged = merged.drop_duplicates(subset=["基金代码"], keep="first")
    return merged


def fetch_tushare_fund_basic(tushare_client, logger) -> pd.DataFrame:
    if tushare_client is None:
        return pd.DataFrame()
    logger.info("抓取 Tushare 基金基础数据")
    try:
        df = tushare_client.fund_basic(market="O", status="L")
        return df if isinstance(df, pd.DataFrame) else pd.DataFrame()
    except Exception as exc:
        logger.warning("Tushare fund_basic 抓取失败，自动跳过: %s", exc)
        return pd.DataFrame()


def build_selected_funds(
    daily_df: pd.DataFrame,
    scale_df: pd.DataFrame,
    tushare_basic_df: pd.DataFrame,
    sample_size: int,
    fallback_fund_type: str,
) -> pd.DataFrame:
    selected = daily_df.copy()
    selected["基金代码"] = selected["基金代码"].astype(str).str.zfill(6)

    if not scale_df.empty:
        scale_enrich = scale_df[
            ["基金代码", "fund_type", "成立日期", "基金经理", "更新日期"]
        ].copy()
        scale_enrich["基金代码"] = scale_enrich["基金代码"].astype(str).str.zfill(6)
        selected = selected.merge(scale_enrich, on="基金代码", how="left")

    if not tushare_basic_df.empty and "ts_code" in tushare_basic_df.columns:
        ts_basic = tushare_basic_df.copy()
        ts_basic["fund_code"] = ts_basic["ts_code"].astype(str).str.split(".").str[0].str.zfill(6)
        selected = selected.merge(
            ts_basic,
            left_on="基金代码",
            right_on="fund_code",
            how="left",
            suffixes=("", "_ts"),
        )

    selected["fund_type"] = selected["fund_type"].fillna(
        selected["invest_type"] if "invest_type" in selected.columns else fallback_fund_type
    )
    selected["fund_type"] = selected["fund_type"].fillna(fallback_fund_type)
    selected = selected.drop_duplicates(subset=["基金代码"], keep="first").head(sample_size)
    return selected


def fetch_akshare_nav(symbol: str, start_date: datetime) -> pd.DataFrame:
    unit_df = ak.fund_open_fund_info_em(symbol=symbol, indicator="单位净值走势")
    accum_df = ak.fund_open_fund_info_em(symbol=symbol, indicator="累计净值走势")
    unit_df = unit_df.rename(
        columns={"净值日期": "nav_date", "单位净值": "unit_nav", "日增长率": "daily_growth_rate"}
    )
    accum_df = accum_df.rename(columns={"净值日期": "nav_date", "累计净值": "accum_nav"})
    merged = unit_df.merge(accum_df, on="nav_date", how="left")
    merged["nav_date"] = pd.to_datetime(merged["nav_date"], errors="coerce")
    merged = merged[merged["nav_date"] >= pd.Timestamp(start_date)]
    return merged


def fetch_tushare_nav(tushare_client, ts_code: str, start_date: datetime, end_date: datetime) -> pd.DataFrame:
    if tushare_client is None or not ts_code:
        return pd.DataFrame()
    df = tushare_client.fund_nav(
        ts_code=ts_code,
        start_date=start_date.strftime("%Y%m%d"),
        end_date=end_date.strftime("%Y%m%d"),
        market="O",
    )
    if df is None or df.empty:
        return pd.DataFrame()
    df = df.rename(
        columns={
            "nav_date": "nav_date",
            "unit_nav": "unit_nav",
            "accum_nav": "accum_nav",
        }
    )
    df["daily_growth_rate"] = None
    df["nav_date"] = pd.to_datetime(df["nav_date"], format="%Y%m%d", errors="coerce")
    return df[["nav_date", "unit_nav", "accum_nav", "daily_growth_rate"]]


def main() -> None:
    args = build_parser().parse_args()
    config = load_config(args.config)
    configure_logging()
    logger = get_logger("fetch_fund_data")
    paths = ensure_directories(config)

    sample_size = int(config["collection"]["sample_size"])
    nav_days = int(config["collection"]["nav_days"])
    request_interval = float(config["collection"].get("request_interval_seconds", 0.2))
    start_date = datetime.now() - timedelta(days=nav_days)
    end_date = datetime.now()

    tushare_client, tushare_token = init_tushare_client(config)
    if tushare_token and tushare_client is None:
        logger.warning("检测到 Tushare token，但客户端初始化失败，将只使用 AKShare。")
    elif tushare_client is None:
        logger.info("未配置 Tushare token，自动跳过 Tushare 数据源。")

    logger.info("抓取 AKShare 开放式基金实时数据")
    daily_df = ak.fund_open_fund_daily_em()
    logger.info("抓取 AKShare 基金经理数据")
    manager_df = ak.fund_manager_em()
    logger.info("抓取 AKShare 基金公司规模数据")
    company_df = ak.fund_aum_em()
    scale_df = fetch_scale_frames(config["collection"]["fund_categories"], logger)
    tushare_basic_df = fetch_tushare_fund_basic(tushare_client, logger)

    selected_df = build_selected_funds(
        daily_df=daily_df,
        scale_df=scale_df,
        tushare_basic_df=tushare_basic_df,
        sample_size=sample_size,
        fallback_fund_type=config["defaults"]["fallback_fund_type"],
    )

    nav_frames: list[pd.DataFrame] = []
    for index, record in selected_df.iterrows():
        symbol = str(record["基金代码"]).zfill(6)
        ts_code = str(record["ts_code"]) if "ts_code" in record and pd.notna(record["ts_code"]) else ""
        logger.info("抓取净值进度 %s/%s: %s", index + 1, len(selected_df), symbol)
        nav_df = pd.DataFrame()
        try:
            nav_df = fetch_akshare_nav(symbol=symbol, start_date=start_date)
            nav_df["data_source"] = "AKSHARE"
        except Exception as exc:
            logger.warning("AKShare 净值抓取失败 %s: %s", symbol, exc)
        if nav_df.empty and tushare_client is not None:
            try:
                nav_df = fetch_tushare_nav(
                    tushare_client=tushare_client,
                    ts_code=ts_code,
                    start_date=start_date,
                    end_date=end_date,
                )
                if not nav_df.empty:
                    nav_df["data_source"] = "TUSHARE"
            except Exception as exc:
                logger.warning("Tushare 净值抓取失败 %s: %s", symbol, exc)

        if not nav_df.empty:
            nav_df["fund_code"] = symbol
            nav_frames.append(nav_df[["fund_code", "nav_date", "unit_nav", "accum_nav", "daily_growth_rate", "data_source"]])
        time.sleep(request_interval)

    nav_history_df = pd.concat(nav_frames, ignore_index=True) if nav_frames else pd.DataFrame(
        columns=["fund_code", "nav_date", "unit_nav", "accum_nav", "daily_growth_rate", "data_source"]
    )

    write_csv(daily_df, paths["raw_dir"] / "ak_fund_daily_raw.csv")
    write_csv(manager_df, paths["raw_dir"] / "ak_fund_manager_raw.csv")
    write_csv(company_df, paths["raw_dir"] / "ak_fund_company_aum_raw.csv")
    write_csv(scale_df, paths["raw_dir"] / "ak_fund_scale_open_raw.csv")
    write_csv(selected_df, paths["raw_dir"] / "selected_funds_raw.csv")
    write_csv(nav_history_df, paths["raw_dir"] / "fund_nav_history_raw.csv")

    if not tushare_basic_df.empty:
        write_csv(tushare_basic_df, paths["raw_dir"] / "ts_fund_basic_raw.csv")

    logger.info("原始数据抓取完成，输出目录: %s", paths["raw_dir"])


if __name__ == "__main__":
    main()

