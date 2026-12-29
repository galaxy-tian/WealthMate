from __future__ import annotations

import hashlib
import logging
from pathlib import Path
from typing import Any
from urllib.parse import quote_plus

import pandas as pd
import yaml

PIPELINE_DIR = Path(__file__).resolve().parent
PROJECT_ROOT = PIPELINE_DIR.parent


def resolve_path(path_value: str | Path) -> Path:
    path = Path(path_value)
    if path.is_absolute():
        return path
    return (PIPELINE_DIR / path).resolve()


def load_config(config_path: str | Path | None = None) -> dict[str, Any]:
    target = resolve_path(config_path or PIPELINE_DIR / "config.yaml")
    with target.open("r", encoding="utf-8") as fp:
        return yaml.safe_load(fp)


def configure_logging(level: str = "INFO") -> None:
    logging.basicConfig(
        level=getattr(logging, level.upper(), logging.INFO),
        format="%(asctime)s [%(levelname)s] %(name)s - %(message)s",
    )


def get_logger(name: str) -> logging.Logger:
    return logging.getLogger(name)


def ensure_directories(config: dict[str, Any]) -> dict[str, Path]:
    output_cfg = config["output"]
    base_dir = resolve_path(output_cfg["base_dir"])
    raw_dir = resolve_path(output_cfg["raw_dir"])
    clean_dir = resolve_path(output_cfg["clean_dir"])
    for path in (base_dir, raw_dir, clean_dir):
        path.mkdir(parents=True, exist_ok=True)
    return {"base_dir": base_dir, "raw_dir": raw_dir, "clean_dir": clean_dir}


def write_csv(df: pd.DataFrame, target: Path) -> None:
    target.parent.mkdir(parents=True, exist_ok=True)
    df.to_csv(target, index=False, encoding="utf-8-sig")


def read_csv(target: Path) -> pd.DataFrame:
    return pd.read_csv(target, dtype=str, encoding="utf-8-sig")


def stable_code(prefix: str, raw_value: str) -> str:
    normalized = (raw_value or "").strip()
    digest = hashlib.md5(normalized.encode("utf-8")).hexdigest()[:12].upper()
    return f"{prefix}_{digest}"


def split_multi_value(value: Any) -> list[str]:
    if value is None or pd.isna(value):
        return []
    text = str(value)
    for sep in ("、", "，", ",", "/", ";", "；", "\n", "\r", " "):
        text = text.replace(sep, "|")
    return [item.strip() for item in text.split("|") if item.strip()]


def normalize_datetime_text(value: Any) -> str | None:
    if value is None or pd.isna(value) or str(value).strip() == "":
        return None
    parsed = pd.to_datetime(value, errors="coerce")
    if pd.isna(parsed):
        return None
    return parsed.strftime("%Y-%m-%d %H:%M:%S")


def normalize_date_text(value: Any) -> str | None:
    if value is None or pd.isna(value) or str(value).strip() == "":
        return None
    parsed = pd.to_datetime(value, errors="coerce")
    if pd.isna(parsed):
        return None
    return parsed.strftime("%Y-%m-%d")


def ensure_required_columns(df: pd.DataFrame, required_columns: list[str], dataset_name: str) -> None:
    missing = [column for column in required_columns if column not in df.columns]
    if missing:
        raise ValueError(f"{dataset_name} 缺少必要字段: {missing}")


def build_mysql_url(config: dict[str, Any]) -> str:
    mysql_cfg = config["mysql"]
    password = quote_plus(str(mysql_cfg.get("password", "")))
    return (
        f"mysql+pymysql://{mysql_cfg['username']}:{password}"
        f"@{mysql_cfg['host']}:{mysql_cfg['port']}/{mysql_cfg['database']}"
        f"?charset={mysql_cfg.get('charset', 'utf8mb4')}"
    )


def infer_risk_level(fund_type: str, mapping: dict[str, Any]) -> int:
    if fund_type in mapping:
        return int(mapping[fund_type])
    for key, value in mapping.items():
        if key in fund_type:
            return int(value)
    if "股票" in fund_type or "QDII" in fund_type:
        return 3
    if "混合" in fund_type or "指数" in fund_type:
        return 2
    if "债券" in fund_type or "货币" in fund_type:
        return 1
    return int(mapping.get("开放式基金", 2))

