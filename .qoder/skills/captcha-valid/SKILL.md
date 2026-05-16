---
name: captcha-valid
description: 使用 @CaptchaValid 注解为任意业务接口添加验证码校验功能。支持自定义字段名，适用于登录外的其他需要验证码保护的场景（如注册、修改密码、敏感操作等）。
version: ['boot2', 'boot3']
platform: ['qoder', 'cursor', 'trae', 'copilot', 'windsurf']
module: ['common']
company: ['public', 'private']
jdk: ['8', '17']
priority: medium
---

# 验证码校验技能（Captcha Valid）

## 功能说明

通过 `@CaptchaValid` 注解为任意业务接口添加验证码校验，无需手动编写校验逻辑。

**核心组件：**
- `@CaptchaValid` - 验证码校验注解
- `CaptchaInterceptor` - 验证码拦截器（自动校验）
- `CaptchaManager` - 验证码管理器（生成和校验）

## 使用场景

- 注册接口需要验证码
- 修改密码接口需要验证码
- 敏感操作需要验证码（如删除、转账）
- 防刷接口需要验证码
- 任何需要人机验证的业务场景

## 核心组件

### 1. @CaptchaValid 注解

位置：`mldong-framework/mldong-base/src/main/java/com/mldong/annotation/CaptchaValid.java`

**注解定义：**
```java
@Inherited
@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.METHOD})
public @interface CaptchaValid {
    // 验证码 UUID 字段名（默认：uuid）
    String uuidKey() default CommonConstant.CAPTCHA_UUID_KEY;
    
    // 验证码 CODE 字段名（默认：code）
    String codeKey() default CommonConstant.CAPTCHA_CODE_KEY;
}
```

### 2. CaptchaInterceptor 拦截器

位置：`mldong-framework/mldong-base/src/main/java/com/mldong/captcha/CaptchaInterceptor.java`

**工作原理：**
```java
public class CaptchaInterceptor implements HandlerInterceptor {
    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if(handler instanceof HandlerMethod) {
            HandlerMethod handlerMethod = (HandlerMethod) handler;
            // 检查方法是否有 @CaptchaValid 注解
            CaptchaValid captchaValid = handlerMethod.getMethodAnnotation(CaptchaValid.class);
            if(captchaValid != null) {
                // 自动校验验证码
                CaptchaManager captchaManager = SpringUtil.getBean(CaptchaManager.class);
                if(!captchaManager.validate(request, captchaValid)) {
                    ServiceException.throwBiz(99999999, "图片验证码错误");
                }
            }
        }
        return true;
    }
}
```

## 代码样例

### 样例 1：注册接口使用验证码

```java
@PostMapping("/sys/user/register")
@ApiOperation(value = "用户注册")
@CaptchaValid  // ← 添加验证码校验
public CommonResult<?> register(@RequestBody @Validated UserParam param) {
    userService.register(param);
    return CommonResult.ok("注册成功");
}
```

**前端请求：**
```java
{
    "userName": "newuser",
    "password": "password123",
    "realName": "新用户",
    "mobilePhone": "13800138000",
    "uuid": "abc123-def456",      // 从验证码接口获取
    "code": "A3K9P"               // 用户输入的验证码
}
```

### 样例 2：修改密码接口使用验证码

```java
@PostMapping("/sys/user/updatePwd")
@ApiOperation(value = "修改密码")
@CaptchaValid  // ← 添加验证码校验
public CommonResult<?> updatePwd(@RequestBody @Validated UserParam param) {
    param.setId(LoginUserHolder.me().getId());
    userService.updatePwd(param);
    return CommonResult.ok("修改密码成功");
}
```

### 样例 3：自定义验证码字段名

```java
@PostMapping("/biz/sensitiveOperation")
@ApiOperation(value = "敏感操作")
@CaptchaValid(uuidKey = "captchaUuid", codeKey = "captchaCode")  // ← 自定义字段名
public CommonResult<?> sensitiveOperation(@RequestBody BizParam param) {
    // 业务逻辑
    return CommonResult.ok("操作成功");
}
```

**前端请求：**
```java
{
    "operationType": "delete",
    "targetId": 123456,
    "captchaUuid": "abc123-def456",  // 自定义字段名
    "captchaCode": "A3K9P"           // 自定义字段名
}
```

### 样例 4：获取验证码（通用）

```java
@PostMapping("/sys/captcha")
@ApiOperation(value = "获取验证码")
public CommonResult<?> captcha(@RequestBody CaptchaParam param) {
    return CommonResult.data(captchaManager.create(param));
}
```

**请求参数（可选）：**
```java
{
    "width": 130,      // 图片宽度（默认130）
    "height": 48,      // 图片高度（默认48）
    "len": 5,          // 字符长度（默认5）
    "charType": 3      // 字符类型（1=纯数字，2=纯字母，3=字母数字混合）
}
```

**返回结果：**
```java
{
    "code": 0,
    "msg": "成功",
    "data": {
        "uuid": "abc123-def456-ghi789",
        "base64": "data:image/png;base64,iVBORw0KGgoAAAANSUhEUg..."
    }
}
```

## 工作流程

```
1. 前端调用验证码接口
   POST /sys/captcha
   ↓
   返回: { uuid, base64 }
   
2. 前端显示验证码图片
   <img src="base64">
   
3. 用户输入验证码并提交业务请求
   POST /biz/xxx
   {
     "param1": "value1",
     "uuid": "abc123...",    // 验证码UUID
     "code": "A3K9P"         // 用户输入的验证码
   }
   
4. CaptchaInterceptor 拦截器自动校验
   ↓
   检查 @CaptchaValid 注解
   ↓
   调用 captchaManager.validate(request, captchaValid)
   ↓
   校验成功 → 继续执行业务逻辑
   校验失败 → 抛出异常 "图片验证码错误"
```

## 验证码获取方式

拦截器支持 3 种方式获取验证码参数：

### 方式 1：从请求正文获取（推荐）

```java
// 前端在 JSON 中传递
{
    "uuid": "abc123...",
    "code": "A3K9P"
}

// 拦截器通过 QueryParamHolder 获取
uuid = QueryParamHolder.me().getStr("uuid");
code = QueryParamHolder.me().getStr("code");
```

### 方式 2：从请求参数获取

```java
// URL 参数
POST /biz/xxx?uuid=abc123&code=A3K9P

// 拦截器获取
uuid = request.getParameter("uuid");
code = request.getParameter("code");
```

### 方式 3：从请求头获取

```java
// 请求头
Headers:
  uuid: abc123...
  code: A3K9P

// 拦截器获取
uuid = request.getHeader("uuid");
code = request.getHeader("code");
```

## 注意事项

### 1. 验证码开关

**重要说明：**

- `MOLE_CAPTCHA_OPEN` 配置**只针对登录接口**的验证码校验有效
- `@CaptchaValid` 注解的校验**不受开关控制，始终生效**

```java
// 获取验证码开关（仅用于登录接口）
Boolean captchaOpen = ConstantContextHolder.getCaptchaOpenFlag();

// 配置项：MOLE_CAPTCHA_OPEN
// 默认值：false（默认关闭）
```

**登录接口中的使用：**
```java
// 登录时检查开关
if(ConstantContextHolder.getCaptchaOpenFlag()){
    // 开关打开时才校验验证码
    if(!captchaManager.validate(HttpServletUtil.getRequest())) {
        ServiceException.throwBiz(SysErrEnum.CAPTCHA_ERROR);
    }
}
```

**业务接口中的使用（不受开关控制）：**
```java
// @CaptchaValid 注解始终生效，不受 MOLE_CAPTCHA_OPEN 控制
@PostMapping("/sys/user/register")
@CaptchaValid  // ← 始终校验验证码
public CommonResult<?> register(@RequestBody UserParam param) {
    // 业务逻辑
}
```

### 2. 字段名配置

```java
// 默认字段名
CommonConstant.CAPTCHA_UUID_KEY = "uuid";
CommonConstant.CAPTCHA_CODE_KEY = "code";

// 自定义字段名
@CaptchaValid(uuidKey = "captchaUuid", codeKey = "captchaCode")
```

### 3. 验证码有效期

- 有效期：10分钟
- 存储位置：Redis
- 校验成功后自动删除（一次性使用）

### 4. 错误处理

验证码校验失败时：
```java
ServiceException.throwBiz(99999999, "图片验证码错误");
```

前端会收到：
```java
{
    "code": 99999999,
    "msg": "图片验证码错误",
    "data": null
}
```

### 5. 与登录验证码的区别

| 特性 | 登录验证码 | @CaptchaValid 验证码 |
|------|-----------|---------------------|
| **使用方式** | 手动校验 | 注解自动校验 |
| **开关控制** | 受 MOLE_CAPTCHA_OPEN 控制 | 不受开关控制 |
| **应用场景** | 仅登录接口 | 任意业务接口 |
| **校验逻辑** | 在 AuthService 中编写 | CaptchaInterceptor 自动处理 |

## 扩展指南

### 添加自定义验证码校验逻辑

如果需要更复杂的校验逻辑（如记录失败次数），可以在拦截器之前添加自定义逻辑：

```java
@PostMapping("/biz/xxx")
@CaptchaValid
public CommonResult<?> bizMethod(@RequestBody BizParam param) {
    // 业务逻辑
    return CommonResult.ok();
}
```

### 批量接口添加验证码

使用切面或基类统一添加：

```java
// 方式1：使用基类
public abstract class CaptchaRequiredController {
    // 子类方法添加 @CaptchaValid
}

// 方式2：使用 AOP
@Aspect
@Component
public class CaptchaAspect {
    @Before("@annotation(captchaValid)")
    public void before(JoinPoint joinPoint, CaptchaValid captchaValid) {
        // 自定义逻辑
    }
}
```

## 常见问题

### Q1: 验证码一直提示错误？

检查以下几点：
1. 前端传递的字段名是否正确（uuid、code）
2. 验证码是否过期（10分钟有效期）
3. 验证码是否已使用（一次性）
4. Redis 是否正常运行

### Q2: 如何关闭某个接口的验证码？

直接移除 `@CaptchaValid` 注解即可。

### Q3: 验证码可以重复使用吗？

不可以。验证码校验成功后会自动从 Redis 中删除。

### Q4: 如何自定义验证码错误提示？

可以修改 CaptchaInterceptor 中的错误码和消息：

```java
if(!captchaManager.validate(request, captchaValid)) {
    ServiceException.throwBiz(自定义错误码, "自定义错误消息");
}
```

## 相关文档

- [@CaptchaValid 注解定义](../../mldong-framework/mldong-base/src/main/java/com/mldong/annotation/CaptchaValid.java)
- [CaptchaInterceptor 拦截器](../../mldong-framework/mldong-base/src/main/java/com/mldong/captcha/CaptchaInterceptor.java)
- [CaptchaManager 验证码管理](../../mldong-framework/mldong-base/src/main/java/com/mldong/captcha/CaptchaManager.java)
- [认证授权技能](../auth/SKILL.md)
