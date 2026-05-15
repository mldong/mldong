---
trigger: always_on
---
# 安全与权限规范

## 适用范围
本规则适用于整个项目的安全认证、权限控制、数据权限等相关代码。

## 技术栈
- **sa-token 1.42.0** - 权限认证框架
- **JWT** - Token 生成与验证
- **Redis** - Token 存储

## 认证规范

### 1. 登录认证

#### 登录流程

```java
@PostMapping("/sys/login")
@ApiOperation(value = "登录")
@SaIgnore  // 登录接口不需要权限
public CommonResult<LoginVO> login(@RequestBody @Validated LoginParam param) {
    // 1. 验证码校验
    captchaManager.check(param.getCaptchaKey(), param.getCaptchaCode());
    
    // 2. 用户认证
    LoginUser loginUser = authService.login(param.getUserName(), param.getPassword());
    
    // 3. 生成 Token
    StpUtil.login(loginUser.getId());
    
    // 4. 存储用户信息到 Session
    StpUtil.getSession().set("loginUser", loginUser);
    
    // 5. 返回 Token
    LoginVO loginVO = new LoginVO();
    loginVO.setToken(StpUtil.getTokenValue());
    return CommonResult.data(loginVO);
}
```

#### Token 验证

框架已配置全局拦截器，自动验证 Token：

```java
// 需要登录的接口：自动验证 Token
// 不需要登录的接口：添加 @SaIgnore 注解
@PostMapping("/sys/login")
@SaIgnore
public CommonResult<?> login() {
    // ...
}
```

### 2. 获取当前用户信息

```java
// 方式 1：通过 LoginUserHolder（推荐）
LoginUser loginUser = LoginUserHolder.me();
Long userId = loginUser.getId();
String userName = loginUser.getUserName();
Long deptId = loginUser.getDeptId();

// 方式 2：通过 StpUtil
Long userId = StpUtil.getLoginIdAsLong();
LoginUser loginUser = (LoginUser) StpUtil.getSession().get("loginUser");
```

### 3. 注销登录

```java
@PostMapping("/sys/logout")
@ApiOperation(value = "注销登录")
public CommonResult<?> logout() {
    StpUtil.logout();  // 注销当前登录
    return CommonResult.ok();
}
```

## 权限控制规范

### 1. 权限注解

#### @SaCheckPermission

```java
// 单权限验证
@PostMapping("/sys/user/save")
@SaCheckPermission("sys:user:save")
public CommonResult<?> save(@RequestBody UserParam param) {
    // ...
}

// 多权限验证（OR 逻辑）
@PostMapping("/sys/user/detail")
@SaCheckPermission(value = {"sys:user:detail", "sys:user:page"}, mode = SaMode.OR)
public CommonResult<?> detail(@RequestBody IdParam param) {
    // ...
}

// 多权限验证（AND 逻辑）
@PostMapping("/sys/user/export")
@SaCheckPermission(value = {"sys:user:export", "sys:user:page"}, mode = SaMode.AND)
public void export(HttpServletResponse response) {
    // ...
}
```

#### @SaIgnore

```java
// 忽略权限验证（如登录、验证码等接口）
@PostMapping("/sys/login")
@SaIgnore
public CommonResult<?> login() {
    // ...
}
```

### 2. 权限标识命名规范

**格式**：`{module}:{entityPath}:{action}`

| 元素 | 说明 | 示例 |
|------|------|------|
| module | 模块名 | `sys`、`biz`、`dev` |
| entityPath | 实体路径（小写驼峰） | `user`、`role`、`dept` |
| action | 操作类型 | `save`、`update`、`remove`、`page`、`detail` |

#### 标准权限标识

| 操作 | 权限标识 | 示例 |
|------|---------|------|
| 新增 | `{module}:{entityPath}:save` | `sys:user:save` |
| 删除 | `{module}:{entityPath}:remove` | `sys:user:remove` |
| 修改 | `{module}:{entityPath}:update` | `sys:user:update` |
| 详情 | `{module}:{entityPath}:detail` | `sys:user:detail` |
| 分页 | `{module}:{entityPath}:page` | `sys:user:page` |
| 列表 | `{module}:{entityPath}:list` | `sys:menu:list` |
| 树形 | `{module}:{entityPath}:tree` | `sys:dept:tree` |
| 导出 | `{module}:{entityPath}:export` | `sys:user:export` |
| 导入 | `{module}:{entityPath}:import` | `sys:user:import` |
| 授权 | `{module}:{entityPath}:grantRole` | `sys:user:grantRole` |

### 3. 代码中验证权限

```java
// 验证单个权限
StpUtil.checkPermission("sys:user:save");

// 验证多个权限（OR 逻辑）
StpUtil.checkPermissionOr("sys:user:detail", "sys:user:page");

// 验证多个权限（AND 逻辑）
StpUtil.checkPermissionAnd("sys:user:export", "sys:user:page");

// 验证角色
StpUtil.checkRole("admin");
```

## 数据权限规范

### 1. 数据权限类型

| 类型 | 说明 | 实现方式 |
|------|------|---------|
| 全部数据 | 不限制 | 超级管理员 |
| 本部门数据 | 仅查看本部门 | `apply_dept_id = #{deptId}` |
| 本部门及以下 | 查看本部门及子部门 | `apply_dept_id IN (本部门及子部门ID列表)` |
| 仅本人数据 | 仅查看自己创建的 | `apply_user_id = #{userId}` |
| 自定义数据 | 按角色配置 | 根据角色配置动态过滤 |

### 2. Service 层实现

```java
@Override
public CommonPage<{Entity}VO> page({Entity}PageParam param) {
    IPage<{Entity}VO> page = param.buildMpPage();
    QueryWrapper queryWrapper = param.buildQueryWrapper();
    queryWrapper.eq("t.is_deleted", YesNoEnum.NO);
    
    // 数据权限过滤
    if (!LoginUserHolder.me().isSuperAdmin()) {
        // 非超级管理员，添加数据权限过滤
        Long deptId = LoginUserHolder.me().getDeptId();
        Long userId = LoginUserHolder.me().getId();
        
        // 方式 1：仅本部门数据
        queryWrapper.eq("t.apply_dept_id", deptId);
        
        // 方式 2：本部门及以下（需要递归查询子部门）
        List<Long> deptIds = deptService.getDeptAndChildrenIds(deptId);
        queryWrapper.in("t.apply_dept_id", deptIds);
        
        // 方式 3：仅本人数据
        queryWrapper.eq("t.apply_user_id", userId);
    }
    
    List<{Entity}VO> list = baseMapper.selectCustom(page, queryWrapper);
    page.setRecords(list);
    return CommonPage.toPage(page);
}
```

### 3. 通用数据权限工具

项目提供了通用的数据权限处理工具：

```java
// 在 Controller 中使用
@PostMapping("/lowCode/{tableName}/page")
public CommonResult<CommonPage<Dict>> tablePage(
        @PathVariable("tableName") String tableName,
        @RequestBody PageParam<Dict> param) {
    
    if(schemaService.validateTableField(tableName, "apply_dept_id","apply_user_id")){
        // 存在申请部门id和申请用户id，自动做数据权限
        return CommonResult.data(
            LowCodeServiceUtil.tablePage(tableName, param, "apply_dept_id", "apply_user_id")
        );
    }
    
    return CommonResult.data(LowCodeServiceUtil.tablePage(tableName, param));
}
```

## 接口安全规范

### 1. 防止越权操作

#### 水平越权防护

```java
// ❌ 错误：未验证资源归属
@PostMapping("/biz/order/detail")
public CommonResult<OrderVO> detail(@RequestBody IdParam param) {
    OrderVO order = orderService.findById(param.getId());
    return CommonResult.data(order);  // 任何人都可以查看任何订单
}

// ✅ 正确：验证资源归属
@PostMapping("/biz/order/detail")
public CommonResult<OrderVO> detail(@RequestBody IdParam param) {
    OrderVO order = orderService.findById(param.getId());
    if (order == null) {
        return CommonResult.fail("订单不存在");
    }
    
    // 验证订单是否属于当前用户
    if (!order.getUserId().equals(LoginUserHolder.me().getId())) {
        return CommonResult.fail("无权查看该订单");
    }
    
    return CommonResult.data(order);
}
```

#### 垂直越权防护

```java
// ❌ 错误：普通用户可以执行管理员操作
@PostMapping("/sys/user/remove")
public CommonResult<?> remove(@RequestBody IdsParam param) {
    userService.removeBatchByIds(param.getIds());
    return CommonResult.ok();
}

// ✅ 正确：添加权限验证
@PostMapping("/sys/user/remove")
@SaCheckPermission("sys:user:remove")  // 仅管理员有此权限
public CommonResult<?> remove(@RequestBody IdsParam param) {
    userService.removeBatchByIds(param.getIds());
    return CommonResult.ok();
}
```

### 2. 敏感操作二次验证

```java
// 删除操作需要二次验证
@PostMapping("/sys/user/remove")
@SaCheckPermission("sys:user:remove")
public CommonResult<?> remove(@RequestBody @Validated RemoveParam param) {
    // 验证二次确认密码
    LoginUser loginUser = LoginUserHolder.me();
    if (!passwordEncoder.matches(param.getPassword(), loginUser.getPassword())) {
        return CommonResult.fail("密码错误");
    }
    
    userService.removeBatchByIds(param.getIds());
    return CommonResult.ok();
}
```

## 密码安全规范

### 1. 密码加密存储

```java
// ✅ 正确：使用 BCrypt 加密
@Service
public class UserServiceImpl extends ServiceImpl<UserMapper, User> implements UserService {
    
    @Autowired
    private PasswordEncoder passwordEncoder;
    
    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean save(UserParam param) {
        User user = new User();
        BeanUtil.copyProperties(param, user);
        
        // 密码加密
        String encodedPassword = passwordEncoder.encode(param.getPassword());
        user.setPassword(encodedPassword);
        
        return super.save(user);
    }
}
```

### 2. 密码修改

```java
@Override
public boolean updatePwd(UserParam param) {
    User user = this.getById(param.getId());
    if (user == null) {
        throw new BusinessException("用户不存在");
    }
    
    // 验证旧密码
    if (!passwordEncoder.matches(param.getOldPassword(), user.getPassword())) {
        throw new BusinessException("旧密码错误");
    }
    
    // 更新新密码
    String encodedPassword = passwordEncoder.encode(param.getNewPassword());
    user.setPassword(encodedPassword);
    
    return this.updateById(user);
}
```

### 3. 密码重置

```java
@Override
public boolean resetPwd(List<Long> ids) {
    // 重置为默认密码
    String defaultPassword = "123456";
    String encodedPassword = passwordEncoder.encode(defaultPassword);
    
    UpdateWrapper<User> updateWrapper = new UpdateWrapper<>();
    updateWrapper.in("id", ids);
    updateWrapper.set("password", encodedPassword);
    
    return this.update(updateWrapper);
}
```

## 接口防刷规范

### 1. 接口限流

```java
// 使用 @SaToken 限流注解
@SaCheckLimit(type = LimitType.IP, count = 100, time = 60)
@PostMapping("/sys/login")
public CommonResult<?> login(@RequestBody LoginParam param) {
    // 同一 IP 60 秒内最多请求 100 次
}
```

### 2. 验证码防护

```java
// 登录前验证验证码
@PostMapping("/sys/login")
public CommonResult<?> login(@RequestBody LoginParam param) {
    // 验证码校验
    captchaManager.check(param.getCaptchaKey(), param.getCaptchaCode());
    
    // 登录逻辑...
}
```

## 数据安全规范

### 1. SQL 注入防护

```java
// ✅ 正确：使用参数化查询
queryWrapper.eq("user_name", userName);

// ❌ 错误：拼接 SQL（会导致 SQL 注入）
queryWrapper.apply("user_name = '" + userName + "'");
```

### 2. XSS 防护

框架已配置全局 XSS 过滤器，自动处理请求参数中的 XSS 攻击。

### 3. 敏感数据脱敏

```java
// 返回前端时脱敏
@Override
public UserVO findById(Long id) {
    UserVO vo = baseMapper.findById(id);
    if (vo != null) {
        // 手机号脱敏
        if (StrUtil.isNotEmpty(vo.getPhone())) {
            vo.setPhone(vo.getPhone().replaceAll("(\\d{3})\\d{4}(\\d{4})", "$1****$2"));
        }
        
        // 邮箱脱敏
        if (StrUtil.isNotEmpty(vo.getEmail())) {
            String[] parts = vo.getEmail().split("@");
            if (parts.length == 2) {
                vo.setEmail(parts[0].charAt(0) + "***@" + parts[1]);
            }
        }
    }
    return vo;
}
```

## 检查清单

### 认证检查
- [ ] 登录接口添加 `@SaIgnore` 注解
- [ ] 登录成功后调用 `StpUtil.login()`
- [ ] 用户信息存储到 Session
- [ ] 返回 Token 给前端
- [ ] 使用 `LoginUserHolder.me()` 获取当前用户

### 权限检查
- [ ] 所有业务接口添加 `@SaCheckPermission`
- [ ] 权限标识格式：`{module}:{entityPath}:{action}`
- [ ] 多权限使用 `mode = SaMode.OR` 或 `SaMode.AND`
- [ ] 不需要权限的接口添加 `@SaIgnore`

### 数据权限检查
- [ ] 非超级管理员添加数据权限过滤
- [ ] 使用 `apply_dept_id` 和 `apply_user_id` 字段
- [ ] 部门数据权限包含子部门

### 安全检查
- [ ] 密码使用 BCrypt 加密
- [ ] 防止水平越权（验证资源归属）
- [ ] 防止垂直越权（验证权限）
- [ ] 敏感操作添加二次验证
- [ ] 使用参数化查询防止 SQL 注入
- [ ] 敏感数据返回前端时脱敏

## 总结

安全与权限的核心原则：
1. **认证优先** - 所有接口默认需要登录，公开的添加 `@SaIgnore`
2. **权限控制** - 所有业务操作验证权限标识
3. **数据隔离** - 非管理员只能查看自己有权查看的数据
4. **防越权** - 验证资源归属，防止水平/垂直越权
5. **敏感保护** - 密码加密、数据脱敏、防 SQL 注入

**关键原则**：
- 默认拒绝，显式授权
- 最小权限原则
- 纵深防御（多层防护）
- 敏感操作二次验证
