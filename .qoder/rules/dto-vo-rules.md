---
trigger: glob
glob: "**/dto/*.java,**/vo/*.java,**/entity/*.java"
---
# DTO/VO 层设计规范

## 版本差异说明

### Swagger 注解（重要）

**Boot2（SpringBoot 2.7.18）- 使用 Swagger2**：
```java
import io.swagger.annotations.ApiModel;        // Boot2: Swagger2 | Boot3: 自动替换为 @Schema
import io.swagger.annotations.ApiModelProperty; // Boot2: Swagger2 | Boot3: 自动替换为 @Schema

@ApiModel(value = "UserParam对象", description = "用户")  // Boot2: @ApiModel | Boot3: @Schema
public class UserParam {
    @ApiModelProperty("用户名")  // Boot2: @ApiModelProperty | Boot3: @Schema
    private String userName;
}
```

**Boot3（SpringBoot 3.2.5）- 使用 SpringDoc**：
```java
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "用户")
public class UserParam {
    @Schema(description = "用户名")
    private String userName;
}
```

**注解对照表**：
| 功能 | Boot2 (Swagger2) | Boot3 (SpringDoc) |
|------|------------------|-------------------|
| 类级别 | `@ApiModel(value = "xxx", description = "yyy")` | `@Schema(description = "yyy")` |
| 字段级别 | `@ApiModelProperty("xxx")` | `@Schema(description = "xxx")` |
| 必填 | `@ApiModelProperty(required = true)` | `@Schema(requiredMode = RequiredMode.REQUIRED)` |

**构建脚本会自动处理此差异**，在维护规则时：
- ✅ 使用 Boot2 的 Swagger2 注解作为源格式
- ✅ 构建脚本会自动转换为 Boot3 的 SpringDoc 注解
- ❌ 不要混用两个版本的注解

## 适用范围
本规则适用于 `mldong-core/mldong-{module}-core/src/main/java/com/mldong/modules/{module}/dto/` 和 `vo/` 下的所有 DTO 和 VO 类。

## 分层架构

```
Controller 层
    ↓
DTO（Param / PageParam）  ← 入参
    ↓
Service 层
    ↓
Entity（实体）
    ↓
Mapper 层
    ↓
VO（视图对象）  ← 出参
    ↓
Controller 层
```

## 包结构规范

```
com.mldong.modules.{module}/
├── dto/           # 入参对象
│   ├── {Entity}Param.java         # 增删改参数
│   └── {Entity}PageParam.java     # 分页查询参数
├── entity/        # 数据库实体（代码生成）
├── vo/            # 出参对象
│   └── {Entity}VO.java            # 视图对象
└── enums/         # 枚举类
```

## Param 设计规范

### 标准 Param

用于新增和修改操作的参数对象。

```java
package com.mldong.modules.{module}.dto;

import com.mldong.validation.Groups;
import io.swagger.annotations.ApiModel;        // Boot2: Swagger2 | Boot3: 自动替换为 @Schema
import io.swagger.annotations.ApiModelProperty; // Boot2: Swagger2 | Boot3: 自动替换为 @Schema
import lombok.Getter;
import lombok.Setter;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import java.io.Serializable;

/**
 * <p>
 * {表注释} 参数
 * </p>
 *
 * @author {author}
 * @since {date}
 */
@Getter
@Setter
@ApiModel(value = "{Entity}Param对象", description = "{表注释}")  // Boot2: @ApiModel | Boot3: @Schema
public class {Entity}Param implements Serializable {
    private static final long serialVersionUID = 1L;

    @ApiModelProperty("主键")  // Boot2: @ApiModelProperty | Boot3: @Schema
    @NotNull(message = "id不能为空", groups = {Groups.Update.class})
    private Long id;

    @ApiModelProperty("字段注释")
    @NotBlank(message = "字段名不能为空", groups = {Groups.Save.class, Groups.Update.class})
    private String fieldName;

    // 其他业务字段...
}
```

### 强制规则

#### 1. 不包含系统默认字段

**❌ 禁止包含以下字段**（由系统自动填充）：
- `createTime` - 创建时间
- `createUser` - 创建人
- `updateTime` - 更新时间
- `updateUser` - 修改人
- `isDeleted` - 删除标记

```java
// ❌ 错误：Param 包含系统字段
public class UserParam implements Serializable {
    private Long id;
    private String userName;
    private Date createTime;      // ❌ 不应该有
    private Long createUser;      // ❌ 不应该有
    private Date updateTime;      // ❌ 不应该有
    private Long updateUser;      // ❌ 不应该有
    private Integer isDeleted;    // ❌ 不应该有
}

// ✅ 正确：仅包含业务字段
public class UserParam implements Serializable {
    private Long id;
    private String userName;
    private String realName;
    private Long deptId;
}
```

#### 2. 使用分组校验

```java
// ID 字段：更新时必填，保存时不填
@ApiModelProperty("主键")
@NotNull(message = "id不能为空", groups = {Groups.Update.class})
private Long id;

// 业务字段：保存和更新时都必填
@ApiModelProperty("用户名")
@NotBlank(message = "用户名不能为空", groups = {Groups.Save.class, Groups.Update.class})
private String userName;

// 可选字段：不添加校验注解
@ApiModelProperty("备注")
private String remark;
```

#### 3. 自定义校验分组

当标准分组不满足需求时，可以定义内部接口：

```java
@Getter
@Setter
@ApiModel(value = "UserParam对象", description = "用户")  // Boot2: @ApiModel | Boot3: @Schema
public class UserParam implements Serializable {
    
    /**
     * 修改个人信息分组
     */
    public interface ValidInfo {}
    
    /**
     * 修改密码分组
     */
    public interface UpdatePwd {}
    
    /**
     * 修改头像分组
     */
    public interface ValidAvatar {}
    
    @ApiModelProperty("主键")  // Boot2: @ApiModelProperty | Boot3: @Schema
    @NotNull(message = "id不能为空", groups = {Groups.Update.class, ValidInfo.class, UpdatePwd.class})
    private Long id;
    
    @ApiModelProperty("用户名")  // Boot2: @ApiModelProperty | Boot3: @Schema
    @NotBlank(message = "用户名不能为空", groups = {Groups.Save.class, Groups.Update.class})
    private String userName;
    
    @ApiModelProperty("旧密码")
    @NotBlank(message = "旧密码不能为空", groups = {UpdatePwd.class})
    private String oldPassword;
    
    @ApiModelProperty("新密码")
    @NotBlank(message = "新密码不能为空", groups = {UpdatePwd.class})
    private String newPassword;
    
    @ApiModelProperty("头像")
    @NotBlank(message = "头像不能为空", groups = {ValidAvatar.class})
    private String avatar;
}
```

## PageParam 设计规范

### 标准 PageParam

用于分页查询的参数对象。

```java
package com.mldong.modules.{module}.dto;

import com.mldong.base.PageParam;
import com.mldong.modules.{module}.entity.{Entity};
import io.swagger.annotations.ApiModel;
import lombok.Data;

/**
 * <p>
 * {表注释} 分页查询参数
 * </p>
 *
 * @author {author}
 * @since {date}
 */
@ApiModel
@Data
public class {Entity}PageParam extends PageParam<{Entity}> {
    // ⚠️ 通常不需要声明具体查询字段
    // 使用通用查询操作符：m_EQ_、m_LIKE_、m_GT_ 等
}
```

### 强制规则

#### 1. 继承 PageParam<Entity>

```java
// ✅ 正确：继承 PageParam<Entity>
public class UserPageParam extends PageParam<User> {
}

// ❌ 错误：不继承或继承其他类
public class UserPageParam {
    private Integer pageNum;
    private Integer pageSize;
}
```

#### 2. 不声明普通查询字段

**❌ 禁止在 PageParam 中声明普通查询字段**，原因：
- 项目已实现通用查询规范
- 前端通过 `m_EQ_`、`m_LIKE_` 等操作符传参
- 避免冗余代码，降低维护成本

```java
// ❌ 错误：声明普通查询字段
public class UserPageParam extends PageParam<User> {
    @ApiModelProperty("用户名")  // Boot2: @ApiModelProperty | Boot3: @Schema
    private String userName;
    
    @ApiModelProperty("部门ID")
    private Long deptId;
    
    @ApiModelProperty("状态")
    private Integer status;
}

// ✅ 正确：不声明查询字段，使用通用查询操作符
public class UserPageParam extends PageParam<User> {
    // 不需要声明 userName、deptId、status 等字段
    // 前端传参示例：
    // {
    //   "m_EQ_deptId": 123,
    //   "m_LIKE_userName": "张",
    //   "m_EQ_status": 1,
    //   "pageNum": 1,
    //   "pageSize": 10
    // }
}
```

#### 3. 仅在特殊场景声明字段

**✅ 允许声明的场景**：
- 业务逻辑相关的特殊参数
- 需要自定义查询逻辑的字段
- 需要 IN 查询但字段名不符合通用规范的场景

```java
// ✅ 正确：特殊业务参数
public class UserPageParam extends PageParam<User> {
    
    @ApiModelProperty("是否仅查询普通管理员")
    private YesNoEnum onlyCommonAdmin;
    
    @ApiModelProperty("用户ID列表（包含）")
    private List<Long> inUserIdList;
    
    @ApiModelProperty("用户ID列表（排除）")
    private List<Long> notInUserIdList;
    
    @ApiModelProperty("关键字搜索")
    private String keywords;
}
```

### 通用查询操作符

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
- `m_IN_` 和 `m_NIN_` 的值使用逗号分隔的字符串，如 `"1,2,3"`
- `m_BT_` 的值使用数组格式，如 `["2024-01-01", "2024-12-31"]`

### 多表关联查询

对于有关联表的查询，使用 `m_{表别名}_{操作符}_{字段名}` 格式：

```json
// 查询用户列表，关联角色和部门
{
  "m_LIKE_name": "张",           // 主表字段
  "m_EQ_deptId": "123",          // 主表字段
  "m_EQ_roleId": "456",          // 关联表字段
  "pageNum": 1,
  "pageSize": 10
}
```

## VO 设计规范

### 标准 VO

用于接口返回的视图对象。

```java
package com.mldong.modules.{module}.vo;

import com.mldong.modules.{module}.entity.{Entity};
import io.swagger.annotations.ApiModel;        // Boot2: Swagger2 | Boot3: 自动替换为 @Schema
import lombok.Data;

/**
 * <p>
 * {表注释} 视图对象
 * </p>
 *
 * @author {author}
 * @since {date}
 */
@Data
@ApiModel(value = "{Entity}VO对象", description = "{表注释}VO")  // Boot2: @ApiModel | Boot3: @Schema
public class {Entity}VO extends {Entity} {
    // 可扩展字段（如关联查询的字段）
}
```

### 强制规则

#### 1. 继承 Entity

```java
// ✅ 正确：VO 继承 Entity
public class UserVO extends User {
    // 扩展字段
    private String deptName;
    private String roleName;
}

// ❌ 错误：VO 不继承 Entity
public class UserVO {
    private Long id;
    private String userName;
    // 重复声明 Entity 的所有字段...
}
```

#### 2. 仅声明扩展字段

VO 只需声明 Entity 中不存在的扩展字段（如关联查询的字段）：

```java
// ✅ 正确：仅声明扩展字段
public class UserVO extends User {
    
    @ApiModelProperty("部门名称")  // Boot2: @ApiModelProperty | Boot3: @Schema
    private String deptName;
    
    @ApiModelProperty("部门编码")
    private String deptCode;
    
    @ApiModelProperty("角色ID列表（逗号分隔）")  // Boot2: @ApiModelProperty | Boot3: @Schema
    private String roleIds;
    
    @ApiModelProperty("角色名称列表（逗号分隔）")
    private String roleNames;
}

// ❌ 错误：重复声明 Entity 的字段
public class UserVO extends User {
    private Long id;              // ❌ Entity 已有
    private String userName;      // ❌ Entity 已有
    private String realName;      // ❌ Entity 已有
    private String deptName;      // ✅ 扩展字段
}
```

#### 3. 树形结构 VO

树形结构的 VO 需要添加 children 字段：

```java
@Data
@ApiModel(value = "DeptVO对象", description = "部门VO")  // Boot2: @ApiModel | Boot3: @Schema
public class DeptVO extends Dept {
    
    @TableField(exist = false)
    @JsonInclude(JsonInclude.Include.NON_EMPTY)
    @ApiModelProperty("子节点")
    private List<INode> children;
    
    @Override
    public List<INode> getChildren() {
        if (children == null) {
            children = new ArrayList<>();
        }
        return children;
    }
}
```

**关键点**：
- 添加 `@TableField(exist = false)` 标注非数据库字段
- 添加 `@JsonInclude(JsonInclude.Include.NON_EMPTY)` 空集合不序列化
- 实现 `INode` 接口的 `getChildren()` 方法
- 在 `getChildren()` 中初始化 children 为空列表

## 字段校验注解规范

### 常用校验注解

| 注解 | 适用类型 | 说明 | 示例 |
|------|---------|------|------|
| `@NotNull` | 任意对象 | 不能为 null | `@NotNull(message = "id不能为空")` |
| `@NotBlank` | String | 不能为 null 且 trimmed 长度 > 0 | `@NotBlank(message = "用户名不能为空")` |
| `@NotEmpty` | 集合/数组 | 不能为 null 且 size > 0 | `@NotEmpty(message = "ID列表不能为空")` |
| `@Size` | String/集合 | 长度限制 | `@Size(min = 6, max = 20, message = "密码长度为6-20位")` |
| `@Email` | String | 邮箱格式 | `@Email(message = "邮箱格式不正确")` |
| `@Pattern` | String | 正则表达式 | `@Pattern(regexp = "^1[3-9]\\d{9}$", message = "手机号格式不正确")` |
| `@Min` | 数值 | 最小值 | `@Min(value = 0, message = "年龄不能小于0")` |
| `@Max` | 数值 | 最大值 | `@Max(value = 150, message = "年龄不能大于150")` |

### 校验注解示例

```java
@Getter
@Setter
@ApiModel(value = "UserParam对象", description = "用户")  // Boot2: @ApiModel | Boot3: @Schema
public class UserParam implements Serializable {
    
    @ApiModelProperty("主键")  // Boot2: @ApiModelProperty | Boot3: @Schema
    @NotNull(message = "id不能为空", groups = {Groups.Update.class})
    private Long id;
    
    @ApiModelProperty("用户名")  // Boot2: @ApiModelProperty | Boot3: @Schema
    @NotBlank(message = "用户名不能为空", groups = {Groups.Save.class, Groups.Update.class})
    @Size(min = 4, max = 20, message = "用户名长度为4-20位", groups = {Groups.Save.class, Groups.Update.class})
    @Pattern(regexp = "^[a-zA-Z0-9_]+$", message = "用户名只能包含字母、数字和下划线", groups = {Groups.Save.class, Groups.Update.class})
    private String userName;
    
    @ApiModelProperty("真实姓名")
    @NotBlank(message = "真实姓名不能为空", groups = {Groups.Save.class, Groups.Update.class})
    @Size(max = 50, message = "真实姓名长度不能超过50位", groups = {Groups.Save.class, Groups.Update.class})
    private String realName;
    
    @ApiModelProperty("邮箱")
    @Email(message = "邮箱格式不正确", groups = {Groups.Save.class, Groups.Update.class})
    private String email;
    
    @ApiModelProperty("手机号")
    @Pattern(regexp = "^1[3-9]\\d{9}$", message = "手机号格式不正确", groups = {Groups.Save.class, Groups.Update.class})
    private String phone;
    
    @ApiModelProperty("年龄")
    @Min(value = 0, message = "年龄不能小于0", groups = {Groups.Save.class, Groups.Update.class})
    @Max(value = 150, message = "年龄不能大于150", groups = {Groups.Save.class, Groups.Update.class})
    private Integer age;
    
    @ApiModelProperty("角色ID列表")
    @NotEmpty(message = "角色不能为空", groups = {Groups.Save.class})
    private List<Long> roleIdList;
}
```

## 注释规范

### 类注释

```java
/**
 * <p>
 * {表注释} 参数
 * </p>
 *
 * @author {author}
 * @since {date}
 */
```

### 字段注释

使用 `@ApiModelProperty` 注解：

```java
@ApiModelProperty("用户名")
private String userName;

@ApiModelProperty("状态(1:启用,2:禁用)")
private Integer status;
```

## 命名规范

### Param 命名

| 类型 | 命名规则 | 示例 |
|------|---------|------|
| 增删改参数 | `{Entity}Param` | `UserParam`、`RoleParam` |
| 分页查询参数 | `{Entity}PageParam` | `UserPageParam`、`RolePageParam` |

### VO 命名

| 类型 | 命名规则 | 示例 |
|------|---------|------|
| 视图对象 | `{Entity}VO` | `UserVO`、`RoleVO` |
| 树形视图 | `{Entity}TreeVO` | `DeptTreeVO`、`MenuTreeVO` |
| 详情视图 | `{Entity}DetailVO` | `OrderDetailVO` |

### 校验分组命名

| 场景 | 命名规则 | 示例 |
|------|---------|------|
| 保存 | `Groups.Save.class` | 系统内置 |
| 更新 | `Groups.Update.class` | 系统内置 |
| 自定义 | `{Entity}Param.{场景}` | `UserParam.ValidInfo.class` |

## 检查清单

### Param 检查
- [ ] 实现 `Serializable` 接口
- [ ] 添加 `private static final long serialVersionUID = 1L`
- [ ] 添加 `@Getter` 和 `@Setter` 注解
- [ ] 添加 `@ApiModel` 注解
- [ ] 不包含系统默认字段（createTime、createUser 等）
- [ ] ID 字段使用 `Groups.Update.class` 校验
- [ ] 必填字段添加 `@NotNull` 或 `@NotBlank` 校验
- [ ] 使用分组校验（`groups` 属性）
- [ ] 字段添加 `@ApiModelProperty` 注释

### PageParam 检查
- [ ] 继承 `PageParam<Entity>`
- [ ] 添加 `@Data` 注解
- [ ] 添加 `@ApiModel` 注解
- [ ] 不声明普通查询字段
- [ ] 仅在特殊场景声明业务参数

### VO 检查
- [ ] 继承对应的 Entity
- [ ] 添加 `@Data` 注解
- [ ] 添加 `@ApiModel` 注解
- [ ] 仅声明扩展字段（不重复 Entity 字段）
- [ ] 树形 VO 实现 `INode` 接口
- [ ] 树形 VO 的 children 字段添加 `@JsonInclude(JsonInclude.Include.NON_EMPTY)`
- [ ] 扩展字段添加 `@ApiModelProperty` 注释

## 总结

DTO/VO 层的核心职责：
1. **Param** - 定义接口入参结构，包含校验规则
2. **PageParam** - 定义分页查询参数，支持通用查询操作符
3. **VO** - 定义接口出参结构，扩展 Entity 字段

**关键原则**：
- Param 不包含系统字段，使用分组校验
- PageParam 不声明普通查询字段，使用通用查询操作符
- VO 继承 Entity，仅声明扩展字段
- 所有字段添加清晰的注释说明
