# mldong 项目代码生成规则

## 规则执行说明

### 适用范围
- ✅ **AI 助手手动编写代码时**：必须严格遵守所有规则
- ⚠️ **CodeGenerator 自动生成代码时**：规则文件不会被自动执行，需要 AI 进行后续检查和修正

### CodeGenerator 生成后的合规性检查流程

由于 `CodeGenerator.java` 只读取 `.ftl` 模板文件，不会读取本规则文件，因此需要**两阶段流程**：

**阶段 1：运行 CodeGenerator 生成基础代码**
```bash
# AI 执行 CodeGenerator
mvn exec:java -Dexec.mainClass="com.mldong.generator.CodeGenerator" \
  -Dexec.args="-url jdbc:mysql://localhost:3306/mldong -user root -pass 123456 -module biz -tables stu_student -author mldong"
```

**阶段 2：AI 读取规则文件并进行合规性修正**
- ✅ 检查是否错误生成了简单查询接口（规则 1）
- ✅ 检查枚举类是否符合规范（规则 2）
- ✅ 检查 PageParam 是否错误声明了查询字段（规则 3）

### 模板文件与规则的关系

| 规则 | 模板是否支持 | 修正方式 |
|------|------------|----------|
| 规则 1：禁止滥用自定义查询 | ✅ 模板已遵守 | 无需修正 |
| 规则 2：枚举类生成规范 | ❌ 模板不支持 | AI 手动生成枚举类 |
| 规则 3：CRUD 强制规范 | ✅ 模板已遵守 | 无需修正 |

---

## 规则 1：禁止滥用自定义查询接口

### 背景
项目已实现**通用查询规范**，前端可通过约定的参数格式（如 `m_EQ_`、`m_LIKE_` 等）实现灵活查询，**无需后端为每个查询场景单独写接口**。

### 约束
在生成 CRUD 代码时，**禁止**为以下场景创建单独的查询接口：
- ❌ 根据单个字段查询列表（如 `listByClassId`、`listByTeacher`）
- ❌ 根据单个字段查询单个对象（如 `findByStudentNo`、`findByCode`）
- ❌ 简单的字段过滤查询（如 `listByGrade`、`listByStatus`）

### 正确做法
✅ 使用通用查询规范，前端通过 `/xxx/page` 接口传参实现：

```json
// 错误：创建单独接口 POST /biz/student/listByClassId
// 正确：使用通用查询
POST /biz/student/page
{
  "m_EQ_classId": 1
}

// 错误：创建单独接口 POST /biz/student/findByStudentNo
// 正确：使用通用查询
POST /biz/student/page
{
  "m_EQ_studentNo": "2024001"
}

// 错误：创建单独接口 POST /biz/course/listByTeacher
// 正确：使用通用查询
POST /biz/course/page
{
  "m_LIKE_teacher": "张"
}
```

### 允许创建自定义查询接口的场景
仅在以下情况下才允许创建自定义查询接口：
1. **复杂统计查询**：如成绩统计（最高分、最低分、平均分）、数据汇总
2. **多表关联查询**：需要 JOIN 多张表且逻辑复杂
3. **特殊业务逻辑**：涉及权限过滤、数据权限、复杂计算
4. **批量操作**：如批量导入、批量更新状态
5. **树形结构查询**：如菜单树、部门树

### 示例对比

#### ❌ 错误示例（不应生成）
```java
// 禁止：简单的单字段查询
@PostMapping("/biz/student/listByClassId")
public CommonResult<List<StudentVO>> listByClassId(@RequestParam Long classId) {
    // ...
}

@PostMapping("/biz/course/listByTeacher")
public CommonResult<List<CourseVO>> listByTeacher(@RequestParam String teacher) {
    // ...
}
```

#### ✅ 正确示例（允许生成）
```java
// 允许：复杂统计查询
@PostMapping("/biz/score/getCourseScoreStats")
public CommonResult<Map<String, Object>> getCourseScoreStats(@RequestParam Long courseId) {
    // 统计最高分、最低分、平均分
}

// 允许：批量操作
@PostMapping("/biz/student/import")
public CommonResult<?> importStudents(@RequestBody List<StudentParam> students) {
    // 批量导入学生
}

// 允许：树形查询
@PostMapping("/biz/menu/tree")
public CommonResult<List<MenuVO>> tree(@RequestBody MenuPageParam param) {
    // 返回树形结构
}
```

---

## 规则 2：枚举类生成规范

### 触发条件
当表字段注释包含以下特征时，**必须**生成枚举类：
- 包含冒号 `:` 分隔的选项值（如 `性别(1:男,2:女)`）
- 状态类字段（如 `status`、`state`）
- 类型类字段（如 `type`、`category`）

### 命名规范
- **目录位置**：`mldong-core/mldong-{module}-core/src/main/java/com/mldong/modules/{module}/enums/`
- **文件命名**：`{表名短名称}{字段名驼峰}Enum.java`
  - 示例：`stu_student` 的 `gender` 字段 → `StudentGenderEnum.java`
- **@DictEnum key**：`{表全名}_{字段名}`
  - 示例：`@DictEnum(key="stu_student_gender", name="学生性别")`

### 完整模板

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

### 必须包含
- ✅ 实现 `CodedEnum` 接口
- ✅ 添加 `@DictEnum` 注解
- ✅ 使用 `message` 字段（非 `label`）
- ✅ 添加 `@JsonCreator` 和 `@JsonValue` 注解
- ✅ 提供 `forValue()` 静态方法
- ✅ 枚举值使用大写下划线命名（如 `MALE`、`STUDYING`）

### 注意事项
- ❌ `is_deleted` 等通用字段使用系统已有的 `YesNoEnum`，无需重复创建

---

## 规则 3：CRUD 代码生成强制规范

### 必须遵守
1. **全部使用 `@PostMapping`** - 禁止使用 `@GetMapping`、`@DeleteMapping` 等
2. **权限注解** - 所有接口必须添加 `@SaCheckPermission`
3. **分页查询** - PageParam 继承 `PageParam<Entity>`，不声明具体查询字段
4. **更新操作** - 使用 `LowCodeServiceUtil.updateById()` 自动忽略空字段
5. **逻辑删除** - 查询时自动过滤 `is_deleted = NO`
6. **统一返回** - 使用 `CommonResult<?>` 封装返回结果
7. **参数校验** - 使用 `@Validated` + `Groups.Save.class` / `Groups.Update.class`

### 包名规范
- **Entity/DTO/VO**：`mldong-core/mldong-{module}-core/src/main/java/com/mldong/modules/{module}/`
- **Controller**：`mldong-admin/src/main/java/com/mldong/modules/{module}/controller/`
- **模块命名**：
  - `sys` - 系统管理模块
  - `biz` - 业务模块（带 `biz_` 前缀的表）
  - `dev` - 开发工具模块

### 禁止行为
- ❌ 在 PageParam 中声明普通查询字段（如 `private String name;`）
- ❌ 为简单查询创建单独接口
- ❌ 使用 `@GetMapping` 删除数据
- ❌ 手动编写 SQL 实现简单 CRUD
- ❌ 使用 `gencode.setting` 配置文件（AI 生成时使用命令行参数）

---

## 规则 5：数据库建表规范

### 表命名规范
- **业务表**：使用 `biz_` 前缀（如 `biz_student`、`biz_course`）
- **中间表**：使用 `r_` 前缀或注释中包含 `r_`（如 `r_user_role`）
- **树型表**：由 `id`、`name`、`parent_id` 字段构成（无前缀要求）

### 主表字段（必须包含）
所有表必须包含以下字段：

```sql
`id` bigint(20) NOT NULL COMMENT '主键ID',
`create_time` datetime DEFAULT NULL COMMENT '创建时间',
`creator` bigint(20) DEFAULT NULL COMMENT '创建人',
`update_time` datetime DEFAULT NULL COMMENT '更新时间',
`operator` bigint(20) DEFAULT NULL COMMENT '修改人',
`is_deleted` tinyint(1) NOT NULL DEFAULT '1' COMMENT '是否删除(1:未删除,2:已删除)',
```

### 索引规范
- 主键索引：`PRIMARY KEY (id)`
- 唯一索引：`UNIQUE KEY uk_{表名}_{字段名} ({字段名})`
- 普通索引：`KEY idx_{表名}_{字段名} ({字段名})`

### 字段类型规范
- **ID**：`bigint(20)`
- **状态/类型**：`tinyint(4)` 或 `int(11)`
- **金额**：`decimal(10,2)`
- **文本**：`varchar(255)` 或 `text`
- **时间**：`datetime`
- **布尔**：`tinyint(1)`（1:是, 2:否）

### 注释规范
- 表注释：`COMMENT='表说明'`
- 字段注释：包含选项值时用括号注明（如 `COMMENT='性别(1:男,2:女)'`）

### 引擎和字符集
```sql
ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='表说明';
```

---

## 总结

**核心原则**：优先使用通用查询，仅在必要时创建自定义接口。

**AI 生成代码时的判断流程**：
1. 这个查询能否通过 `m_EQ_`、`m_LIKE_` 等操作符实现？
   - 是 → ❌ 不生成单独接口
   - 否 → 继续判断
2. 是否涉及复杂统计、多表关联、特殊业务逻辑？
   - 是 → ✅ 生成自定义接口
   - 否 → ❌ 不生成单独接口
