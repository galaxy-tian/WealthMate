from __future__ import annotations

import argparse
import subprocess
import sys
from pathlib import Path

from pipeline_utils import PIPELINE_DIR


def build_parser() -> argparse.ArgumentParser:
    parser = argparse.ArgumentParser(description="一键执行抓取、清洗、导入流程")
    parser.add_argument("--config", default="config.yaml", help="配置文件路径")
    return parser


def main() -> None:
    args = build_parser().parse_args()
    scripts = [
        "fetch_fund_data.py",
        "clean_fund_data.py",
        "import_to_mysql.py",
    ]
    for script in scripts:
        subprocess.run(
            [sys.executable, str(PIPELINE_DIR / script), "--config", args.config],
            check=True,
        )


if __name__ == "__main__":
    main()

