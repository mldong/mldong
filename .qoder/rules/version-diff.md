# SpringBoot2 vs SpringBoot3 版本差异

> ⚠️ **AI 注意：** 生成代码前，请先检查当前项目的 SpringBoot 版本，然后应用对应的包名和注解！

## 判断当前版本

查看项目根目录 `pom.xml`：

```xml
<parent>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-parent</artifactId>
    <version>2.7.18</version>  <!-- 2.x → Boot2，3.x → Boot3 -->
</parent>
```

- **2.x.x** → 使用 Boot2 规范（javax）
- **3.x.x** → 使用 Boot3 规范（jakarta）

---

## 1. Servlet API 包名

| 类名 | Boot2 (javax) | Boot3 (jakarta) |
|------|---------------|-----------------|
| HttpServletRequest | `javax.servlet.http.HttpServletRequest` | `jakarta.servlet.http.HttpServletRequest` |
| HttpServletResponse | `javax.servlet.http.HttpServletResponse` | `jakarta.servlet.http.HttpServletResponse` |
| HttpSession | `javax.servlet.http.HttpSession` | `jakarta.servlet.http.HttpSession` |
| Filter | `javax.servlet.Filter` | `jakarta.servlet.Filter` |
| ServletContext | `javax.servlet.ServletContext` | `jakarta.servlet.ServletContext` |

**示例：**

```java
// Boot2
import javax.servlet.http.HttpServletRequest;

// Boot3
import jakarta.servlet.http.HttpServletRequest;
```

---

## 2. Hutool 工具类（重要差异）

| 版本 | JDK 版本 | Maven 坐标 | Java EE / Jakarta | 说明 |
|------|---------|-----------|------------------|------|
| **4.x** | JDK 1.7 | `cn.hutool:hutool-all:4.x` | Java EE | JDK 1.7 编译 |
| **5.x** | JDK 1.8 | `cn.hutool:hutool-all:5.x` | Java EE | JDK 1.8 编译，适配 JDK 11/17/21 |
| **6.x** | JDK 1.8 | `org.dromara.hutool:hutool-all:6.x` | **Jakarta EE** | JDK 1.8 编译，适配 JDK 11/17/21 |
| **7.x** | JDK 17 | `cn.hutool.v7:hutool-all:7.x` | **Jakarta EE** | JDK 17 编译，适配 17+ |

### 2.1 版本选择建议

| 项目版本 | 推荐 Hutool 版本 | Maven 坐标 |
|---------|----------------|-----------|
| **Boot2 (JDK 8)** | 5.x | `cn.hutool:hutool-all:5.8.37` |
| **Boot3 (JDK 17)** | 6.x | `org.dromara.hutool:hutool-all:6.0.0-M21` |

### 2.2 ⚠️ Boot3 依赖冲突处理

**问题场景：**
Boot3 项目使用 Hutool 6.x，但其他依赖（如第三方库）可能引入了 Hutool 5.x，导致版本冲突。

**解决方案：使用 Maven 排除 + 强制版本**

```xml
<!-- 在 pom.xml 中强制使用 Hutool 6.x -->
<dependency>
    <groupId>org.dromara.hutool</groupId>
    <artifactId>hutool-all</artifactId>
    <version>6.0.0-M21</version>
</dependency>

<!-- 如果其他依赖引入了 Hutool 5.x，需要排除 -->
<dependency>
    <groupId>com.some-third-party</groupId>
    <artifactId>some-library</artifactId>
    <version>x.x.x</version>
    <exclusions>
        <exclusion>
            <groupId>cn.hutool</groupId>
            <artifactId>hutool-all</artifactId>
        </exclusion>
        <!-- 或者排除 hutool-core、hutool-extra 等拆分后的模块 -->
        <exclusion>
            <groupId>cn.hutool</groupId>
            <artifactId>hutool-core</artifactId>
        </exclusion>
    </exclusions>
</dependency>
```

**检查依赖冲突：**

```bash
# 查看 Hutool 依赖树
mvn dependency:tree | grep hutool

# 如果发现多个版本，使用 <exclusions> 排除旧版本
```

### 2.3 包名差异

| 工具类 | Boot2 (Hutool 5.x) | Boot3 (Hutool 6.x) | 说明 |
|--------|-------------------|-------------------|------|
| Dict | `cn.hutool.core.lang.Dict` | `org.dromara.hutool.core.map.Dict` | ⚠️ **包名不同** |
| SpringUtil | `cn.hutool.extra.spring.SpringUtil` | `org.dromara.hutool.extra.spring.SpringUtil` | ⚠️ **包名不同** |
| StrUtil | `cn.hutool.core.util.StrUtil` | `org.dromara.hutool.core.text.StrUtil` | ⚠️ **包名不同** |
| BeanUtil | `cn.hutool.core.bean.BeanUtil` | `org.dromara.hutool.core.bean.BeanUtil` | ⚠️ **包名不同** |
| JSONUtil | `cn.hutool.json.JSONUtil` | ❌ **不使用** | ⚠️ 使用自定义 `JsonTool` |

### 2.4 ⚠️ Boot3 使用自定义 JsonTool

**原因：**
- Hutool 6.x 的 JSON 工具在 Boot3 中可能存在兼容性问题
- 项目统一使用基于 Jackson 的自定义 JSON 工具类

**JsonTool 位置：**
```
mldong-framework/mldong-base/src/main/java/com/mldong/util/JsonTool.java
```

**主要方法：**

```java
import com.mldong.util.JsonTool;
import org.dromara.hutool.core.map.Dict;
import java.util.List;

// 1. 对象转 JSON 字符串
String json = JsonTool.toJson(object);

// 2. JSON 字符串转对象
MyClass obj = JsonTool.fromJson(json, MyClass.class);

// 3. JSON 字符串转 Dict
Dict dict = JsonTool.fromJson(json);

// 4. JSON 字符串转 List
List<MyClass> list = JsonTool.fromJsonToList(json, MyClass.class);

// 5. 格式化的 JSON 字符串
String prettyJson = JsonTool.toPrettyJson(object);

// 6. byte[] 转对象
MyClass obj = JsonTool.fromJson(jsonBytes, MyClass.class);
Dict dict = JsonTool.fromJson(jsonBytes);
```

**特性：**
- ✅ 基于 Jackson ObjectMapper
- ✅ Long 类型自动序列化为字符串（避免前端精度丢失）
- ✅ 支持 Java 8 日期时间类型（JavaTimeModule）
- ✅ 忽略未知属性（FAIL_ON_UNKNOWN_PROPERTIES = false）
- ✅ Hutool JSONObject 自动转换为 Map

**使用规范：**

```java
// ❌ 错误：Boot3 中不要使用 Hutool 的 JSONUtil
import cn.hutool.json.JSONUtil;
JSONUtil.toJsonStr(object);  // 不要用这个

// ✅ 正确：使用项目自定义的 JsonTool
import com.mldong.util.JsonTool;
JsonTool.toJson(object);
```

> 💡 **重要：** Boot3 项目中所有 JSON 处理统一使用 `JsonTool`，不要使用 Hutool 的 JSON 工具类。

> 💡 **说明：** Hutool 6.x 使用 Jakarta EE，核心工具类包名从 `cn.hutool.*` 变为 `org.dromara.hutool.*`。Boot3 项目中 JSON 处理统一使用自定义 `JsonTool`。

---

## 3. Swagger 注解（重要差异）

| 功能 | Boot2 (Swagger2) | Boot3 (SpringDoc) |
|------|------------------|-------------------|
| **依赖** | `springfox-boot-starter` | `springdoc-openapi-starter-webmvc-ui` |
| **类注解** | `@Api(tags = "xxx")` | `@Tag(name = "xxx", description = "xxx")` |
| **方法注解** | `@ApiOperation("xxx")` | `@Operation(summary = "xxx", description = "xxx")` |
| **参数注解** | `@ApiParam("xxx")` | `@Parameter(description = "xxx")` |
| **模型注解** | `@ApiModel("xxx")` | `@Schema(description = "xxx")` |
| **字段注解** | `@ApiModelProperty("xxx")` | `@Schema(description = "xxx")` |
| **忽略字段** | `@ApiModelProperty(hidden = true)` | `@Schema(hidden = true)` |
| **枚举值** | `@ApiModelProperty allowableValues="A,B"` | `@Schema allowableValues = {"A", "B"}` |

**Boot2 示例：**

```java
@Api(tags = "用户管理")
@RestController
public class UserController {
    
    @ApiOperation("获取用户列表")
    @GetMapping("/users")
    public List<UserVO> list(
        @ApiParam("页码") @RequestParam Integer pageNum,
        @ApiParam("每页数量") @RequestParam Integer pageSize
    ) {
        return userService.list(pageNum, pageSize);
    }
}

@ApiModel("用户VO")
public class UserVO {
    @ApiModelProperty("用户ID")
    private Long id;
    
    @ApiModelProperty("用户名")
    private String username;
}
```

**Boot3 示例：**

```java
@Tag(name = "用户管理", description = "用户相关接口")
@RestController
public class UserController {
    
    @Operation(summary = "获取用户列表", description = "分页查询用户")
    @GetMapping("/users")
    public List<UserVO> list(
        @Parameter(description = "页码") @RequestParam Integer pageNum,
        @Parameter(description = "每页数量") @RequestParam Integer pageSize
    ) {
        return userService.list(pageNum, pageSize);
    }
}

@Schema(description = "用户VO")
public class UserVO {
    @Schema(description = "用户ID")
    private Long id;
    
    @Schema(description = "用户名")
    private String username;
}
```

---

## 4. JDK 版本

| 项目 | Boot2 | Boot3 |
|------|-------|-------|
| JDK 版本 | JDK 8 | JDK 17+ |
| 虚拟线程 | ❌ 不支持 | ✅ 支持（Java 21+） |
| Record 类 | ❌ 不支持 | ✅ 支持 |
| Switch 表达式 | ❌ 不支持 | ✅ 支持 |

---

## 5. 其他常见差异

### 5.1 依赖管理

| 依赖 | Boot2 | Boot3 |
|------|-------|-------|
| Validation | `javax.validation` | `jakarta.validation` |
| JPA | `javax.persistence` | `jakarta.persistence` |
| Transaction | `javax.transaction` | `jakarta.transaction` |

---

## 📋 AI 使用指南

**生成代码时的检查清单：**

1. ✅ 先检查项目 `pom.xml` 中的 SpringBoot 版本
2. ✅ 如果是 Boot3，将所有 `javax.*` 替换为 `jakarta.*`
3. ✅ 如果是 Boot3，将 Swagger2 注解替换为 SpringDoc 注解
4. ✅ 根据 Boot 版本选择正确的 Hutool 版本：
   - Boot2 → Hutool 5.x (`cn.hutool:hutool-all:5.8.37`)
   - Boot3 → Hutool 6.x (`org.dromara.hutool:hutool-all:6.0.0-M21`)
5. ✅ Boot3 项目中检查 Hutool 依赖冲突，使用 `<exclusions>` 排除旧版本
6. ✅ 如果是 Boot3，Hutool 工具类包名从 `cn.hutool.*` 改为 `org.dromara.hutool.*`
   - `cn.hutool.core.lang.Dict` → `org.dromara.hutool.core.map.Dict`
   - `cn.hutool.extra.spring.SpringUtil` → `org.dromara.hutool.extra.spring.SpringUtil`
   - `cn.hutool.core.util.StrUtil` → `org.dromara.hutool.core.text.StrUtil`
7. ✅ 如果是 Boot3，JSON 处理统一使用 `JsonTool`，不要使用 Hutool 的 JSONUtil
8. ✅ 其他依赖（Validation、JPA 等）注意 javax → jakarta

**常见错误：**

```
❌ 错误：在 Boot3 项目中使用 javax.servlet.http.HttpServletRequest
✅ 正确：在 Boot3 项目中使用 jakarta.servlet.http.HttpServletRequest

❌ 错误：在 Boot3 项目中使用 @Api、@ApiOperation
✅ 正确：在 Boot3 项目中使用 @Tag、@Operation
```

---

## 🔗 相关文档

- [代码生成规则](code-generation-rules.md)
- [DTO/VO 规则](dto-vo-rules.md)
- [Controller 规则](controller-rules.md)
