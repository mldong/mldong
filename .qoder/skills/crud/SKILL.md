---
name: crud
description: 根据数据库表结构生成符合 mldong 项目规范的 CRUD 代码，包括 Entity、Param、PageParam、VO、Mapper、Service、ServiceImpl、Controller 和 Mapper XML。在需要为数据库表生成后端 CRUD 接口、或手动编写新增模块的 CRUD 代码时使用。
version: ['boot2', 'boot3']
platform: ['qoder', 'cursor', 'trae', 'copilot', 'windsurf']
module: ['sys', 'biz', 'dev', 'wf']
company: ['public', 'private']
jdk: ['8', '17']
priority: high
---

# mldong CRUD 代码生成

## 规范概述

mldong 项目使用 MyBatis-Plus + sa-token + Hutool 技术栈，CRUD 代码遵循以下分层规范：

| 文件 | 包路径 | 说明 |
|------|--------|------|
| Entity | `modules.{module}.entity` | 数据库实体类 |
| Param | `modules.{module}.dto` | 增删改参数DTO |
| PageParam | `modules.{module}.dto` | 分页查询参数DTO |
| VO | `modules.{module}.vo` | 视图对象，继承Entity |
| Mapper | `modules.{module}.mapper` | MyBatis Mapper接口 |
| Service | `modules.{module}.service` | 服务接口 |
| ServiceImpl | `modules.{module}.service.impl` | 服务实现 |
| Controller | `modules.{module}.controller` | 前端控制器 |
| Mapper XML | `resources/mapper/{module}` | SQL映射文件 |

## 关键约定

1. **包命名**：`com.mldong.modules.{module}.{layer}`
2. **DTO层**：Param / PageParam 放在 `dto` 包下
3. **VO层**：VO 放在 `vo` 包下，**继承 Entity**
4. **分页参数**：PageParam 继承 `PageParam<Entity>`，使用 `buildMpPage()` 和 `buildQueryWrapper()`
5. **权限注解**：使用 `@SaCheckPermission("{module}:{entityPath}:action")`
6. **请求方式**：全部使用 `@PostMapping`
7. **更新工具**：使用 `LowCodeServiceUtil.updateById()` 实现更新，自动忽略空字段
8. **逻辑删除**：查询时通过 `queryWrapper.eq("t.is_deleted", YesNoEnum.NO)` 过滤
9. **主键策略**：使用 `@TableId(type = IdType.AUTO)` 自增主键
10. **验证分组**：Save 操作使用 `Groups.Save.class`，Update 操作使用 `Groups.Update.class`

## 使用流程

**CRUD 代码必须通过 `CodeGenerator.java` 生成，不允许手动编写。**

项目内置了基于 MyBatis-Plus Generator 的代码生成器，自动读取数据库表结构生成完整 CRUD 代码。

### 步骤 1：从配置文件获取数据库连接

优先从 `mldong-admin/src/main/resources/application-local.yml` 中解析数据库配置：

```yaml
spring:
  datasource:
    url: jdbc:mysql://${DB_HOST:172.16.31.160}:${DB_PORT:3306}/${DB_NAME:mldong-plus}?...
    username: ${DB_USER:root}
    password: ${DB_PASSWORD:8Eli#gr#AUk}
```

提取实际值（如果使用了环境变量 `${DB_HOST}` 等，使用默认值）：
- `url`: `jdbc:mysql://172.16.31.160:3306/mldong-plus?autoReconnect=true&useUnicode=true&characterEncoding=utf8&zeroDateTimeBehavior=CONVERT_TO_NULL&useSSL=false&serverTimezone=Asia/Shanghai&nullCatalogMeansCurrent=true&allowPublicKeyRetrieval=true`
- `username`: `root`
- `password`: `8Eli#gr#AUk`

### 步骤 2：执行 DDL 建表（如需）

如果表还未创建，使用项目内置的 `DdlExecutor`：

```bash
export JAVA_HOME="/path/to/jdk"
export PATH="/path/to/jdk/bin:/path/to/maven/bin:$PATH"
cd mldong-generator
mvn compile exec:java -Dexec.mainClass="com.mldong.generator.DdlExecutor" \
  -Dexec.args="-url 'jdbc:mysql://172.16.31.160:3306/mldong-plus?...' -user root -pass '8Eli#gr#AUk' -file src/main/resources/sql/xxx_tables.sql"
```

### 步骤 3：执行生成器

**CodeGenerator 支持两种运行模式**：

#### 模式 A：命令行参数模式（推荐 AI 使用）

```bash
cd mldong-generator
mvn exec:java -Dexec.mainClass="com.mldong.generator.CodeGenerator" \
  -Dexec.args="-url {db_url} -user {username} -pass {password} -module {module} -tables {table_names} -prefix {prefix} -override entity,mapper,service,controller,param,pageParam,vo"
```

**参数说明**：
| 参数 | 说明 | 示例 |
|------|------|------|
| `-url` | 数据库连接URL（必填） | `jdbc:mysql://172.16.31.160:3306/mldong-plus?...` |
| `-user` | 数据库用户名（必填） | `root` |
| `-pass` | 数据库密码（必填） | `8Eli#gr#AUk` |
| `-driver` | JDBC驱动类名（可选） | `com.mysql.cj.jdbc.Driver` |
| `-module` | 模块名（必填） | `sys`、`biz`、`dev` |
| `-tables` | 表名称，逗号分隔（必填） | `sys_user,sys_role` 或 `biz_project%` |
| `-prefix` | 表前缀（可选） | `sys_`、`biz_` |
| `-author` | 作者名（可选，默认 `mldong`） | `zhangsan` |
| `-override` | 覆盖配置，逗号分隔（可选） | `entity,mapper,service,controller,param,pageParam,vo` |

**完整示例**：

```bash
export JAVA_HOME="/d/software/jdks/dragonwell-1.8.0_482"
export PATH="/d/software/jdks/dragonwell-1.8.0_482/bin:/d/software/apache-maven-3.6.3/bin:$PATH"

cd mldong-generator
mvn exec:java -Dexec.mainClass="com.mldong.generator.CodeGenerator" \
  -Dexec.args="-url 'jdbc:mysql://172.16.31.160:3306/mldong-plus?autoReconnect=true&useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai' -user root -pass '8Eli#gr#AUk' -module sys -tables sys_notice,sys_notice_user -prefix sys_ -override entity,mapper,service,controller,param,pageParam,vo"
```

#### 模式 B：配置文件模式（默认，适合 IDE 右键运行）

无参数时，生成器会自动读取 `mldong-generator/src/main/resources/gencode.setting` 配置文件。

用户只需在 IDE 中右键 `CodeGenerator.java` → `Run 'CodeGenerator.main()'` 即可。

**3.1 如果提示 `java: command not found` 或 `mvn: command not found`**

IDEA 内置终端默认不继承系统 PATH，即使桌面 Git Bash 有 java/mvn 命令，IDEA 终端也可能找不到。

**定位 Java/Maven 路径的方法**：

1. **Maven 路径**：查看 `.idea/workspace.xml` 中的 `customMavenHome` 配置项
2. **Java 路径**：查看 IDEA 安装目录下的 `jbr` 目录，或系统已安装的 JDK 目录（如 `D:/software/jdks/dragonwell-1.8.0_xxx`）
3. **直接搜索**：在桌面 Git Bash 中执行 `which java` / `which mvn` 获取路径

**临时配置并执行**：

```bash
export JAVA_HOME="/d/software/jdks/dragonwell-1.8.0_xxx"
export PATH="/d/software/jdks/dragonwell-1.8.0_xxx/bin:/d/software/apache-maven-3.6.3/bin:$PATH"
```

**3.2 如果终端环境确实无法运行**

提示用户在 IDE（IntelliJ IDEA）中直接运行 `com.mldong.generator.CodeGenerator` 的 `main()` 方法（无参数模式会自动读取配置文件）。

### 步骤 4：代码生成后合规性检查与修正

**重要**：`CodeGenerator.java` 只读取 `.ftl` 模板文件，不会读取 `.qoder/rules/code-generation-rules.md` 规则文件。

因此，**代码生成后必须执行合规性检查和修正**：

#### 4.1 检查清单

| 检查项 | 规则 | 模板是否支持 | 修正方式 |
|--------|------|------------|----------|
| 是否错误生成了简单查询接口（如 listByXxx） | 规则 1 | ✅ 模板已遵守 | 一般无需修正 |
| 枚举类是否符合规范 | 规则 2 | ❌ 模板不支持 | AI 手动生成枚举类（见步骤 6） |
| PageParam 是否错误声明了查询字段 | 规则 3 | ✅ 模板已遵守 | 一般无需修正 |

### 步骤 5：检查生成结果

代码将按以下目录输出：

| 文件类型 | 输出目录 |
|---------|---------|
| Entity | `mldong-core/mldong-{module}-core/src/main/java/com/mldong/modules/{module}/entity` |
| Param | `mldong-core/mldong-{module}-core/src/main/java/com/mldong/modules/{module}/dto` |
| PageParam | `mldong-core/mldong-{module}-core/src/main/java/com/mldong/modules/{module}/dto` |
| VO | `mldong-core/mldong-{module}-core/src/main/java/com/mldong/modules/{module}/vo` |
| Mapper | `mldong-core/mldong-{module}-core/src/main/java/com/mldong/modules/{module}/mapper` |
| Mapper XML | `mldong-core/mldong-{module}-core/src/main/java/com/mldong/modules/{module}/mapper/mapping` |
| Service | `mldong-core/mldong-{module}-core/src/main/java/com/mldong/modules/{module}/service` |
| ServiceImpl | `mldong-core/mldong-{module}-core/src/main/java/com/mldong/modules/{module}/service/impl` |
| Controller | `mldong-admin/src/main/java/com/mldong/modules/{module}/controller` |

**生成器注意事项**：
- 生成器模板位于 `mldong-generator/src/main/resources/templates/`
- `defaultFields` 配置指定了 Param 中不生成的默认字段（createTime, createUser, updateTime, updateUser, isDeleted）
- 如需修改模板风格，直接编辑 `.ftl` 模板文件后重新运行生成器即可

### 步骤 6：分析字段并生成枚举类（可选）

**6.1 分析表字段，识别需要枚举的字段**：

通常在以下情况下需要创建枚举类：
- 字段注释中包含冒号 `:` 分隔的选项值（如 `性别(1:男,2:女)`）
- 状态类字段（如 `status`、`type`、`state` 等）
- 类型类字段（如 `type`、`category` 等）
- 其他有固定选项值的字段

**6.2 枚举类生成规范**：

1. **目录位置**：`mldong-core/mldong-{module}-core/src/main/java/com/mldong/modules/{module}/enums/`
2. **文件命名**：`{表名短名称}{字段名驼峰}Enum.java`（如 `StudentGenderEnum.java`）
3. **类命名**：`{表名驼峰}{字段名驼峰}Enum`（如 `StudentGenderEnum`）

**6.3 枚举类模板**：

```java
package com.mldong.modules.{module}.enums;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import com.mldong.annotation.DictEnum;
import com.mldong.base.CodedEnum;

/**
 * {字段注释}
 * @author {author}
 * @date {date}
 */
@DictEnum(key="{表全名}_{字段名}",name="{字段注释}")
public enum {表名驼峰}{字段名驼峰}Enum implements CodedEnum {
    {选项1_NAME}({code1},"{label1}"),
    {选项2_NAME}({code2},"{label2}"),
    ;
    private Integer code;
    private String message;
    @JsonCreator
    public static {表名驼峰}{字段名驼峰}Enum forValue(Object value) {
        return CodedEnum.codeOf({表名驼峰}{字段名驼峰}Enum.class, value).get();
    }
    {表名驼峰}{字段名驼峰}Enum(Integer code, String message) {
        this.code = code;
        this.message = message;
    }
    @JsonValue
    @Override
    public Integer getCode() {
        return this.code;
    }

    @Override
    public String getMessage() {
        return this.message;
    }
}
```

**6.4 示例 - 学生性别枚举**：

```java
package com.mldong.modules.biz.enums;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import com.mldong.annotation.DictEnum;
import com.mldong.base.CodedEnum;

/**
 * 学生性别
 * @author mldong
 * @date 2026-05-13
 */
@DictEnum(key="stu_student_gender",name="学生性别")
public enum StudentGenderEnum implements CodedEnum {
    MALE(1,"男"),
    FEMALE(2,"女"),
    ;
    private Integer code;
    private String message;
    @JsonCreator
    public static StudentGenderEnum forValue(Object value) {
        return CodedEnum.codeOf(StudentGenderEnum.class, value).get();
    }
    StudentGenderEnum(Integer code, String message) {
        this.code = code;
        this.message = message;
    }
    @JsonValue
    @Override
    public Integer getCode() {
        return this.code;
    }

    @Override
    public String getMessage() {
        return this.message;
    }
}
```

**6.5 示例 - 学生状态枚举**：

```java
package com.mldong.modules.biz.enums;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import com.mldong.annotation.DictEnum;
import com.mldong.base.CodedEnum;

/**
 * 学生状态
 * @author mldong
 * @date 2026-05-13
 */
@DictEnum(key="stu_student_status",name="学生状态")
public enum StudentStatusEnum implements CodedEnum {
    STUDYING(1,"在读"),
    GRADUATED(2,"毕业"),
    SUSPENDED(3,"休学"),
    DROPPED(4,"退学"),
    ;
    private Integer code;
    private String message;
    @JsonCreator
    public static StudentStatusEnum forValue(Object value) {
        return CodedEnum.codeOf(StudentStatusEnum.class, value).get();
    }
    StudentStatusEnum(Integer code, String message) {
        this.code = code;
        this.message = message;
    }
    @JsonValue
    @Override
    public Integer getCode() {
        return this.code;
    }

    @Override
    public String getMessage() {
        return this.message;
    }
}
```

**6.6 注意事项**：
- 如果 `enums/` 目录不存在，需要创建该目录
- 枚举值命名使用大写下划线格式（如 `MALE`、`STUDYING`）
- 对于 `is_deleted` 等通用字段，使用系统已有的 `YesNoEnum`，无需重复创建
- 枚举类生成后，可在前端下拉框、数据字典等场景中使用
- 枚举类需要实现 `CodedEnum` 接口，并添加 `@DictEnum` 注解
- 必须添加 `@JsonCreator` 和 `@JsonValue` 注解，用于 Jackson 序列化
- `@DictEnum` 的 `key` 格式为 `{表全名}_{字段名}`（如 `stu_student_gender`）
- 字段使用 `message` 而非 `label`，方法为 `getMessage()`

### 步骤 7：通用查询规范（无需在 PageParam 中声明）

**7.1 设计原则**

项目已实现通用查询能力，**不建议在 `*PageParam` 中为每个查询字段显式声明属性**，原因：
- 避免冗余代码，降低维护成本
- 字段变更时无需同步修改 PageParam
- 通用查询能力已经足够灵活

**7.2 通用查询操作符**

所有分页查询接口统一支持以下查询参数格式：

| 操作符 | 前缀 | 说明 | SQL 等价 | JSON 示例 |
|--------|------|------|---------|----------|
| 等于 | `m_EQ_` | 精确匹配 | `= ` | `{"m_EQ_status": 1}` |
| 不等于 | `m_NE_` | 不等于 | `<> ` | `{"m_NE_status": 4}` |
| 大于 | `m_GT_` | 大于 | `> ` | `{"m_GT_createTime": "2024-01-01"}` |
| 大于等于 | `m_GE_` | 大于等于 | `>= ` | `{"m_GE_createTime": "2024-01-01"}` |
| 小于 | `m_LT_` | 小于 | `< ` | `{"m_LT_createTime": "2024-12-31"}` |
| 小于等于 | `m_LE_` | 小于等于 | `<= ` | `{"m_LE_createTime": "2024-12-31"}` |
| 区间 | `m_BT_` | between | `BETWEEN 值1 AND 值2` | `{"m_BT_createTime": ["2024-01-01", "2024-12-31"]}` |
| 模糊查询 | `m_LIKE_` | 全模糊 | `LIKE '%值%'` | `{"m_LIKE_name": "张"}` |
| 非模糊 | `m_NLIKE_` | 非模糊 | `NOT LIKE '%值%'` | `{"m_NLIKE_name": "张"}` |
| 左模糊 | `m_LLIKE_` | 左模糊 | `LIKE '%值'` | `{"m_LLIKE_name": "张"}` |
| 右模糊 | `m_RLIKE_` | 右模糊 | `LIKE '值%'` | `{"m_RLIKE_name": "张"}` |
| IN | `m_IN_` | 包含 | `IN (值1,值2)` | `{"m_IN_status": "1,2,3"}` |
| NOT IN | `m_NIN_` | 不包含 | `NOT IN (值1,值2)` | `{"m_NIN_status": "3,4"}` |

**注意**：
- 操作符前缀格式为 `m_{操作名}_字段名`
- `m_IN_` 和 `m_NIN_` 的值使用逗号分隔的字符串，如 `"1,2,3"`
- `m_BT_` 的值使用数组格式，如 `["2024-01-01", "2024-12-31"]`

**7.3 查询示例**

所有查询接口统一使用 `POST` + `@RequestBody` 方式：

```json
// 学生表查询示例

// 1. 查询姓"张"的学生
POST /biz/student/page
Content-Type: application/json

{
  "m_LK_name": "张"
}

// 2. 查询性别为男的学生
POST /biz/student/page
Content-Type: application/json

{
  "m_EQ_gender": 1
}

// 3. 查询在读状态的学生
POST /biz/student/page
Content-Type: application/json

{
  "m_EQ_status": 1
}

// 4. 组合查询：姓张且性别为男
POST /biz/student/page
Content-Type: application/json

{
  "m_LK_name": "张",
  "m_EQ_gender": 1
}

// 5. 复杂查询：状态为在读或毕业，并分页
POST /biz/student/page
Content-Type: application/json

{
  "m_IN_status": "1,2",
  "pageNum": 1,
  "pageSize": 10
}
```

**7.4 多表关联查询**

对于有关联表的查询，使用 `m_{表别名}_{操作符}_{字段名}` 格式：

**格式说明**：
- `m_{操作符}_{字段名}` - 主表查询（3段式）
- `m_{表别名}_{操作符}_{字段名}` - 关联表查询（4段式）

**表别名**：
- 由 Mapper XML 中的 LEFT JOIN 别名决定
- 常见别名：`b`、`c`、`d` 等单个字母

**示例 - 用户表关联角色、部门查询**：

参考 `sys_user` 表的关联查询方式：

```json
// 查询用户列表，关联角色和部门

// 1. 查询姓名包含"张"的用户
POST /sys/user/page
Content-Type: application/json

{
  "m_LIKE_name": "张"
}

// 2. 查询指定部门的用户
POST /sys/user/page
Content-Type: application/json

{
  "m_EQ_deptId": "1704792169135079426"
}

// 3. 查询指定角色的用户（通过中间表关联）
POST /sys/user/page
Content-Type: application/json

{
  "m_EQ_roleId": "1735191814393401346"
}

// 4. 组合查询：姓名包含"张"且属于指定部门
POST /sys/user/page
Content-Type: application/json

{
  "m_LIKE_name": "张",
  "m_EQ_deptId": "1704792169135079426"
}

// 5. 复杂查询：指定角色、部门，并分页
POST /sys/user/page
Content-Type: application/json

{
  "m_EQ_roleId": "1735191814393401346",
  "m_EQ_deptId": "1704792169135079426",
  "pageNum": 1,
  "pageSize": 10
}
```

**示例 - 学生表关联班级查询**：

```json
// 假设 Student 表 LEFT JOIN Class 表（别名 b）

// 1. 查询班级名称包含"计算机"的学生
POST /biz/student/page
Content-Type: application/json

{
  "m_b_LIKE_name": "计算机"
}

// 2. 查询指定班级ID的学生
POST /biz/student/page
Content-Type: application/json

{
  "m_EQ_classId": "123456"
}

// 3. 组合查询：班级名称包含"计算机"且状态为在读
POST /biz/student/page
Content-Type: application/json

{
  "m_b_LIKE_name": "计算机",
  "m_EQ_status": 1
}
```

**7.5 特殊业务参数**

仅在以下情况下需要在 `*PageParam` 中添加属性：
- 业务逻辑相关的特殊参数（如 `UserPageParam.onlyCommonAdmin`）
- 需要自定义查询逻辑的字段
- 需要 `IN` 查询但字段名不符合通用规范的场景

**7.6 前端对接建议**

将此规范提供给前端团队，作为通用查询能力的标准文档。前端可以：
- 基于此规范封装统一的查询组件
- 在 API 文档工具（如 Swagger/Apifox）中查看接口说明
- 无需等待后端逐个定义查询参数

## 常见问题排查

### 问题 1：缺少必要的命令行参数

**现象**：执行时提示 `错误: 缺少必要的参数`。

**原因**：`-url`、`-user`、`-pass`、`-module`、`-tables` 是必填参数。

**解决**：确保所有必填参数都已传入，参考步骤 3 的完整示例。

### 问题 2：文件已存在，生成器跳过

**现象**：日志中出现 `文件[XXX.java]已存在，且未开启文件覆盖配置`。

**原因**：对应类型的文件未在 `-override` 参数中指定。

**解决**：在 `-override` 参数中添加需要覆盖的文件类型，如 `-override entity,mapper,service,controller,param,pageParam,vo`。

### 问题 3：找不到 java 或 mvn 命令

**现象**：执行时提示 `java: command not found` 或 `mvn: command not found`。

**原因**：IDEA 终端默认不继承系统 PATH 环境变量。

**解决**：
1. 在桌面 Git Bash 中执行 `which java` / `which mvn` 确认路径
2. 或查看 `.idea/workspace.xml` 中的 `customMavenHome` 获取 Maven 路径
3. 使用 `export JAVA_HOME` / `export PATH` 临时配置后执行

## 代码模板

### 1. Entity

```java
package com.mldong.modules.{module}.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Getter;
import lombok.Setter;

import java.io.Serializable;
import java.util.Date;

/**
 * <p>
 * {table.comment} 实体类
 * </p>
 */
@Getter
@Setter
@TableName("{table_name}")
@ApiModel(value = "{Entity}对象", description = "{table.comment}")
public class {Entity} implements Serializable {
    private static final long serialVersionUID = 1L;

    @ApiModelProperty("主键")
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    // TODO: 根据表字段补充

    @ApiModelProperty("创建时间")
    @JsonFormat(timezone = "GMT+8", pattern = "yyyy-MM-dd HH:mm:ss")
    private Date createTime;

    @ApiModelProperty("更新时间")
    @JsonFormat(timezone = "GMT+8", pattern = "yyyy-MM-dd HH:mm:ss")
    private Date updateTime;

    @ApiModelProperty("是否删除")
    @TableLogic
    private String isDeleted;
}
```

### 2. Param

```java
package com.mldong.modules.{module}.dto;

import com.mldong.validation.Groups;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Getter;
import lombok.Setter;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import java.io.Serializable;

/**
 * <p>
 * {table.comment} 参数
 * </p>
 */
@Getter
@Setter
@ApiModel(value = "{Entity}Param对象", description = "{table.comment}")
public class {Entity}Param implements Serializable {
    private static final long serialVersionUID = 1L;

    @ApiModelProperty("主键")
    @NotNull(message = "id不能为空", groups = {Groups.Update.class})
    private Long id;

    // TODO: 根据表字段补充，非空字段加 @NotBlank/@NotNull
}
```

### 3. PageParam

```java
package com.mldong.modules.{module}.dto;

import com.mldong.base.PageParam;
import com.mldong.modules.{module}.entity.{Entity};
import io.swagger.annotations.ApiModel;
import lombok.Data;

@ApiModel
@Data
public class {Entity}PageParam extends PageParam<{Entity}> {
}
```

### 4. VO

```java
package com.mldong.modules.{module}.vo;

import com.mldong.modules.{module}.entity.{Entity};
import io.swagger.annotations.ApiModel;
import lombok.Data;

/**
 * <p>
 * {table.comment} 视图对象
 * </p>
 */
@Data
@ApiModel(value = "{Entity}VO对象", description = "{table.comment}VO")
public class {Entity}VO extends {Entity} {
}
```

### 5. Mapper

```java
package com.mldong.modules.{module}.mapper;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Constants;
import com.mldong.modules.{module}.entity.{Entity};
import com.mldong.modules.{module}.vo.{Entity}VO;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * <p>
 * {table.comment} Mapper 接口
 * </p>
 */
@Mapper
public interface {Entity}Mapper extends BaseMapper<{Entity}> {
    List<{Entity}VO> selectCustom(IPage<{Entity}VO> page, @Param(Constants.WRAPPER) Wrapper<{Entity}> wrapper);
    {Entity}VO findById(@Param("id") Long id);
}
```

### 6. Service

```java
package com.mldong.modules.{module}.service;

import com.mldong.base.CommonPage;
import com.mldong.modules.{module}.dto.{Entity}PageParam;
import com.mldong.modules.{module}.dto.{Entity}Param;
import com.mldong.modules.{module}.entity.{Entity};
import com.mldong.modules.{module}.vo.{Entity}VO;
import com.baomidou.mybatisplus.extension.service.IService;

/**
 * <p>
 * {table.comment} 服务类
 * </p>
 */
public interface {Entity}Service extends IService<{Entity}> {
    boolean save({Entity}Param param);
    boolean update({Entity}Param param);
    CommonPage<{Entity}VO> page({Entity}PageParam param);
    {Entity}VO findById(Long id);
}
```

### 7. ServiceImpl

```java
package com.mldong.modules.{module}.service.impl;

import cn.hutool.core.bean.BeanUtil;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.mldong.base.CommonPage;
import com.mldong.base.YesNoEnum;
import com.mldong.modules.{module}.dto.{Entity}PageParam;
import com.mldong.modules.{module}.dto.{Entity}Param;
import com.mldong.modules.{module}.entity.{Entity};
import com.mldong.modules.{module}.mapper.{Entity}Mapper;
import com.mldong.modules.{module}.service.{Entity}Service;
import com.mldong.modules.{module}.vo.{Entity}VO;
import com.mldong.util.LowCodeServiceUtil;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * <p>
 * {table.comment} 服务实现类
 * </p>
 */
@Service
public class {Entity}ServiceImpl extends ServiceImpl<{Entity}Mapper, {Entity}> implements {Entity}Service {

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean save({Entity}Param param) {
        param.setId(null);
        {Entity} entity = new {Entity}();
        BeanUtil.copyProperties(param, entity);
        return super.save(entity);
    }

    @Override
    public boolean update({Entity}Param param) {
        {Entity} entity = new {Entity}();
        BeanUtil.copyProperties(param, entity);
        return LowCodeServiceUtil.updateById(baseMapper, entity, {Entity}Param.class);
    }

    @Override
    public CommonPage<{Entity}VO> page({Entity}PageParam param) {
        IPage<{Entity}VO> page = param.buildMpPage();
        QueryWrapper queryWrapper = param.buildQueryWrapper();
        queryWrapper.eq("t.is_deleted", YesNoEnum.NO);
        List<{Entity}VO> list = baseMapper.selectCustom(page, queryWrapper);
        page.setRecords(list);
        return CommonPage.toPage(page);
    }

    @Override
    public {Entity}VO findById(Long id) {
        return baseMapper.findById(id);
    }
}
```

### 8. Controller

```java
package com.mldong.modules.{module}.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaMode;
import com.mldong.base.CommonPage;
import com.mldong.base.CommonResult;
import com.mldong.base.IdParam;
import com.mldong.base.IdsParam;
import com.mldong.modules.{module}.dto.{Entity}PageParam;
import com.mldong.modules.{module}.dto.{Entity}Param;
import com.mldong.modules.{module}.service.{Entity}Service;
import com.mldong.modules.{module}.vo.{Entity}VO;
import com.mldong.validation.Groups;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * <p>
 * {table.comment} 前端控制器
 * </p>
 */
@RestController
@Api(tags = "{table.comment}管理")
@RequiredArgsConstructor
public class {Entity}Controller {
    private final {Entity}Service {entityPath}Service;

    @PostMapping("/{module}/{entityPath}/save")
    @ApiOperation(value = "添加{table.comment}")
    @SaCheckPermission("{module}:{entityPath}:save")
    public CommonResult<?> save(@RequestBody @Validated({Groups.Save.class}) {Entity}Param param) {
        {entityPath}Service.save(param);
        return CommonResult.ok();
    }

    @PostMapping("/{module}/{entityPath}/remove")
    @ApiOperation(value = "删除{table.comment}")
    @SaCheckPermission("{module}:{entityPath}:remove")
    public CommonResult<?> remove(@RequestBody IdsParam param) {
        {entityPath}Service.removeBatchByIds(param.getIds());
        return CommonResult.ok();
    }

    @PostMapping("/{module}/{entityPath}/update")
    @ApiOperation(value = "修改{table.comment}")
    @SaCheckPermission("{module}:{entityPath}:update")
    public CommonResult<?> update(@RequestBody @Validated({Groups.Update.class}) {Entity}Param param) {
        {entityPath}Service.update(param);
        return CommonResult.ok();
    }

    @PostMapping("/{module}/{entityPath}/detail")
    @ApiOperation(value = "查询单个{table.comment}")
    @SaCheckPermission(value = {"{module}:{entityPath}:detail", "{module}:{entityPath}:page"}, mode = SaMode.OR)
    public CommonResult<{Entity}VO> detail(@RequestBody IdParam param) {
        return CommonResult.data({entityPath}Service.findById(param.getId()));
    }

    @PostMapping("/{module}/{entityPath}/page")
    @ApiOperation(value = "分页查询{table.comment}列表")
    @SaCheckPermission("{module}:{entityPath}:page")
    public CommonResult<CommonPage<{Entity}VO>> page(@RequestBody {Entity}PageParam param) {
        return CommonResult.data({entityPath}Service.page(param));
    }
}
```

### 9. Mapper XML

```xml
<?xml version="1.0" encoding="UTF-8"?>
<!DOCTYPE mapper PUBLIC "-//mybatis.org//DTD Mapper 3.0//EN" "http://mybatis.org/dtd/mybatis-3-mapper.dtd">
<mapper namespace="com.mldong.modules.{module}.mapper.{Entity}Mapper">

    <select id="selectCustom" resultType="com.mldong.modules.{module}.vo.{Entity}VO">
        select * from {table_name} t ${ew.customSqlSegment}
    </select>

    <select id="findById" resultType="com.mldong.modules.{module}.vo.{Entity}VO">
        select * from {table_name} t where t.id = #{id}
    </select>
</mapper>
```

## 树形结构扩展

当实体为树形结构时（如菜单、部门），需额外添加：

**Entity 添加**：
```java
import com.mldong.tree.INode;
import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.List;
import java.util.ArrayList;

@TableField(exist = false)
@JsonInclude(JsonInclude.Include.NON_EMPTY)
private List<INode> children;

@Override
public List<INode> getChildren() {
    if (children == null) {
        children = new ArrayList<>();
    }
    return children;
}
```

**Service 添加**：
```java
List<{Entity}VO> tree({Entity}PageParam param);
```

**ServiceImpl 添加**：
```java
@Override
public List<{Entity}VO> tree({Entity}PageParam param) {
    QueryWrapper queryWrapper = param.buildQueryWrapper();
    queryWrapper.orderByAsc("sort");
    List<{Entity}> list = this.list(queryWrapper);
    return TreeTool.listToTree(BeanUtil.copyToList(list, {Entity}VO.class), 0L, {Entity}VO.class);
}
```

**Controller 添加**：
```java
@PostMapping("/{module}/{entityPath}/tree")
@ApiOperation(value = "查询{table.comment}树")
@SaCheckPermission("{module}:{entityPath}:tree")
public CommonResult<List<{Entity}VO>> tree(@RequestBody {Entity}PageParam param) {
    return CommonResult.data({entityPath}Service.tree(param));
}
```

## 占位符说明

| 占位符 | 说明 | 示例 |
|--------|------|------|
| `{module}` | 模块名 | `sys`、`biz`、`dev` |
| `{Entity}` | 实体类名（大写驼峰） | `User`、`Role` |
| `{entityPath}` | 实体路径（小写驼峰） | `user`、`role` |
| `{table_name}` | 数据库表名 | `sys_user`、`biz_order` |
| `{table.comment}` | 表注释 | `用户`、`角色` |
