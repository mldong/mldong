@echo off
REM start-admin.bat - mldong-admin 快速启动模板(Windows 版)
REM
REM ⚠️ 这是提交到仓库的【模板】,不要直接修改本文件。
REM    本地启动请复制为 start-admin.local.bat 并在其中改环境变量:
REM      copy start-admin.bat start-admin.local.bat
REM    start-admin.local.bat 已被 .gitignore 忽略,不会进仓库。
REM
REM 用法:
REM   start-admin.bat              REM 用模板默认值启动
REM   copy start-admin.bat start-admin.local.bat && start-admin.local.bat  REM 本地定制启动
REM
REM 环境变量说明(对应 application-local.yml 中的 ${VAR:默认值}):
REM   DB_HOST / DB_PORT / DB_NAME / DB_USER / DB_PASSWORD      MySQL 连接
REM   REDIS_HOST / REDIS_PORT / REDIS_DB / REDIS_PASSWORD       Redis 连接
REM
REM 启动方式: mvn spring-boot:run -pl mldong-admin -Dspring-boot.run.profiles=local
REM 默认启用 g.skip-permission-check=true,所有 @SaCheckPermission 默认通过(登录仍校验)

cd /d "%~dp0"

REM === 环境变量(本地覆盖请改 start-admin.local.bat) ===
if not defined DB_HOST set DB_HOST=172.16.31.160
if not defined DB_PORT set DB_PORT=3306
if not defined DB_NAME set DB_NAME=mldong-plus
if not defined DB_USER set DB_USER=root
if not defined DB_PASSWORD set DB_PASSWORD=8Eli#gr#AUk

if not defined REDIS_HOST set REDIS_HOST=172.16.31.160
if not defined REDIS_PORT set REDIS_PORT=6379
if not defined REDIS_DB set REDIS_DB=0
if not defined REDIS_PASSWORD set REDIS_PASSWORD=gEwjEHLM

REM === 启动 ===
echo ▶ 启动 mldong-admin (profile=local)
echo   MySQL: %DB_HOST%:%DB_PORT%/%DB_NAME% (user=%DB_USER%)
echo   Redis: %REDIS_HOST%:%REDIS_PORT%/%REDIS_DB%
echo ────────────────────────────────────────

REM === JVM 字符集 ===
REM Windows 中文系统 JVM 默认 charset = GBK,会导致 MldongRequestWrapper 在二次编码时
REM 把 UTF-8 body 错乱成 GBK 字节流,Jackson 解析失败(Issue #1 docs/framework-issues/2026-07-05-base-framework-fixes.md)
REM 强制 UTF-8 是治本路径,wrapper 修复只是 wrapper 层的兜底。已有 JAVA_TOOL_OPTIONS 时追加,
REM 不覆盖业务方已有的自定义参数(例:远程调试 -agentlib:jdwp)。
if defined JAVA_TOOL_OPTIONS (
  set "JAVA_TOOL_OPTIONS=%JAVA_TOOL_OPTIONS% -Dfile.encoding=UTF-8 -Dconsole.encoding=UTF-8 -Dsun.jnu.encoding=UTF-8"
) else (
  set "JAVA_TOOL_OPTIONS=-Dfile.encoding=UTF-8 -Dconsole.encoding=UTF-8 -Dsun.jnu.encoding=UTF-8"
)

REM 首次运行或依赖模块有改动时,需先 install 整个工程到本地仓库
REM (admin 依赖 mldong-base / mldong-*-core 等,-pl 单跑会找不到 jar)
if not exist "%USERPROFILE%\.m2\repository\com\mldong\mldong-base\2.0\mldong-base-2.0.jar" (
  echo ▶ 首次运行,先 mvn install 依赖模块...
  call mvn install -DskipTests -q
)

call mvn spring-boot:run -pl mldong-admin -Dspring-boot.run.profiles=local -Dspring-boot.run.arguments="--g.skip-permission-check=true"

REM === 打 jar 启动(可选) ===
REM mvn package -DskipTests -pl mldong-admin -am
REM java -Dspring.profiles.active=local --g.skip-permission-check=true -jar mldong-admin\target\*.jar
