---
name: start-admin
description: 启动 mldong-admin 后端模块（本地默认 2.x=28082 / 3.x=28083 / 4.x=28084）。管理端 API，支持用户/角色/权限/工作流/在线开发等所有后台功能。根据用户环境（开发机/远程/容器）智能选择数据库与 Redis 连接方式，支持 local/dev/demo 三种 profile。所有连接信息通过环境变量注入，绝不硬编码。完成启动后输出可访问的后端地址和默认账号。当用户提到"启动后端"、"启动 admin"、"跑 mldong-admin"、"boot2 启动"、"mldong 启动"、"启动 mldong"时使用。
version: ['boot2']
platform: ['qoder', 'cursor', 'trae', 'copilot', 'windsurf']
module: ['sys', 'wf', 'biz', 'dev']
company: ['public', 'private']
jdk: ['8']
priority: high
---

# mldong-admin 后端启动技能（boot2 / boot3 通用）

## 仓库结构说明

**mldong 是单仓多分支，不是多仓：**

| 分支 | 本地目录示例 | 技术栈 | 用途 |
|------|-------------|--------|------|
| `master` | `mldong-boot2/` | Java 8 + SpringBoot 2 | 当前主推版（演示站用） |
| `boot3` | `mldong-boot3/` | Java 17 + SpringBoot 3 | 新版（Java 17+） |

**数据库 / API 完全兼容**：boot2 和 boot3 共享同一份 DDL 脚本、同一套业务接口，**数据库可以互相迁移**。

**首次获取代码：**
```bash
# 方式 1：clone 后切换分支（推荐，只需要一份代码）
git clone https://gitee.com/mldong/mldong.git
cd mldong
git checkout master     # boot2
# 或
git checkout boot3      # boot3

# 方式 2：直接 clone 指定分支
git clone -b master https://gitee.com/mldong/mldong.git mldong-boot2
git clone -b boot3 https://gitee.com/mldong/mldong.git mldong-boot3
```

**已有本地代码怎么办？**

如果你**已经有 mldong-boot2 或 mldong-boot3 目录**（比如别人给的项目源码、公司内网包、解压的 tarball），**不要重新 clone**！重新 clone 会覆盖你的修改。直接用：

```bash
# 进入已有目录
cd /path/to/your/mldong-boot2

# 验证当前分支
git branch --show-current
# 应该是 master（boot2）或 boot3

# 如果不是想要的分支，切换（前提：你的工作目录是干净的或已 commit）
git status
git checkout master    # 或 boot3
```

**典型场景：**
- 公司内网有完整 mldong 仓库 → 直接 cd 进去用
- 下载的开源压缩包 → 解压后用，无需 clone
- 同事给的某个分支 tag → `git checkout tags/v2.0.0` 切到指定版本

**注意：**
- 切换分支前**先 commit 或 stash 未保存的修改**（否则会被 checkout 失败拒绝）
- `mldong-boot2/` 和 `mldong-boot3/` 是**两个独立目录**，对应不同分支
- **不要把 boot2 的数据库脚本导入到 boot3 库**（DDL 可能有差异）
- 技能文件放在 `.qoder/skills/start-app/`
- **boot3 的 .qoder 目录通过仓库根的 `sync-to-boot3.sh` 同步**（不用在 boot3 分支独立维护技能）

## ⚠️ 重要原则

1. **不硬编码任何连接信息** — DB、Redis 的 IP/端口/账号/密码一律走环境变量
2. **不绑定特定开发机** — 当前机器的 IP/路径是临时值，迁移到任何机器都应能工作
3. **优先用现成 profile** — 项目已定义 local/dev/demo/profile，不要新建
4. **优先用官方 Docker** — 官方 docker-compose 已配好 MySQL+Redis+MinIO+Nginx
5. **不擅自装环境** — 缺失 JDK/Maven/Node/Docker 时**停下来问用户**，不自动下载安装

## 环境检查（第一步必须做）

启动前**先验证依赖**，缺啥停下来问用户：

```bash
# 1. 后端依赖
java -version    # boot2: JDK 8+, boot3: JDK 17+
mvn -version     # 3.6+

# 2. 前端依赖（如果也启前端）
node -version    # ^22.18.0 || ^24.0.0
pnpm -version    # >=10.0.0

# 3. 数据库连接工具（可选）
mysql --version
redis-cli --version

# 4. Docker 方案
docker --version
docker compose version
```

**如果命令报错（command not found），不要自动安装！** 停下来输出：

```
❌ 缺少依赖：java
   原因：java -version 失败 / 找不到 java
   建议：联系系统管理员安装，或用 Docker 方案
   
   请确认后再继续：
   - 是否允许我用某方式安装（如 choco / scoop / apt / docker）？
   - 或者这台机器由谁负责环境？
```

**绝不能做的事：**
- ❌ 偷偷 `apt install` / `choco install` / `brew install`
- ❌ 偷偷 `curl | bash` 装 SDKMAN、nvm、fnm
- ❌ 偷偷改 `~/.bashrc` / `~/.zshrc` 加 PATH
- ❌ 把工具装到 `/usr/local/`、`~/bin` 等用户目录而不知会

**理由：**
- 用户环境可能受公司安全策略管控，自动装会触发审计
- 自动装可能装错版本（如 OpenJDK vs Oracle JDK）
- 自动装可能装到没空间/没权限的目录
- 用户可能希望用特定包管理器（scoop vs choco vs portable）

## 快速开始（最常用）

### 场景 1：本地已经有 MySQL/Redis（最常见）

```bash
# 1. 设置连接环境变量（按你的实际值替换）
export DB_HOST=127.0.0.1
export DB_PORT=3306
export DB_NAME=mldong-plus
export DB_USER=root
export DB_PASSWORD=your_password
export REDIS_HOST=127.0.0.1
export REDIS_PORT=6379
export REDIS_PASSWORD=your_redis_password
export REDIS_DB=0
# export REDIS_USERNAME=your_acl_user   # 可选：Redis 6+ ACL 用户名，留空则沿用 default 用户（Redis 5 兼容）

# 2. boot2
cd mldong
git checkout master
java -jar mldong-admin/target/mldong-admin-2.0.jar \
  --spring.profiles.active=local

# 3. boot3（需要 JDK 17+）
cd mldong
git checkout boot3
java -jar mldong-admin/target/mldong-admin-3.0.jar \
  --spring.profiles.active=local

# 4. boot4（需要 JDK 21+）
cd mldong
git checkout boot4
java -jar mldong-admin/target/mldong-admin-4.0.jar \
  --spring.profiles.active=local
```

### 场景 2：使用官方 Docker 启动全套

```bash
# boot2
curl -fsSL https://www.mldong.com/deploy/mldong-boot2/deploy.sh | bash
# 默认端口：20080（前端 + 后端反代）
# 自动启动：MySQL 8 + Redis 7 + MinIO + Nginx + 后端

# boot3
curl -fsSL https://www.mldong.com/deploy/mldong-boot3/deploy.sh | bash
```

### 场景 3：从源码构建并启动

```bash
cd mldong                              # 在仓库根目录
git checkout master                    # boot2
mvn -pl mldong-admin -am clean package -DskipTests

# 启动（必须传 spring.profiles.active，否则会用 default profile 找不存在的数据源）
java -jar mldong-admin/target/mldong-admin-2.0.jar \
  --spring.profiles.active=local
```

## Spring Profile 详解

`mldong-admin/src/main/resources/` 下有 6 个 profile，**全部用 MySQL**（没有 H2）：

| Profile | 用途 | 备注 |
|---------|------|------|
| `application.yml` | 公共配置 | 走 `${DB_HOST}` 等环境变量，所有 profile 共享 |
| `application-local.yml` | 本地开发 | 默认本机 MySQL/Redis |
| `application-dev.yml` | 远程开发服务器 | 团队共享开发环境 |
| `application-demo.yml` | 演示环境 | 线上 demo 数据库 |
| `application-test.yml` | 本地测试 | 同 local，但关闭 sa-token 日志（`sa-token.is-log: false`） |
| `application-prod.yml` | 生产环境 | 生产库 |

**所有 profile 共享 `application.yml` 里的环境变量占位符：**
```yaml
DB_HOST     # 默认 172.16.31.160
DB_PORT     # 默认 3306
DB_NAME     # 默认 mldong-plus
DB_USER     # 默认 root
DB_PASSWORD # 默认 8Eli#gr#AUk
REDIS_HOST  # 默认 172.16.31.160
REDIS_PORT  # 默认 6379
REDIS_DB    # 默认 0
REDIS_PASSWORD # 默认 gEwjEHLM
REDIS_USERNAME # 默认空：Redis 6+ ACL 用户名，留空则沿用 default 用户（Redis 5 兼容）
```

## 故障排查

### ❌ Application run failed: Communications link failure
**原因**：MySQL 连不上  
**排查**：
1. `Test-NetConnection -ComputerName $DB_HOST -Port $DB_PORT` 或 `telnet`
2. 检查防火墙/安全组
3. 确认 MySQL 允许远程连接（`mysql -u root -e "GRANT ALL ON *.* TO 'root'@'%';"`）
4. **多网卡场景（最隐蔽）**：Java 进程可能用了错误的网络接口。日志里会看到 `Get network interface info: name:eth24`，说明 JDBC 走了 eth24 出去而不是预期接口。
   - 验证：用 Python 测连通 → `python -c "import socket; s=socket.socket(); s.settimeout(5); s.connect(('$DB_HOST', $DB_PORT))"`
   - 解决：JVM 启动加 `-Djava.net.preferIPv4Stack=true` 或在 `application-local.yml` 的 URL 改用 IP 走 host 路由

### ❌ Caused by: ConnectException: Connection timed out
**原因**：与上一条同根，但**可能是首次连接握手慢**（容器刚启动 / DB 刚导入数据 / Hikari 预热超时）  
**解决**：
- 第一次失败时**等 10-30 秒重试**（不是真网络不通，是握手超时）
- 或在 `application.yml` 加：`spring.datasource.hikari.connection-timeout: 30000`
- 或在 JDBC URL 加 `&connectTimeout=30000&socketTimeout=60000`

### ❌ Could not create connection to database server
**原因**：环境变量未生效，启动时用了占位符默认值  
**解决**：
```bash
# 验证环境变量已设置
echo $DB_HOST $DB_PORT $DB_NAME
# 必须显式传 profile
java -jar ... --spring.profiles.active=local
```

### ❌ ConstantsInitListener: 获取数据库constants配置信息失败
**原因**：sys_config 表为空（首次启动或全新数据库）  
**解决**：导入 `doc/sql/mldong-plus1.0.sql` 主库脚本

### ❌ 端口 2808x 被占用
**解决**：
- `application.yml` 中 `server.port` 改值
- 或停掉占用进程：`netstat -ano | findstr 2808` → `taskkill /F /PID <pid>`

### ❌ Unsupported class file major version 61/65（boot3 跑在 JDK 8/11 上）
**原因**：boot3 最低要 JDK 17  
**解决**：
```bash
java -version   # 必须 17+
# 多 JDK 切换：JAVA_HOME=/path/to/jdk17
```

## 默认账号

| 账号 | 密码 | 来源 |
|------|------|------|
| admin | 123456 | 演示环境（sql 脚本） |
| superAdmin | 123456 | 本地环境（sql 脚本） |

## 默认端口

| 服务 | 端口 | 说明 |
|------|------|------|
| mldong-admin | 28082 / 28083 / 28084 | 后端主端口（2.x/3.x/4.x） |
| 管理 actuator | 50082 / 50083 / 50084 | 暴露 health/shutdown endpoint |
| mldong-app | 18081 | 移动端（如启用） |

## 一键检查脚本

```bash
# 保存为 check-env.sh，所有机器通用
#!/bin/bash
echo "== 环境变量 =="
echo "DB_HOST=$DB_HOST"
echo "DB_PORT=$DB_PORT"
echo "DB_NAME=$DB_NAME"
echo "DB_USER=$DB_USER"
echo "REDIS_HOST=$REDIS_HOST"
echo "REDIS_PORT=$REDIS_PORT"
echo ""
echo "== TCP 连通性 =="
nc -zv $DB_HOST $DB_PORT 2>&1
nc -zv $REDIS_HOST $REDIS_PORT 2>&1
```

## 输出模板（启动成功后）

```
✅ mldong-admin 启动成功
   访问地址: http://localhost:2808x（按版本线 28082/28083/28084）
   进程 PID: 12345
   Profile: local
   数据库: 192.168.x.x:3306/mldong-plus
   Redis:   192.168.x.x:6379/0
   默认账号: admin / 123456
```

## 注意事项

- **不修改** `application.yml` 公共配置里的默认值（会被 git 跟踪）
- **不提交** 个人本地 IP/密码到任何 profile 文件
- **跨机器协作**时，profile 文件用环境变量占位符；个人配置靠 export
- **数据库脚本**永远从 `doc/sql/` 取，不要在网上找过时版本
