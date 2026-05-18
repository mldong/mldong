---
trigger: glob
glob: "**/controller/*.java"
---
# Controller 层开发规范

## 适用范围
本规则适用于 `mldong-admin/src/main/java/com/mldong/modules/{module}/controller/` 下的所有 Controller 类。

## 版本差异说明

### Swagger 注解（重要）

**Boot2（SpringBoot 2.7.18）- 使用 Swagger2**：
```java
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;

@RestController
@Api(tags = "用户管理")
public class UserController {
    
    @PostMapping("/sys/user/save")
    @ApiOperation(value = "添加用户")
    public CommonResult<?> save(@RequestBody UserParam param) {
        // ...
    }
}
```

**Boot3（SpringBoot 3.2.5）- 使用 SpringDoc**：
```java
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.Operation;

@RestController
@Tag(name = "用户管理")
public class UserController {
    
    @PostMapping("/sys/user/save")
    @Operation(summary = "添加用户")
    public CommonResult<?> save(@RequestBody UserParam param) {
        // ...
    }
}
```

**注解对照表**：
| 功能 | Boot2 (Swagger2) | Boot3 (SpringDoc) |
|------|------------------|-------------------|
| 类级别 | `@Api(tags = "xxx")` | `@Tag(name = "xxx")` |
| 方法级别 | `@ApiOperation(value = "xxx")` | `@Operation(summary = "xxx")` |
| 参数 | `@ApiParam` | `@Parameter` |
| 模型 | `@ApiModel` | `@Schema` |
| 字段 | `@ApiModelProperty` | `@Schema` |

**构建脚本会自动处理此差异**，在维护规则时：
- ✅ 使用 Boot2 的 Swagger2 注解作为源格式
- ✅ 构建脚本会自动转换为 Boot3 的 SpringDoc 注解
- ❌ 不要混用两个版本的注解

## 强制规则

### 1. 请求映射规范

#### ✅ 必须遵守
- **全部使用 `@PostMapping`** - 禁止使用 `@GetMapping`、`@DeleteMapping`、`@PutMapping`、`@PatchMapping`
- **统一路径格式**：`/{module}/{entityPath}/{action}`
- **使用 `@RequestBody`** 接收参数（除文件上传外）

#### ❌ 禁止行为
```java
// ❌ 错误：使用其他 HTTP 方法
@GetMapping("/sys/user/detail")
@DeleteMapping("/sys/user/remove")
@PutMapping("/sys/user/update")

// ✅ 正确：统一使用 @PostMapping
@PostMapping("/sys/user/detail")
@PostMapping("/sys/user/remove")
@PostMapping("/sys/user/update")
```

### 2. 权限注解规范

#### ✅ 必须遵守
- 所有业务接口必须添加 `@SaCheckPermission` 注解
- 权限标识格式：`{module}:{entityPath}:{action}`
- 多权限使用 `mode = SaMode.OR`

```java
// 单权限
@SaCheckPermission("sys:user:save")

// 多权限（满足其一即可）
@SaCheckPermission(value = {"sys:user:detail", "sys:user:page"}, mode = SaMode.OR)

// 不需要权限的接口（如登录、验证码）
@SaIgnore
```

#### ❌ 禁止行为
```java
// ❌ 错误：缺少权限注解
@PostMapping("/sys/user/save")
@ApiOperation(value = "添加用户")  // Swagger2/SpringDoc 注解（版本差异见下方说明）
public CommonResult<?> save(@RequestBody UserParam param) {
    // ...
}

// ✅ 正确：添加权限注解
@PostMapping("/sys/user/save")
@ApiOperation(value = "添加用户")
@SaCheckPermission("sys:user:save")
public CommonResult<?> save(@RequestBody UserParam param) {
    // ...
}
```

### 3. 参数校验规范

#### ✅ 必须遵守
- 使用 `@Validated` 注解 + 分组校验
- 保存操作使用 `Groups.Save.class`
- 更新操作使用 `Groups.Update.class`
- 自定义场景使用自定义分组（如 `UserParam.ValidInfo.class`）

```java
// 保存操作
@PostMapping("/sys/user/save")
public CommonResult<?> save(@RequestBody @Validated({Groups.Save.class}) UserParam param) {
    // ...
}

// 更新操作
@PostMapping("/sys/user/update")
public CommonResult<?> update(@RequestBody @Validated({Groups.Update.class}) UserParam param) {
    // ...
}

// 自定义校验分组
@PostMapping("/sys/user/updateInfo")
public CommonResult<?> updateInfo(@RequestBody @Validated({UserParam.ValidInfo.class}) UserParam param) {
    // ...
}
```

### 4. 返回结果规范

#### ✅ 必须遵守
- 统一使用 `CommonResult<?>` 封装返回结果
- 成功返回：`CommonResult.ok()` 或 `CommonResult.ok(msg)`
- 失败返回：`CommonResult.fail(msg)` 或 `CommonResult.fail(errEnum)`
- 数据返回：`CommonResult.data(data)`

```java
// 成功-无数据
userService.save(param);
return CommonResult.ok();

// 成功-带消息
if(isSuccess) {
    return CommonResult.ok("重置用户密码成功");
}

// 成功-带数据
return CommonResult.data(userService.findById(param.getId()));
return CommonResult.data(userService.page(param));

// 失败-简单消息
return CommonResult.fail("操作失败");

// 失败-错误枚举
return CommonResult.fail(ErrEnum.PARAM_ERROR);
```

#### ❌ 禁止行为
```java
// ❌ 错误：直接返回数据
@PostMapping("/sys/user/detail")
public UserVO detail(@RequestBody IdParam param) {
    return userService.findById(param.getId());
}

// ❌ 错误：返回 Map 或其他类型
@PostMapping("/sys/user/info")
public Map<String, Object> info() {
    return userService.getInfo();
}

// ✅ 正确：使用 CommonResult 封装
@PostMapping("/sys/user/detail")
public CommonResult<UserVO> detail(@RequestBody IdParam param) {
    return CommonResult.data(userService.findById(param.getId()));
}
```

### 5. 类定义规范

#### ✅ 必须遵守
```java
@RestController
@Api(tags = "用户管理")
@RequiredArgsConstructor
public class UserController {
    private final UserService userService;
    
    // 方法实现...
}
```

**关键要素**：
- `@RestController` - 声明为 REST 控制器
- `@Api(tags = "xxx管理")` - Swagger 文档标签
- `@RequiredArgsConstructor` - Lombok 构造器注入
- 使用 `private final` 声明服务依赖

#### ❌ 禁止行为
```java
// ❌ 错误：使用 @Autowired 或 @Resource
@Autowired
private UserService userService;

@Resource
private UserService userService;

// ✅ 正确：构造器注入
@RequiredArgsConstructor
public class UserController {
    private final UserService userService;
}
```

## 标准接口模板

### CRUD 标准接口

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
import io.swagger.annotations.Api;        // Boot2: Swagger2 | Boot3: 自动替换为 springdoc
import io.swagger.annotations.ApiOperation; // Boot2: Swagger2 | Boot3: 自动替换为 springdoc
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * <p>
 * {表注释} 前端控制器
 * </p>
 *
 * @author {author}
 * @since {date}
 */
@RestController
@Api(tags = "{表注释}管理")  // Boot2: Swagger2 | Boot3: 自动替换为 @Tag
@RequiredArgsConstructor
public class {Entity}Controller {
    private final {Entity}Service {entityPath}Service;

    /**
     * 添加{表注释}
     * @param param
     * @return
     */
    @PostMapping("/{module}/{entityPath}/save")
    @ApiOperation(value = "添加{表注释}")  // Boot2: @ApiOperation | Boot3: @Operation
    @SaCheckPermission("{module}:{entityPath}:save")
    public CommonResult<?> save(@RequestBody @Validated({Groups.Save.class}) {Entity}Param param) {
        {entityPath}Service.save(param);
        return CommonResult.ok();
    }

    /**
     * 删除{表注释}
     * @param param
     * @return
     */
    @PostMapping("/{module}/{entityPath}/remove")
    @ApiOperation(value = "删除{表注释}")
    @SaCheckPermission("{module}:{entityPath}:remove")
    public CommonResult<?> remove(@RequestBody IdsParam param) {
        {entityPath}Service.removeBatchByIds(param.getIds());
        return CommonResult.ok();
    }

    /**
     * 修改{表注释}
     * @param param
     * @return
     */
    @PostMapping("/{module}/{entityPath}/update")
    @ApiOperation(value = "修改{表注释}")
    @SaCheckPermission("{module}:{entityPath}:update")
    public CommonResult<?> update(@RequestBody @Validated({Groups.Update.class}) {Entity}Param param) {
        {entityPath}Service.update(param);
        return CommonResult.ok();
    }

    /**
     * 查询单个{表注释}
     * @param param
     * @return
     */
    @PostMapping("/{module}/{entityPath}/detail")
    @ApiOperation(value = "查询单个{表注释}")
    @SaCheckPermission(value = {"{module}:{entityPath}:detail", "{module}:{entityPath}:page"}, mode = SaMode.OR)
    public CommonResult<{Entity}VO> detail(@RequestBody IdParam param) {
        return CommonResult.data({entityPath}Service.findById(param.getId()));
    }

    /**
     * 分页查询{表注释}列表
     * @param param
     * @return
     */
    @PostMapping("/{module}/{entityPath}/page")
    @ApiOperation(value = "分页查询{表注释}列表")
    @SaCheckPermission("{module}:{entityPath}:page")
    public CommonResult<CommonPage<{Entity}VO>> page(@RequestBody {Entity}PageParam param) {
        return CommonResult.data({entityPath}Service.page(param));
    }
}
```

### 树形结构接口

在标准 CRUD 基础上增加：

```java
/**
 * 查询{表注释}列表
 * @param param
 * @return
 */
@PostMapping("/{module}/{entityPath}/list")
@ApiOperation(value = "查询{表注释}列表")
@SaCheckPermission("{module}:{entityPath}:list")
public CommonResult<List<{Entity}>> list(@RequestBody {Entity}PageParam param) {
    if(StrUtil.isEmpty(param.getOrderBy())){
        param.setOrderBy("sort asc");
    }
    return CommonResult.data({entityPath}Service.list(param.buildQueryWrapper()));
}

/**
 * 查询{表注释}树
 * @param param
 * @return
 */
@PostMapping("/{module}/{entityPath}/tree")
@ApiOperation(value = "查询{表注释}树")
@SaCheckPermission("{module}:{entityPath}:tree")
public CommonResult<List<{Entity}>> tree(@RequestBody {Entity}PageParam param) {
    return CommonResult.data({entityPath}Service.tree(param));
}
```

### 下拉选择接口

```java
/**
 * {实体}下拉列表
 * @param param
 * @return
 */
@PostMapping("/{module}/{entityPath}/select")
@ApiOperation(value = "{实体}下拉列表")
public CommonResult<List<LabelValueVO>> select(@RequestBody @Validated {Entity}PageParam param) {
    return CommonResult.data({entityPath}Service.select(param));
}
```

## 命名规范

### 权限标识命名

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

### 方法命名

| 操作 | 方法名 | 说明 |
|------|--------|------|
| 新增 | `save` | 保存新记录 |
| 删除 | `remove` | 删除记录（支持批量） |
| 修改 | `update` | 更新记录 |
| 详情 | `detail` | 查询单条详情 |
| 分页 | `page` | 分页查询 |
| 列表 | `list` | 列表查询（不分页） |
| 树形 | `tree` | 树形查询 |
| 下拉 | `select` | 下拉选择列表 |

## 注释规范

### 类注释
```java
/**
 * <p>
 * {表注释} 前端控制器
 * </p>
 *
 * @author {author}
 * @since {date}
 */
```

### 方法注释
```java
/**
 * 添加{表注释}
 * @param param 参数
 * @return 结果
 */
```

**简化版**（代码生成器使用）：
```java
/**
 * 添加{表注释}
 * @param param
 * @return
 */
```

## 检查清单

开发 Controller 时，逐项检查：

- [ ] 使用 `@RestController` 注解
- [ ] 使用 `@Api(tags = "xxx管理")` 注解
- [ ] 使用 `@RequiredArgsConstructor` 注解
- [ ] 所有依赖使用 `private final` 声明
- [ ] 所有接口使用 `@PostMapping`
- [ ] 所有业务接口添加 `@SaCheckPermission`
- [ ] 权限标识格式正确：`{module}:{entityPath}:{action}`
- [ ] 添加 `@ApiOperation` 注解
- [ ] 使用 `@Validated` 进行参数校验
- [ ] 保存操作使用 `Groups.Save.class`
- [ ] 更新操作使用 `Groups.Update.class`
- [ ] 统一使用 `CommonResult<?>` 封装返回
- [ ] 路径格式：`/{module}/{entityPath}/{action}`
- [ ] 方法命名符合规范
- [ ] 注释完整清晰

## 特殊场景

### 1. 不需要权限的接口

```java
@PostMapping("/sys/login")
@ApiOperation(value = "登录")
@SaIgnore  // 忽略权限验证
public CommonResult<LoginVO> login(@RequestBody @Validated LoginParam param) {
    // ...
}
```

### 2. 个人接口（无需权限标识）

```java
@PostMapping("/sys/user/info")
@ApiOperation(value = "获取用户个人信息", notes = "sys:user:info")
public CommonResult<LoginUser> info() {
    return CommonResult.data(userService.info());
}
```

### 3. 多权限 OR 逻辑

```java
@PostMapping("/sys/user/detail")
@ApiOperation(value = "查询单个用户")
@SaCheckPermission(value = {"sys:user:detail", "sys:user:page"}, mode = SaMode.OR)
public CommonResult<UserVO> detail(@RequestBody IdParam param) {
    return CommonResult.data(userService.findById(param.getId()));
}
```

### 4. 自定义校验分组

```java
@PostMapping("/sys/user/updatePwd")
@ApiOperation(value = "修改用户个人密码")
public CommonResult<?> updatePwd(@RequestBody @Validated({UserParam.UpdatePwd.class}) UserParam param) {
    // ...
}
```

## 总结

Controller 层的核心职责：
1. **接收请求** - 统一 POST 方式
2. **参数校验** - 使用 `@Validated` + 分组
3. **权限验证** - 使用 `@SaCheckPermission`
4. **调用服务** - 委托给 Service 层处理
5. **封装响应** - 使用 `CommonResult` 统一返回

**关键原则**：Controller 应保持简洁，不包含业务逻辑，仅做请求转发和响应封装。
