---
name: auth
description: 生成符合 mldong 项目规范的认证授权代码，包括登录、退出、验证码、第三方账号绑定、用户扮演等功能。基于 Sa-Token 实现完整的认证授权体系。
version: ['boot2', 'boot3']
platform: ['qoder', 'cursor', 'trae', 'copilot', 'windsurf']
module: ['sys']
company: ['public', 'private']
jdk: ['8', '17']
priority: high
---

# 认证授权技能（Auth）

## 功能说明

为 mldong 项目生成完整的认证授权模块代码，包括：
- 用户登录/退出
- 图片验证码
- 第三方账号绑定/解绑
- 用户扮演（调试/运维）
- SM2 加密传输
- LoginUser 上下文管理

## 使用场景

- 新项目需要完整的登录认证模块
- 需要添加第三方登录（微信、钉钉、企业微信等）
- 需要实现用户扮演功能（超级管理员调试）
- 需要 SM2 加密传输密码（国密合规）
- 需要验证码防暴力破解

## 技术栈

- **认证框架**：Sa-Token
- **密码加密**：SM2 国密算法（可选）
- **验证码**：CaptchaManager
- **上下文管理**：LoginUserHolder
- **登录用户**：LoginUser（包含完整用户信息）

## 核心组件

### 1. ConstantContextHolder（系统配置获取句柄）

位置：`mldong-framework/mldong-base/src/main/java/com/mldong/context/constant/ConstantContextHolder.java`

**作用**：统一管理系统配置参数，支持从 sys_config 表、环境变量中动态获取配置。

**常用方法：**
```java
// 验证码开关
Boolean captchaOpen = ConstantContextHolder.getCaptchaOpenFlag();

// SM2加密开关
Boolean sm2Open = ConstantContextHolder.getSm2OpenFlag();

// SM2公钥
String publicKey = ConstantContextHolder.getSm2PublicKey();

// SM2私钥
String privateKey = ConstantContextHolder.getSm2PrivateKey();

// 默认密码
String defaultPassword = ConstantContextHolder.getDefaultPassword();

// 授权白名单账号
List<String> whiteList = ConstantContextHolder.getGrantTypeWhiteListAccount();

// 缓存前缀
String cachePrefix = ConstantContextHolder.getCacheKeyPrefix();
```

**配置来源优先级：**
1. 环境变量（System.getenv）
2. sys_config 表（ConstantContext 缓存）
3. 默认值（代码中指定）

**配置项说明：**

| 配置项 | 说明 | 默认值 |
|--------|------|--------|
| `MOLE_CAPTCHA_OPEN` | 验证码开关 | false |
| `MOLE_SM2_OPEN_FLAG` | SM2加密开关 | false |
| `MOLE_SM2_PUBLIC_KEY` | SM2公钥 | （内置测试公钥） |
| `MOLE_SM2_PRIVATE_KEY` | SM2私钥 | （内置测试私钥） |
| `M_DEFAULT_PASSWORD` | 默认密码 | 123456 |
| `GRANT_TYPE_WHITE_LIST_ACCOUNT` | 授权白名单 | superAdmin,admin,mldong |

### 2. CaptchaManager（验证码管理器）

位置：`mldong-framework/mldong-base/src/main/java/com/mldong/captcha/CaptchaManager.java`

**验证码生成：**
```java
// 方式1：默认参数（130x48，5位字母数字混合）
CaptchaModel captcha = captchaManager.create();

// 方式2：自定义尺寸和位数
CaptchaModel captcha = captchaManager.create(150, 50, 4);

// 方式3：完整参数（包含字符类型）
CaptchaModel captcha = captchaManager.create(130, 48, 5, Captcha.TYPE_NUM_AND_UPPER);
// Captcha.TYPE_NUM = 1（纯数字）
// Captcha.TYPE_ALPHA = 2（纯字母）
// Captcha.TYPE_NUM_AND_UPPER = 3（字母数字混合）

// 方式4：使用 CaptchaParam 对象
CaptchaParam param = new CaptchaParam();
param.setWidth(130);
param.setHeight(48);
param.setLen(5);
param.setCharType(3);
CaptchaModel captcha = captchaManager.create(param);
```

**验证码校验（3种方式）：**
```java
// 方式1：直接传递 uuid 和 code
boolean valid = captchaManager.validate(uuid, code);

// 方式2：从 HttpServletRequest 中自动获取
// 默认从请求参数或请求头获取：captchaUuid、captchaCode
boolean valid = captchaManager.validate(request);

// 方式3：从请求正文中获取（通过 QueryParamHolder）
// 登录时常用此方式，前端在请求体中传递
boolean valid = captchaManager.validate(request, captchaValid);
```

**验证码存储：**
- 存储位置：Redis（通过 CaptchaCache）
- 有效期：10分钟
- Key 格式：`{uuid}`
- Value 格式：验证码文本

### 3. LoginHandler（登录前后处理器）

位置：`mldong-framework/mldong-base/src/main/java/com/mldong/auth/LoginHandler.java`

**作用**：登录流程的扩展点，支持在登录前后添加自定义逻辑，保持登录骨架不变。

**接口定义：**
```java
public interface LoginHandler {
    /**
     * 登录前处理
     * 用于添加自定义校验逻辑（如IP限制、时间限制等）
     */
    Dict preLogin(Dict param);

    /**
     * 登录后处理
     * 用于补充扩展信息到 LoginUser（如第三方账号、自定义属性等）
     */
    LoginUser postLogin(LoginUser loginUser);
}
```

**登录流程中的执行顺序：**
```java
// 1. 基础校验（验证码、SM2解密、用户名密码）
// 2. 登录前处理（遍历所有 LoginHandler）
loginHandlerMap.forEach((key, handler) -> {
    handler.preLogin(userDict);  // 可做特殊校验
});

// 3. 转换为 LoginUser
LoginUser loginUser = toLoginUser(user);

// 4. 登录后处理（遍历所有 LoginHandler）
loginHandlerMap.forEach((key, handler) -> {
    handler.postLogin(loginUser);  // 追加扩展信息
});

// 5. Sa-Token 登录
StpUtil.login(user.getId(), loginModel);
StpUtil.getTokenSession().set(CommonConstant.LOGIN_USER_KEY, loginUser);
```

**默认实现（DefaultLoginHandler）：**
```java
@RequiredArgsConstructor
public class DefaultLoginHandler implements LoginHandler {
    private final RelThirdAccountMapper relThirdAccountMapper;
    
    @Override
    public Dict preLogin(Dict param) {
        // 默认不做处理，直接返回
        return param;
    }

    @Override
    public LoginUser postLogin(LoginUser loginUser) {
        // 补充第三方账号绑定信息
        List<RelThirdAccount> relThirdAccountList = relThirdAccountMapper.selectList(
            Wrappers.lambdaQuery(RelThirdAccount.class)
                .eq(RelThirdAccount::getUserId, loginUser.getId())
        );
        List<String> thirdTypeList = relThirdAccountList.stream()
            .map(RelThirdAccount::getThirdType)
            .collect(Collectors.toList());
        loginUser.setRelThirdAccountTypeList(thirdTypeList);
        return loginUser;
    }
}
```

**自定义 LoginHandler 示例：**
```java
/**
 * IP白名单登录处理器
 */
@Component
public class IpWhiteListLoginHandler implements LoginHandler {
    @Override
    public Dict preLogin(Dict param) {
        // 登录前校验IP
        String clientIp = HttpServletUtil.getRequest().getRemoteAddr();
        if(!isIpInWhiteList(clientIp)) {
            throw new ServiceException("IP不在白名单中");
        }
        return param;
    }

    @Override
    public LoginUser postLogin(LoginUser loginUser) {
        // 登录后追加IP信息
        loginUser.getExt().put("loginIp", 
            HttpServletUtil.getRequest().getRemoteAddr());
        return loginUser;
    }
    
    private boolean isIpInWhiteList(String ip) {
        // IP白名单校验逻辑
        return true;
    }
}
```

**关键点：**
- 所有 LoginHandler 实现类会自动注册到 `loginHandlerMap`
- 不需要修改登录骨架，只需新增实现类
- `preLogin` 用于校验，可以抛出异常阻止登录
- `postLogin` 用于补充信息，修改 LoginUser 对象

### 4. LoginUser（登录用户对象）

位置：`mldong-framework/mldong-base/src/main/java/com/mldong/auth/LoginUser.java`

包含完整的用户信息：
- 基本信息：id、userName、realName、nickName
- 角色信息：roleIds、roleNames、roleCodes、roleDataScopeMap
- 部门信息：deptId、deptName、deptCode
- 岗位信息：postId、postName、postCode
- 登录信息：loginTimestamp、lastLoginTime、loginIp、loginBrowser
- 安全标识：superAdmin、adminType
- 扩展属性：ext（Dict 类型）

### 5. LoginUserHolder（用户上下文）

位置：`mldong-framework/mldong-base/src/main/java/com/mldong/web/LoginUserHolder.java`

获取当前登录用户：
```java
LoginUser loginUser = LoginUserHolder.me();
Long userId = loginUser.getId();
String userName = LoginUserHolder.getUserName();
```

### 6. AuthService（认证服务）

位置：`mldong-core/mldong-sys-core/src/main/java/com/mldong/modules/sys/service/AuthService.java`

核心接口：
- `LoginToken login(LoginParam param)` - 登录
- `void logout(String token)` - 退出
- `LoginUser toLoginUser(User user)` - 转换 LoginUser
- `LoginToken playUser(Long userId)` - 扮演用户
- `LoginToken unPlayUser()` - 退出扮演
- `void relThirdAccountByCode(Long userId, String code, String relType)` - 绑定第三方账号
- `void unRelThirdAccount(Long userId, String relType)` - 解绑第三方账号

### 7. AuthController（认证控制器）

位置：`mldong-admin/src/main/java/com/mldong/modules/sys/controller/AuthController.java`

核心接口：
- `POST /sys/login` - 登录
- `POST /sys/logout` - 退出
- `POST /sys/captcha` - 获取验证码
- `POST /sys/getCaptchaOpenFlag` - 获取验证码开关
- `POST /sys/playUser` - 扮演用户（需权限：sys:playUser）
- `POST /sys/unPlayUser` - 退出扮演
- `POST /sys/relThirdAccountByCode` - 绑定第三方账号
- `POST /sys/unRelThirdAccount` - 解绑第三方账号
- `POST /sys/getSm2PublicKey` - 获取 SM2 公钥

## 代码样例

### 样例 1：登录接口

```java
@PostMapping("/sys/login")
@ApiOperation(value="登录")
public CommonResult<?> login(@RequestBody @Validated LoginParam param) {
    return CommonResult.data(authService.login(param));
}
```

**请求参数（LoginParam）：**
```java
@Data
public class LoginParam {
    @ApiModelProperty(value = "用户名")
    private String userName;
    @ApiModelProperty(value = "密码")
    private String password;
    @ApiModelProperty(value = "授权类型")
    private String grantType;
}
```

**返回结果（CommonResult<LoginToken>）：**
```java
{
    "code": 0,
    "msg": "成功",
    "data": {
        "userId": 123456,
        "token": "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9..."
    }
}
```

**说明：**
- `userId` - 用户ID
- `token` - 访问凭证，后续请求需要在请求头中传递
- **登录接口不返回完整的 LoginUser 信息**
- LoginUser 信息需要通过 `POST /sys/user/info` 接口获取
- LoginUser 信息存储在 Token Session 中，通过 `LoginUserHolder.me()` 获取

### 样例 2：退出登录

```java
@PostMapping("/sys/logout")
@ApiOperation(value="退出")
public CommonResult<?> logout(@RequestHeader(name = "Authorization", required = false) String authorization) {
    if(StrUtil.isNotEmpty(authorization)){
        String token = authorization.replace("Bearer ","");
        authService.logout(token);
    }
    return CommonResult.ok();
}
```

### 样例 3：获取用户信息（包含扩展信息）

```java
@PostMapping("/sys/user/info")
@ApiOperation(value="获取用户个人信息")
public CommonResult<LoginUser> info() {
    return CommonResult.data(userService.info());
}
```

**返回结果（CommonResult<LoginUser>）：**
```java
{
    "code": 0,
    "msg": "成功",
    "data": {
        "id": 123456,
        "userName": "admin",
        "realName": "管理员",
        "nickName": "超级管理员",
        "adminType": 1,
        "superAdmin": true,
        "sex": 1,
        "mobilePhone": "13800138000",
        "email": "admin@example.com",
        "avatar": "http://example.com/avatar.jpg",
        "deptId": 100,
        "deptName": "研发部",
        "deptCode": "dev",
        "postId": 10,
        "postName": "技术总监",
        "postCode": "cto",
        "roleIds": [1, 2],
        "roleNames": ["超级管理员", "系统管理员"],
        "roleCodes": ["admin", "sys_admin"],
        "roleDataScopeMap": {
            "1": 1,
            "2": 2
        },
        "relThirdAccountTypeList": ["wechat", "dingtalk"],
        "ext": {
            // 这里是自定义扩展信息，通过 LoginHandler.postLogin() 追加
            // 例如：loginUser.getExt().put("customKey", "customValue")
        },
        "appCode": "platform",
        "loginTimestamp": 1704067200000,
        "lastLoginTime": "2024-01-01 10:00:00",
        "loginIp": "192.168.1.100",
        "loginBrowser": "Chrome 120.0"
    }
}
```

**关键说明：**
- **扩展信息在这里返回**（不是登录接口）
- `info()` 方法会再次调用所有 LoginHandler.postLogin()
- 这样可以实时查询最新的扩展信息（因为 Token Session 不方便更新）
- 每次调用 `/sys/user/info` 都会重新执行 postLogin，确保数据是最新的

**执行流程：**
```java
public LoginUser info() {
    LoginUser loginUser = LoginUserHolder.me();
    
    // 登录后追加的扩展信息，在这里实时查询
    // （因jwt不方便更新，所以放在这里查询出来后再追加）
    if(ObjectUtil.isNotEmpty(loginHandlerMap)) {
        loginHandlerMap.forEach((key, loginHandler)->{
            loginHandler.postLogin(loginUser);  // ← 实时查询最新数据
        });
    }
    
    // 补充其他信息
    loginUser.setLastLoginTime(new Date(loginUser.getLoginTimestamp()));
    // ...
    
    return loginUser;
}
```

### 样例 4：图片验证码

```java
@PostMapping("/sys/captcha")
@ApiOperation(value="图片验证码")
public CommonResult<?> captcha(@RequestBody CaptchaParam param) {
    return CommonResult.data(captchaManager.create(param));
}
```

**请求参数（CaptchaParam）：**
```java
{
    "width": 130,      // 图片宽度（可选，默认130）
    "height": 48,      // 图片高度（可选，默认48）
    "len": 5,          // 字符长度（可选，默认5）
    "charType": 2      // 字符类型（可选，默认2=字母数字混合）
                       // 1=纯数字，2=纯字母，3=字母数字混合
}
```

**返回结果（CommonResult<CaptchaModel>）：**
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

**说明：**
- `uuid` - 验证码唯一标识，登录时需传递
- `base64` - 验证码图片的 Base64 编码，可直接用于 `<img src="base64">`
- 验证码有效期 10 分钟，存储于 Redis

**登录时校验验证码：**
```java
// 前端在登录时传递 uuid 和 code
{
    "userName": "admin",
    "password": "encrypted_password",
    "uuid": "abc123-def456-ghi789",  // 从验证码接口获取
    "code": "A3K9P"                  // 用户输入的验证码
}
```

**说明：**
- 字段名：`uuid` 和 `code`（定义在 CommonConstant 中）
- 可以从请求正文、请求参数或请求头中传递
- 登录时通过 `captchaManager.validate(request)` 自动校验

### 样例 5：用户扮演（调试功能）

```java
@PostMapping("/sys/playUser")
@ApiOperation(value="扮演用户")
@SaCheckPermission("sys:playUser")
public CommonResult<?> playUser(@RequestBody Dict dict) {
    Long userId = dict.getLong("userId");
    return CommonResult.data(authService.playUser(userId));
}
```

**使用场景：**
- 超级管理员需要以普通用户身份查看系统
- 运维人员调试用户相关问题
- 测试人员模拟不同角色的操作

### 样例 6：第三方账号绑定

**接口定义：**
```java
@PostMapping("/sys/relThirdAccountByCode")
@ApiOperation(value="登录状态下关联第三方账号")
public CommonResult<?> relThirdAccountByCode(@RequestBody Dict dict) {
    LoginUser loginUser = LoginUserHolder.me();
    Long userId = loginUser.getId();
    String code = dict.getStr("code");
    String relType = dict.getStr("relType");  // wxMa、dingtalk、work_wechat
    authService.relThirdAccountByCode(userId, code, relType);
    return CommonResult.ok();
}

@PostMapping("/sys/unRelThirdAccount")
@ApiOperation(value="登录状态取消关联第三方账号")
public CommonResult<?> unRefThirdAccount(@RequestBody Dict dict) {
    LoginUser loginUser = LoginUserHolder.me();
    Long userId = loginUser.getId();
    String relType = dict.getStr("relType");
    authService.unRelThirdAccount(userId, relType);
    return CommonResult.ok();
}
```

**核心组件：RelThirdAccountHandler**

位置：`mldong-framework/mldong-base/src/main/java/com/mldong/auth/handler/RelThirdAccountHandler.java`

**接口定义：**
```java
public interface RelThirdAccountHandler {
    /**
     * 关联处理
     * @param dict 包含 code、relType 等参数
     * @return 第三方账号列表
     */
    List<RelThirdAccountModel> relHandle(Dict dict);

    /**
     * 取消关联处理
     * @param dict 请求参数
     * @return 需要删除的第三方账号类型列表
     */
    List<String> unRelHandle(Dict dict);
}
```

**系统现有的实现类：**

1. **RelWxMaHandler** - 微信小程序账号关联

```java
/**
 * 微信授权关联处理类
 */
@Component
public class RelWxMaHandler implements RelThirdAccountHandler {
    @Override
    public List<RelThirdAccountModel> relHandle(Dict dict) {
        List<RelThirdAccountModel> relThirdAccountModelList = new ArrayList<>();
        String code = dict.getStr("code");
        
        // 调用微信 API 获取 openid 和 unionid
        WxMaService wxMaService = SpringUtil.getBean(WxMaService.class);
        WxMaJscode2SessionResult sessionResult = wxMaService.getUserService().getSessionInfo(code);
        String openid = sessionResult.getOpenid();
        String unionid = sessionResult.getUnionid();
        
        // 构建关联账号列表
        if(ObjectUtil.isNotEmpty(openid)) {
            RelThirdAccountModel openidAccount = new RelThirdAccountModel();
            openidAccount.setThirdAccount(openid);
            openidAccount.setThirdType(CommonConstant.WX_OPENID);
            relThirdAccountModelList.add(openidAccount);
        }
        if(ObjectUtil.isNotEmpty(unionid)) {
            RelThirdAccountModel unionidAccount = new RelThirdAccountModel();
            unionidAccount.setThirdAccount(unionid);
            unionidAccount.setThirdType(CommonConstant.WX_UNIONID);
            relThirdAccountModelList.add(unionidAccount);
        }
        return relThirdAccountModelList;
    }

    @Override
    public List<String> unRelHandle(Dict dict) {
        // 返回需要删除的账号类型
        return CollectionUtil.newArrayList(
            CommonConstant.WX_OPENID,
            CommonConstant.WX_UNIONID
        );
    }
}
```

**使用方式：**

```java
// 关联微信小程序账号
POST /sys/relThirdAccountByCode
{
    "code": "wx_auth_code",
    "relType": "WxMa"  // 匹配 RelWxMaHandler（首字母大写）
}

// 取消关联微信小程序账号
POST /sys/unRelThirdAccount
{
    "relType": "WxMa"
}
```

**命名规则：**
- `rel` + relType + "Handler" = Bean 名称
- 例如：`relType="WxMa"` → Bean 名称 `relWxMaHandler`
- 系统通过 `relThirdAccountHandlerMap.get("rel" + relType + "Handler")` 获取对应的实现类
- **注意**：relType 的首字母需要大写，与类名保持一致

**关联逻辑：**
```java
public void relThirdAccountByCode(Long userId, String code, String relType) {
    // 1. 获取 Handler
    String handlerName = StrUtil.format("rel{}Handler", relType);
    RelThirdAccountHandler handler = relThirdAccountHandlerMap.get(handlerName);
    
    // 2. 调用 relHandle 获取第三方账号信息
    List<RelThirdAccountModel> res = handler.relHandle(dict);
    
    // 3. 遍历并关联（同一用户 thirdType 唯一）
    res.forEach(item -> {
        relThirdAccount(userId, item.getThirdType(), item.getThirdAccount());
    });
}
```

**取消关联逻辑：**
```java
public void unRelThirdAccount(Long userId, String relType) {
    // 1. 获取 Handler
    String handlerName = StrUtil.format("rel{}Handler", relType);
    RelThirdAccountHandler handler = relThirdAccountHandlerMap.get(handlerName);
    
    // 2. 调用 unRelHandle 获取需要删除的账号类型
    List<String> thirdTypeList = handler.unRelHandle(dict);
    
    // 3. 批量删除
    relThirdAccountMapper.delete(
        Wrappers.lambdaQuery(RelThirdAccount.class)
            .eq(RelThirdAccount::getUserId, userId)
            .in(RelThirdAccount::getThirdType, thirdTypeList)
    );
}
```

**添加新的第三方账号关联：**

```java
/**
 * 钉钉账号关联处理类
 */
@Component
public class RelDingtalkHandler implements RelThirdAccountHandler {
    @Override
    public List<RelThirdAccountModel> relHandle(Dict dict) {
        String code = dict.getStr("code");
        
        // 调用钉钉 API 获取用户信息
        // ...
        
        List<RelThirdAccountModel> list = new ArrayList<>();
        RelThirdAccountModel model = new RelThirdAccountModel();
        model.setThirdAccount(dingtalkUserId);
        model.setThirdType(CommonConstant.DINGTALK_USER_ID);
        list.add(model);
        
        return list;
    }

    @Override
    public List<String> unRelHandle(Dict dict) {
        return CollectionUtil.newArrayList(CommonConstant.DINGTALK_USER_ID);
    }
}
```

### 样例 7：SM2 加密公钥获取

```java
@PostMapping("/sys/getSm2PublicKey")
@ApiOperation(value="获取sm2加密公钥")
@SaIgnore
public CommonResult<?> getSm2PublicKey() {
    boolean flag = ConstantContextHolder.getSm2OpenFlag();
    String publicKey = "";
    if (flag) {
        publicKey = ConstantContextHolder.getSm2PublicKey();
    }
    Dict dict = Dict.create();
    dict.put("publicKey", publicKey);
    return CommonResult.data(dict);
}
```

## 安全机制

### 1. 密码加密

- 前端使用 SM2 公钥加密密码
- 后端使用 SM2 私钥解密
- 密码存储使用 BCrypt 加密

### 2. Token 管理

- 基于 Sa-Token 实现
- 支持 Token 刷新
- 支持多端登录控制
- 支持 Token 过期自动续期

### 3. 权限控制

```java
// 需要特定权限
@SaCheckPermission("sys:playUser")

// 忽略权限检查（公开接口）
@SaIgnore
```

### 4. 验证码防护

- 图片验证码防暴力破解
- 支持验证码开关（生产环境可关闭）
- 验证码有效期控制

**验证码开关：**
```java
// 通过 ConstantContextHolder 获取验证码开关
Boolean captchaOpen = ConstantContextHolder.getCaptchaOpenFlag();

// 在登录时校验
if(ConstantContextHolder.getCaptchaOpenFlag()){
    if(!captchaManager.validate(HttpServletUtil.getRequest())) {
        visLogService.saveVisLog(VisTypeEnum.LOGIN, userName, "N", "登录失败，验证码错误");
        ServiceException.throwBiz(SysErrEnum.CAPTCHA_ERROR);
    }
}
```

**配置方式：**
- 配置项：`MOLE_CAPTCHA_OPEN`（存储在 sys_config 表）
- 默认值：`false`（默认关闭）
- 获取接口：`POST /sys/getCaptchaOpenFlag`

## 扩展指南

### 方式 1：通过 LoginHandler 扩展（推荐）

**优势**：不需要修改登录骨架，新增实现类即可，符合开闭原则。

**场景 1：添加自定义校验逻辑**

```java
/**
 * 登录时间限制处理器
 */
@Component
public class TimeLimitLoginHandler implements LoginHandler {
    @Override
    public Dict preLogin(Dict param) {
        // 校验登录时间（如：只允许工作时间登录）
        LocalTime now = LocalTime.now();
        if(now.isBefore(LocalTime.of(8, 0)) || now.isAfter(LocalTime.of(18, 0))) {
            throw new ServiceException("非工作时间，禁止登录");
        }
        return param;
    }

    @Override
    public LoginUser postLogin(LoginUser loginUser) {
        // 不需要处理后，直接返回
        return loginUser;
    }
}
```

**场景 2：补充扩展信息**

有两种方式可以补充扩展信息到 LoginUser：

**方式 A：使用 ext 扩展属性（推荐）**

适合临时性、非核心的扩展信息，不需要修改 LoginUser 结构。

```java
/**
 * 用户偏好设置处理器
 */
@Component
public class UserPreferenceLoginHandler implements LoginHandler {
    private final UserPreferenceMapper preferenceMapper;
    
    @Override
    public Dict preLogin(Dict param) {
        return param;
    }

    @Override
    public LoginUser postLogin(LoginUser loginUser) {
        // 查询用户偏好设置
        UserPreference preference = preferenceMapper.selectByUserId(loginUser.getId());
        if(preference != null) {
            // 存入扩展属性（推荐使用 ext）
            loginUser.getExt().put("theme", preference.getTheme());
            loginUser.getExt().put("language", preference.getLanguage());
            loginUser.getExt().put("timezone", preference.getTimezone());
        }
        return loginUser;
    }
}
```

**使用 ext 扩展信息：**
```java
// 获取扩展信息
LoginUser loginUser = LoginUserHolder.me();

// 从 ext 中获取自定义扩展信息
String customData = loginUser.getExt().getStr("customKey");
List<String> thirdAccounts = loginUser.getExt().get("relThirdAccountTypeList");

// LoginUser 的实际字段（来自 UserServiceImpl.info() 返回）
Long userId = loginUser.getId();
String userName = loginUser.getUserName();
String realName = loginUser.getRealName();
List<Long> roleIds = loginUser.getRoleIds();
List<String> roleCodes = loginUser.getRoleCodes();
Long deptId = loginUser.getDeptId();
String deptName = loginUser.getDeptName();
boolean superAdmin = loginUser.isSuperAdmin();
Dict ext = loginUser.getExt();  // 扩展属性
List<String> relThirdAccountTypeList = loginUser.getRelThirdAccountTypeList();
```

**方式 B：给 LoginUser 增加新字段**

适合核心的、需要强类型校验的扩展信息。

```java
// 1. 在 LoginUser 类中添加字段
@Data
public class LoginUser implements Serializable {
    // ... 原有字段
    
    /**
     * 用户等级
     */
    private Integer userLevel;
    
    /**
     * 会员过期时间
     */
    private Date vipExpireTime;
    
    /**
     * 最后登录设备
     */
    private String lastDevice;
}
```

```java
// 2. 在 LoginHandler 中设置字段值
@Component
@RequiredArgsConstructor
public class VipInfoLoginHandler implements LoginHandler {
    private final VipInfoMapper vipInfoMapper;
    
    @Override
    public Dict preLogin(Dict param) {
        return param;
    }

    @Override
    public LoginUser postLogin(LoginUser loginUser) {
        // 查询会员信息
        VipInfo vipInfo = vipInfoMapper.selectByUserId(loginUser.getId());
        if(vipInfo != null) {
            // 直接设置字段（强类型）
            loginUser.setUserLevel(vipInfo.getUserLevel());
            loginUser.setVipExpireTime(vipInfo.getExpireTime());
            loginUser.setLastDevice(vipInfo.getLastDevice());
        }
        return loginUser;
    }
}
```

**两种方式对比：**

| 方式 | 适用场景 | 优点 | 缺点 |
|------|---------|------|------|
| **ext 扩展** | 临时性、非核心信息 | 无需修改 LoginUser 结构，灵活 | 无类型校验，需要类型转换 |
| **新增字段** | 核心的、常用信息 | 强类型校验，IDE 提示好 | 需要修改 LoginUser 类 |

**建议：**
- 优先使用 `ext` 扩展属性（灵活、解耦）
- 只有当信息非常核心且频繁使用时，才考虑新增字段

### 方式 2：通过 ILoginGranter 扩展授权类型

用于实现不同的登录方式（如微信小程序登录、短信验证码登录等）。

**系统现有的实现类：**

1. **WxMaGranter** - 微信小程序授权登录（基于 code 获取 openid/unionid）
2. **WxMaPhoneGranter** - 微信小程序手机号授权登录（支持自动注册）

**实现类 1：微信小程序授权登录**

```java
/**
 * 微信小程序授权
 */
@Component
@RequiredArgsConstructor
public class WxMaGranter implements ILoginGranter {
    private final RelThirdAccountMapper relThirdAccountMapper;
    private final UserMapper userMapper;
    
    @Override
    public Dict grant(Dict param) {
        String code = param.getStr("code");
        WxMaService wxMaService = SpringUtil.getBean(WxMaService.class);
        
        // 调用微信 API 获取 openid 和 unionid
        WxMaJscode2SessionResult sessionResult = wxMaService.getUserService().getSessionInfo(code);
        String openid = sessionResult.getOpenid();
        String unionid = sessionResult.getUnionid();
        
        // 通过第三方账号关系查询用户
        User user = null;
        if(StrUtil.isNotEmpty(unionid)) {
            user = getUser(unionid, CommonConstant.WX_UNIONID);
        }
        if(user == null) {
            user = getUser(openid, CommonConstant.WX_OPENID);
        }
        
        // 用户不存在或未关联微信账号
        if(user == null) {
            Dict data = Dict.create();
            data.put(CommonConstant.WX_OPENID, openid);
            data.put(CommonConstant.WX_UNIONID, unionid);
            ServiceException.throwBiz(AuthErrEnum.NO_REL_WX, data);
        }
        
        // 检查用户是否被锁定
        if(ObjectUtil.equals(user.getIsLocked(), YesNoEnum.YES)) {
            ServiceException.throwBiz(AuthErrEnum.USER_IS_LOCKED);
        }
        
        return BeanUtil.toBean(user, Dict.class);
    }
    
    private User getUser(String thirdAccount, String thirdType) {
        List<RelThirdAccount> list = relThirdAccountMapper.selectList(
            Wrappers.lambdaQuery(RelThirdAccount.class)
                .select(RelThirdAccount::getUserId)
                .eq(RelThirdAccount::getThirdAccount, thirdAccount)
                .eq(RelThirdAccount::getThirdType, thirdType)
                .orderByDesc(RelThirdAccount::getUpdateTime)
        );
        if(CollectionUtil.isNotEmpty(list)) {
            return userMapper.selectById(list.get(0).getUserId());
        }
        return null;
    }
}
```

**实现类 2：微信小程序手机号授权登录（支持自动注册）**

```java
/**
 * 微信小程序手机号授权登录
 */
@Component
@RequiredArgsConstructor
public class WxMaPhoneGranter implements ILoginGranter {
    private final UserService userService;
    
    @Override
    public Dict grant(Dict param) {
        String code = param.getStr("code");
        String openid = param.getStr(CommonConstant.WX_OPENID);
        String unionid = param.getStr(CommonConstant.WX_UNIONID);
        
        WxMaService wxMaService = SpringUtil.getBean(WxMaService.class);
        
        // 获取手机号
        WxMaPhoneNumberInfo phoneInfo = wxMaService.getUserService().getPhoneNoInfo(code);
        String phone = phoneInfo.getPurePhoneNumber();
        
        // 查询用户，不存在则自动注册
        User user = userService.getByPhone(phone);
        if(user == null) {
            user = userService.createUserByPhone(
                phone, 
                AdminTypeEnum.COMMON_ADMIN.getCode(),
                "微信小程序手机号授权登录自动注册"
            );
        }
        
        // 自动关联微信账号
        AuthService authService = SpringUtil.getBean(AuthService.class);
        if(StrUtil.isNotEmpty(openid)) {
            authService.relThirdAccount(user.getId(), CommonConstant.WX_OPENID, openid);
        }
        if(StrUtil.isNotEmpty(unionid)) {
            authService.relThirdAccount(user.getId(), CommonConstant.WX_UNIONID, unionid);
        }
        
        return BeanUtil.toBean(user, Dict.class);
    }
}
```

**使用方式：**

前端传递 `grantType` 参数，系统会自动匹配对应的 Granter：

```java
// 微信小程序授权登录
{
    "grantType": "wxMa",  // 匹配 WxMaGranter
    "code": "wx_login_code"
}

// 微信小程序手机号授权登录
{
    "grantType": "wxMaPhone",  // 匹配 WxMaPhoneGranter
    "code": "wx_phone_code",
    "openid": "optional_openid",
    "unionid": "optional_unionid"
}
```

**命名规则：**
- `grantType` + "Granter" = Bean 名称
- 例如：`grantType="wxMa"` → Bean 名称 `wxMaGranter`
- 系统通过 `loginGranterMap.get(param.getGrantType()+"Granter")` 获取对应的实现类

## 注意事项

### 1. LoginUser 字段说明

- `superAdmin` - 是否为超级管理员（自动判断）
- `roleDataScopeMap` - 角色数据权限（用于数据权限过滤）
- `appCode` - 当前应用编码（从请求头获取）
- `ext` - 扩展属性（可存储自定义信息）

### 2. Token 传递方式

请求头：
```
Authorization: Bearer eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9...
```

### 3. 用户扮演注意事项

- 只有超级管理员才能扮演其他用户
- 扮演时保留原始用户信息（可回溯）
- 退出扮演后恢复原始登录状态

### 4. 第三方账号绑定

- 一个用户可绑定多个第三方账号
- 同一第三方账号只能绑定一个用户
- 支持解绑操作

### 5. 验证码开关

通过 sys_config 表配置控制是否启用验证码：

**配置项：**
- `MOLE_CAPTCHA_OPEN`（存储在 sys_config 表）
- 默认值：`false`（默认关闭）

**获取接口：**
```java
POST /sys/getCaptchaOpenFlag
```

**使用方式：**
```java
// 在登录时检查开关
if(ConstantContextHolder.getCaptchaOpenFlag()){
    // 开关打开时才校验验证码
    if(!captchaManager.validate(HttpServletUtil.getRequest())) {
        ServiceException.throwBiz(SysErrEnum.CAPTCHA_ERROR);
    }
}
```

**说明：**
- 开发环境：建议关闭，方便测试
- 生产环境：建议开启，防止暴力破解
- 通过数据库配置动态控制，无需重启服务

## 常见问题

### Q1: 如何获取当前登录用户？

```java
LoginUser loginUser = LoginUserHolder.me();
```

### Q2: 如何实现免登录接口？

```java
@SaIgnore
@PostMapping("/public/xxx")
public CommonResult<?> xxx() {
    // ...
}
```

### Q3: 如何检查用户权限？

```java
// 注解方式
@SaCheckPermission("sys:user:list")

// 代码方式
StpUtil.checkPermission("sys:user:list");
```

### Q4: 如何实现第三方登录？

mldong 通过 `ILoginGranter` 接口实现第三方登录扩展：

**已实现的第三方登录：**
- 微信小程序授权登录（WxMaGranter）
- 微信小程序手机号授权登录（WxMaPhoneGranter）

**添加新的第三方登录：**

1. 创建 Granter 实现类：
```java
@Component
public class XxxGranter implements ILoginGranter {
    @Override
    public Dict grant(Dict param) {
        // 1. 调用第三方 API 获取用户信息
        // 2. 查询或创建用户
        // 3. 返回用户信息（Dict）
        return BeanUtil.toBean(user, Dict.class);
    }
}
```

2. 前端传递 grantType：
```java
{
    "grantType": "xxx",  // 匹配 XxxGranter
    "code": "third_party_code"
}
```

**说明：**
- mldong 未集成 Sa-Token 的 SSO 和 OAuth2 模块
- 第三方登录通过 ILoginGranter 扩展实现
- 参考 WxMaGranter 和 WxMaPhoneGranter 的实现

## 相关文档

- [LoginUser 完整定义](../../mldong-framework/mldong-base/src/main/java/com/mldong/auth/LoginUser.java)
- [AuthService 实现](../../mldong-core/mldong-sys-core/src/main/java/com/mldong/modules/sys/service/impl/AuthServiceImpl.java)
- [AuthController 完整代码](../../mldong-admin/src/main/java/com/mldong/modules/sys/controller/AuthController.java)
- [LoginHandler 接口](../../mldong-framework/mldong-base/src/main/java/com/mldong/auth/LoginHandler.java)
- [ILoginGranter 接口](../../mldong-framework/mldong-base/src/main/java/com/mldong/auth/ILoginGranter.java)
- [CaptchaManager 验证码管理](../../mldong-framework/mldong-base/src/main/java/com/mldong/captcha/CaptchaManager.java)
- [ConstantContextHolder 系统配置](../../mldong-framework/mldong-base/src/main/java/com/mldong/context/constant/ConstantContextHolder.java)
