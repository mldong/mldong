---
name: data-permission
description: 配置基于部门和用户的数据权限过滤代码。在需要为业务模块添加数据权限控制时使用。
version: ['boot2', 'boot3']
platform: ['qoder', 'cursor', 'trae', 'copilot', 'windsurf']
module: ['sys', 'biz']
company: ['public', 'private']
jdk: ['8', '17']
priority: medium
---

# mldong 数据权限配置技能

## 适用场景
- 需要为业务模块添加数据权限控制
- 不同角色查看不同范围的数据
- 基于部门层级进行数据隔离
- 基于用户进行数据隔离

## 数据权限实现方式

项目提供两种数据权限实现方式：

| 方式 | 适用场景 | 实现方式 | 说明 |
|------|---------|---------|------|
| **@DataScope 注解** | Mapper 层自动过滤 | 在 Mapper 接口或方法上添加注解 | 推荐，自动化程度高 |
| **手动实现** | Service 层手动控制 | 在 Service 中手动添加过滤条件 | 适合复杂场景 |

## @DataScope 注解方式（推荐）

### 注解说明

```java
@Inherited
@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.METHOD, ElementType.TYPE})
public @interface DataScope {
    // 部门字段名（默认：deptId）
    String deptFieldName() default "deptId";
    
    // 主表别名（默认：空）
    String tableAlias() default "";
    
    // 是否忽略数据权限（默认：false）
    boolean ignore() default false;
    
    // 用户ID字段名（默认：createUser）
    String userFieldName() default "createUser";
    
    // 数据权限SQL构造器（默认：DefaultDataAuthSqlBuilder）
    Class<? extends DataAuthSqlBuilder> clazz() default DefaultDataAuthSqlBuilder.class;
}
```

### 使用方式 1：在 Mapper 接口类上添加（对整个 Mapper 生效）

```java
@Mapper
@DataScope(tableAlias = "t")  // 对整个 Mapper 的所有方法生效
public interface ProjectMapper extends BaseMapper<Project> {
    
    // 所有方法都会自动应用数据权限过滤
    List<ProjectVO> selectCustom(IPage<ProjectVO> page, @Param(Constants.WRAPPER) Wrapper<Project> wrapper);
    
    ProjectVO findById(@Param("id") Long id);
}
```

### 使用方式 2：在 Mapper 方法上添加（仅对单个方法生效）

```java
@Mapper
public interface ProjectMapper extends BaseMapper<Project> {
    
    // 仅此方法应用数据权限过滤
    @DataScope(tableAlias = "t")
    List<ProjectVO> selectCustom(IPage<ProjectVO> page, @Param(Constants.WRAPPER) Wrapper<Project> wrapper);
    
    // 此方法不应用数据权限
    ProjectVO findById(@Param("id") Long id);
}
```

### 使用方式 3：类级别 + 方法级别组合

```java
@Mapper
@DataScope(tableAlias = "t")  // 类级别：所有方法默认启用
public interface ProjectMapper extends BaseMapper<Project> {
    
    // 继承类级别的 @DataScope
    List<ProjectVO> selectCustom(IPage<ProjectVO> page, @Param(Constants.WRAPPER) Wrapper<Project> wrapper);
    
    // 方法级别：显式忽略数据权限
    @DataScope(ignore = true)
    ProjectVO findById(@Param("id") Long id);
}
```

### 使用方式 4：自定义字段名

如果业务表的部门字段不是 `deptId`，而是 `applyDeptId`：

```java
@Mapper
@DataScope(
    tableAlias = "t",
    deptFieldName = "applyDeptId",  // 自定义部门字段名
    userFieldName = "applyUserId"   // 自定义用户字段名
)
public interface ProjectMapper extends BaseMapper<Project> {
    // ...
}
```

### 使用方式 5：自定义 SQL 构造器

如果默认的 `DefaultDataAuthSqlBuilder` 不满足需求，可以自定义：

```java
@Mapper
@DataScope(
    tableAlias = "t",
    clazz = CustomDataAuthSqlBuilder.class  // 自定义 SQL 构造器
)
public interface ProjectMapper extends BaseMapper<Project> {
    // ...
}
```

**自定义 SQL 构造器示例：**

```java
@Component
public class CustomDataAuthSqlBuilder implements DataAuthSqlBuilder {
    
    @Override
    public String build(LoginUser loginUser, DataScope dataScope) {
        // 自定义 SQL 逻辑
        String tableAlias = dataScope.tableAlias();
        String deptFieldName = StrUtil.toUnderlineCase(dataScope.deptFieldName());
        deptFieldName = StrUtil.isEmpty(tableAlias) ? deptFieldName : tableAlias + "." + deptFieldName;
        
        // 示例：仅查看本部门数据
        return StrUtil.format("({} = {})", deptFieldName, loginUser.getDeptId());
    }
}
```

### 工作原理

1. **DataPermissionAop** - AOP 拦截器
   - 拦截所有 Mapper 方法
   - 检查是否标注了 `@DataScope` 注解
   - 如果未标注，默认忽略数据权限
   - 如果标注了 `ignore=true`，忽略数据权限

2. **DataPermissionHandlerImpl** - MyBatis-Plus 插件
   - 解析 `@DataScope` 注解
   - 调用 `DataAuthSqlBuilder` 构建 SQL 条件
   - 将条件拼接到原有 WHERE 子句

3. **DefaultDataAuthSqlBuilder** - 默认 SQL 构造器
   - 根据用户角色的数据权限范围构建 SQL
   - 支持：全部数据、本部门、本部门及以下、仅本人、自定义

### 数据权限范围

根据用户角色配置的数据权限范围，自动构建不同的 SQL：

| 权限范围 | 说明 | SQL 示例 |
|---------|------|----------|
| **全部数据** | 超级管理员 | 不添加过滤条件 |
| **本部门** | 仅本部门数据 | `t.dept_id = #{deptId}` |
| **本部门及以下** | 本部门及子部门 | `t.dept_id IN (1,2,3,...)` |
| **仅本人** | 仅自己创建的数据 | `t.create_user = #{userId}` |
| **自定义** | 角色配置的部门 | `t.dept_id IN (SELECT dept_id FROM sys_role_dept WHERE role_id=?)` |

### 业务表必备字段

```sql
-- 数据权限相关字段
`dept_id` bigint(20) DEFAULT NULL COMMENT '部门ID',
`create_user` bigint(20) DEFAULT NULL COMMENT '创建用户',
```

**说明：**
- `dept_id` - 记录数据所属部门（字段名可自定义）
- `create_user` - 记录数据创建者（字段名可自定义）

### 角色数据权限配置表

系统已提供标准的角色部门关系表：

```sql
-- 角色部门关系表（用于自定义数据权限）
CREATE TABLE `sys_role_dept`  (
  `id` bigint(20) NOT NULL COMMENT '主键',
  `role_id` bigint(20) NOT NULL COMMENT '角色ID',
  `dept_id` bigint(20) NOT NULL COMMENT '部门ID',
  PRIMARY KEY (`id`),
  INDEX `idx_role_dept_rid`(`role_id`),
  INDEX `idx_role_dept_did`(`dept_id`)
) ENGINE = InnoDB COMMENT = 'r_角色部门关系';
```

**说明：**
- 当角色数据权限为“自定义数据权限”时，通过此表配置角色可访问的部门
- 一个角色可以配置多个部门
- 查询时通过 `SELECT dept_id FROM sys_role_dept WHERE role_id=?` 获取部门列表

**插入示例：**

```sql
-- 为角色 ID 1705019929250172930 配置数据权限：可访问部门 1、2、3
INSERT INTO `sys_role_dept` VALUES (1, 1705019929250172930, 1);
INSERT INTO `sys_role_dept` VALUES (2, 1705019929250172930, 2);
INSERT INTO `sys_role_dept` VALUES (3, 1705019929250172930, 3);
```

### 保存数据时自动填充

```java
@Override
@Transactional(rollbackFor = Exception.class)
public boolean save(ProjectParam param) {
    param.setId(null);
    Project project = new Project();
    BeanUtil.copyProperties(param, project);
    
    // 自动填充数据权限字段
    LoginUser loginUser = LoginUserHolder.me();
    project.setDeptId(loginUser.getDeptId());
    project.setCreateUser(loginUser.getId());
    
    return super.save(project);
}
```

---

## 手动实现方式（适合复杂场景）

### 标准实现模板

```java
@Override
public CommonPage<ProjectVO> page(ProjectPageParam param) {
    IPage<ProjectVO> page = param.buildMpPage();
    QueryWrapper queryWrapper = param.buildQueryWrapper();
    queryWrapper.eq("t.is_deleted", YesNoEnum.NO);
    
    // 数据权限过滤
    applyDataPermission(queryWrapper);
    
    List<ProjectVO> list = baseMapper.selectCustom(page, queryWrapper);
    page.setRecords(list);
    return CommonPage.toPage(page);
}

/**
 * 应用数据权限过滤
 * @param queryWrapper 查询条件
 */
private void applyDataPermission(QueryWrapper queryWrapper) {
    LoginUser loginUser = LoginUserHolder.me();
    
    // 超级管理员查看所有数据
    if (loginUser.isSuperAdmin()) {
        return;
    }
    
    // 获取用户的数据权限范围
    Map<Long, Integer> roleDataScopeMap = loginUser.getRoleDataScopeMap();
    
    // 仅有一个，且是仅查看本人数据权限的，或者未配置有，则只能查看自己的数据
    if ((ObjectUtil.isNotEmpty(roleDataScopeMap)
            && roleDataScopeMap.size() == 1
            && roleDataScopeMap.containsValue(RoleDataScopeEnum.SELF_DATA.getCode())) 
            || ObjectUtil.isEmpty(roleDataScopeMap)) {
        queryWrapper.eq("t.create_user", loginUser.getId());
        return;
    }
    
    StringBuilder sqlSegment = new StringBuilder();
    AtomicBoolean hasDeptDataScope = new AtomicBoolean(false);
    AtomicBoolean hasDeptAndSubDataScope = new AtomicBoolean(false);
    
    roleDataScopeMap.forEach((roleId, ds) -> {
        if (ObjectUtil.equals(ds, RoleDataScopeEnum.CUSTOM_DATA.getCode())) {
            // 自定义数据权限,会关联sys_role_dept表
            sqlSegment.append(StrUtil.format(
                " t.dept_id in(select dept_id from sys_role_dept where role_id={}) or", roleId));
        } else if (ObjectUtil.equals(ds, RoleDataScopeEnum.DEPT_DATA.getCode())) {
            // 本部门数据权限
            if (!hasDeptDataScope.get()) {
                sqlSegment.append(StrUtil.format(" t.dept_id = {} or", loginUser.getDeptId()));
                hasDeptDataScope.set(true);
            }
        } else if (ObjectUtil.equals(ds, RoleDataScopeEnum.DEPT_AND_SUB_DATA.getCode())) {
            // 本部门及以下部门数据权限
            if (!hasDeptAndSubDataScope.get()) {
                List<Long> deptAllSubIdList = LoginUserHolder.getDeptAllSubIdList();
                if (loginUser.getDeptId() != null) {
                    deptAllSubIdList.add(loginUser.getDeptId());
                }
                sqlSegment.append(StrUtil.format(
                    " t.dept_id in('{}') or", StrUtil.join(",", deptAllSubIdList)));
                hasDeptAndSubDataScope.set(true);
            }
        }
    });
    
    // 默认情况下，都可以查看自己的数据
    sqlSegment.append(StrUtil.format(" t.create_user = {} or", loginUser.getId()));
    
    if (sqlSegment.length() > 0) {
        String sql = sqlSegment.substring(0, sqlSegment.length() - 3);
        queryWrapper.apply("(" + sql + ")");
    }
}
```

### 简化实现

如果业务不需要复杂的数据权限类型，可以使用简化版本：

```java
@Override
public CommonPage<ProjectVO> page(ProjectPageParam param) {
    IPage<ProjectVO> page = param.buildMpPage();
    QueryWrapper queryWrapper = param.buildQueryWrapper();
    queryWrapper.eq("t.is_deleted", YesNoEnum.NO);
    
    // 非超级管理员，仅查看本部门数据
    if (!LoginUserHolder.me().isSuperAdmin()) {
        queryWrapper.eq("t.dept_id", LoginUserHolder.me().getDeptId());
    }
    
    List<ProjectVO> list = baseMapper.selectCustom(page, queryWrapper);
    page.setRecords(list);
    return CommonPage.toPage(page);
}
```

## LowCode 通用数据权限

对于低代码平台，提供了通用的数据权限处理：

```java
@PostMapping("/lowCode/{tableName}/page")
@ApiOperation(value = "根据表名称分页查询")
public CommonResult<CommonPage<Dict>> tablePage(
        @PathVariable("tableName") String tableName,
        @RequestBody PageParam<Dict> param) {
    
    if (!LoginUserHolder.me().isSuperAdmin()) {
        StpUtil.checkPermissionOr(StrUtil.format("lowCode:{}:page", tableName));
    }
    
    // 检查表是否包含数据权限字段
    if (schemaService.validateTableField(tableName, "apply_dept_id", "apply_user_id")) {
        // 存在申请部门id和申请用户id，自动做数据权限
        return CommonResult.data(
            LowCodeServiceUtil.tablePage(tableName, param, "apply_dept_id", "apply_user_id")
        );
    }
    
    // 不包含数据权限字段，正常查询
    return CommonResult.data(LowCodeServiceUtil.tablePage(tableName, param));
}
```

**LowCodeServiceUtil 自动处理逻辑**：
1. 检查表是否包含 `apply_dept_id` 和 `apply_user_id` 字段
2. 如果包含，自动添加数据权限过滤
3. 根据当前用户的部门和ID进行过滤

## 部门树查询

### 获取本部门及子部门ID列表

```java
@Override
public List<Long> getDeptAndChildrenIds(Long deptId) {
    List<Long> ids = new ArrayList<>();
    ids.add(deptId);
    
    // 递归查询子部门
    List<Dept> children = this.list(
        new QueryWrapper<Dept>().eq("parent_id", deptId)
    );
    
    for (Dept child : children) {
        ids.addAll(getDeptAndChildrenIds(child.getId()));
    }
    
    return ids;
}
```

### 优化版本（使用缓存）

```java
@Override
public List<Long> getDeptAndChildrenIds(Long deptId) {
    // 先从缓存获取
    String cacheKey = "dept:children:" + deptId;
    List<Long> ids = CacheUtil.get(cacheKey, List.class);
    
    if (ids == null) {
        // 缓存未命中，查询数据库
        ids = doGetDeptAndChildrenIds(deptId);
        
        // 写入缓存（1小时）
        CacheUtil.put(cacheKey, ids, 3600);
    }
    
    return ids;
}

private List<Long> doGetDeptAndChildrenIds(Long deptId) {
    List<Long> ids = new ArrayList<>();
    ids.add(deptId);
    
    List<Dept> children = this.list(
        new QueryWrapper<Dept>().eq("parent_id", deptId)
    );
    
    for (Dept child : children) {
        ids.addAll(doGetDeptAndChildrenIds(child.getId()));
    }
    
    return ids;
}
```

## 角色数据权限配置

### 数据库设计

```sql
-- 角色表增加数据权限字段
ALTER TABLE sys_role ADD COLUMN data_scope tinyint(4) DEFAULT 4 COMMENT '数据权限(1:全部,2:本部门,3:本部门及以下,4:仅本人,5:自定义)';

-- 自定义数据权限表
DROP TABLE IF EXISTS `sys_role_dept`;
CREATE TABLE `sys_role_dept` (
  `id` bigint(20) NOT NULL COMMENT '主键',
  `role_id` bigint(20) NOT NULL COMMENT '角色ID',
  `dept_id` bigint(20) NOT NULL COMMENT '部门ID',
  PRIMARY KEY (`id`),
  KEY `idx_role_id` (`role_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='角色部门关系表（自定义数据权限）';
```

### Service 实现

```java
@Override
public List<Long> getCustomDataScopeDeptIds(Long userId) {
    // 获取用户的所有角色
    List<Long> roleIds = userRoleService.getRoleIdsByUserId(userId);
    
    // 查询角色配置的部门ID
    List<Long> deptIds = new ArrayList<>();
    for (Long roleId : roleIds) {
        Role role = roleService.getById(roleId);
        if (role != null && role.getDataScope() == 5) {
            // 自定义数据权限
            List<Long> customDeptIds = roleDeptService.getDeptIdsByRoleId(roleId);
            deptIds.addAll(customDeptIds);
        }
    }
    
    return deptIds;
}
```

## 数据权限测试

### 单元测试

```java
@Test
public void test_data_permission_super_admin() {
    // 模拟超级管理员
    mockSuperAdmin();
    
    CommonPage<OrderVO> page = orderService.page(new OrderPageParam());
    
    // 超级管理员应该看到所有数据
    assertTrue(page.getRecordCount() > 0);
}

@Test
public void test_data_permission_dept_only() {
    // 模拟部门经理
    mockDeptManager(123L);
    
    CommonPage<OrderVO> page = orderService.page(new OrderPageParam());
    
    // 应该只看到本部门数据
    for (OrderVO order : page.getRows()) {
        assertEquals(123L, order.getApplyDeptId());
    }
}

@Test
public void test_data_permission_user_only() {
    // 模拟普通员工
    mockNormalUser(456L);
    
    CommonPage<OrderVO> page = orderService.page(new OrderPageParam());
    
    // 应该只看到自己的数据
    for (OrderVO order : page.getRows()) {
        assertEquals(456L, order.getApplyUserId());
    }
}
```

## 前端对接规范

### 1. 接口返回

```json
{
  "code": 0,
  "msg": "成功",
  "data": {
    "recordCount": 100,
    "totalPage": 10,
    "pageSize": 10,
    "pageNum": 1,
    "rows": [
      {
        "id": 1,
        "orderNo": "ORD202601010001",
        "applyDeptId": 123,
        "applyUserId": 456
      }
    ]
  }
}
```

### 2. 前端显示

前端可以根据数据权限字段显示归属信息：

```javascript
// 表格列定义
{
  title: '所属部门',
  key: 'applyDeptId',
  render: (h, params) => {
    return h('span', params.row.deptName || '-');
  }
},
{
  title: '创建人',
  key: 'applyUserId',
  render: (h, params) => {
    return h('span', params.row.userName || '-');
  }
}
```

## 注意事项

### 1. 数据一致性

保存数据时必须填充数据权限字段：

```java
// ✅ 正确：保存时填充
entity.setApplyDeptId(loginUser.getDeptId());
entity.setApplyUserId(loginUser.getId());

// ❌ 错误：忘记填充，导致数据权限失效
```

### 2. 性能优化

大数据量时使用索引：

```sql
-- 为数据权限字段添加索引
ALTER TABLE biz_order ADD INDEX idx_apply_dept_id (apply_dept_id);
ALTER TABLE biz_order ADD INDEX idx_apply_user_id (apply_user_id);
```

### 3. 跨部门数据

某些场景需要查看跨部门数据：

```java
// 特殊接口允许查看跨部门数据
@PostMapping("/biz/order/listAll")
@SaCheckPermission("biz:order:listAll")
public CommonResult<List<OrderVO>> listAll(@RequestBody OrderPageParam param) {
    // 不进行数据权限过滤
    return CommonResult.data(orderService.listAll(param));
}
```

## 检查清单

### 数据库设计检查
- [ ] 业务表包含 `apply_dept_id` 字段
- [ ] 业务表包含 `apply_user_id` 字段
- [ ] 数据权限字段添加索引

### Service 实现检查
- [ ] 保存数据时自动填充数据权限字段
- [ ] 分页查询添加数据权限过滤
- [ ] 超级管理员不添加过滤
- [ ] 数据权限逻辑正确（本部门/子部门/本人）

### 性能检查
- [ ] 数据权限字段有索引
- [ ] 部门树查询使用缓存
- [ ] 避免 N+1 查询问题

## 总结

数据权限的核心原则：
1. **字段必备** - 业务表必须包含 `apply_dept_id` 和 `apply_user_id`
2. **自动填充** - 保存数据时自动填充当前用户的部门和ID
3. **查询过滤** - 查询时根据用户角色添加数据权限过滤
4. **超级豁免** - 超级管理员可以查看所有数据
5. **性能优先** - 数据权限字段必须添加索引

**关键原则**：
- 默认拒绝，显式授权
- 最小权限原则
- 自动化填充，避免遗漏
- 缓存优化，提升性能

---

## 扩展方案：基于资源维度的数据权限（可选）

> **说明**：当前版本使用基于角色的统一数据权限规则，所有业务模块使用同一套权限配置。如果你的业务需要更细粒度的控制（如：不同业务模块使用不同的数据权限），可以参考此扩展方案。

### 适用场景

| 场景 | 说明 | 示例 |
|------|------|------|
| **不同模块不同权限** | 各业务模块独立配置数据权限 | 订单：本部门可见；图书：全部可见 |
| **角色权限差异化** | 同一角色对不同资源有不同权限 | 销售经理对订单有全部权限，对合同仅本部门权限 |
| **动态权限配置** | 需要后台动态调整权限规则 | 临时开放某模块的查看全部权限 |

### 实现思路

#### 1. 新增数据库表

```sql
-- 角色数据权限配置表（按资源维度）
CREATE TABLE `sys_role_data_permission`  (
  `id` bigint(20) NOT NULL COMMENT '主键',
  `role_id` bigint(20) NOT NULL COMMENT '角色ID',
  `resource_type` varchar(64) NOT NULL COMMENT '资源类型（如：biz_order, biz_book）',
  `data_scope` int(11) NOT NULL COMMENT '数据权限范围（1:全部 2:本部门 3:本部门及以下 4:仅本人 5:自定义）',
  `custom_dept_ids` varchar(500) COMMENT '自定义部门ID列表（JSON格式）',
  `create_time` datetime(3) DEFAULT NULL COMMENT '创建时间',
  `create_user` bigint(20) DEFAULT NULL COMMENT '创建用户',
  PRIMARY KEY (`id`),
  INDEX `idx_rdp_role_id`(`role_id`),
  INDEX `idx_rdp_resource`(`resource_type`)
) ENGINE = InnoDB COMMENT = '角色数据权限配置表';
```

#### 2. 自定义 DataAuthSqlBuilder

```java
@Component
public class ResourceBasedDataAuthSqlBuilder implements DataAuthSqlBuilder {
    
    @Autowired
    private RoleDataPermissionMapper permissionMapper;
    
    @Override
    public String build(LoginUser loginUser, DataScope dataScope) {
        // 1. 获取资源类型（从 Mapper 类名或注解中提取）
        String resourceType = extractResourceType(dataScope);
        
        // 2. 查询该角色对当前资源的权限配置
        Integer dataScope = getRoleDataScopeForResource(loginUser, resourceType);
        
        // 3. 根据权限范围构建 SQL
        return buildSqlByScope(dataScope, loginUser, dataScope);
    }
    
    private String extractResourceType(DataScope dataScope) {
        // 方式1：从 Mapper 类名推断
        // OrderMapper -> biz_order
        
        // 方式2：从 @DataScope 注解的自定义属性获取
        // @DataScope(resourceType = "biz_order")
        
        // 方式3：从配置文件映射获取
        // orderMapper: biz_order
        
        return "biz_order";  // 示例
    }
    
    private Integer getRoleDataScopeForResource(LoginUser user, String resourceType) {
        // 查询 sys_role_data_permission 表
        // 如果用户有多个角色，取最大权限（数字越小权限越大）
        List<RoleDataPermission> permissions = permissionMapper.selectList(
            Wrappers.lambdaQuery(RoleDataPermission.class)
                .in(RoleDataPermission::getRoleId, user.getRoleIds())
                .eq(RoleDataPermission::getResourceType, resourceType)
        );
        
        // 取最大权限
        return permissions.stream()
            .map(RoleDataPermission::getDataScope)
            .min(Integer::compareTo)
            .orElse(4);  // 默认：仅本人
    }
}
```

#### 3. 使用方式

```java
@Mapper
@DataScope(
    tableAlias = "t",
    clazz = ResourceBasedDataAuthSqlBuilder.class  // 使用基于资源的权限控制
)
public interface OrderMapper extends BaseMapper<Order> {
    // 订单模块使用独立的权限配置
}

@Mapper
@DataScope(
    tableAlias = "t",
    clazz = ResourceBasedDataAuthSqlBuilder.class
)
public interface BookMapper extends BaseMapper<Book> {
    // 图书模块使用独立的权限配置
}
```

#### 4. 前端角色管理改造

**当前界面：** 单选数据权限范围

**新界面：** 表格形式，按资源配置

| 资源类型 | 数据权限 | 自定义部门 |
|---------|---------|-----------|
| 订单管理 (biz_order) | [本部门 ▼] | - |
| 图书管理 (biz_book) | [全部数据 ▼] | - |
| 客户管理 (biz_customer) | [自定义 ▼] | [🌳 选择部门] |

### 数据迁移方案

```sql
-- 迁移脚本：将旧的角色 data_scope 迁移到新的资源配置表
INSERT INTO sys_role_data_permission (id, role_id, resource_type, data_scope)
SELECT 
  id,
  role_id,
  'default',  -- 默认资源类型
  data_scope
FROM sys_role
WHERE data_scope IS NOT NULL;

-- 后续：移除 sys_role.data_scope 字段（可选）
-- ALTER TABLE sys_role DROP COLUMN data_scope;
```

### 注意事项

1. **实施成本**：约 11-16 天（含数据库改造、后端开发、前端改造、测试）
2. **风险等级**：中（影响登录流程和数据权限核心逻辑）
3. **建议策略**：
   - 先在个别模块试点，验证后再全量推广
   - 保留兼容期，同时支持新旧两种方式
   - 充分测试各种权限组合场景

4. **大厂常见做法**：
   - 内部系统（ERP、CRM）：基于资源的权限配置
   - SaaS 产品：租户隔离 + 角色权限双重控制
   - 金融/政务：行级 + 列级权限 + 审计日志

### 是否采用此方案？

| 维度 | 当前方案（统一规则） | 扩展方案（资源维度） |
|------|-------------------|-------------------|
| **适用场景** | 80% 的中小企业系统 | 复杂业务、多模块系统 |
| **配置复杂度** | 低（角色级别配置） | 中（角色+资源级别配置） |
| **灵活性** | 中 | 高 |
| **开发成本** | 低 | 中 |
| **维护成本** | 低 | 中 |

**建议**：
- ✅ 如果当前业务使用统一规则足够，**无需升级**
- ✅ 如果有特定模块需要特殊权限，**使用自定义 DataAuthSqlBuilder**
- ✅ 如果业务复杂度持续增长，**考虑升级到资源维度方案**

### 相关参考

- 框架已支持自定义 `DataAuthSqlBuilder`，可通过此扩展点实现特定业务逻辑
- `DefaultDataAuthSqlBuilder` 源码位置：`mldong-framework/mldong-base/src/main/java/com/mldong/auth/data/builder/DefaultDataAuthSqlBuilder.java`
- `DataPermissionAop` 切面源码：`mldong-framework/mldong-base/src/main/java/com/mldong/aop/DataPermissionAop.java`
