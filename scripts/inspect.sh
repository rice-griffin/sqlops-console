#!/usr/bin/env bash
# 定时健康巡检：拉取巡检结论与 Markdown 报告，按日期归档到 scripts/output。
set -euo pipefail

BASE_URL="${SQLOPS_BASE_URL:-http://localhost:8080}"
DATASOURCE="${1:-local-mysql}"
OUT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)/output"
STAMP="$(date +%Y%m%d-%H%M%S)"

mkdir -p "${OUT_DIR}"

curl -fsS "${BASE_URL}/api/metrics/sample" -X POST > "${OUT_DIR}/metrics-${STAMP}.json"
curl -fsS "${BASE_URL}/api/health/inspection?datasource=${DATASOURCE}" \
  > "${OUT_DIR}/inspection-${STAMP}.json"
curl -fsS "${BASE_URL}/api/health/report?datasource=${DATASOURCE}" \
  > "${OUT_DIR}/report-${STAMP}.md"

echo "巡检完成，结果写入 ${OUT_DIR}"
