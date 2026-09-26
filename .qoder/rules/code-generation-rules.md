---
trigger: always_on
---
# mldong 项目代码生成规则

> 📖 **版本提示：** 如果你的项目是 SpringBoot3 版本，请先查看 [版本差异规则](version-diff.md)

## 规则执行说明

### 适用范围
- ✅ **AI 助手手动编写代码时**：必须严格遵守所有规则
- ⚠️ **CodeGenerator 自动生成代码时**：规则文件不会被自动执行，需要 AI 进行后续检查和修正

### CodeGenerator 生成后的合规性检查流程

由于 `CodeGenerator.java` 只读取 `.ftl` 模板文件，不会读取本规则文件，因此需要**两阶段流程**：

**阶段 1：运行 CodeGenerator 生成基础代码**
```bash
# AI 执行 CodeGenerator
mvn exec:java -Dexec.mainClass="com.mldong.generator.CodeGenerator" \
  -Dexec.args="-url jdbc:mysql://localhost:3306/mldong -user root -pass 123456 -module biz -tables stu_student -author mldong"
```

**阶段 2：AI 读取规则文件并进行合规性修正**
- ✅ 检查是否错误生成了简单查询接口（规则 1）
- ✅ 检查枚举类是否符合规范（规则 2）
- ✅ 检查 PageParam 是否错误声明了查询字段（规则 3）

### 模板文件与规则的关系

| 规则 | 模板是否支持 | 修正方式 |
|------|------------|----------|
| 规则 1：禁止滥用自定义查询 | ✅ 模板已遵守 | 无需修正 |
| 规则 2：枚举类生成规范 | ❌ 模板不支持 | AI 手动生成枚举类 |
| 规则 3：CRUD 强制规范 | ✅ 模板已遵守 | 无需修正 |

---

## 规则 1：禁止滥用自定义查询接口

### 背景
项目已实现**通用查询规范**，前端可通过约定的参数格式（如 `m_EQ_`、`m_LIKE_` 等）实现灵活查询，**无需后端为每个查询场景单独写接口**。

### 约束
在生成 CRUD 代码时，**禁止**为以下场景创建单独的查询接口：
- ❌ 根据单个字段查询列表（如 `listByClassId`、`listByTeacher`）
- ❌ 根据单个字段查询单个对象（如 `findByStudentNo`、`findByCode`）
- ❌ 简单的字段过滤查询（如 `listByGrade`、`listByStatus`）

### 正确做法
✅ 使用通用查询规范，前端通过 `/xxx/page` 接口传参实现：

```json
// 错误：创建单独接口 POST /biz/student/listByClassId
// 正确：使用通用查询
POST /biz/student/page
{
  "m_EQ_classId": 1
}

// 错误：创建单独接口 POST /biz/student/findByStudentNo
// 正确：使用通用查询
POST /biz/student/page
{
  "m_EQ_studentNo": "2024001"
}

// 错误：创建单独接口 POST /biz/course/listByTeacher
// 正确：使用通用查询
POST /biz/course/page
{
  "m_LIKE_teacher": "张"
}
```

### 允许创建自定义查询接口的场景
仅在以下情况下才允许创建自定义查询接口：
1. **复杂统计查询**：如成绩统计（最高分、最低分、平均分）、数据汇总
2. **多表关联查询**：需要 JOIN 多张表且逻辑复杂
3. **特殊业务逻辑**：涉及权限过滤、数据权限、复杂计算
4. **批量操作**：如批量导入、批量更新状态
5. **树形结构查询**：如菜单树、部门树

### 示例对比

#### ❌ 错误示例（不应生成）
```java
// 禁止：简单的单字段查询
@PostMapping("/biz/student/listByClassId")
public CommonResult<List<StudentVO>> listByClassId(@RequestParam Long classId) {
    // ...
}

@PostMapping("/biz/course/listByTeacher")
public CommonResult<List<CourseVO>> listByTeacher(@RequestParam String teacher) {
    // ...
}
```

#### ✅ 正确示例（允许生成）
```java
// 允许：复杂统计查询
@PostMapping("/biz/score/getCourseScoreStats")
public CommonResult<Map<String, Object>> getCourseScoreStats(@RequestParam Long courseId) {
    // 统计最高分、最低分、平均分
}

// 允许：批量操作
@PostMapping("/biz/student/import")
public CommonResult<?> importStudents(@RequestBody List<StudentParam> students) {
    // 批量导入学生
}

// 允许：树形查询
@PostMapping("/biz/menu/tree")
public CommonResult<List<MenuVO>> tree(@RequestBody MenuPageParam param) {
    // 返回树形结构
}
```

---

## 规则 2：枚举类生成规范

### 触发条件
当表字段注释包含以下特征时，**必须**生成枚举类：
- 包含冒号 `:` 分隔的选项值（如 `性别(1:男,2:女)`）
- 状态类字段（如 `status`、`state`）
- 类型类字段（如 `type`、`category`）

### 命名规范
- **目录位置**：`mldong-core/mldong-{module}-core/src/main/java/com/mldong/modules/{module}/enums/`
- **文件命名**：`{表名短名称}{字段名驼峰}Enum.java`
  - 示例：`stu_student` 的 `gender` 字段 → `StudentGenderEnum.java`
- **@DictEnum key**：`{表全名}_{字段名}`
  - 示例：`@DictEnum(key="stu_student_gender", name="学生性别")`

### 完整模板

```java
package com.mldong.modules.{module}.enums;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import com.mldong.annotation.DictEnum;
import com.mldong.base.CodedEnum;

/**
 * {字段注释}
 * @author {author}
 * @date {date}
 */
@DictEnum(key="{表全名}_{字段名}",name="{字段注释}")
public enum {表名驼峰}{字段名驼峰}Enum implements CodedEnum {
    {选项1_NAME}({code1},"{label1}"),
    {选项2_NAME}({code2},"{label2}"),
    ;
    private Integer code;
    private String message;
    @JsonCreator
    public static {表名驼峰}{字段名驼峰}Enum forValue(Object value) {
        return CodedEnum.codeOf({表名驼峰}{字段名驼峰}Enum.class, value).get();
    }
    {表名驼峰}{字段名驼峰}Enum(Integer code, String message) {
        this.code = code;
        this.message = message;
    }
    @JsonValue
    @Override
    public Integer getCode() {
        return this.code;
    }

    @Override
    public String getMessage() {
        return this.message;
    }
}
```

### 必须包含
- ✅ 实现 `CodedEnum` 接口
- ✅ 添加 `@DictEnum` 注解
- ✅ 使用 `message` 字段（非 `label`）
- ✅ 添加 `@JsonCreator` 和 `@JsonValue` 注解
- ✅ 提供 `forValue()` 静态方法
- ✅ 枚举值使用大写下划线命名（如 `MALE`、`STUDYING`）

### 注意事项
- ❌ `is_deleted` 等通用字段使用系统已有的 `YesNoEnum`，无需重复创建

---

## 规则 3：CRUD 代码生成强制规范

### 必须遵守
1. **全部使用 `@PostMapping`** - 禁止使用 `@GetMapping`、`@DeleteMapping` 等
2. **权限注解** - 所有接口必须添加 `@SaCheckPermission`
3. **分页查询** - PageParam 继承 `PageParam<Entity>`，不声明具体查询字段
4. **更新操作** - 使用 `LowCodeServiceUtil.updateById()` 自动忽略空字段
5. **逻辑删除** - 查询时自动过滤 `is_deleted = NO`
6. **统一返回** - 使用 `CommonResult<?>` 封装返回结果
7. **参数校验** - 使用 `@Validated` + `Groups.Save.class` / `Groups.Update.class`

### 包名规范
- **Entity/DTO/VO**：`mldong-core/mldong-{module}-core/src/main/java/com/mldong/modules/{module}/`
- **Controller**：`mldong-admin/src/main/java/com/mldong/modules/{module}/controller/`
- **模块命名**：
  - `sys` - 系统管理模块
  - `biz` - 业务模块（带 `biz_` 前缀的表）
  - `dev` - 开发工具模块

### 禁止行为
- ❌ 在 PageParam 中声明普通查询字段（如 `private String name;`）
- ❌ 为简单查询创建单独接口
- ❌ 使用 `@GetMapping` 删除数据
- ❌ 手动编写 SQL 实现简单 CRUD
- ❌ 使用 `gencode.setting` 配置文件（AI 生成时使用命令行参数）

---

## 规则 5：数据库建表规范

### 表命名规范
- **业务表**：使用 `biz_` 前缀（如 `biz_student`、`biz_course`）
- **中间表**：使用 `r_` 前缀或注释中包含 `r_`（如 `r_user_role`）
- **树型表**：由 `id`、`name`、`parent_id` 字段构成（无前缀要求）

### 主表字段（必须包含）
所有表必须包含以下字段：

```sql
`id` bigint(20) NOT NULL COMMENT '主键',
`create_time` datetime(3) NULL DEFAULT NULL COMMENT '创建时间',
`create_user` bigint(20) NULL DEFAULT NULL COMMENT '创建用户',
`update_time` datetime(3) NULL DEFAULT NULL COMMENT '更新时间',
`update_user` bigint(20) NULL DEFAULT NULL COMMENT '更新用户',
`is_deleted` tinyint(1) NULL DEFAULT 0 COMMENT '删除标识（0:未删除,1:已删除）',
```

### 索引规范
- 主键索引：`PRIMARY KEY (id)`
- 唯一索引：`UNIQUE KEY uk_{表名}_{字段名} ({字段名})`
- 普通索引：`KEY idx_{表名}_{字段名} ({字段名})`

### 字段类型规范
- **ID**：`bigint(20)`
- **状态/类型**：`tinyint(4)` 或 `int(11)`
- **金额**：`decimal(10,2)`
- **文本**：`varchar(255)` 或 `text`
- **时间**：`datetime`
- **布尔**：`tinyint(1)`（1:是, 2:否）

### 注释规范
- 表注释：`COMMENT='表说明'`
- 字段注释：包含选项值时用括号注明（如 `COMMENT='性别(1:男,2:女)'`）

### 引擎和字符集
```sql
ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='表说明';
```

---

## 规则 4：Excel 导入导出规范

### 优先使用低代码通用导入导出

框架已通过 `LowCodeController` 提供通用导入导出接口，**80% 的场景无需编写 Controller 代码**。

#### 低代码方式（推荐）⭐

**适用场景**：单表数据导入导出

**实现方式**：
- ✅ 无需编写 Controller 接口（使用 `LowCodeController` 通用接口）
- ✅ 通过 `excelColumns` 配置导出列（前端或后端）
- ✅ 使用 `handlerType` 指定自定义列处理器

**通用接口**：
```
POST /{module}/{table}/generateExportUrl          # 获取导出链接
GET  /{module}/{table}/export?token=xxx           # 导出数据
POST /{module}/{table}/downloadImportTemplate     # 下载导入模板
POST /{module}/{table}/importTo                   # 导入数据
```

**前端配置示例**：
```javascript
{
  excelColumns: [
    {
      name: '状态',
      key: 'status',
      handlerType: 'apiDictExcelColumnHandler',  // 字典处理器
      componentProps: { code: 'sys_status' }
    },
    {
      name: '创建时间',
      key: 'createTime',
      handlerType: 'dateExcelColumnHandler',  // 日期处理器
      componentProps: { valueFormat: 'yyyy-MM-dd' }
    }
  ]
}
```

#### 自定义方式（复杂场景）

**适用场景**：
- 需要主从表嵌套导出（如字典+字典项）
- 需要特殊的导入校验逻辑
- 需要自定义导出格式

**实现方式**：
- Service 实现 `IMyExcelExportServer<Param, PageParam>` 接口
- 编写专属 Controller 接口

#### 自定义列处理器

框架内置 4 种处理器：

| 处理器 | Order | 说明 |
|--------|-------|------|
| DefaultExcelColumnHandler | 0 | 默认处理器（不转换） |
| ApiDictExcelColumnHandler | 10 | 字典值转换 |
| DateExcelColumnHandler | 15 | 日期格式化 |
| RelIdExcelColumnHandler | 20 | 关联ID转换 |

**自定义处理器示例**：
```java
@Component
public class DateExcelColumnHandler implements IExcelColumnHandler {
    @Override
    public String toName(MyExcelExportEntity excelExportEntity, Object value) {
        if (value instanceof Date) {
            Dict props = getComponentProps(excelExportEntity);
            String format = props.get("valueFormat", "yyyy-MM-dd HH:mm:ss");
            return DateUtil.format((Date) value, format);
        }
        return value.toString();
    }

    @Override
    public String toValue(MyExcelExportEntity excelExportEntity, Object value) {
        return value.toString();
    }

    @Override
    public String getMessage() {
        return "日期转换类";
    }

    @Override
    public int getOrder() {
        return 15;
    }
}
```

---

## 规则 5：Redis 缓存规范

### 使用 AbstractRedisCacheOperator

框架提供统一的缓存抽象层，**优先使用 `AbstractRedisCacheOperator` 实现 Redis 缓存**。

#### 实现步骤

**步骤 1：创建缓存类**
```java
public class {Entity}Cache extends AbstractRedisCacheOperator<{Entity}CacheModel> {
    public {Entity}Cache(RedisTemplate<String, {Entity}CacheModel> redisTemplate) {
        super(redisTemplate);
    }

    @Override
    public String getCommonKeyPrefix() {
        return "{module}_{entity}:";  // 以 : 结尾
    }
}
```

**步骤 2：配置 RedisTemplate**
```java
@Bean
public RedisTemplate<String, {Entity}CacheModel> {entityPath}CacheRedisTemplate(
        RedisConnectionFactory redisConnectionFactory) {
    
    RedisTemplate<String, {Entity}CacheModel> redisTemplate = new RedisTemplate<>();
    redisTemplate.setConnectionFactory(redisConnectionFactory);
    redisTemplate.setKeySerializer(new StringRedisSerializer());
    redisTemplate.setValueSerializer(new FastJson2JsonRedisSerializer({Entity}CacheModel.class));
    redisTemplate.afterPropertiesSet();
    return redisTemplate;
}
```

**步骤 3：在 Service 中使用**
```java
@Service
@RequiredArgsConstructor
public class {Entity}ServiceImpl extends ServiceImpl<{Entity}Mapper, {Entity}> 
    implements {Entity}Service {
    
    private final {Entity}Cache {entityPath}Cache;
    
    @Override
    public {Entity}CacheModel getData(String key) {
        // 1. 先查缓存
        {Entity}CacheModel cacheModel = {entityPath}Cache.get(key);
        if (cacheModel != null) {
            return cacheModel;
        }
        
        // 2. 缓存未命中，查数据库
        {Entity} entity = baseMapper.selectByKey(key);
        if (entity == null) {
            return null;
        }
        
        // 3. 构建缓存模型并写入缓存
        {Entity}CacheModel model = buildCacheModel(entity);
        {entityPath}Cache.put(key, model, 3600L);  // 1小时过期
        
        return model;
    }
    
    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean update({Entity}Param param) {
        // 更新数据库
        boolean success = updateById(entity);
        
        // 清除缓存
        if (success) {
            {entityPath}Cache.remove(param.getKey());
        }
        
        return success;
    }
}
```

#### 延迟双删策略

使用 `RedisUtil.delayedDoubleRemove()` 保证缓存一致性：

```java
@Override
@Transactional(rollbackFor = Exception.class)
public boolean update({Entity}Param param) {
    return RedisUtil.delayedDoubleRemove(
        {entityPath}Cache,  // 缓存操作类
        (obj) -> {
            // 更新数据库
            {Entity} entity = new {Entity}();
            BeanUtil.copyProperties(param, entity);
            return updateById(entity);
        },
        param,              // 入参对象
        "id"                // ID 字段名
    );
}
```

#### 系统内置缓存类

| 缓存类 | Key 前缀 | 说明 |
|--------|---------|------|
| DictCache | sys_dict: | 字典数据缓存 |
| CaptchaCache | captcha: | 验证码缓存 |
| TimerCache | timers: | 定时任务缓存 |
| SseCache | sse: | SSE 消息缓存 |
| RolePermCodeCache | ROLE_PERM_CODE: | 角色权限缓存 |

---

## 规则 6：数据字典实现方式选择规范

### 三种实现方式

框架提供三种数据字典实现方式，**根据场景选择合适的方式**：

#### 方式 1：枚举类字典（推荐用于固定选项）

**适用场景**：
- 选项固定不变（如性别、删除状态）
- 需要类型安全
- 编译期校验

**实现方式**：
- 实现 `CodedEnum` 接口
- 添加 `@DictEnum` 注解

```java
@DictEnum(key="stu_student_gender", name="学生性别")
public enum StudentGenderEnum implements CodedEnum {
    MALE(1, "男"),
    FEMALE(2, "女");
    
    private Integer code;
    private String message;
    
    // ... 省略实现
}
```

#### 方式 2：动态数据字典（推荐用于可配置选项）

**适用场景**：
- 选项需要后台动态管理
- 用户可自行添加/修改选项
- 需要支持多语言

**数据库表**：
- `sys_dict` - 字典主表
- `sys_dict_item` - 字典项表

**使用方式**：
- 后台管理界面配置
- 前端使用 `ApiDict` 组件
- 数据类型 `data_type` 必须与数据库字段类型严格匹配（1:字符串, 2:整型）

#### 方式 3：自定义字典服务（CustomDictService）

**适用场景**：
- 字典数据来自外部系统
- 需要动态计算字典项
- 特殊业务逻辑

**实现方式**：
- 实现 `CustomDictService` 接口
- 添加 `@Component` 注解

**系统样例**：
- `ExcelCustomDictService` - Excel 列处理器字典
- `AssignmentHandlerScanner` - 任务分配处理器字典
- `PreProcessCustomService` - 预处理服务字典
- `PostProcessCustomService` - 后处理服务字典

```java
@Component
@RequiredArgsConstructor
public class ExcelCustomDictService implements CustomDictService {
    private final List<IExcelColumnHandler> excelColumnHandlerList;
    
    @Override
    public DictModel getDictModel() {
        dictModel = new DictModel();
        dictModel.setName("ExcelCustomDictService|Excel自定义列处理类");
        dictModel.setDictKey("excel_column_handler");
        
        excelColumnHandlerList.sort(Comparator.comparingInt(IExcelColumnHandler::getOrder));
        excelColumnHandlerList.forEach(item -> {
            DictItemModel dictItem = new DictItemModel();
            dictItem.setName(item.getMessage());
            dictItem.setDictItemKey(item.getClass().getSimpleName());
            dictItem.setDictItemValue(StrUtil.lowerFirst(item.getClass().getSimpleName()));
            dictModel.getItems().add(dictItem);
        });
        
        return dictModel;
    }
}
```

---

## 规则 7：数据权限配置规范

### 使用 @DataScope 注解

框架提供 `@DataScope` 注解实现数据权限控制，**支持多种使用方式**。

#### 注解属性

```java
@DataScope(
    deptFieldName = "deptId",      // 部门字段名（默认：deptId）
    userFieldName = "createUser",  // 用户字段名（默认：createUser）
    tableAlias = "t",              // 表别名
    ignore = false,                // 是否忽略数据权限
    clazz = DefaultDataAuthSqlBuilder.class  // SQL 构造器
)
```

#### 使用方式 1：类级别注解（推荐）

在 Mapper 接口上添加注解，所有方法生效：

```java
@Mapper
@DataScope(tableAlias = "t")
public interface OrderMapper extends BaseMapper<Order> {
    // 所有查询自动添加数据权限过滤
}
```

#### 使用方式 2：方法级别注解

仅对特定方法生效：

```java
@Mapper
public interface OrderMapper extends BaseMapper<Order> {
    
    @DataScope(tableAlias = "t")
    List<OrderVO> selectListWithPermission(OrderPageParam param);
}
```

#### 使用方式 3：组合使用

类级别默认配置 + 方法级别覆盖：

```java
@Mapper
@DataScope(tableAlias = "t")  // 默认配置
public interface OrderMapper extends BaseMapper<Order> {
    
    @DataScope(tableAlias = "t", ignore = true)  // 忽略数据权限
    List<Order> selectAllForAdmin();
}
```

#### 使用方式 4：自定义字段名

```java
@Mapper
@DataScope(
    tableAlias = "t",
    deptFieldName = "applyDeptId",   // 自定义部门字段
    userFieldName = "applyUserId"    // 自定义用户字段
)
public interface ApplyMapper extends BaseMapper<Apply> {
}
```

#### 使用方式 5：自定义 SQL 构造器

```java
@Mapper
@DataScope(
    tableAlias = "t",
    clazz = CustomDataAuthSqlBuilder.class  // 自定义 SQL 构造逻辑
)
public interface SpecialMapper extends BaseMapper<Special> {
}
```

#### 数据权限范围

| 范围 | 值 | 说明 |
|------|---|------|
| 全部数据 | 1 | 查看所有数据 |
| 本部门数据 | 2 | 仅查看本部门数据 |
| 本部门及以下 | 3 | 查看本部门及子部门数据 |
| 仅本人数据 | 4 | 仅查看自己创建的数据 |
| 自定义 | 5 | 根据 `sys_role_dept` 表配置 |

#### sys_role_dept 表结构

用于自定义数据权限配置：

```sql
CREATE TABLE `sys_role_dept`  (
  `id` bigint(20) NOT NULL COMMENT '主键',
  `role_id` bigint(20) NOT NULL COMMENT '角色ID',
  `dept_id` bigint(20) NOT NULL COMMENT '部门ID',
  PRIMARY KEY (`id`),
  INDEX `idx_role_dept_rid`(`role_id`),
  INDEX `idx_role_dept_did`(`dept_id`)
) ENGINE = InnoDB COMMENT = '角色部门关系表';
```

---

## 规则 8：禁止核心模块直接依赖（强制）⭐

### 背景

项目采用 **Maven 多模块架构**，通过 `mldong-api` 层实现模块间的依赖解耦。如果核心模块（`mldong-core`）之间直接依赖，会导致：
- ❌ 循环依赖问题
- ❌ 模块耦合度高
- ❌ 无法独立编译和部署
- ❌ 违反依赖倒置原则

### 约束

**禁止以下行为**：
- ❌ `mldong-sys-core` 直接依赖 `mldong-wf-core`
- ❌ `mldong-biz-core` 直接依赖 `mldong-sys-core`
- ❌ 任何 `mldong-{module}-core` 模块之间相互依赖
- ❌ 在 Service 或 Provider 中注入其他模块的 Service 或 Mapper

### 正确做法

✅ **只能通过 `mldong-api` 接口进行跨模块调用**：

```
mldong-biz-core（业务实现层）
  ├── 依赖 mldong-biz-api（业务接口层）
  ├── 依赖 mldong-sys-api（系统接口层）← 跨模块调用
  └── 依赖 mldong-wf-api（工作流接口层）← 跨模块调用
```

### 实现步骤

#### 步骤 1：在 mldong-api 模块定义接口

**路径**：`mldong-api/mldong-{module}-api/src/main/java/com/mldong/modules/{module}/api/`

```java
package com.mldong.modules.sys.api;

import cn.hutool.core.lang.Dict;

/**
 * 用户接口
 */
public interface UserApi {
    /**
     * 根据 ID 查询
     */
    Dict findById(Long id);
    
    /**
     * 通过手机号获取
     */
    Dict getByPhone(String phone);
}
```

#### 步骤 2：在 mldong-core 模块实现接口

**路径**：`mldong-core/mldong-{module}-core/src/main/java/com/mldong/modules/{module}/provider/`

```java
package com.mldong.modules.sys.provider;

import cn.hutool.core.lang.Dict;
import com.mldong.modules.sys.api.UserApi;
import com.mldong.modules.sys.service.SysUserService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 用户接口实现
 */
@Component
@RequiredArgsConstructor
public class UserProvider implements UserApi {
    
    private final SysUserService sysUserService;
    
    @Override
    public Dict findById(Long id) {
        // 实现逻辑
    }
    
    @Override
    public Dict getByPhone(String phone) {
        // 实现逻辑
    }
}
```

#### 步骤 3：在其他模块中调用 API

```java
package com.mldong.modules.biz.service.impl;

import com.mldong.modules.sys.api.UserApi;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * 业务 Service 实现
 */
@Service
@RequiredArgsConstructor
public class BizServiceImpl implements BizService {
    
    // ✅ 正确：注入 API 接口
    private final UserApi userApi;
    
    @Override
    public boolean doBusiness(Long userId) {
        // 跨模块调用
        Dict user = userApi.findById(userId);
        // ...
        return true;
    }
}
```

### 示例对比

#### ❌ 错误示例（禁止）

```java
package com.mldong.modules.biz.service.impl;

import com.mldong.modules.sys.service.SysUserService;  // ❌ 错误：直接依赖其他模块的 Service
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class BizServiceImpl implements BizService {
    
    // ❌ 错误：注入其他模块的 Service
    private final SysUserService sysUserService;
    
    @Override
    public boolean doBusiness(Long userId) {
        // ❌ 错误：直接调用其他模块的 Service
        SysUser user = sysUserService.getById(userId);
        return true;
    }
}
```

**错误原因**：
- `mldong-biz-core` 的 `pom.xml` 不能依赖 `mldong-sys-core`
- 违反模块解耦原则
- 导致循环依赖风险

#### ✅ 正确示例（推荐）

```java
package com.mldong.modules.biz.service.impl;

import com.mldong.modules.sys.api.UserApi;  // ✅ 正确：只依赖 API 接口
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class BizServiceImpl implements BizService {
    
    // ✅ 正确：注入 API 接口
    private final UserApi userApi;
    
    @Override
    public boolean doBusiness(Long userId) {
        // ✅ 正确：通过 API 接口调用
        Dict user = userApi.findById(userId);
        return true;
    }
}
```

**正确原因**：
- `mldong-biz-core` 只依赖 `mldong-sys-api`
- 实现模块解耦
- 支持独立编译和部署

### 系统内置 API 列表

| API 接口 | 所在模块 | 说明 |
|---------|---------|------|
| UserApi | mldong-sys-api | 用户接口 |
| DeptApi | mldong-sys-api | 部门接口 |
| DictApi | mldong-sys-api | 字典接口 |
| MessageApi | mldong-sys-api | 消息接口 |
| TaskExecutionApi | mldong-sys-api | 任务执行接口 |
| WfFlowEngineApi | mldong-wf-api | 工作流引擎接口 |
| WfUserApi | mldong-wf-api | 工作流用户接口 |
| SchemaApi | mldong-dev-api | 元数据接口 |

### 依赖规则总结

```
✅ 允许：
mldong-admin → mldong-{module}-core
mldong-{module}-core → mldong-{module}-api
mldong-{module}-core → mldong-{other}-api  （跨模块依赖 API）

❌ 禁止：
mldong-{module}-core → mldong-{other}-core  （核心模块直接依赖）
```

### Maven 配置示例

**mldong-biz-core/pom.xml**：

```xml
<dependencies>
    <!-- ✅ 正确：依赖自己的 API 层 -->
    <dependency>
        <groupId>com.mldong</groupId>
        <artifactId>mldong-biz-api</artifactId>
    </dependency>
    
    <!-- ✅ 正确：依赖其他模块的 API 层 -->
    <dependency>
        <groupId>com.mldong</groupId>
        <artifactId>mldong-sys-api</artifactId>
    </dependency>
    
    <dependency>
        <groupId>com.mldong</groupId>
        <artifactId>mldong-wf-api</artifactId>
    </dependency>
    
    <!-- ❌ 错误：禁止依赖其他模块的 core 层 -->
    <!-- <dependency>
        <groupId>com.mldong</groupId>
        <artifactId>mldong-sys-core</artifactId>
    </dependency> -->
</dependencies>
```

### 注意事项

1. **Provider 命名规范**：实现类必须以 `Provider` 结尾
   - `UserProvider`、`MessageProvider`、`TaskExecutionProvider`

2. **Provider 注册**：必须添加 `@Component` 注解
   - 确保 Spring 能扫描并注册到容器

3. **返回值类型**：使用 `Dict` 而非实体类
   - 避免暴露内部数据结构
   - 提高接口灵活性

4. **方法重载**：提供多种参数组合
   - 极简版、标准版、完整版
   - 方便调用方按需使用

5. **事务管理**：跨模块调用时注意事务传播
   - 使用 `Propagation.REQUIRES_NEW` 独立事务

---

## 规则 9：数据库建表规范

**核心原则**：优先使用通用查询，仅在必要时创建自定义接口。

**AI 生成代码时的判断流程**：
1. 这个查询能否通过 `m_EQ_`、`m_LIKE_` 等操作符实现？
   - 是 → ❌ 不生成单独接口
   - 否 → 继续判断
2. 是否涉及复杂统计、多表关联、特殊业务逻辑？
   - 是 → ✅ 生成自定义接口
   - 否 → ❌ 不生成单独接口

**新增规则速查**：
- ✅ 规则 4：Excel 导入导出优先使用低代码方式
- ✅ 规则 5：Redis 缓存使用 AbstractRedisCacheOperator
- ✅ 规则 6：数据字典根据场景选择三种实现方式
- ✅ 规则 7：数据权限使用 @DataScope 注解
- ✅ 规则 8：禁止核心模块直接依赖，强制通过 API 接口调用 ⭐
- ✅ 规则 9：数据库建表规范
