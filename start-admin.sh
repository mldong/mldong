#!/usr/bin/env bash
# start-admin.sh - mldong-admin 快速启动模板(bash 版)
#
# ⚠️ 这是提交到仓库的【模板】,不要直接修改本文件。
#    本地启动请复制为 start-admin.local.sh 并在其中改环境变量:
#      cp start-admin.sh start-admin.local.sh
#    start-admin.local.sh 已被 .gitignore 忽略,不会进仓库。
#
# 用法:
#   ./start-admin.sh              # 用模板默认值启动
#   cp start-admin.sh start-admin.local.sh && ./start-admin.local.sh  # 本地定制启动
#
# 环境变量说明(对应 application-local.yml 中的 ${VAR:默认值}):
#   DB_HOST / DB_PORT / DB_NAME / DB_USER / DB_PASSWORD      MySQL 连接
#   REDIS_HOST / REDIS_PORT / REDIS_DB / REDIS_PASSWORD       Redis 连接
#
# 启动方式: mvn spring-boot:run -pl mldong-admin -Dspring-boot.run.profiles=local
# 默认启用 g.skip-permission-check=true,所有 @SaCheckPermission 默认通过(登录仍校验)
# 如需打 jar 再启动,见脚本末尾注释。

set -euo pipefail
SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
cd "$SCRIPT_DIR"

# === 环境变量(本地覆盖请改 start-admin.local.sh) ===
export DB_HOST="${DB_HOST:-172.16.31.160}"
export DB_PORT="${DB_PORT:-3306}"
export DB_NAME="${DB_NAME:-mldong-plus}"
export DB_USER="${DB_USER:-root}"
export DB_PASSWORD="${DB_PASSWORD:-8Eli#gr#AUk}"

export REDIS_HOST="${REDIS_HOST:-172.16.31.160}"
export REDIS_PORT="${REDIS_PORT:-6379}"
export REDIS_DB="${REDIS_DB:-0}"
export REDIS_PASSWORD="${REDIS_PASSWORD:-gEwjEHLM}"

# === 启动 ===
echo "▶ 启动 mldong-admin (profile=local)"
echo "  MySQL: ${DB_HOST}:${DB_PORT}/${DB_NAME} (user=${DB_USER})"
echo "  Redis: ${REDIS_HOST}:${REDIS_PORT}/${REDIS_DB}"
echo "────────────────────────────────────────"

# === JVM 字符集 ===
# Windows 中文系统 JVM 默认 charset = GBK,会导致 MldongRequestWrapper 在二次编码时
# 把 UTF-8 body 错乱成 GBK 字节流,Jackson 解析失败(Issue #1 docs/framework-issues/2026-07-05-base-framework-fixes.md)
# 强制 UTF-8 是治本路径,wrapper 修复只是 wrapper 层的兜底。已有 JAVA_TOOL_OPTIONS 时追加,
# 不覆盖业务方已有的自定义参数(例:远程调试 -agentlib:jdwp)。
export JAVA_TOOL_OPTIONS="${JAVA_TOOL_OPTIONS:-} -Dfile.encoding=UTF-8 -Dconsole.encoding=UTF-8 -Dsun.jnu.encoding=UTF-8"

# 首次运行或依赖模块有改动时,需先 install 整个工程到本地仓库
# (admin 依赖 mldong-base / mldong-*-core 等,-pl 单跑会找不到 jar)
if [[ ! -f ~/.m2/repository/com/mldong/mldong-base/2.0/mldong-base-2.0.jar ]]; then
  echo "▶ 首次运行,先 mvn install 依赖模块..."
  mvn install -DskipTests -q
fi

mvn spring-boot:run -pl mldong-admin -Dspring-boot.run.profiles=local -Dspring-boot.run.arguments="--g.skip-permission-check=true"

# === 打 jar 启动(可选) ===
# mvn package -DskipTests -pl mldong-admin -am
# java -Dspring.profiles.active=local --g.skip-permission-check=trueadmin -am
# java -Dspring.profiles.active=local -jar mldong-admin/target/*.jar
