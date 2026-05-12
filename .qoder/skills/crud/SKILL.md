---
name: crud
description: 根据数据库表结构生成符合 mldong 项目规范的 CRUD 代码，包括 Entity、Param、PageParam、VO、Mapper、Service、ServiceImpl、Controller 和 Mapper XML。在需要为数据库表生成后端 CRUD 接口、或手动编写新增模块的 CRUD 代码时使用。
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

### 步骤 0：执行 DDL 建表

在生成代码之前，需要先将表创建到数据库中。使用项目内置的 `DdlExecutor`：

```bash
export JAVA_HOME="/path/to/jdk"
export PATH="/path/to/jdk/bin:/path/to/maven/bin:$PATH"
cd mldong-generator
mvn compile exec:java -Dexec.mainClass="com.mldong.generator.DdlExecutor" -Dexec.args="src/main/resources/sql/xxx_tables.sql"
```

### 步骤 1：配置生成参数

编辑 `mldong-generator/src/main/resources/gencode.setting`：

```ini
# 数据库配置
db.url=jdbc:mysql://{host}:{port}/{database}?autoReconnect=true&useUnicode=true&characterEncoding=utf8&serverTimeZone=UTT
db.username={username}
db.password={password}

# 目标项目根目录（相对于 mldong-generator 模块的上级目录）
targetProject=..

# 作者
author=mldong
# 包名配置
packageParent=com.mldong.modules
# 基础包
basePackage=com.mldong
# 模块名（如 sys、biz、dev）
moduleName={module}

# 表名称（支持多张表逗号分隔，或模糊匹配如 sys_user%）
tableName={table_name}

# 表前缀（生成类名时会自动去掉前缀）
tablePrefix={prefix}_

# 覆盖配置（true=覆盖已有文件，false=跳过）
entityFileOverride=true
mapperFileOverride=false
serviceFileOverride=false
controllerFileOverride=false
paramFileOverride=false
pageParamFileOverride=false
voFileOverride=false
```

### 步骤 2：执行生成器

**2.1 尝试直接执行**

```bash
cd mldong-generator
mvn exec:java -Dexec.mainClass="com.mldong.generator.CodeGenerator"
```

**2.2 如果提示 `java: command not found` 或 `mvn: command not found`**

IDEA 内置终端默认不继承系统 PATH，即使桌面 Git Bash 有 java/mvn 命令，IDEA 终端也可能找不到。

**定位 Java/Maven 路径的方法**：

1. **Maven 路径**：查看 `.idea/workspace.xml` 中的 `customMavenHome` 配置项
2. **Java 路径**：查看 IDEA 安装目录下的 `jbr` 目录，或系统已安装的 JDK 目录（如 `D:/software/jdks/dragonwell-1.8.0_xxx`）
3. **直接搜索**：在 Git Bash 中执行 `which java` / `where mvn` 获取路径

**临时配置并执行**（将路径替换为实际路径）：

```bash
export JAVA_HOME="/d/software/jdks/dragonwell-1.8.0_xxx"
export PATH="/d/software/jdks/dragonwell-1.8.0_xxx/bin:/d/software/apache-maven-3.6.3/bin:$PATH"
cd mldong-generator
mvn compile exec:java -Dexec.mainClass="com.mldong.generator.CodeGenerator"
```

**2.3 如果终端环境确实无法运行**

提示用户在 IDE（IntelliJ IDEA）中直接运行 `com.mldong.generator.CodeGenerator` 的 `main()` 方法。

### 步骤 3：检查生成结果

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

## 常见问题排查

### 问题 1：文件生成到了错误位置

**现象**：文件出现在 `mldong-generator/mldong-core/...` 或更外层目录。

**原因**：`gencode.setting` 中缺少 `targetProject` 配置，或配置错误。

**解决**：确保 `targetProject=..`（相对于 `mldong-generator` 模块的上级目录，即项目根目录）。

### 问题 2：文件已存在，生成器跳过

**现象**：日志中出现 `文件[XXX.java]已存在，且未开启文件覆盖配置`。

**原因**：对应类型的 `fileOverride` 配置为 `false`。

**解决**：如需覆盖已有文件，将对应配置改为 `true`（如 `entityFileOverride=true`）。

### 问题 3：找不到 java 或 mvn 命令

**现象**：执行时提示 `java: command not found` 或 `mvn: command not found`。

**原因**：IDEA 终端默认不继承系统 PATH 环境变量。

**解决**：
1. 在桌面 Git Bash 中执行 `which java` / `where mvn` 确认路径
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
