---
name: redis-cache
description: 创建基于 AbstractRedisCacheOperator 的 Redis 缓存类，用于业务数据缓存。在需要为业务模块添加 Redis 缓存功能时使用。
version: ['boot2', 'boot3']
platform: ['qoder', 'cursor', 'trae', 'copilot', 'windsurf']
module: ['sys', 'biz', 'dev', 'wf']
company: ['public', 'private']
jdk: ['8', '17']
priority: medium
---

# mldong Redis 缓存技能

## 适用场景
- 需要为业务数据添加 Redis 缓存
- 需要缓存频繁查询的数据（如字典、配置、权限等）
- 需要分布式环境下的数据共享
- 需要设置缓存过期时间
- 需要使用延迟双删策略保证缓存一致性

## 缓存体系架构

框架提供了统一的缓存抽象层，支持 Redis 和内存两种缓存实现：

```
CacheOperator<T> (接口)
  ├── AbstractRedisCacheOperator<T> (Redis 缓存基类)
  │   ├── DictCache (字典缓存)
  │   ├── CaptchaCache (验证码缓存)
  │   ├── TimerCache (定时任务缓存)
  │   ├── SseCache (SSE 消息缓存)
  │   └── RolePermCodeCache (角色权限缓存)
  │
  └── AbstractMemoryCacheOperator<T> (内存缓存基类 - TimedCache)
```

## 核心组件

### 1. CacheOperator 接口

定义缓存操作的标准接口：

```java
public interface CacheOperator<T> {
    /**
     * 添加缓存（无过期时间）
     */
    void put(String key, T value);

    /**
     * 添加缓存（带过期时间，单位：秒）
     */
    void put(String key, T value, Long timeoutSeconds);

    /**
     * 获取缓存
     */
    Object get(String key);

    /**
     * 删除缓存（支持批量删除）
     */
    void remove(String... key);

    /**
     * 获取所有缓存 Key（不带前缀）
     */
    Collection<String> getAllKeys();

    /**
     * 获取所有缓存值
     */
    Collection<T> getAllValues();

    /**
     * 获取所有键值对
     */
    Map<String, T> getAllKeyValues();

    /**
     * 获取缓存 Key 前缀（用于区分不同业务）
     */
    String getCommonKeyPrefix();
}
```

### 2. AbstractRedisCacheOperator 抽象类

Redis 缓存的基类，实现了 CacheOperator 接口：

```java
public abstract class AbstractRedisCacheOperator<T> implements CacheOperator<T> {
    private final RedisTemplate<String, T> redisTemplate;
    private String cacheKeyPrefix = "";  // 从配置获取的通用前缀
    
    public AbstractRedisCacheOperator(RedisTemplate<String, T> redisTemplate) {
        this.redisTemplate = redisTemplate;
        cacheKeyPrefix = ConstantContextHolder.getCacheKeyPrefix();
    }

    @Override
    public void put(String key, T value) {
        // 完整 Key = cacheKeyPrefix + getCommonKeyPrefix() + key
        redisTemplate.boundValueOps(cacheKeyPrefix + getCommonKeyPrefix() + key).set(value);
    }

    @Override
    public void put(String key, T value, Long timeoutSeconds) {
        redisTemplate.boundValueOps(cacheKeyPrefix + getCommonKeyPrefix() + key)
            .set(value, timeoutSeconds, TimeUnit.SECONDS);
    }

    @Override
    public T get(String key) {
        return redisTemplate.boundValueOps(cacheKeyPrefix + getCommonKeyPrefix() + key).get();
    }

    @Override
    public void remove(String... key) {
        // 支持批量删除
        ArrayList<String> keys = CollectionUtil.toList(key);
        List<String> withPrefixKeys = keys.stream()
            .map(i -> cacheKeyPrefix + getCommonKeyPrefix() + i)
            .collect(Collectors.toList());
        redisTemplate.delete(withPrefixKeys);
    }
    
    // ... 其他方法
}
```

### 3. RedisTemplate 配置

每种缓存类型需要配置专属的 RedisTemplate，指定序列化方式：

```java
@Bean
public RedisTemplate<String, DictModel> dictCacheRedisTemplate(
    RedisConnectionFactory redisConnectionFactory) {
    
    RedisTemplate<String, DictModel> redisTemplate = new RedisTemplate<>();
    redisTemplate.setConnectionFactory(redisConnectionFactory);
    
    // Key 使用 String 序列化
    redisTemplate.setKeySerializer(new StringRedisSerializer());
    
    // Value 使用 FastJSON2 序列化
    redisTemplate.setValueSerializer(new FastJson2JsonRedisSerializer<>(DictModel.class));
    
    redisTemplate.afterPropertiesSet();
    return redisTemplate;
}
```

---

## 实现步骤

### 步骤 1：创建缓存类

继承 `AbstractRedisCacheOperator`，实现 `getCommonKeyPrefix()` 方法：

```java
package com.mldong.modules.{module}.cache;

import com.mldong.cache.base.AbstractRedisCacheOperator;
import com.mldong.modules.{module}.dto.{Entity}CacheModel;
import org.springframework.data.redis.core.RedisTemplate;

/**
 * {实体}缓存类
 * @author mldong
 */
public class {Entity}Cache extends AbstractRedisCacheOperator<{Entity}CacheModel> {
    
    public {Entity}Cache(RedisTemplate<String, {Entity}CacheModel> redisTemplate) {
        super(redisTemplate);
    }

    @Override
    public String getCommonKeyPrefix() {
        // 缓存 Key 前缀，用于区分不同业务
        // 实际 Key = cacheKeyPrefix + "{module}_{entity}:" + key
        return "{module}_{entity}:";
    }
}
```

**示例：字典缓存类**

```java
package com.mldong.modules.sys.cache;

import com.mldong.cache.base.AbstractRedisCacheOperator;
import com.mldong.dict.model.DictModel;
import org.springframework.data.redis.core.RedisTemplate;

/**
 * 字典缓存类
 * @author mldong
 */
public class DictCache extends AbstractRedisCacheOperator<DictModel> {
    
    public DictCache(RedisTemplate<String, DictModel> redisTemplate) {
        super(redisTemplate);
    }

    @Override
    public String getCommonKeyPrefix() {
        return "sys_dict:";
    }
}
```

### 步骤 2：创建缓存数据模型

定义需要缓存的数据结构：

```java
package com.mldong.modules.{module}.dto;

import lombok.Data;
import java.io.Serializable;
import java.util.List;

/**
 * {实体}缓存模型
 * @author mldong
 */
@Data
public class {Entity}CacheModel implements Serializable {
    
    private static final long serialVersionUID = 1L;
    
    /**
     * 缓存的字段1
     */
    private String field1;
    
    /**
     * 缓存的字段2
     */
    private String field2;
    
    /**
     * 缓存的列表数据
     */
    private List<{SubEntity}> subList;
}
```

**示例：字典缓存模型**

```java
package com.mldong.dict.model;

import lombok.Data;
import java.io.Serializable;
import java.util.List;

/**
 * 字典缓存模型
 * @author mldong
 */
@Data
public class DictModel implements Serializable {
    
    private static final long serialVersionUID = 1L;
    
    /**
     * 字典名称
     */
    private String name;
    
    /**
     * 字典 Key（编码）
     */
    private String dictKey;
    
    /**
     * 字典项列表
     */
    private List<DictItemModel> items;
}
```

### 步骤 3：配置 Bean

在配置类中注册缓存类和 RedisTemplate：

```java
package com.mldong.modules.{module}.config;

import com.mldong.common.serializer.FastJson2JsonRedisSerializer;
import com.mldong.modules.{module}.cache.{Entity}Cache;
import com.mldong.modules.{module}.dto.{Entity}CacheModel;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.serializer.StringRedisSerializer;

/**
 * {模块}缓存配置
 * @author mldong
 */
@Configuration
public class {Module}CacheConfig {
    
    /**
     * 注册缓存类
     */
    @Bean
    public {Entity}Cache {entityPath}Cache(RedisTemplate<String, {Entity}CacheModel> redisTemplate) {
        return new {Entity}Cache(redisTemplate);
    }
    
    /**
     * 配置 RedisTemplate
     */
    @Bean
    public RedisTemplate<String, {Entity}CacheModel> {entityPath}CacheRedisTemplate(
            RedisConnectionFactory redisConnectionFactory) {
        
        RedisTemplate<String, {Entity}CacheModel> redisTemplate = new RedisTemplate<>();
        redisTemplate.setConnectionFactory(redisConnectionFactory);
        
        // Key 使用 String 序列化
        redisTemplate.setKeySerializer(new StringRedisSerializer());
        
        // Value 使用 FastJSON2 序列化
        redisTemplate.setValueSerializer(new FastJson2JsonRedisSerializer({Entity}CacheModel.class));
        
        redisTemplate.afterPropertiesSet();
        return redisTemplate;
    }
}
```

**示例：字典缓存配置**

```java
package com.mldong.modules.sys.config;

import com.mldong.common.serializer.FastJson2JsonRedisSerializer;
import com.mldong.dict.model.DictModel;
import com.mldong.modules.sys.cache.DictCache;
import org.springframework.context.annotation.Bean;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.serializer.StringRedisSerializer;

/**
 * 系统缓存配置
 * @author mldong
 */
public class SysCacheConfig {
    
    @Bean
    public DictCache dictCache(RedisTemplate<String, DictModel> redisTemplate) {
        return new DictCache(redisTemplate);
    }
    
    @Bean
    public RedisTemplate<String, DictModel> dictCacheRedisTemplate(
            RedisConnectionFactory redisConnectionFactory) {
        
        RedisTemplate<String, DictModel> redisTemplate = new RedisTemplate<>();
        redisTemplate.setConnectionFactory(redisConnectionFactory);
        redisTemplate.setKeySerializer(new StringRedisSerializer());
        redisTemplate.setValueSerializer(new FastJson2JsonRedisSerializer<>(DictModel.class));
        redisTemplate.afterPropertiesSet();
        return redisTemplate;
    }
}
```

### 步骤 4：在 Service 中使用缓存

```java
@Service
@RequiredArgsConstructor
public class {Entity}ServiceImpl extends ServiceImpl<{Entity}Mapper, {Entity}> 
    implements {Entity}Service {
    
    private final {Entity}Cache {entityPath}Cache;
    
    /**
     * 查询数据（带缓存）
     */
    @Override
    public {Entity}CacheModel getData(String key) {
        // 1. 先从缓存获取
        {Entity}CacheModel cacheModel = {entityPath}Cache.get(key);
        if (cacheModel != null) {
            return cacheModel;
        }
        
        // 2. 缓存未命中，查询数据库
        {Entity} entity = baseMapper.selectByKey(key);
        if (entity == null) {
            return null;
        }
        
        // 3. 构建缓存模型
        {Entity}CacheModel model = buildCacheModel(entity);
        
        // 4. 存入缓存（设置过期时间：3600 秒 = 1 小时）
        {entityPath}Cache.put(key, model, 3600L);
        
        return model;
    }
    
    /**
     * 更新数据（清除缓存）
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean update({Entity}Param param) {
        // 1. 更新数据库
        {Entity} entity = new {Entity}();
        BeanUtil.copyProperties(param, entity);
        boolean success = updateById(entity);
        
        // 2. 清除缓存
        if (success) {
            {entityPath}Cache.remove(param.getKey());
        }
        
        return success;
    }
    
    /**
     * 删除数据（清除缓存）
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean removeByIds(List<Long> ids) {
        // 1. 查询待删除数据的 Key
        List<{Entity}> entities = listByIds(ids);
        String[] keys = entities.stream()
            .map({Entity}::getKey)
            .toArray(String[]::new);
        
        // 2. 删除数据库
        boolean success = super.removeByIds(ids);
        
        // 3. 清除缓存
        if (success) {
            {entityPath}Cache.remove(keys);
        }
        
        return success;
    }
    
    /**
     * 清空所有缓存
     */
    @Override
    public void clearCache() {
        {entityPath}Cache.getAllKeys().forEach({entityPath}Cache::remove);
    }
    
    /**
     * 构建缓存模型
     */
    private {Entity}CacheModel buildCacheModel({Entity} entity) {
        {Entity}CacheModel model = new {Entity}CacheModel();
        BeanUtil.copyProperties(entity, model);
        return model;
    }
}
```

**示例：字典 Service 使用缓存**

```java
@Service
@RequiredArgsConstructor
public class DictServiceImpl extends ServiceImpl<DictMapper, Dict> 
    implements DictService {
    
    private final DictCache dictCache;
    
    /**
     * 获取字典数据（带缓存）
     */
    @Override
    public List<Dict> getByDictType(String dictType) {
        // 1. 先从缓存获取
        DictModel dictModel = dictCache.get(dictType);
        if (dictModel != null) {
            return dictModelToDictList(dictModel);
        }
        
        // 2. 查询数据库
        Dict dict = baseMapper.selectOne(
            Wrappers.lambdaQuery(Dict.class)
                .eq(Dict::getCode, dictType)
        );
        if (dict == null) {
            return Collections.emptyList();
        }
        
        // 3. 查询字典项
        List<DictItem> items = dictItemService.list(
            Wrappers.lambdaQuery(DictItem.class)
                .eq(DictItem::getDictId, dict.getId())
                .eq(DictItem::getEnabled, YesNoEnum.YES)
                .orderByAsc(DictItem::getSort)
        );
        
        // 4. 构建缓存模型
        DictModel model = new DictModel();
        model.setName(dict.getName());
        model.setDictKey(dict.getCode());
        model.setItems(buildDictItemModels(items));
        
        // 5. 存入缓存（永久缓存，不设置过期时间）
        dictCache.put(dictType, model);
        
        return dictModelToDictList(model);
    }
    
    /**
     * 清空字典缓存
     */
    @Override
    public void clearCache() {
        dictCache.getAllKeys().forEach(dictCache::remove);
    }
}
```

### 步骤 5：添加 Controller 接口（可选）

提供清空缓存的接口：

```java
@RestController
@Api(tags = "{实体}管理")
@RequiredArgsConstructor
public class {Entity}Controller {
    private final {Entity}Service {entityPath}Service;
    
    /**
     * 清空缓存
     */
    @PostMapping("/{module}/{entityPath}/clearCache")
    @ApiOperation(value = "清空缓存")
    @SaCheckPermission("{module}:{entityPath}:clearCache")
    public CommonResult<?> clearCache() {
        {entityPath}Service.clearCache();
        return CommonResult.ok();
    }
}
```

---

## 高级用法

### 1. 延迟双删策略

使用 `RedisUtil.delayedDoubleRemove()` 保证缓存一致性：

```java
@Override
@Transactional(rollbackFor = Exception.class)
public boolean update({Entity}Param param) {
    // 使用延迟双删
    return RedisUtil.delayedDoubleRemove(
        {entityPath}Cache,  // 缓存操作类
        (obj) -> {
            // 更新数据库
            {Entity} entity = new {Entity}();
            BeanUtil.copyProperties(param, entity);
            return updateById(entity);
        },
        param,              // 入参对象
        "id"                // ID 字段名（用于提取 Key）
    );
}
```

**延迟双删原理**：
1. 先删除缓存
2. 更新数据库
3. 延时 5 秒后再删除缓存（防止并发读请求导致脏数据）

### 2. 自定义扩展方法

在缓存类中添加业务特定的方法：

```java
public class RolePermCodeCache extends AbstractRedisCacheOperator<RolePermCode> {
    
    public RolePermCodeCache(RedisTemplate<String, RolePermCode> redisTemplate) {
        super(redisTemplate);
    }

    @Override
    public String getCommonKeyPrefix() {
        return "ROLE_PERM_CODE:";
    }
    
    /**
     * 根据角色 ID 和应用编码删除缓存
     */
    public void remove(Long roleId, String appCode) {
        String key = appCode + "_" + roleId;
        this.remove(key.toUpperCase());
    }
}
```

### 3. 批量操作

```java
// 批量删除
String[] keys = {"key1", "key2", "key3"};
{entityPath}Cache.remove(keys);

// 获取所有缓存
Collection<String> allKeys = {entityPath}Cache.getAllKeys();
Collection<{Entity}CacheModel> allValues = {entityPath}Cache.getAllValues();
Map<String, {Entity}CacheModel> allKeyValues = {entityPath}Cache.getAllKeyValues();
```

### 4. 缓存 Key 命名规范

完整 Key 格式：`{cacheKeyPrefix}{commonKeyPrefix}{key}`

示例：
- 字典缓存：`mldong_sys_dict:sys_status`
- 角色权限缓存：`mldong_ROLE_PERM_CODE:ADMIN_SYS`
- 验证码缓存：`mldong_captcha:abc123`

说明：
- `cacheKeyPrefix`：从配置文件获取（如 `mldong_`）
- `commonKeyPrefix`：缓存类定义的前缀（如 `sys_dict:`）
- `key`：业务 Key（如 `sys_status`）

---

## 系统内置缓存类

| 缓存类 | Key 前缀 | 缓存类型 | 说明 |
|--------|---------|---------|------|
| **DictCache** | `sys_dict:` | DictModel | 字典数据缓存 |
| **CaptchaCache** | `captcha:` | String | 验证码缓存 |
| **TimerCache** | `timers:` | TimerModel | 定时任务缓存 |
| **SseCache** | `sse:` | SseModel | SSE 消息缓存 |
| **RolePermCodeCache** | `ROLE_PERM_CODE:` | RolePermCode | 角色权限缓存 |

---

## 注意事项

### 1. 缓存穿透

查询不存在的数据时，会反复查询数据库：

**解决方案**：缓存空值

```java
{Entity} entity = baseMapper.selectByKey(key);
if (entity == null) {
    // 缓存空值，设置较短过期时间（如 60 秒）
    {entityPath}Cache.put(key, null, 60L);
    return null;
}
```

### 2. 缓存雪崩

大量缓存在同一时间过期：

**解决方案**：随机过期时间

```java
// 设置随机过期时间（1-2 小时）
long timeout = 3600 + new Random().nextInt(3600);
{entityPath}Cache.put(key, model, timeout);
```

### 3. 缓存一致性

更新数据库后，及时清除或更新缓存：

**推荐策略**：
- 写操作：删除缓存（不更新）
- 读操作：缓存未命中时查询数据库并写入缓存
- 使用延迟双删保证一致性

### 4. 序列化配置

必须为每种缓存类型配置专属的 RedisTemplate：

```java
// 错误：共用同一个 RedisTemplate
@Bean
public RedisTemplate<String, Object> commonRedisTemplate(...) {
    // 会导致序列化问题
}

// 正确：每种类型独立配置
@Bean
public RedisTemplate<String, DictModel> dictCacheRedisTemplate(...) {
    // 指定具体的类型
}
```

### 5. 内存缓存 vs Redis 缓存

| 特性 | 内存缓存（TimedCache） | Redis 缓存 |
|------|----------------------|-----------|
| 适用场景 | 单机应用、临时数据 | 分布式应用、共享数据 |
| 性能 | 极快（内存直接访问） | 快（网络 IO） |
| 持久化 | 无 | 支持 |
| 分布式 | 不支持 | 支持 |
| 数据量 | 受限于 JVM 内存 | 受限于 Redis 内存 |

**选择建议**：
- 单机应用、数据量小、无需共享 → 内存缓存
- 分布式部署、数据共享、持久化 → Redis 缓存

---

## 检查清单

### 缓存类创建检查
- [ ] 继承 `AbstractRedisCacheOperator<T>`
- [ ] 实现 `getCommonKeyPrefix()` 方法
- [ ] Key 前缀以 `:` 结尾（如 `sys_dict:`）
- [ ] 添加 `@Component` 或在配置类中注册 Bean

### RedisTemplate 配置检查
- [ ] 为每种缓存类型配置专属 RedisTemplate
- [ ] Key 使用 `StringRedisSerializer`
- [ ] Value 使用 `FastJson2JsonRedisSerializer<T>`
- [ ] 指定具体的泛型类型

### Service 使用检查
- [ ] 先查缓存，缓存未命中再查数据库
- [ ] 查询结果写入缓存（设置合理过期时间）
- [ ] 更新/删除操作清除缓存
- [ ] 使用延迟双删保证一致性（可选）
- [ ] 提供清空缓存的接口（可选）

### 性能检查
- [ ] 避免缓存穿透（缓存空值）
- [ ] 避免缓存雪崩（随机过期时间）
- [ ] 避免缓存击穿（加锁查询）
- [ ] 监控缓存命中率

---

## 总结

Redis 缓存的核心流程：
1. **创建缓存类** - 继承 `AbstractRedisCacheOperator`
2. **配置 RedisTemplate** - 指定序列化方式
3. **Service 使用缓存** - 先查缓存，未命中查库
4. **维护缓存一致性** - 更新/删除时清除缓存
5. **高级优化** - 延迟双删、缓存穿透/雪崩防护

**关键原则**：
- 缓存是加速手段，不是数据存储
- 缓存可以丢失，数据库是数据源
- 先删除缓存，再更新数据库
- 使用延迟双删保证一致性
- 合理设置过期时间，避免内存泄漏

**扩展能力**：
- 框架支持 Redis 和内存两种缓存实现
- 可通过实现 `CacheOperator` 接口自定义缓存策略
- 内置延迟双删工具方法 `RedisUtil.delayedDoubleRemove()`
- 支持批量操作、全局查询等高级功能
