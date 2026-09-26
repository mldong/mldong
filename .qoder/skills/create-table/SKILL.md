---
name: create-table
description: 根据 mldong 项目开发规范生成符合标准的数据库建表语句（DDL）。在用户需要新增业务表、设计数据库表结构、或编写 CREATE TABLE 语句时使用。
version: ['boot2', 'boot3']
platform: ['qoder', 'cursor', 'trae', 'copilot', 'windsurf']
module: ['sys', 'biz', 'dev', 'wf']
company: ['public', 'private']
jdk: ['8', '17']
priority: high
---

# mldong 数据库建表规范

## 核心原则

- 所有表必须通过**标准 DDL 语句**创建，字段、命名、类型严格遵循本规范
- 建表完成后，使用 `CodeGenerator` 生成 CRUD 代码（参见 `crud` Skill）

## 表命名规范

| 规则 | 说明 | 示例 |
|------|------|------|
| 分隔符 | 使用下划线 `_` | `biz_project` |
| 业务前缀 | 业务模块统一使用 `biz_` | `biz_project`、`biz_subject_category` |
| 子表 | 加上主表前缀 | `biz_project_opslog`、`biz_project_attachment` |
| 中间表 | 两主表组合命名，注释加 `r_` 前缀 | `biz_project_user`，注释：`r_项目成员关系表` |

## 字段规范

### 普通主表必备字段

| 列名 | 数据类型 | 备注 | 默认值 |
|------|----------|------|--------|
| `id` | `bigint(20)` | 主键，雪花 ID（`IdType.ASSIGN_ID`，非自增） | 系统自动生成 |
| `create_time` | `datetime(3)` | 创建时间 | 系统自动生成 |
| `create_user` | `bigint(20)` | 创建用户 | 系统自动生成 |
| `update_time` | `datetime(3)` | 更新时间 | 系统自动生成 |
| `update_user` | `bigint(20)` | 更新用户 | 系统自动生成 |
| `is_deleted` | `tinyint(1)` | 删除标识（0:未删除,1:已删除） | `0` |

### 树型主表必备字段

树型表在普通主表基础上增加：

| 列名 | 数据类型 | 备注 | 默认值 |
|------|----------|------|--------|
| `parent_id` | `bigint(20)` | 父节点ID | `0` |
| `name` | `varchar(64)` | 名称 | 录入 |
| `sort` | `bigint(20)` | 排序 | 系统自动生成 |

### 字段类型约定

- 主键：`bigint(20) NOT NULL`
- 字符串：`varchar(64)` / `varchar(255)` / `varchar(1000)` 按需求选择
- 整型：`int(11)` / `bigint(20)`
- 布尔/状态：`tinyint(1)`
- 时间：`datetime(3)`
- JSON/长文本：`varchar(1000)` 或 `text`
- 金额/小数：`decimal(10,2)`

## DDL 模板

### 普通主表

```sql
DROP TABLE IF EXISTS `biz_xxx`;
CREATE TABLE `biz_xxx` (
  `id` bigint(20) NOT NULL COMMENT '主键',
  -- 业务字段在此添加
  `create_time` datetime(3) NULL DEFAULT NULL COMMENT '创建时间',
  `create_user` bigint(20) NULL DEFAULT NULL COMMENT '创建用户',
  `update_time` datetime(3) NULL DEFAULT NULL COMMENT '更新时间',
  `update_user` bigint(20) NULL DEFAULT NULL COMMENT '更新用户',
  `is_deleted` tinyint(1) NULL DEFAULT 0 COMMENT '删除标识（0:未删除,1:已删除）',
  PRIMARY KEY (`id`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_general_ci COMMENT = 'XXX表' ROW_FORMAT = Dynamic;
```

### 树型主表

```sql
DROP TABLE IF EXISTS `biz_xxx`;
CREATE TABLE `biz_xxx` (
  `id` bigint(20) NOT NULL COMMENT '主键',
  `parent_id` bigint(20) NULL DEFAULT 0 COMMENT '父节点ID',
  `name` varchar(64) NOT NULL COMMENT '名称',
  `sort` bigint(20) NULL DEFAULT NULL COMMENT '排序',
  -- 业务字段在此添加
  `create_time` datetime(3) NULL DEFAULT NULL COMMENT '创建时间',
  `create_user` bigint(20) NULL DEFAULT NULL COMMENT '创建用户',
  `update_time` datetime(3) NULL DEFAULT NULL COMMENT '更新时间',
  `update_user` bigint(20) NULL DEFAULT NULL COMMENT '更新用户',
  `is_deleted` tinyint(1) NULL DEFAULT 0 COMMENT '删除标识（0:未删除,1:已删除）',
  PRIMARY KEY (`id`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_general_ci COMMENT = 'XXX表' ROW_FORMAT = Dynamic;
```

### 子表

```sql
DROP TABLE IF EXISTS `biz_主表_子业务`;
CREATE TABLE `biz_主表_子业务` (
  `id` bigint(20) NOT NULL COMMENT '主键',
  `主表_id` bigint(20) NOT NULL COMMENT '主表ID',
  -- 业务字段在此添加
  `create_time` datetime(3) NULL DEFAULT NULL COMMENT '创建时间',
  `create_user` bigint(20) NULL DEFAULT NULL COMMENT '创建用户',
  `update_time` datetime(3) NULL DEFAULT NULL COMMENT '更新时间',
  `update_user` bigint(20) NULL DEFAULT NULL COMMENT '更新用户',
  `is_deleted` tinyint(1) NULL DEFAULT 0 COMMENT '删除标识（0:未删除,1:已删除）',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_主表_id`(`主表_id`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_general_ci COMMENT = 'XXX子表' ROW_FORMAT = Dynamic;
```

### 中间表（关系表）

```sql
DROP TABLE IF EXISTS `biz_表A_表B`;
CREATE TABLE `biz_表A_表B` (
  `id` bigint(20) NOT NULL COMMENT '主键',
  `表A_id` bigint(20) NOT NULL COMMENT '表AID',
  `表B_id` bigint(20) NOT NULL COMMENT '表BID',
  -- 可选：扩展字段如 is_read、sort 等
  `create_time` datetime(3) NULL DEFAULT NULL COMMENT '创建时间',
  `update_time` datetime(3) NULL DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_表A_id`(`表A_id`) USING BTREE,
  INDEX `idx_表B_id`(`表B_id`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_general_ci COMMENT = 'r_XXX关系表' ROW_FORMAT = Dynamic;
```

## 使用流程

当用户需要新建表时：

1. **确认表类型**：普通主表 / 树型主表 / 子表 / 中间表
2. **确认表名**：按命名规范确定（如 `biz_project`、`biz_project_attachment`）
3. **确认业务字段**：根据需求列出字段名、类型、注释、是否非空
4. **选择模板**：复制对应模板，填入表名、注释、业务字段
5. **输出完整 DDL**：生成可直接执行的 SQL（保存到 `mldong-generator/src/main/resources/sql/` 目录）
6. **执行 DDL**：使用 `DdlExecutor` 工具执行建表（参见下方 DDL 执行说明）
7. **提醒后续步骤**：建表完成后，使用 `crud` Skill 生成代码

## DDL 执行

项目内置 `DdlExecutor` 工具类，支持两种运行模式，可直接执行 SQL 文件到数据库。

### 模式 A：命令行参数模式（推荐 AI 使用）

```bash
# 设置环境变量
export JAVA_HOME="/path/to/jdk"
export PATH="/path/to/jdk/bin:/path/to/maven/bin:$PATH"

# 从 application-local.yml 获取数据库配置后执行
cd mldong-generator
mvn compile exec:java -Dexec.mainClass="com.mldong.generator.DdlExecutor" \
  -Dexec.args="-url 'jdbc:mysql://172.16.31.160:3306/mldong-plus?...' -user root -pass '8Eli#gr#AUk' -file src/main/resources/sql/xxx_tables.sql"
```

**参数说明**：

| 参数 | 说明 | 示例 |
|------|------|------|
| `-url` | 数据库连接URL（必填） | `jdbc:mysql://172.16.31.160:3306/mldong-plus?...` |
| `-user` | 数据库用户名（必填） | `root` |
| `-pass` | 数据库密码（必填） | `8Eli#gr#AUk` |
| `-driver` | JDBC驱动类名（可选） | `com.mysql.cj.jdbc.Driver` |
| `-file` | SQL文件路径（可选，支持逗号分隔多个文件） | `src/main/resources/sql/xxx_tables.sql` |

### 模式 B：配置文件模式（默认，适合 IDE 右键运行）

无参数时，工具会自动读取 `mldong-generator/src/main/resources/gencode.setting` 配置文件。

用户只需在 IDE 中右键 `DdlExecutor.java` → `Run 'DdlExecutor.main()'` 即可。

### 注意事项

- 支持指定单个SQL文件路径，或默认执行项目 `docs/sql/` 目录下所有 `.sql` 文件
- 执行使用事务，失败自动回滚
- 表已存在时会自动跳过

## 字段设计检查清单

- [ ] 表名使用下划线分隔，业务表带 `biz_` 前缀
- [ ] 主表包含 `id`、`create_time`、`create_user`、`update_time`、`update_user`、`is_deleted`
- [ ] 树型表额外包含 `parent_id`、`name`、`sort`
- [ ] 子表包含 `主表_id` 外键字段，并建立索引
- [ ] 中间表注释以 `r_` 开头
- [ ] 所有字段都有中文注释
- [ ] 主键为 `bigint(20) NOT NULL`
- [ ] `is_deleted` 默认值为 `0`
- [ ] 字符串字段指定了合适的长度（64 / 255 / 1000）
- [ ] 需要查询的字段建立了索引
