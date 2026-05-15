---
name: optimize-schema
description: 智能分析 dev/schema 元数据表之间的关联关系，自动补充 storageType、targetTable、foreignKey 等关联配置。在批量导入表后或需要优化元数据关联配置时使用。
version: ['boot2', 'boot3']
platform: ['qoder', 'cursor', 'trae', 'copilot', 'windsurf']
module: ['sys', 'biz', 'dev', 'wf']
company: ['public', 'private']
jdk: ['8', '17']
priority: medium
---

# Schema 关联优化

## 功能概述

智能分析 dev/schema 元数据表之间的关联关系，自动补充以下配置:
- `storageType`: 4 (ONE2ONE) 或 5 (ONE2MANY)
- `targetTable`: 关联 schema 的 ID
- `foreignKey`: 子表中的外键字段名
- 优化搜索配置、字典配置等

## 使用场景

### 场景 1: 批量导入表后统一优化
```
/optimize-schema
```

### 场景 2: 优化指定模块
```
/optimize-schema biz
```

### 场景 3: 优化指定表
```
/optimize-schema biz_leave,biz_approval
```

## 执行流程

### 步骤 1: 从配置文件获取数据库连接

优先从 `mldong-admin/src/main/resources/application-local.yml` 中解析数据库配置:

```yaml
spring:
  datasource:
    url: jdbc:mysql://${DB_HOST:172.16.31.160}:${DB_PORT:3306}/${DB_NAME:mldong-plus}?...
    username: ${DB_USER:root}
    password: ${DB_PASSWORD:8Eli#gr#AUk}
```

提取实际值:
- `url`: `jdbc:mysql://172.16.31.160:3306/mldong-plus?autoReconnect=true&useUnicode=true&characterEncoding=utf8&zeroDateTimeBehavior=CONVERT_TO_NULL&useSSL=false&serverTimezone=Asia/Shanghai&nullCatalogMeansCurrent=true&allowPublicKeyRetrieval=true`
- `username`: `root`
- `password`: `8Eli#gr#AUk`

### 步骤 2: 查询所有元数据

**使用 JDBC 直连查询** (参考 DdlExecutor 方式,不依赖 Spring Boot):

```bash
# 方式1: 使用 mldong-generator 的 Maven 命令
cd mldong-generator
mvn compile exec:java -Dexec.mainClass="com.mldong.generator.SchemaQueryExecutor" \
  -Dexec.args="-url 'jdbc:mysql://172.16.31.160:3306/mldong-plus?...' -user root -pass '8Eli#gr#AUk'"
```

**或者创建一个新的工具类 `SchemaQueryExecutor.java`**:

```java
package com.mldong.generator;

import java.sql.*;

/**
 * Schema 元数据查询工具
 * 查询 dev_schema 和 dev_schema_field 表的所有数据
 */
public class SchemaQueryExecutor {
    public static void main(String[] args) throws Exception {
        // 解析命令行参数 (参考 DdlExecutor)
        String url = parseArg(args, "-url");
        String user = parseArg(args, "-user");
        String pass = parseArg(args, "-pass");
        
        // JDBC 连接
        Class.forName("com.mysql.cj.jdbc.Driver");
        try (Connection conn = DriverManager.getConnection(url, user, pass)) {
            String sql = "SELECT s.id AS schema_id, s.table_name, s.table_remark, " +
                        "s.module_name, sf.id AS field_id, sf.field_name, " +
                        "sf.field_camel_name, sf.data_type, sf.field_size, " +
                        "sf.component, sf.variable, sf.is_primary " +
                        "FROM dev_schema s " +
                        "LEFT JOIN dev_schema_field sf ON s.id = sf.schema_id AND sf.is_deleted = 0 " +
                        "WHERE s.is_deleted = 0 " +
                        "ORDER BY s.table_name, sf.sort";
            
            try (Statement stmt = conn.createStatement();
                 ResultSet rs = stmt.executeQuery(sql)) {
                
                // 输出 JSON 格式供 AI 分析
                System.out.println("[");
                boolean first = true;
                while (rs.next()) {
                    if (!first) System.out.println(",");
                    System.out.print("{");
                    System.out.print("\"schema_id\":\"" + rs.getString("schema_id") + "\",");
                    System.out.print("\"table_name\":\"" + rs.getString("table_name") + "\",");
                    // ... 其他字段
                    System.out.print("}");
                    first = false;
                }
                System.out.println("]");
            }
        }
    }
    
    private static String parseArg(String[] args, String key) {
        for (int i = 0; i < args.length - 1; i++) {
            if (args[i].equals(key)) return args[i + 1];
        }
        return null;
    }
}
```

**查询结果示例** (JSON 格式):
```json
[
  {
    "schema_id": "1750042389569511426",
    "table_name": "biz_leave",
    "module_name": "biz",
    "fields": [
      {
        "field_id": "1750042389569511427",
        "field_name": "user_id",
        "data_type": "13",
        "component": "ApiSelect",
        "variable": "{\"ApiSelect_api\":\"/sys/user/select\"}"
      }
    ]
  }
]
```

### 步骤 3: AI 分析关联关系

基于查询结果,AI 分析以下关联:

#### 3.1 用户关联 (sys_user)
**识别规则**:
- 字段名: `user_id`, `create_user`, `update_user`, `approver_id`, `handler_id` 等
- 目标表: `sys_user`
- 配置: `storageType=4`, `targetTable=sys_user的schema_id`, `foreignKey=id`

#### 3.2 部门关联 (sys_dept)
**识别规则**:
- 字段名: `dept_id`, `dept_code` 等
- 目标表: `sys_dept`
- 配置: `storageType=4`, `targetTable=sys_dept的schema_id`, `foreignKey=id`

#### 3.3 业务表关联
**识别规则**:
- 字段名以 `_id` 结尾,如 `leave_id`, `order_id`, `student_id` 等
- 根据前缀匹配目标表 (如 `leave_id` → `biz_leave`)
- 配置: `storageType=4`, `targetTable=目标表的schema_id`, `foreignKey=id`

#### 3.4 字典优化
**识别规则**:
- 字段名包含 `status`, `type`, `flag` 等
- 检查是否已有对应的数据字典枚举类
- 优化 `ApiDict_code` 配置

#### 3.5 搜索优化
**识别规则**:
- 关联字段 → `searchType=IN`
- 文本字段 → `searchType=LIKE`
- 数字/日期字段 → `searchType=EQ`

### 步骤 4: 生成优化 SQL

根据分析结果,生成 UPDATE 语句:

```sql
-- 示例: 优化 user_id 字段
UPDATE dev_schema_field 
SET variable = JSON_SET(
    variable,
    '$.storageType', 4,
    '$.targetTable', '1750042389569511426',
    '$.foreignKey', 'id'
)
WHERE id = '字段ID';
```

### 步骤 5: 输出优化报告

展示优化统计:
```
📊 优化报告
━━━━━━━━━━━━━━━━━━━━━━━━
表: biz_leave
  ✓ user_id → 添加 sys_user 关联 (storageType=4)
  ✓ dept_id → 添加 sys_dept 关联 (storageType=4)  
  ✓ status → 优化字典配置 (ApiDict_code=biz_leave_status)
  ✓ title → 添加搜索配置 (searchType=LIKE)

表: biz_approval
  ✓ leave_id → 添加 biz_leave 关联 (storageType=4)
  ✓ approver_id → 添加 sys_user 关联 (storageType=4)

总计: 6 个字段已优化
```

## 关键规则

### 关联字段推断优先级
1. **系统表优先**: `user_id`, `dept_id` 等常见字段
2. **业务表匹配**: 根据字段前缀匹配表名
3. **模糊匹配**: 字段名包含表名关键词

### storageType 规则
- **4 (ONE2ONE)**: `_id` 结尾的字段,通常是一对一
- **5 (ONE2MANY)**: 需要前端手动配置 (智能推断不处理)

### targetTable 规则
- 必须是目标表的 **schema ID** (如 `1750042389569511426`)
- 通过查询 `dev_schema` 表获取

### foreignKey 规则
- 通常是目标表的主键 `id`
- 对于多对多关联,可能是其他字段

## 注意事项

1. **仅优化,不破坏**: 只补充缺失的配置,不覆盖已有配置
2. **可逆操作**: 生成优化 SQL 前先备份
3. **人工确认**: 输出优化报告,用户确认后执行
4. **性能优先**: 直接 SQL 查询,不依赖 Spring 容器

## 技术实现要点

### JDBC 直连方式
参考 `DdlExecutor.java` 的实现:
```java
Class.forName("com.mysql.cj.jdbc.Driver");
try (Connection conn = DriverManager.getConnection(url, user, pass)) {
    // 执行查询
}
```

### Maven 命令执行
```bash
cd mldong-generator
mvn compile exec:java -Dexec.mainClass="com.mldong.generator.SchemaQueryExecutor" \
  -Dexec.args="-url 'jdbc:mysql://...' -user root -pass 'xxx'"
```

### JSON 字段更新
MySQL 5.7+ 支持 JSON 函数:
```sql
UPDATE dev_schema_field 
SET variable = JSON_SET(variable, '$.storageType', 4)
WHERE id = 'xxx';
```

### 变量解析
`variable` 字段存储的是 JSON 字符串,需要:
1. 解析现有 JSON
2. 合并新配置
3. 更新回数据库
