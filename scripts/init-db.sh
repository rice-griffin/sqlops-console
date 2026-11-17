#!/usr/bin/env bash
# 初始化工单元数据库。本地直连 MySQL 时使用，容器方式由 docker-compose 自动完成。
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
DB_HOST="${SQLOPS_DB_HOST:-127.0.0.1}"
DB_PORT="${SQLOPS_DB_PORT:-3306}"
DB_USER="${MYSQL_ADMIN_USER:-root}"

echo "初始化 ${DB_HOST}:${DB_PORT} 上的 sqlops 库"
mysql -h"${DB_HOST}" -P"${DB_PORT}" -u"${DB_USER}" -p < "${ROOT_DIR}/sql/schema.sql"
mysql -h"${DB_HOST}" -P"${DB_PORT}" -u"${DB_USER}" -p < "${ROOT_DIR}/sql/seed.sql"
echo "完成"
