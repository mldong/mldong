---
name: constant-config
description: 使用 ConstantContextHolder 获取系统配置参数，支持从 sys_config 表、环境变量中动态获取配置。统一管理系统常量配置，避免硬编码。
version: ['boot2', 'boot3']
platform: ['qoder', 'cursor', 'trae', 'copilot', 'windsurf']
module: ['sys']
company: ['public', 'private']
jdk: ['8', '17']
priority: medium
---

# 系统配置技能（Constant Config）

## 功能说明

使用 `ConstantContextHolder` 统一管理系统配置参数，支持：
- 从 sys_config 表动态获取配置
- 从环境变量中获取配置
- 支持默认值fallback
- 配置热更新（修改数据库后立即生效）

## 使用场景

- 需要获取系统级配置参数（验证码开关、SM2加密开关等）
- 需要动态配置，避免硬编码
- 需要支持环境变量覆盖配置
- 需要在代码中获取数据库配置项

## 核心组件

### ConstantContextHolder（系统配置获取句柄）

位置：`mldong-framework/mldong-base/src/main/java/com/mldong/context/constant/ConstantContextHolder.java`

**作用**：统一管理系统配置参数，提供静态方法获取各类配置。

## 常用配置项

### 1. 认证授权相关

```java
// 验证码开关
Boolean captchaOpen = ConstantContextHolder.getCaptchaOpenFlag();
// 配置项：MOLE_CAPTCHA_OPEN
// 默认值：false

// SM2加密开关
Boolean sm2Open = ConstantContextHolder.getSm2OpenFlag();
// 配置项：MOLE_SM2_OPEN_FLAG
// 默认值：false

// SM2公钥
String publicKey = ConstantContextHolder.getSm2PublicKey();
// 配置项：MOLE_SM2_PUBLIC_KEY
// 默认值：（内置测试公钥）

// SM2私钥
String privateKey = ConstantContextHolder.getSm2PrivateKey();
// 配置项：MOLE_SM2_PRIVATE_KEY
// 默认值：（内置测试私钥）

// 默认密码
String defaultPassword = ConstantContextHolder.getDefaultPassword();
// 配置项：M_DEFAULT_PASSWORD
// 默认值：123456

// 授权白名单账号
List<String> whiteList = ConstantContextHolder.getGrantTypeWhiteListAccount();
// 配置项：GRANT_TYPE_WHITE_LIST_ACCOUNT
// 默认值：superAdmin,admin,mldong
```

### 2. 系统基础配置

```java
// 缓存前缀
String cachePrefix = ConstantContextHolder.getCacheKeyPrefix();
// 配置项：CACHE_KEY_PREFIX
// 默认值：{spring.application.name}-{spring.profiles.active}:

// 上传基本目录
String uploadPath = ConstantContextHolder.getUploadBasePath();
// 配置项：UPLOAD_BASE_PATH
// 默认值：""

// 图片服务器地址
String imgBaseUrl = ConstantContextHolder.getImgBaseUrl();
// 配置项：IMG_BASE_URL
// 默认值：""

// 图片服务器地址（内网）
String imgBaseUrlInner = ConstantContextHolder.getImgBaseUrlInner();
// 配置项：IMG_BASE_URL_INNER
// 默认值：""

// 平台接口地址
String platformApiUrl = ConstantContextHolder.getPlatformApiBaseUrl();
// 配置项：PLATFORM_API_BASE_URL
// 默认值：null
```

### 3. 安全配置

```java
// 获取忽略XSS过滤的接口列表
List<String> ignoreUrls = ConstantContextHolder.getIgnoreXssFilterUrl();
// 配置项：MOLE_IGNORE_XSS_FILTER_URL
// 示例：/api/public/**,/api/test/**
```

## 代码样例

### 样例 1：登录时校验验证码开关

```java
@PostMapping("/sys/login")
public CommonResult<?> login(@RequestBody LoginParam param) {
    // 检查验证码开关
    if(ConstantContextHolder.getCaptchaOpenFlag()){
        // 开关打开时才校验验证码
        if(!captchaManager.validate(HttpServletUtil.getRequest())) {
            visLogService.saveVisLog(VisTypeEnum.LOGIN, param.getUserName(), "N", "登录失败，验证码错误");
            ServiceException.throwBiz(SysErrEnum.CAPTCHA_ERROR);
        }
    }
    // 执行登录逻辑...
}
```

### 样例 2：获取SM2公钥用于前端加密

```java
@PostMapping("/sys/getSm2PublicKey")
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

### 样例 3：密码加密时使用SM2

```java
public LoginToken login(LoginParam param) {
    // 检查SM2加密开关
    if(ConstantContextHolder.getSm2OpenFlag()){
        String decryptStr = sm2Decrypt(param.getPassword());
        if (decryptStr != null) {
            param.setPassword(decryptStr);
        }
    }
    // 继续登录逻辑...
}

private static String sm2Decrypt(String cipherText) {
    try {
        // 使用SM2私钥解密前端加密的密码
        SM2 sm2 = SmUtil.sm2(
            ConstantContextHolder.getSm2PrivateKey(),
            ConstantContextHolder.getSm2PublicKey()
        );
        byte[] cipher = SecureUtil.decode(cipherText);
        try {
            // sm-crypto 的 C1 是 64 字节裸坐标，而 hutool 以首字节 02/03/04 判断是否补 04，
            // 裸坐标首字节恰好命中时会漏补导致解密偶发失败，故这里无条件补 04
            byte[] withPrefix = new byte[cipher.length + 1];
            withPrefix[0] = 0x04;
            System.arraycopy(cipher, 0, withPrefix, 1, cipher.length);
            return StrUtil.utf8Str(sm2.decrypt(withPrefix, KeyType.PrivateKey));
        } catch (Exception e1) {
            // 兼容已带 SEC1 前缀的密文
            return StrUtil.utf8Str(sm2.decrypt(cipher, KeyType.PrivateKey));
        }
    } catch (Exception e) {
        // 不做强校验，后续还有用户名密码校验兜底
        log.warn("SM2 解密失败，保留原始密码进行后续校验", e);
        return null;
    }
}
```

### 样例 4：检查授权白名单

```java
public LoginToken login(LoginParam param) {
    String grantType = param.getGrantType();
    // 非白名单账号下，校验授权类型
    if(!ConstantContextHolder.getGrantTypeWhiteListAccount().contains(param.getUserName())) {
        MenuAppCodeEnum.checkGrantType(appCode, grantType);
    }
    // 继续登录逻辑...
}
```

### 样例 5：获取自定义配置项

```java
// 获取字符串配置
String customValue = ConstantContextHolder.getSysConfig("CUSTOM_CONFIG", String.class, false);

// 获取字符串配置（带默认值）
String defaultValue = ConstantContextHolder.getSysConfigWithDefault(
    "CUSTOM_CONFIG", 
    String.class, 
    "default_value"
);

// 获取布尔配置
Boolean boolValue = ConstantContextHolder.getSysConfigWithDefault(
    "CUSTOM_BOOL_CONFIG", 
    Boolean.class, 
    false
);

// 获取整数配置
Integer intValue = ConstantContextHolder.getSysConfigWithDefault(
    "CUSTOM_INT_CONFIG", 
    Integer.class, 
    100
);
```

## 配置来源优先级

ConstantContextHolder 按以下优先级获取配置：

1. **环境变量**（System.getenv）- 最高优先级
2. **sys_config 表**（ConstantContext 缓存）- 中等优先级
3. **默认值**（代码中指定）- 最低优先级

**示例：**
```java
// 配置项：MOLE_CAPTCHA_OPEN
// 1. 优先从环境变量获取：System.getenv("MOLE_CAPTCHA_OPEN")
// 2. 其次从 sys_config 表获取：SELECT value FROM sys_config WHERE code='MOLE_CAPTCHA_OPEN'
// 3. 最后使用默认值：false
```

## 配置项说明

### 系统内置配置项

| 配置项 | 说明 | 类型 | 默认值 |
|--------|------|------|--------|
| `MOLE_CAPTCHA_OPEN` | 验证码开关 | Boolean | false |
| `MOLE_SM2_OPEN_FLAG` | SM2加密开关 | Boolean | false |
| `MOLE_SM2_PUBLIC_KEY` | SM2公钥 | String | （内置测试公钥） |
| `MOLE_SM2_PRIVATE_KEY` | SM2私钥 | String | （内置测试私钥） |
| `M_DEFAULT_PASSWORD` | 默认密码 | String | 123456 |
| `GRANT_TYPE_WHITE_LIST_ACCOUNT` | 授权白名单 | String | superAdmin,admin,mldong |
| `CACHE_KEY_PREFIX` | 缓存前缀 | String | {app}-{env}: |
| `UPLOAD_BASE_PATH` | 上传路径 | String | "" |
| `IMG_BASE_URL` | 图片服务器地址 | String | "" |
| `IMG_BASE_URL_INNER` | 图片服务器内网地址 | String | "" |
| `PLATFORM_API_BASE_URL` | 平台接口地址 | String | null |
| `MOLE_IGNORE_XSS_FILTER_URL` | 忽略XSS过滤接口 | String | null |

### 添加自定义配置项

**方式 1：通过数据库配置**

```sql
-- 在 sys_config 表中添加配置
INSERT INTO sys_config (code, value, remark) 
VALUES ('CUSTOM_CONFIG', 'custom_value', '自定义配置');
```

**方式 2：通过环境变量配置**

```bash
# 在 .env 文件或系统环境变量中设置
export CUSTOM_CONFIG=custom_value
```

**方式 3：在代码中获取**

```java
// 获取自定义配置（带默认值）
String value = ConstantContextHolder.getSysConfigWithDefault(
    "CUSTOM_CONFIG", 
    String.class, 
    "default_value"
);
```

## 注意事项

### 1. 配置项命名规范

- 使用大写字母+下划线分隔
- 以模块名作为前缀（如 `MOLE_`、`WX_`）
- 语义清晰，见名知意

**示例：**
```
✅ 正确：MOLE_CAPTCHA_OPEN
✅ 正确：WX_MP_APPID
❌ 错误：captchaOpen
❌ 错误：moleCaptchaOpen
```

### 2. 配置缓存机制

- sys_config 表的配置会缓存到 ConstantContext 中
- 修改数据库配置后，缓存会自动更新
- 环境变量配置每次都会重新读取

### 3. 类型转换

```java
// 支持的类型转换
String strValue = ConstantContextHolder.getSysConfig("CODE", String.class, false);
Boolean boolValue = ConstantContextHolder.getSysConfig("CODE", Boolean.class, false);
Integer intValue = ConstantContextHolder.getSysConfig("CODE", Integer.class, false);
Long longValue = ConstantContextHolder.getSysConfig("CODE", Long.class, false);
```

### 4. 异常处理

```java
// 获取配置时，如果不存在且未提供默认值，可能返回 null
String value = ConstantContextHolder.getSysConfig("NON_EXIST", String.class, false);
// value = null

// 如果设置 nullThrowExp=true，配置不存在时会抛出异常
String value = ConstantContextHolder.getSysConfig("NON_EXIST", String.class, true);
// 抛出 ServiceException
```

### 5. 环境变量覆盖

生产环境建议使用环境变量覆盖敏感配置：

```bash
# .env 文件
MOLE_SM2_OPEN_FLAG=true
MOLE_SM2_PUBLIC_KEY=your_production_public_key
MOLE_SM2_PRIVATE_KEY=your_production_private_key
```

## 常见问题

### Q1: 修改数据库配置后多久生效？

配置修改后立即生效，ConstantContext 会实时更新缓存。

### Q2: 如何添加新的配置项？

1. 在 sys_config 表中插入配置
2. 在 ConstantContextHolder 中添加对应的 getter 方法
3. 在代码中使用 getter 方法获取配置

### Q3: 环境变量和数据库配置哪个优先级高？

环境变量优先级最高，可以覆盖数据库配置。

### Q4: 默认密码配置在哪里使用？

在创建新用户时，如果未指定密码，使用默认密码：

```java
String defaultPassword = ConstantContextHolder.getDefaultPassword();
user.setPassword(SecureUtil.md5(defaultPassword + salt));
```

## 相关文档

- [ConstantContextHolder 完整代码](../../mldong-framework/mldong-base/src/main/java/com/mldong/context/constant/ConstantContextHolder.java)
- [sys_config 表结构](../../doc/sql/mldong-plus1.0.sql)
- [认证授权技能](../auth/SKILL.md)
