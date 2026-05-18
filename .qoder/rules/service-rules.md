---
trigger: glob
glob: "**/service/*.java,**/service/impl/*.java"
---
# Service 层开发规范

## 适用范围
本规则适用于 `mldong-core/mldong-{module}-core/src/main/java/com/mldong/modules/{module}/service/` 和 `service/impl/` 下的所有 Service 接口和实现类。

## 架构设计

### 分层结构
```
Service 接口（interface）
    ↓
ServiceImpl 实现类（@Service）
    ↓
Mapper 接口（数据访问层）
```

### 继承关系
- **Service 接口**：继承 `IService<Entity>`
- **ServiceImpl**：继承 `ServiceImpl<Mapper, Entity>` 并实现 Service 接口

## Service 接口规范

### 标准 CRUD 接口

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
 * {表注释} 服务类
 * </p>
 *
 * @author {author}
 * @since {date}
 */
public interface {Entity}Service extends IService<{Entity}> {
    
    /**
     * 添加{表注释}
     * @param param
     * @return
     */
    boolean save({Entity}Param param);

    /**
     * 更新{表注释}
     * @param param
     * @return
     */
    boolean update({Entity}Param param);

    /**
     * 自定义分页查询{表注释}
     * @param param
     * @return
     */
    CommonPage<{Entity}VO> page({Entity}PageParam param);
    
    /**
     * 通过id查询
     * @param id
     * @return
     */
    {Entity}VO findById(Long id);
}
```

### 树形结构接口

在标准接口基础上增加：

```java
/**
 * 获取{表注释}树
 * @param param
 * @return
 */
List<{Entity}VO> tree({Entity}PageParam param);
```

### 下拉选择接口

```java
/**
 * 获取{表注释}下拉列表
 * @param param
 * @return
 */
List<LabelValueVO> select({Entity}PageParam param);
```

## ServiceImpl 实现规范

### 标准 CRUD 实现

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
 * {表注释} 服务实现类
 * </p>
 *
 * @author {author}
 * @since {date}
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

## 强制规则

### 1. 保存操作（save）

#### ✅ 必须遵守
```java
@Override
@Transactional(rollbackFor = Exception.class)
public boolean save({Entity}Param param) {
    param.setId(null);  // 确保ID为空
    {Entity} entity = new {Entity}();
    BeanUtil.copyProperties(param, entity);  // 属性拷贝
    return super.save(entity);
}
```

**关键点**：
- 添加 `@Transactional(rollbackFor = Exception.class)` 事务注解
- 显式设置 `param.setId(null)` 防止前端传入ID
- 使用 `BeanUtil.copyProperties()` 进行属性拷贝
- 调用 `super.save()` 使用 MyBatis-Plus 内置方法

#### ❌ 禁止行为
```java
// ❌ 错误：未清空ID
public boolean save({Entity}Param param) {
    {Entity} entity = new {Entity}();
    BeanUtil.copyProperties(param, entity);
    return super.save(entity);
}

// ❌ 错误：缺少事务注解
public boolean save({Entity}Param param) {
    // ...
}

// ❌ 错误：使用 insert 而非 save
public boolean save({Entity}Param param) {
    {Entity} entity = new {Entity}();
    BeanUtil.copyProperties(param, entity);
    return baseMapper.insert(entity) > 0;
}
```

### 2. 更新操作（update）

#### ✅ 必须遵守
```java
@Override
public boolean update({Entity}Param param) {
    {Entity} entity = new {Entity}();
    BeanUtil.copyProperties(param, entity);
    return LowCodeServiceUtil.updateById(baseMapper, entity, {Entity}Param.class);
}
```

**关键点**：
- **使用 `LowCodeServiceUtil.updateById()`** - 自动忽略空字段
- 传入 Param 的 Class 对象，用于判断哪些字段需要更新
- 不需要显式添加事务注解（工具类内部已处理）

#### ❌ 禁止行为
```java
// ❌ 错误：使用 MyBatis-Plus 原生 updateById
public boolean update({Entity}Param param) {
    {Entity} entity = new {Entity}();
    BeanUtil.copyProperties(param, entity);
    return super.updateById(entity);  // 会将空字段也更新到数据库
}

// ❌ 错误：手动编写 update SQL
public boolean update({Entity}Param param) {
    // 手动拼接 SQL...
}

// ✅ 正确：使用 LowCodeServiceUtil
public boolean update({Entity}Param param) {
    {Entity} entity = new {Entity}();
    BeanUtil.copyProperties(param, entity);
    return LowCodeServiceUtil.updateById(baseMapper, entity, {Entity}Param.class);
}
```

### 3. 分页查询（page）

#### ✅ 必须遵守
```java
@Override
public CommonPage<{Entity}VO> page({Entity}PageParam param) {
    // 1. 构建分页对象
    IPage<{Entity}VO> page = param.buildMpPage();
    
    // 2. 构建查询条件
    QueryWrapper queryWrapper = param.buildQueryWrapper();
    
    // 3. 添加逻辑删除过滤
    queryWrapper.eq("t.is_deleted", YesNoEnum.NO);
    
    // 4. 执行自定义查询
    List<{Entity}VO> list = baseMapper.selectCustom(page, queryWrapper);
    
    // 5. 设置结果并返回
    page.setRecords(list);
    return CommonPage.toPage(page);
}
```

**关键点**：
- 使用 `param.buildMpPage()` 构建 MyBatis-Plus 分页对象
- 使用 `param.buildQueryWrapper()` 构建查询条件（支持通用查询操作符）
- **必须添加逻辑删除过滤**：`queryWrapper.eq("t.is_deleted", YesNoEnum.NO)`
- 使用 `baseMapper.selectCustom()` 执行自定义查询
- 使用 `CommonPage.toPage(page)` 转换为通用分页对象

#### ❌ 禁止行为
```java
// ❌ 错误：缺少逻辑删除过滤
public CommonPage<{Entity}VO> page({Entity}PageParam param) {
    IPage<{Entity}VO> page = param.buildMpPage();
    QueryWrapper queryWrapper = param.buildQueryWrapper();
    List<{Entity}VO> list = baseMapper.selectCustom(page, queryWrapper);
    page.setRecords(list);
    return CommonPage.toPage(page);
}

// ❌ 错误：使用 MyBatis-Plus 原生 selectPage
public CommonPage<{Entity}VO> page({Entity}PageParam param) {
    IPage<{Entity}> page = param.buildMpPage();
    QueryWrapper<{Entity}> queryWrapper = param.buildQueryWrapper();
    queryWrapper.eq("is_deleted", YesNoEnum.NO.getCode());
    return CommonPage.toPage(baseMapper.selectPage(page, queryWrapper));
}

// ✅ 正确：使用 selectCustom 并添加逻辑删除过滤
public CommonPage<{Entity}VO> page({Entity}PageParam param) {
    IPage<{Entity}VO> page = param.buildMpPage();
    QueryWrapper queryWrapper = param.buildQueryWrapper();
    queryWrapper.eq("t.is_deleted", YesNoEnum.NO);
    List<{Entity}VO> list = baseMapper.selectCustom(page, queryWrapper);
    page.setRecords(list);
    return CommonPage.toPage(page);
}
```

### 4. 详情查询（findById）

#### ✅ 必须遵守
```java
@Override
public {Entity}VO findById(Long id) {
    return baseMapper.findById(id);
}
```

**关键点**：
- 直接调用 Mapper 的 `findById()` 方法
- 返回 VO 对象而非 Entity

### 5. 树形查询（tree）

#### ✅ 必须遵守
```java
@Override
public List<{Entity}VO> tree({Entity}PageParam param) {
    QueryWrapper queryWrapper = param.buildQueryWrapper();
    queryWrapper.orderByAsc("sort");  // 按排序字段排序
    List<{Entity}> list = this.list(queryWrapper);
    List<{Entity}VO> treeData = TreeTool.listToTree(
        BeanUtil.copyToList(list, {Entity}VO.class), 
        0L, 
        {Entity}VO.class
    );
    return treeData;
}
```

**关键点**：
- 使用 `this.list()` 查询所有数据（树形通常数据量不大）
- 按 `sort` 字段排序
- 使用 `TreeTool.listToTree()` 转换为树形结构
- 根节点 ID 为 `0L`

### 6. 下拉选择（select）

#### ✅ 必须遵守
```java
@Override
public List<LabelValueVO> select({Entity}PageParam param) {
    return LowCodeServiceUtil.select(
        baseMapper, 
        param, 
        "name",    // label 字段
        "id"       // value 字段
    );
}
```

**关键点**：
- 使用 `LowCodeServiceUtil.select()` 工具方法
- 指定 label 和 value 字段名

## 事务管理规范

### 何时添加事务

#### ✅ 必须添加事务的场景
- **保存操作（save）**：`@Transactional(rollbackFor = Exception.class)`
- **批量操作**：批量插入、批量更新、批量删除
- **多表操作**：涉及多张表的增删改
- **复杂业务逻辑**：包含多个数据库操作的业务方法

```java
@Override
@Transactional(rollbackFor = Exception.class)
public boolean batchSave(List<{Entity}Param> params) {
    for ({Entity}Param param : params) {
        save(param);
    }
    return true;
}
```

#### ❌ 不需要事务的场景
- **查询操作**：page、findById、list、tree 等纯查询方法
- **更新操作（update）**：使用 `LowCodeServiceUtil.updateById()` 已内部处理

### 事务传播行为

```java
// 默认传播行为：REQUIRED（支持当前事务，如果不存在则创建新事务）
@Transactional(rollbackFor = Exception.class)

// 如果需要其他传播行为
@Transactional(propagation = Propagation.REQUIRES_NEW, rollbackFor = Exception.class)
```

## 异常处理规范

### ✅ 推荐做法
```java
@Override
@Transactional(rollbackFor = Exception.class)
public boolean save({Entity}Param param) {
    // 业务校验
    if (existsByCode(param.getCode())) {
        throw new BusinessException("编码已存在");
    }
    
    param.setId(null);
    {Entity} entity = new {Entity}();
    BeanUtil.copyProperties(param, entity);
    return super.save(entity);
}
```

### ❌ 禁止行为
```java
// ❌ 错误：使用 try-catch 吞掉异常
@Override
public boolean save({Entity}Param param) {
    try {
        // ...
    } catch (Exception e) {
        e.printStackTrace();  // 不要吞掉异常
        return false;
    }
}

// ❌ 错误：返回错误码而非抛异常
@Override
public boolean save({Entity}Param param) {
    if (existsByCode(param.getCode())) {
        return false;  // 应该抛出异常
    }
    // ...
}
```

## 复杂查询处理

### 多表关联查询

在 ServiceImpl 中处理复杂查询逻辑：

```java
@Override
public CommonPage<UserVO> page(UserPageParam param) {
    IPage<UserVO> page = param.buildMpPage();
    QueryWrapper queryWrapper = param.buildQueryWrapper();
    
    // 业务逻辑过滤
    if(ObjectUtil.equals(YesNoEnum.YES, param.getOnlyCommonAdmin())) {
        queryWrapper.eq("t.admin_type", AdminTypeEnum.COMMON_ADMIN);
    } else {
        queryWrapper.ne("t.admin_type", AdminTypeEnum.SUPER_ADMIN);
    }
    
    // 关键字搜索
    if(StrUtil.isNotEmpty(param.getKeywords())) {
        String keyWord = "%" + param.getKeywords() + "%";
        queryWrapper.apply("(t.real_name like {0} or t.user_name like {0})", keyWord);
    }
    
    // 默认排序
    if(StrUtil.isEmpty(param.getOrderBy())) {
        queryWrapper.orderByAsc("d.sort");
        queryWrapper.orderByAsc("p.sort");
        queryWrapper.orderByAsc("t.user_name");
    }
    
    List<UserVO> list = baseMapper.selectCustom(page, queryWrapper);
    page.setRecords(list);
    
    // 后置处理
    return CommonPage.toPage(page, new IRowHandler<UserVO>() {
        @Override
        public void handle(UserVO vo) {
            vo.setRoleIds(CollectionUtil.join(
                userRoleService.getRoleIdsByUserId(vo.getId()), 
                ","
            ));
        }
    });
}
```

### 数据权限过滤

```java
@Override
public CommonPage<{Entity}VO> page({Entity}PageParam param) {
    IPage<{Entity}VO> page = param.buildMpPage();
    QueryWrapper queryWrapper = param.buildQueryWrapper();
    queryWrapper.eq("t.is_deleted", YesNoEnum.NO);
    
    // 数据权限过滤
    if(!LoginUserHolder.me().isSuperAdmin()) {
        queryWrapper.eq("t.apply_dept_id", LoginUserHolder.me().getDeptId());
    }
    
    List<{Entity}VO> list = baseMapper.selectCustom(page, queryWrapper);
    page.setRecords(list);
    return CommonPage.toPage(page);
}
```

## 缓存使用规范

### 缓存查询方法

```java
@Override
public {Entity}VO getInCache(Long id) {
    // 先从缓存获取
    {Entity}VO vo = CacheUtil.get(CacheKeyPrefix.{ENTITY}, id, {Entity}VO.class);
    if (vo == null) {
        // 缓存未命中，查询数据库
        vo = findById(id);
        if (vo != null) {
            // 写入缓存
            CacheUtil.put(CacheKeyPrefix.{ENTITY}, id, vo);
        }
    }
    return vo;
}
```

## 检查清单

开发 Service 层时，逐项检查：

### Service 接口
- [ ] 继承 `IService<Entity>`
- [ ] 方法签名清晰明确
- [ ] 参数使用 Param/ PageParam
- [ ] 返回值使用 VO/CommonPage
- [ ] JavaDoc 注释完整

### ServiceImpl 实现
- [ ] 添加 `@Service` 注解
- [ ] 继承 `ServiceImpl<Mapper, Entity>`
- [ ] 实现对应的 Service 接口
- [ ] 方法添加 `@Override` 注解

### save 方法
- [ ] 添加 `@Transactional(rollbackFor = Exception.class)`
- [ ] 设置 `param.setId(null)`
- [ ] 使用 `BeanUtil.copyProperties()`
- [ ] 调用 `super.save()`

### update 方法
- [ ] 使用 `LowCodeServiceUtil.updateById()`
- [ ] 传入 Param 的 Class 对象
- [ ] 不手动添加事务注解

### page 方法
- [ ] 使用 `param.buildMpPage()` 构建分页对象
- [ ] 使用 `param.buildQueryWrapper()` 构建查询条件
- [ ] 添加逻辑删除过滤：`queryWrapper.eq("t.is_deleted", YesNoEnum.NO)`
- [ ] 使用 `baseMapper.selectCustom()` 执行查询
- [ ] 使用 `CommonPage.toPage(page)` 转换结果

### tree 方法
- [ ] 按 `sort` 字段排序
- [ ] 使用 `TreeTool.listToTree()` 转换树形结构
- [ ] 根节点 ID 为 `0L`

### 事务管理
- [ ] 保存/批量操作添加事务注解
- [ ] 查询方法不添加事务
- [ ] 使用 `rollbackFor = Exception.class`

### 异常处理
- [ ] 业务校验失败抛出异常
- [ ] 不使用 try-catch 吞掉异常
- [ ] 使用 `BusinessException` 或自定义异常

## 总结

Service 层的核心职责：
1. **业务逻辑处理** - 实现复杂的业务规则
2. **事务管理** - 确保数据一致性
3. **数据转换** - Param → Entity → VO
4. **查询组装** - 构建查询条件、分页、排序
5. **委托 Mapper** - 数据访问操作交由 Mapper 处理

**关键原则**：
- save 操作必须加事务并清空 ID
- update 操作必须使用 `LowCodeServiceUtil.updateById()`
- page 查询必须过滤逻辑删除
- 保持业务逻辑内聚，避免在 Controller 层处理业务
