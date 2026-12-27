#!/usr/bin/env bash
# 智善心理 v2.0 · 本地开发依赖（独立 MySQL 8 -> 127.0.0.1:3307 + Redis -> 127.0.0.1:6380）
# 不碰本机已有 3306 / 6379 实例；数据目录默认 $HOME/.zhishanxinli-devdb（可用 DEVDB_HOME 覆盖）。
# 用法: scripts/dev-deps.sh start|init-db|status|stop
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
DEVDB_HOME="${DEVDB_HOME:-$HOME/.zhishanxinli-devdb}"
MYSQL_PORT="${MYSQL_PORT:-3307}"
REDIS_PORT="${REDIS_PORT:-6380}"
DB_NAME="${DB_NAME:-zhishanxinli}"

# 定位 mysqld（优先 PATH，其次 Homebrew 常见目录）
MYSQL_BIN="${MYSQL_BIN:-$(command -v mysqld || true)}"
if [[ -z "$MYSQL_BIN" ]]; then
  for c in /opt/homebrew/opt/mysql@8.0/bin /opt/homebrew/opt/mysql/bin /usr/local/mysql/bin; do
    if [[ -x "$c/mysqld" ]]; then MYSQL_BIN="$c/mysqld"; break; fi
  done
fi
if [[ -z "$MYSQL_BIN" || ! -x "$MYSQL_BIN" ]]; then
  echo "✗ 未找到 mysqld，请安装 MySQL 8 或设置 MYSQL_BIN" >&2
  exit 1
fi
MYSQL_DIR="$(dirname "$MYSQL_BIN")"
MYSQL="$MYSQL_DIR/mysql"
MYSQLADMIN="$MYSQL_DIR/mysqladmin"

mysql_up() { "$MYSQLADMIN" -h127.0.0.1 -P"$MYSQL_PORT" -uroot --connect-timeout=2 ping >/dev/null 2>&1; }
redis_up() { [[ "$(redis-cli -h 127.0.0.1 -p "$REDIS_PORT" ping 2>/dev/null || true)" == "PONG" ]]; }

start_mysql() {
  if mysql_up; then echo "✓ MySQL 已在 127.0.0.1:$MYSQL_PORT 运行"; return; fi
  mkdir -p "$DEVDB_HOME/mysql"
  if [[ ! -d "$DEVDB_HOME/mysql/mysql" ]]; then
    echo "· 初始化 MySQL 数据目录 $DEVDB_HOME/mysql"
    "$MYSQL_BIN" --initialize-insecure --datadir="$DEVDB_HOME/mysql" --log-error="$DEVDB_HOME/mysql-init.err"
  fi
  "$MYSQL_BIN" --datadir="$DEVDB_HOME/mysql" --port="$MYSQL_PORT" --socket="$DEVDB_HOME/mysql.sock" \
    --bind-address=127.0.0.1 --mysqlx=0 --pid-file="$DEVDB_HOME/mysql.pid" \
    --log-error="$DEVDB_HOME/mysql.err" --daemonize
  for _ in $(seq 1 40); do
    if mysql_up; then echo "✓ MySQL 已启动 127.0.0.1:$MYSQL_PORT"; return; fi
    sleep 0.5
  done
  echo "✗ MySQL 启动超时，见 $DEVDB_HOME/mysql.err" >&2; exit 1
}

start_redis() {
  if redis_up; then echo "✓ Redis 已在 127.0.0.1:$REDIS_PORT 运行"; return; fi
  mkdir -p "$DEVDB_HOME/redis"
  redis-server --port "$REDIS_PORT" --bind 127.0.0.1 --daemonize yes \
    --dir "$DEVDB_HOME/redis" --save "" --appendonly no \
    --pidfile "$DEVDB_HOME/redis.pid" --logfile "$DEVDB_HOME/redis.log"
  for _ in $(seq 1 20); do
    if redis_up; then echo "✓ Redis 已启动 127.0.0.1:$REDIS_PORT"; return; fi
    sleep 0.25
  done
  echo "✗ Redis 启动超时，见 $DEVDB_HOME/redis.log" >&2; exit 1
}

init_db() {
  "$MYSQL" -h127.0.0.1 -P"$MYSQL_PORT" -uroot \
    -e "CREATE DATABASE IF NOT EXISTS \`$DB_NAME\` DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;"
  local tables
  tables="$("$MYSQL" -h127.0.0.1 -P"$MYSQL_PORT" -uroot -N -B -e "SELECT COUNT(*) FROM information_schema.tables WHERE table_schema='$DB_NAME';")"
  if [[ "$tables" == "0" ]]; then
    echo "· 导入 RuoYi 基础表 backend/sql/base/ry_20261117.sql -> $DB_NAME"
    "$MYSQL" -h127.0.0.1 -P"$MYSQL_PORT" -uroot --default-character-set=utf8mb4 "$DB_NAME" \
      < "$ROOT/backend/sql/base/ry_20261117.sql"
  else
    echo "✓ 数据库 $DB_NAME 已有 $tables 张表，跳过基础脚本"
  fi
  echo "✓ 数据库 $DB_NAME 就绪（zhishan 表由应用启动时 Flyway 迁移创建）"
}

show_status() {
  if mysql_up; then echo "MySQL: UP 127.0.0.1:$MYSQL_PORT"; else echo "MySQL: DOWN"; fi
  if redis_up; then echo "Redis: UP 127.0.0.1:$REDIS_PORT"; else echo "Redis: DOWN"; fi
}

stop_all() {
  if mysql_up; then "$MYSQLADMIN" -h127.0.0.1 -P"$MYSQL_PORT" -uroot shutdown; echo "✓ MySQL 已停止"; fi
  if redis_up; then redis-cli -h 127.0.0.1 -p "$REDIS_PORT" shutdown nosave >/dev/null 2>&1 || true; echo "✓ Redis 已停止"; fi
}

case "${1:-}" in
  start) start_mysql; start_redis ;;
  init-db) init_db ;;
  status) show_status ;;
  stop) stop_all ;;
  *) echo "用法: $0 start|init-db|status|stop" >&2; exit 2 ;;
esac