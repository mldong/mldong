---
trigger: glob
glob: "**/mapper/*.java,**/mapper/mapping/*.xml"
---
# Mapper 层开发规范

## 适用范围
本规则适用于 `mldong-core/mldong-{module}-core/src/main/java/com/mldong/modules/{module}/mapper/` 下的所有 Mapper 接口和 XML 文件。

## 架构设计

### 继承关系
```java
public interface {Entity}Mapper extends BaseMapper<{Entity}> {
    // 自定义方法
}
```

- 继承 MyBatis-Plus 的 `BaseMapper<Entity>`
- 获得内置的 CRUD 方法（insert、deleteById、selectById 等）

## Mapper 接口规范

### 标准 Mapper 接口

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
 * {表注释} Mapper 接口
 * </p>
 *
 * @author {author}
 * @since {date}
 */
@Mapper
public interface {Entity}Mapper extends BaseMapper<{Entity}> {
    
    /**
     * 自定义分页查询
     * @param page 分页对象
     * @param wrapper 查询条件
     * @return 结果列表
     */
    List<{Entity}VO> selectCustom(IPage<{Entity}VO> page, @Param(Constants.WRAPPER) Wrapper<{Entity}> wrapper);
    
    /**
     * 根据ID查询详情
     * @param id 主键ID
     * @return 详情对象
     */
    {Entity}VO findById(@Param("id") Long id);
}
```

### 强制规则

#### 1. 必须包含的标准方法

所有业务模块的 Mapper 必须包含以下两个方法：

```java
// 1. 自定义分页查询（支持通用查询操作符）
List<{Entity}VO> selectCustom(IPage<{Entity}VO> page, @Param(Constants.WRAPPER) Wrapper<{Entity}> wrapper);

// 2. 根据ID查询详情
{Entity}VO findById(@Param("id") Long id);
```

#### 2. 方法命名规范

| 操作类型 | 命名规则 | 示例 |
|---------|---------|------|
| 分页查询 | `selectCustom` | 固定方法名，不要修改 |
| 详情查询 | `findById` | 固定方法名，不要修改 |
| 统计查询 | `countBy{条件}` | `countByStatus`、`countByDeptId` |
| 列表查询 | `listBy{条件}` | `listByRoleId`、`listByParentId` |
| 批量查询 | `batch{操作}` | `batchUpdateStatus` |

#### 3. 参数注解规范

```java
// ✅ 正确：使用 @Param 注解
{Entity}VO findById(@Param("id") Long id);

List<{Entity}> listByStatus(@Param("status") Integer status);

// ❌ 错误：缺少 @Param 注解（多参数时必须）
{Entity}VO findById(Long id);

// ✅ 正确：单参数可以不加 @Param（但建议统一加上）
int countByStatus(Integer status);
```

### 自定义查询方法示例

#### 1. 统计查询

```java
/**
 * 统计指定状态的数量
 * @param status 状态
 * @return 数量
 */
int countByStatus(@Param("status") Integer status);
```

对应的 XML：
```xml
<select id="countByStatus" resultType="int">
    SELECT COUNT(*) FROM {table_name} 
    WHERE status = #{status} AND is_deleted = 1
</select>
```

#### 2. 列表查询

```java
/**
 * 根据角色ID查询用户列表
 * @param roleId 角色ID
 * @return 用户列表
 */
List<UserVO> listByRoleId(@Param("roleId") Long roleId);
```

对应的 XML：
```xml
<select id="listByRoleId" resultType="com.mldong.modules.sys.vo.UserVO">
    SELECT t.* FROM sys_user t
    INNER JOIN sys_user_role ur ON t.id = ur.user_id
    WHERE ur.role_id = #{roleId} AND t.is_deleted = 1
</select>
```

#### 3. 批量更新

```java
/**
 * 批量更新状态
 * @param ids ID列表
 * @param status 新状态
 * @return 更新数量
 */
int batchUpdateStatus(@Param("ids") List<Long> ids, @Param("status") Integer status);
```

对应的 XML：
```xml
<update id="batchUpdateStatus">
    UPDATE {table_name} 
    SET status = #{status}, update_time = NOW()
    WHERE id IN
    <foreach collection="ids" item="id" open="(" separator="," close=")">
        #{id}
    </foreach>
</update>
```

## Mapper XML 规范

### 标准 XML 文件

```xml
<?xml version="1.0" encoding="UTF-8"?>
<!DOCTYPE mapper PUBLIC "-//mybatis.org//DTD Mapper 3.0//EN" "http://mybatis.org/dtd/mybatis-3-mapper.dtd">
<mapper namespace="com.mldong.modules.{module}.mapper.{Entity}Mapper">

    <!-- 自定义分页查询 -->
    <select id="selectCustom" resultType="com.mldong.modules.{module}.vo.{Entity}VO">
        SELECT * FROM {table_name} t ${ew.customSqlSegment}
    </select>
    
    <!-- 根据ID查询详情 -->
    <select id="findById" resultType="com.mldong.modules.{module}.vo.{Entity}VO">
        SELECT * FROM {table_name} t WHERE t.id = #{id}
    </select>

</mapper>
```

### 文件位置

```
mldong-core/mldong-{module}-core/src/main/java/com/mldong/modules/{module}/mapper/mapping/{Entity}Mapper.xml
```

### 强制规则

#### 1. selectCustom 方法

**固定写法，不要修改**：

```xml
<select id="selectCustom" resultType="com.mldong.modules.{module}.vo.{Entity}VO">
    SELECT * FROM {table_name} t ${ew.customSqlSegment}
</select>
```

**关键点**：
- 使用 `t` 作为表别名
- 使用 `${ew.customSqlSegment}` 接收动态查询条件
- 返回类型为 VO（不是 Entity）
- 不要添加 WHERE 条件（由 Service 层通过 QueryWrapper 构建）

#### 2. findById 方法

**标准写法**：

```xml
<select id="findById" resultType="com.mldong.modules.{module}.vo.{Entity}VO">
    SELECT * FROM {table_name} t WHERE t.id = #{id}
</select>
```

**关键点**：
- 使用 `#{id}` 参数化查询（防止 SQL 注入）
- 返回类型为 VO

#### 3. 多表关联查询

```xml
<select id="selectCustom" resultType="com.mldong.modules.sys.vo.UserVO">
    SELECT 
        t.*,
        d.name AS deptName,
        d.code AS deptCode
    FROM sys_user t
    LEFT JOIN sys_dept d ON t.dept_id = d.id
    ${ew.customSqlSegment}
</select>
```

**关键点**：
- 主表使用 `t` 作为别名
- 关联表使用有意义的别名（如 `d` 表示 dept）
- 字段名冲突时使用 `AS` 指定别名
- 确保 VO 中有对应的扩展字段

## SQL 编写规范

### 1. 表别名规范

```xml
<!-- ✅ 正确：主表使用 t，关联表使用有意义的别名 -->
<select id="selectCustom" resultType="com.mldong.modules.sys.vo.UserVO">
    SELECT t.*, d.name AS deptName
    FROM sys_user t
    LEFT JOIN sys_dept d ON t.dept_id = d.id
    ${ew.customSqlSegment}
</select>

<!-- ❌ 错误：别名不规范 -->
<select id="selectCustom" resultType="com.mldong.modules.sys.vo.UserVO">
    SELECT u.*, d.name AS deptName
    FROM sys_user u
    LEFT JOIN sys_dept d ON u.dept_id = d.id
    ${ew.customSqlSegment}
</select>
```

### 2. 字段选择规范

```xml
<!-- ✅ 正确：明确指定需要的字段 -->
<select id="selectCustom" resultType="com.mldong.modules.sys.vo.UserVO">
    SELECT 
        t.id,
        t.user_name,
        t.real_name,
        t.dept_id,
        d.name AS deptName
    FROM sys_user t
    LEFT JOIN sys_dept d ON t.dept_id = d.id
    ${ew.customSqlSegment}
</select>

<!-- ⚠️ 可接受：简单查询使用 SELECT * -->
<select id="selectCustom" resultType="com.mldong.modules.sys.vo.UserVO">
    SELECT * FROM sys_user t ${ew.customSqlSegment}
</select>

<!-- ❌ 错误：多表关联时使用 SELECT * -->
<select id="selectCustom" resultType="com.mldong.modules.sys.vo.UserVO">
    SELECT * FROM sys_user t
    LEFT JOIN sys_dept d ON t.dept_id = d.id
    ${ew.customSqlSegment}
</select>
```

### 3. 动态 SQL 规范

#### if 条件

```xml
<select id="listByCondition" resultType="com.mldong.modules.biz.vo.OrderVO">
    SELECT * FROM biz_order t
    <where>
        <if test="status != null">
            AND t.status = #{status}
        </if>
        <if test="startTime != null">
            AND t.create_time &gt;= #{startTime}
        </if>
        <if test="endTime != null">
            AND t.create_time &lt;= #{endTime}
        </if>
    </where>
</select>
```

#### foreach 循环

```xml
<update id="batchUpdateStatus">
    UPDATE biz_order 
    SET status = #{status}
    WHERE id IN
    <foreach collection="ids" item="id" open="(" separator="," close=")">
        #{id}
    </foreach>
</update>
```

#### choose when otherwise

```xml
<select id="listByType" resultType="com.mldong.modules.biz.vo.ProductVO">
    SELECT * FROM biz_product t
    <where>
        <choose>
            <when test="type == 1">
                AND t.category = '电子产品'
            </when>
            <when test="type == 2">
                AND t.category = '服装'
            </when>
            <otherwise>
                AND t.category = '其他'
            </otherwise>
        </choose>
    </where>
</select>
```

### 4. 特殊字符处理

```xml
<!-- 使用 CDATA -->
<select id="listByDate" resultType="com.mldong.modules.biz.vo.OrderVO">
    SELECT * FROM biz_order t
    <![CDATA[
    WHERE t.create_time >= #{startTime}
    AND t.create_time <= #{endTime}
    ]]>
</select>

<!-- 使用 XML 实体 -->
<select id="listByDate" resultType="com.mldong.modules.biz.vo.OrderVO">
    SELECT * FROM biz_order t
    WHERE t.create_time &gt;= #{startTime}
    AND t.create_time &lt;= #{endTime}
</select>
```

### 5. 逻辑删除处理

在自定义 SQL 中手动处理逻辑删除：

```xml
<select id="listByStatus" resultType="com.mldong.modules.biz.vo.OrderVO">
    SELECT * FROM biz_order t
    WHERE t.status = #{status}
    AND t.is_deleted = 1  <!-- 必须过滤逻辑删除 -->
</select>
```

## 性能优化规范

### 1. 分页查询

```xml
<!-- ✅ 正确：使用分页查询 -->
<select id="selectCustom" resultType="com.mldong.modules.biz.vo.OrderVO">
    SELECT * FROM biz_order t ${ew.customSqlSegment}
</select>

<!-- ❌ 错误：一次性查询所有数据 -->
<select id="listAll" resultType="com.mldong.modules.biz.vo.OrderVO">
    SELECT * FROM biz_order t
</select>
```

### 2. 索引使用

在 SQL 中注意使用索引：

```xml
<!-- ✅ 正确：使用有索引的字段作为查询条件 -->
<select id="listByUserId" resultType="com.mldong.modules.biz.vo.OrderVO">
    SELECT * FROM biz_order t
    WHERE t.user_id = #{userId}  <!-- user_id 有索引 -->
    ${ew.customSqlSegment}
</select>
```

### 3. 避免 N+1 查询

```xml
<!-- ✅ 正确：使用 JOIN 一次性查询 -->
<select id="selectCustom" resultType="com.mldong.modules.sys.vo.UserVO">
    SELECT 
        t.*,
        d.name AS deptName
    FROM sys_user t
    LEFT JOIN sys_dept d ON t.dept_id = d.id
    ${ew.customSqlSegment}
</select>

<!-- ❌ 错误：先查用户，再循环查部门（N+1 问题） -->
```

## 检查清单

### Mapper 接口检查
- [ ] 添加 `@Mapper` 注解
- [ ] 继承 `BaseMapper<Entity>`
- [ ] 包含 `selectCustom` 方法
- [ ] 包含 `findById` 方法
- [ ] 方法参数使用 `@Param` 注解
- [ ] 返回类型使用 VO（不是 Entity）
- [ ] JavaDoc 注释完整

### Mapper XML 检查
- [ ] namespace 正确指向 Mapper 接口全限定名
- [ ] `selectCustom` 使用 `${ew.customSqlSegment}`
- [ ] `findById` 使用 `#{id}` 参数
- [ ] 主表使用 `t` 作为别名
- [ ] 关联查询使用 JOIN 并指定别名
- [ ] 自定义查询过滤逻辑删除
- [ ] 多表关联时明确指定字段（不使用 SELECT *）
- [ ] 返回类型使用 VO 的全限定名

### SQL 编写检查
- [ ] 使用参数化查询（`#{}` 而非 `${}`）
- [ ] 动态 SQL 使用 `<where>`、`<if>`、`<foreach>` 等标签
- [ ] 特殊字符使用 CDATA 或 XML 实体
- [ ] 注意使用索引字段
- [ ] 避免 N+1 查询问题
- [ ] 分页查询使用 `selectCustom` 方法

## 常见错误

### 错误 1：selectCustom 返回类型错误

```xml
<!-- ❌ 错误：返回 Entity -->
<select id="selectCustom" resultType="com.mldong.modules.biz.entity.Order">
    SELECT * FROM biz_order t ${ew.customSqlSegment}
</select>

<!-- ✅ 正确：返回 VO -->
<select id="selectCustom" resultType="com.mldong.modules.biz.vo.OrderVO">
    SELECT * FROM biz_order t ${ew.customSqlSegment}
</select>
```

### 错误 2：表别名不一致

```java
// Mapper 接口
List<OrderVO> selectCustom(IPage<OrderVO> page, @Param(Constants.WRAPPER) Wrapper<Order> wrapper);
```

```xml
<!-- ❌ 错误：XML 中使用 u 而不是 t -->
<select id="selectCustom" resultType="com.mldong.modules.biz.vo.OrderVO">
    SELECT * FROM biz_order u ${ew.customSqlSegment}
</select>

<!-- ✅ 正确：统一使用 t -->
<select id="selectCustom" resultType="com.mldong.modules.biz.vo.OrderVO">
    SELECT * FROM biz_order t ${ew.customSqlSegment}
</select>
```

### 错误 3：忘记过滤逻辑删除

```xml
<!-- ❌ 错误：未过滤逻辑删除 -->
<select id="countByStatus" resultType="int">
    SELECT COUNT(*) FROM biz_order
    WHERE status = #{status}
</select>

<!-- ✅ 正确：过滤逻辑删除 -->
<select id="countByStatus" resultType="int">
    SELECT COUNT(*) FROM biz_order
    WHERE status = #{status}
    AND is_deleted = 1
</select>
```

## 总结

Mapper 层的核心职责：
1. **数据访问** - 提供数据库 CRUD 操作
2. **SQL 映射** - 将 Java 方法映射到 SQL 语句
3. **结果映射** - 将数据库结果映射为 VO 对象
4. **动态查询** - 支持 MyBatis-Plus 的动态查询条件

**关键原则**：
- `selectCustom` 和 `findById` 是标准方法，不要修改
- 返回类型统一使用 VO，不使用 Entity
- 主表别名固定使用 `t`
- 自定义 SQL 必须过滤逻辑删除
- 使用参数化查询防止 SQL 注入
