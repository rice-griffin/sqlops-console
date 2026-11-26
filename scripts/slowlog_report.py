#!/usr/bin/env python3
"""MySQL 慢日志离线分析：解析、指纹归一化、TopN 聚合，输出 CSV 或 Markdown。

后端控制台里的 SlowLogParser 负责在线解析，这个脚本用于离线批量分析：
把多台实例的慢日志拉到本地后统一出报表，不需要连数据库。
"""

from __future__ import annotations

import argparse
import csv
import re
import sys
from collections import defaultdict
from pathlib import Path

TIME_RE = re.compile(r"^#\s*Time:\s*(.+)$")
USER_RE = re.compile(r"^#\s*User@Host:\s*(\S+)")
QUERY_RE = re.compile(
    r"^#\s*Query_time:\s*([\d.]+)\s+Lock_time:\s*([\d.]+)\s+"
    r"Rows_sent:\s*(\d+)\s+Rows_examined:\s*(\d+)"
)
STRING_RE = re.compile(r"'(?:[^']|'')*'")
NUMBER_RE = re.compile(r"\b\d+(?:\.\d+)?\b")


def fingerprint(sql: str) -> str:
    """把字面量替换成占位符，得到可聚合的 SQL 指纹。"""
    normalized = STRING_RE.sub("?", sql)
    normalized = NUMBER_RE.sub("?", normalized)
    return " ".join(normalized.upper().split())


def parse(content: str) -> list[dict]:
    """解析慢日志文本，返回每条查询的字段字典。"""
    records: list[dict] = []
    current = {
        "time": "",
        "user": "",
        "query_time": 0.0,
        "lock_time": 0.0,
        "rows_sent": 0,
        "rows_examined": 0,
        "sql": [],
    }

    def flush() -> None:
        if not current["sql"]:
            return
        sql_text = " ".join(current["sql"]).strip()
        records.append(
            {
                "time": current["time"],
                "user": current["user"],
                "query_time": current["query_time"],
                "lock_time": current["lock_time"],
                "rows_sent": current["rows_sent"],
                "rows_examined": current["rows_examined"],
                "sql": sql_text,
                "fingerprint": fingerprint(sql_text),
            }
        )

    for raw_line in content.splitlines():
        line = raw_line.strip()
        if not line:
            continue
        if TIME_RE.match(line):
            flush()
            current = {
                "time": TIME_RE.match(line).group(1),
                "user": "",
                "query_time": 0.0,
                "lock_time": 0.0,
                "rows_sent": 0,
                "rows_examined": 0,
                "sql": [],
            }
        elif USER_RE.match(line):
            current["user"] = USER_RE.match(line).group(1)
        elif QUERY_RE.match(line):
            match = QUERY_RE.match(line)
            current["query_time"] = float(match.group(1))
            current["lock_time"] = float(match.group(2))
            current["rows_sent"] = int(match.group(3))
            current["rows_examined"] = int(match.group(4))
        elif line.startswith("#"):
            continue
        elif line.upper().startswith(("SET ", "USE ")):
            continue
        else:
            current["sql"].append(line)
    flush()
    return records


def summarize(records: list[dict], top: int = 10) -> list[dict]:
    """按指纹聚合，按总耗时倒序返回前 top 条。"""
    groups: dict[str, list[dict]] = defaultdict(list)
    for record in records:
        groups[record["fingerprint"]].append(record)

    stats = []
    for pattern, group in groups.items():
        total_ms = sum(item["query_time"] for item in group) * 1000
        stats.append(
            {
                "fingerprint": pattern,
                "count": len(group),
                "total_ms": round(total_ms, 3),
                "avg_ms": round(total_ms / len(group), 3),
                "max_rows_examined": max(item["rows_examined"] for item in group),
                "sample_sql": group[0]["sql"],
            }
        )
    stats.sort(key=lambda item: item["total_ms"], reverse=True)
    return stats[: max(top, 0)]


def to_markdown(stats: list[dict]) -> str:
    lines = [
        "# 慢查询 TopN",
        "",
        "| SQL 指纹 | 次数 | 总耗时(ms) | 平均耗时(ms) | 最大扫描行数 |",
        "| --- | --- | --- | --- | --- |",
    ]
    for item in stats:
        pattern = item["fingerprint"].replace("|", "\\|")
        lines.append(
            f"| `{pattern}` | {item['count']} | {item['total_ms']} | "
            f"{item['avg_ms']} | {item['max_rows_examined']} |"
        )
    lines.append("")
    return "\n".join(lines)


def to_csv(stats: list[dict], path: Path) -> None:
    fields = ["fingerprint", "count", "total_ms", "avg_ms", "max_rows_examined", "sample_sql"]
    with path.open("w", encoding="utf-8", newline="") as handle:
        writer = csv.DictWriter(handle, fieldnames=fields)
        writer.writeheader()
        writer.writerows(stats)


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description="MySQL 慢日志 TopN 分析")
    parser.add_argument("--input", required=True, help="慢日志文件路径")
    parser.add_argument("--output", help="输出文件路径，不传则打印到标准输出")
    parser.add_argument("--format", choices=["markdown", "csv"], default="markdown")
    parser.add_argument("--top", type=int, default=10)
    args = parser.parse_args(argv)

    source = Path(args.input)
    if not source.is_file():
        print(f"文件不存在：{source}", file=sys.stderr)
        return 1

    records = parse(source.read_text(encoding="utf-8", errors="replace"))
    stats = summarize(records, args.top)
    if args.format == "csv":
        target = Path(args.output) if args.output else None
        if target is None:
            print("CSV 格式需要 --output 参数", file=sys.stderr)
            return 1
        to_csv(stats, target)
        print(f"已写入 {target}，共 {len(records)} 条查询、{len(stats)} 组指纹")
    else:
        text = to_markdown(stats)
        if args.output:
            Path(args.output).write_text(text, encoding="utf-8")
            print(f"已写入 {args.output}")
        else:
            print(text)
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
