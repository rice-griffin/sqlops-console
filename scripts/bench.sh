#!/usr/bin/env bash
# 用 sysbench 制造读写负载，配合控制台的指标看板观察 QPS 与连接数变化。
# 依赖：sysbench、可连接的目标 MySQL 实例。
set -euo pipefail

DB_HOST="${SQLOPS_DB_HOST:-127.0.0.1}"
DB_PORT="${SQLOPS_DB_PORT:-3306}"
DB_USER="${SQLOPS_DB_USER:-sqlops}"
DB_PASS="${SQLOPS_DB_PASSWORD:-sqlops123}"
DB_NAME="${SQLOPS_DB_NAME:-sqlops}"
TABLES="${BENCH_TABLES:-4}"
TABLE_SIZE="${BENCH_TABLE_SIZE:-100000}"
THREADS="${BENCH_THREADS:-8}"
DURATION="${BENCH_DURATION:-60}"
ACTION="${1:-run}"

COMMON_ARGS=(
  --db-driver=mysql
  --mysql-host="${DB_HOST}"
  --mysql-port="${DB_PORT}"
  --mysql-user="${DB_USER}"
  --mysql-password="${DB_PASS}"
  --mysql-db="${DB_NAME}"
  --tables="${TABLES}"
  --table-size="${TABLE_SIZE}"
)

case "${ACTION}" in
  prepare)
    sysbench oltp_read_write "${COMMON_ARGS[@]}" prepare
    ;;
  run)
    sysbench oltp_read_write "${COMMON_ARGS[@]}" \
      --threads="${THREADS}" --time="${DURATION}" --report-interval=5 run
    ;;
  cleanup)
    sysbench oltp_read_write "${COMMON_ARGS[@]}" cleanup
    ;;
  *)
    echo "用法: $0 {prepare|run|cleanup}" >&2
    exit 1
    ;;
esac
