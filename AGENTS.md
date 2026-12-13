# mldong (boot2) · AGENTS.md

> AI 协作须知:Java 快速开发框架 · boot2 基线分支

## 1. 项目定位

本仓是 mldong 框架的 **boot2 基线**(`master` 分支),Spring Boot 2.x。模块结构:

- `mldong-admin` — 启动模块(含 `MldongAdminApplication` 主类、`application*.yml` 配置)
- `mldong-core/*` — 业务核心(biz / dev / sys / wf)
- `mldong-api/*` — 业务 API 契约
- `mldong-framework` — 框架基础设施
- `mldong-generator` — 代码生成器

## 2. 快速启动(AI agent 必读)

### 2.1 启动脚本

仓库根目录提供启动模板,**不要修改这两个模板文件**:

- `start-admin.sh` — bash 版
- `start-admin.bat` — Windows 版

本地定制启动(改环境变量)请复制为 local 版,local 版被 `.gitignore` 忽略,不会进仓库:

```bash
cp start-admin.sh start-admin.local.sh      # bash
# 或
copy start-admin.bat start-admin.local.bat  # Windows
```

### 2.2 环境变量

脚本统一设置 `application-local.yml` 用到的数据库与 Redis 环境变量:

| 变量 | 用途 | 模板默认值 |
|---|---|---|
| `DB_HOST` / `DB_PORT` / `DB_NAME` | MySQL 地址/端口/库名 | `172.16.31.160` / `3306` / `mldong-plus` |
| `DB_USER` / `DB_PASSWORD` | MySQL 账号 | `root` / 见脚本 |
| `REDIS_HOST` / `REDIS_PORT` / `REDIS_DB` | Redis 地址/端口/库号 | `172.16.31.160` / `6379` / `0` |
| `REDIS_PASSWORD` | Redis 密码 | 见脚本 |
| `REDIS_USERNAME` | Redis 6+ ACL 用户名(`AUTH <user> <password>`) | 留空＝不启用 ACL,沿用 default 用户(Redis 5 兼容);脚本未设置,需要时自行 export |

> 模板默认值是框架维护者的本机环境(见全局记忆 `/memories/dev-env.md`)。你的本机若不同,复制 local 版后改掉,不要改模板。

### 2.3 启动命令

脚本内部执行(无需手动敲):

```
mvn spring-boot:run -pl mldong-admin -Dspring-boot.run.profiles=local
```

启动后服务端口 `28082`,管理端口 `50082`。

## 3. 关键认知 / 坑

1. **不要修改 `start-admin.sh` / `start-admin.bat` 模板**:这是提交进仓库的公共模板,本地改动用 `start-admin.local.*` 承载。AI agent 看到这两个模板文件,应直接用或复制 local 版,不要编辑它们。
2. **`application-local.yml` 的默认值是框架维护者本机环境**:直接跑模板能连上维护者的 VM(`172.16.31.160`),但那不是你的环境。本机中间件地址以全局记忆 `/memories/dev-env.md` 为准,缺了就引导用户配置。
3. **profile 用 `local`**:启动脚本固定传 `-Dspring-boot.run.profiles=local`,对应 `application-local.yml`。`application.yml` 里的 `@spring.active@` 是 Maven filter 占位符,`spring-boot:run` 时不生效,靠命令行 profile 覆盖。
