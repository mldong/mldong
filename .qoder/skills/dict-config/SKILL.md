---
name: dict-config
description: 生成数据字典枚举类、字典项配置、前端字典绑定代码。在需要创建新的数据字典或枚举类型时使用。
version: ['boot2', 'boot3']
platform: ['qoder', 'cursor', 'trae', 'copilot', 'windsurf']
module: ['sys', 'biz', 'dev', 'wf']
company: ['public', 'private']
jdk: ['8', '17']
priority: medium
---

# mldong 数据字典配置技能

## 适用场景
- 需要为业务模块创建新的枚举类型
- 需要配置数据字典供前端下拉框使用
- 需要将数据库中的字典值转换为枚举
- 需要统一管理状态、类型等固定选项值
- 需要实现动态数据字典（字典表 + 字典项表）
- 需要创建自定义字典服务（扫描类、动态获取等）

## 三种字典实现方式

| 方式 | 适用场景 | 是否需要数据库表 | 是否支持后台管理 | 示例 |
|------|---------|---------------|----------------|------|
| **枚举类字典** | 固定的业务状态、类型等 | ❌ | ❌ | 学生状态、订单状态、审核状态 |
| **动态数据字典** | 需要后台管理的字典 | ✅ sys_dict + sys_dict_item | ✅ | 流程分类、业务类型 |
| **自定义字典服务** | 动态获取的字典（扫描类、查询外部系统等） | ❌ | ✅ | Excel列处理器、工作流参与者、拦截器 |

---

## 方式 1：枚举类字典（适合固定值）

**使用场景：** 值固定不变，不需要后台管理，如：学生状态、订单状态、审核状态等。

### 使用示例

**用户需求：** "生成学生状态的枚举类"

**执行步骤：**

#### 1. 创建枚举类

```java
package com.mldong.modules.xxx.enums;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import com.mldong.annotation.DictEnum;
import com.mldong.base.CodedEnum;

/**
 * 学生状态
 * 
 * @author mldong
 * @date 2026-05-13
 */
@DictEnum(key="stu_student_status", name="学生状态")
public enum StudentStatusEnum implements CodedEnum {
    
    STUDYING(1, "在读"),
    SUSPENDED(2, "休学"),
    GRADUATED(3, "毕业"),
    DROPPED_OUT(4, "退学"),
    ;
    
    private Integer code;
    private String message;
    
    @JsonCreator
    public static StudentStatusEnum forValue(Object value) {
        return CodedEnum.codeOf(StudentStatusEnum.class, value).get();
    }
    
    StudentStatusEnum(Integer code, String message) {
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

**关键注解说明：**
- `@DictEnum` - 标记为字典枚举
  - `key` - 字典键（格式：`{表全名}_{字段名}`）
  - `name` - 字典名称
- `CodedEnum` - 必须实现的接口
- `@JsonCreator` - JSON 反序列化支持
- `@JsonValue` - JSON 序列化支持

**重要：数据类型说明**

枚举类的 `code` 字段类型决定了前端字典的数据类型：
- 如果枚举实现 `CodedEnum<Integer>`，则 `dataType = 2`（整型）
- 如果枚举实现 `CodedEnum<String>`，则 `dataType = 1`（字符串）

前端组件是**强类型**的，使用 `===` 严格匹配，因此数据类型必须一致！

**示例：**
```java
// 整型枚举（dataType = 2）
public enum StudentStatusEnum implements CodedEnum<Integer> {
    STUDYING(1, "在读"),  // code 是 Integer
    // ...
}

// 字符串枚举（dataType = 1）
public enum OrderStatusEnum implements CodedEnum<String> {
    PENDING("pending", "待支付"),  // code 是 String
    // ...
}
```

#### 2. 前端使用

前端使用统一的 `ApiDict` 组件：

**表格列回显：**
```javascript
{
  field: 'status',
  title: '学生状态',
  minWidth: 100,
  cellRender: {
    name: 'ApiDict',
    props: {
      code: 'stu_student_status',  // @DictEnum 的 key 值
    },
  },
}
```

**表单选择：**
```javascript
{
  fieldName: 'status',
  label: '学生状态',
  component: 'ApiDict',
  componentProps: {
    placeholder: '请选择学生状态',
    allowClear: true,
    code: 'stu_student_status',  // @DictEnum 的 key 值
  },
  formItemClass: 'md:col-span-12 sm:col-span-1',
  rules: 'selectRequired',
}
```

#### 3. 在 Param 中使用

```java
@Getter
@Setter
@ApiModel(value = "StudentParam对象", description = "学生")
public class StudentParam implements Serializable {
    
    @ApiModelProperty("学生状态")
    @Excel(name = "学生状态", dict = "stu_student_status")
    private Integer status;
    
    // 其他字段...
}
```

---

## 方式 2：动态数据字典（适合需要后台管理的字典）

**使用场景：** 需要支持后台增删改查，值可能变化的字典，如：流程分类、业务类型等。

**数据库表结构：** 使用 `doc/sql/mldong-plus1.0.sql` 中定义的标准表

### 数据库表结构

```sql
-- 字典主表
CREATE TABLE `sys_dict`  (
  `id` bigint(20) NOT NULL COMMENT '字典ID',
  `name` varchar(64) NOT NULL COMMENT '字典名称',
  `code` varchar(64) NOT NULL COMMENT '唯一编码',
  `data_type` int(11) DEFAULT 1 COMMENT '数据类型(1:字符串；2：整型)',
  `group_code` varchar(64) NOT NULL COMMENT '分组编码',
  `sort` bigint(20) DEFAULT 999 COMMENT '排序',
  `enabled` tinyint(1) DEFAULT 1 COMMENT '是否启用',
  `remark` varchar(255) DEFAULT NULL COMMENT '备注',
  `create_time` datetime(3) DEFAULT NULL COMMENT '创建时间',
  `create_user` bigint(20) DEFAULT NULL COMMENT '创建用户',
  `update_time` datetime(3) DEFAULT NULL COMMENT '更新时间',
  `update_user` bigint(20) DEFAULT NULL COMMENT '更新用户',
  `is_deleted` tinyint(1) DEFAULT 0 COMMENT '是否删除',
  PRIMARY KEY (`id`),
  INDEX `idx_dict_code`(`code`),
  INDEX `idx_dict_group_code`(`group_code`)
) ENGINE = InnoDB COMMENT = '字典';

-- 字典项表
CREATE TABLE `sys_dict_item`  (
  `id` bigint(20) NOT NULL COMMENT '字典项ID',
  `dict_id` bigint(20) NOT NULL COMMENT '字典ID',
  `name` varchar(64) NOT NULL COMMENT '字典项名称',
  `code` varchar(100) NOT NULL COMMENT '唯一编码',
  `sort` bigint(20) DEFAULT 999 COMMENT '排序',
  `enabled` tinyint(1) DEFAULT NULL COMMENT '是否启用',
  `remark` varchar(255) DEFAULT NULL COMMENT '备注',
  `create_time` datetime(3) DEFAULT NULL COMMENT '创建时间',
  `create_user` bigint(20) DEFAULT NULL COMMENT '创建用户',
  `update_time` datetime(3) DEFAULT NULL COMMENT '更新时间',
  `update_user` bigint(20) DEFAULT NULL COMMENT '更新用户',
  `is_deleted` tinyint(1) DEFAULT 0 COMMENT '是否删除',
  PRIMARY KEY (`id`),
  INDEX `idx_dict_item_dict_id`(`dict_id`)
) ENGINE = InnoDB COMMENT = '字典项';
```

**重要：data_type 字段说明**

`data_type` 决定了字典值的数据类型，**必须与数据库表字段类型严格一致**：

| data_type | 数据类型 | 适用场景 | 示例 |
|-----------|---------|---------|------|
| 1 | 字符串（String） | 字典项值为字符串 | 订单状态：'pending', 'paid', 'shipped' |
| 2 | 整型（Integer） | 字典项值为数字 | 学生状态：1, 2, 3, 4 |

**为什么需要严格区分？**

前端组件使用 `===` 强类型匹配，如果类型不一致会导致字典值无法正确显示：

```javascript
// ❌ 错误：数据库存的是字符串 "1"，但前端传入的是数字 1
if (value === dictValue) {  // "1" === 1 → false，无法匹配！
  // 字典值无法显示
}

// ✅ 正确：类型一致
if (value === dictValue) {  // 1 === 1 → true，正确匹配！
  // 字典值正常显示
}
```

**选择规则：**
- 如果数据库表的字段类型是 `varchar/char`，则 `data_type = 1`（字符串）
- 如果数据库表的字段类型是 `int/tinyint/bigint`，则 `data_type = 2`（整型）

### 使用示例

**用户需求：** "插入一个业务类型字典，包含：请假、报销、出差"

**执行步骤：**

#### 1. 确定数据类型

**关键：** 根据业务表字段类型决定 `data_type`：

```sql
-- 查看业务表字段类型
DESC biz_order;  -- 假设 status 字段是 varchar(50)

-- 则 data_type = 1 (字符串)
-- 字典项的 code 值应该是：'pending', 'paid', 'shipped'
```

#### 2. 生成插入 SQL

```sql
-- 插入字典主表（整型示例：data_type = 2）
INSERT INTO `sys_dict` VALUES (
  1712269710221545473,  -- id (雪花算法生成)
  '业务类型',            -- name
  'biz_type',           -- code (字典编码，前端使用)
  2,                    -- data_type (2:整型)
  'default',            -- group_code
  1,                    -- sort
  1,                    -- enabled
  NULL,                 -- remark
  NOW(3),               -- create_time
  1,                    -- create_user
  NOW(3),               -- update_time
  1,                    -- update_user
  0                     -- is_deleted
);

-- 插入字典项（整型值）
INSERT INTO `sys_dict_item` VALUES (
  1712269898998779906,  -- id
  1712269710221545473,  -- dict_id (关联字典ID)
  '请假',               -- name
  '1',                  -- code (字典项值，虽然是字符串类型，但表示整型值)
  1,                    -- sort
  1,                    -- enabled
  NULL,                 -- remark
  NOW(3),               -- create_time
  1,                    -- create_user
  NOW(3),               -- update_time
  1,                    -- update_user
  0                     -- is_deleted
);

INSERT INTO `sys_dict_item` VALUES (
  1712269964610277377,
  1712269710221545473,
  '报销',
  '2',
  2, 1, NULL, NOW(3), 1, NOW(3), 1, 0
);

INSERT INTO `sys_dict_item` VALUES (
  1712270042536251394,
  1712269710221545473,
  '出差',
  '3',
  3, 1, NULL, NOW(3), 1, NOW(3), 1, 0
);
```

**字符串类型示例：**

```sql
-- 插入字典主表（字符串示例：data_type = 1）
INSERT INTO `sys_dict` VALUES (
  1712269710221545473,
  '订单状态',
  'order_status',
  1,                    -- data_type (1:字符串)
  'default',
  1, 1, NULL, NOW(3), 1, NOW(3), 1, 0
);

-- 插入字典项（字符串值）
INSERT INTO `sys_dict_item` VALUES (
  1712269898998779906,
  1712269710221545473,
  '待支付',
  'pending',            -- code 是字符串
  1, 1, NULL, NOW(3), 1, NOW(3), 1, 0
);

INSERT INTO `sys_dict_item` VALUES (
  1712269964610277377,
  1712269710221545473,
  '已支付',
  'paid',
  2, 1, NULL, NOW(3), 1, NOW(3), 1, 0
);

INSERT INTO `sys_dict_item` VALUES (
  1712270042536251394,
  1712269710221545473,
  '已发货',
  'shipped',
  3, 1, NULL, NOW(3), 1, NOW(3), 1, 0
);
```

**重要：** 执行 SQL 插入到数据库！

#### 2. 执行 SQL

使用 `create-table` 技能中的 `DdlExecutor` 工具执行 SQL：

```bash
cd mldong-generator
mvn compile exec:java -Dexec.mainClass="com.mldong.generator.DdlExecutor" \
  -Dexec.args="-url 'jdbc:mysql://host:port/db?...' -user root -pass 'password' -file insert_dict.sql"
```

或者直接运行 `DdlExecutor.java`（无参数模式，读取配置文件）。

#### 3. 前端使用

前端使用统一的 `ApiDict` 组件：

**表格列回显：**
```javascript
{
  field: 'bizType',
  title: '业务类型',
  minWidth: 100,
  cellRender: {
    name: 'ApiDict',
    props: {
      code: 'biz_type',  // sys_dict.code
    },
  },
}
```

**表单选择：**
```javascript
{
  fieldName: 'bizType',
  label: '业务类型',
  component: 'ApiDict',
  componentProps: {
    placeholder: '请选择业务类型',
    allowClear: true,
    code: 'biz_type',  // sys_dict.code
  },
  formItemClass: 'md:col-span-12 sm:col-span-1',
  rules: 'selectRequired',
}
```

#### 4. 后台管理

---

## 方式 3：自定义字典服务（适合动态获取的字典）

**使用场景：** 字典值需要动态获取，如：扫描实现类、查询外部系统、组合多个数据源等。

**接口定义：** `com.mldong.dict.CustomDictService`

### 接口说明

```java
package com.mldong.dict;

import com.mldong.dict.model.DictModel;
import java.util.Map;

/**
 * 自定义字典服务，由业务模块实现
 */
public interface CustomDictService {
    /**
     * 根据字典键获取字典模型
     * @param args 参数（通常包含 dictType）
     * @return DictModel
     */
    DictModel getByDictKey(Map<String, Object> args);

    /**
     * 获取当前模型
     * @return DictModel
     */
    DictModel getDictModel();
}
```

### 项目中的样例

#### 样例 1：ExcelCustomDictService（扫描 Excel 列处理器）

**文件位置：** `mldong-framework/mldong-base/src/main/java/com/mldong/excel/ExcelCustomDictService.java`

```java
@Component
@RequiredArgsConstructor
public class ExcelCustomDictService implements CustomDictService {
    private final List<IExcelColumnHandler> excelColumnHandlerList;
    DictModel dictModel = null;

    @Override
    public DictModel getDictModel() {
        if(dictModel!=null) return dictModel;
        dictModel = new DictModel();
        dictModel.setName("ExcelCustomDictService|Excel自定义列处理类");
        dictModel.setDictKey("excel_column_handler");
        dictModel.setItems(new ArrayList<>());
        
        // 扫描所有 IExcelColumnHandler 实现类
        excelColumnHandlerList.sort(Comparator.comparingInt(IExcelColumnHandler::getOrder));
        excelColumnHandlerList.forEach(item->{
            DictItemModel dictItem = new DictItemModel();
            dictItem.setName(item.getMessage());
            dictItem.setDictItemKey(item.getClass().getSimpleName());
            dictItem.setDictItemValue(StrUtil.lowerFirst(item.getClass().getSimpleName()));
            dictModel.getItems().add(dictItem);
        });
        return dictModel;
    }

    @Override
    public DictModel getByDictKey(Map<String, Object> args) {
        if ("excel_column_handler".equalsIgnoreCase(Convert.toStr(args.get("dictType")))){
            return getDictModel();
        }
        return null;
    }
}
```

**使用场景：** 为 Excel 列处理器提供下拉选项

#### 样例 2：AssignmentHandlerScanner（扫描工作流参与者处理器）

**文件位置：** `mldong-core/mldong-wf-core/src/main/java/com/mldong/modules/wf/flow/handlers/AssignmentHandlerScanner.java`

```java
@Component
public class AssignmentHandlerScanner implements ResourceLoaderAware, CustomDictService {
	private List<AssignmentHandler> assignmentHandlerList = new ArrayList<>();
	
	@PostConstruct
	private void init() {
		doScan(); // 扫描所有 AssignmentHandler 实现类
	}
	
	private void doScan() {
		// 扫描指定包下的所有类
		String packageSearchPath = ResourcePatternResolver.CLASSPATH_ALL_URL_PREFIX
				.concat(ClassUtils.convertClassNameToResourcePath(FULLTEXT_SACN_PACKAGE_PATH))
				.concat("/**/*.class");
		
		// 过滤出实现 AssignmentHandler 接口的类
		// 添加到 assignmentHandlerList
	}
	
	@Override
	public DictModel getDictModel() {
		DictModel dictModel = new DictModel();
		dictModel.setName("AssignmentHandlerScanner|工作流参与者处理类");
		dictModel.setDictKey("wf_assignment_handler");
		List<DictItemModel> items = new ArrayList<>();
		dictModel.setItems(items);
		
		assignmentHandlerList.forEach(item->{
			DictItemModel dictItem = new DictItemModel();
			dictItem.setName(item.getMessage());
			dictItem.setDictItemKey(item.getClass().getSimpleName());
			dictItem.setDictItemValue(item.getClass().getSimpleName());
			items.add(dictItem);
		});
		return dictModel;
	}

	@Override
	public DictModel getByDictKey(Map<String, Object> args) {
		if ("wf_assignment_handler".equalsIgnoreCase(Convert.toStr(args.get("dictType")))){
			return getDictModel();
		}
		return null;
	}
}
```

**使用场景：** 为工作流节点配置参与者处理器

#### 样例 3：PreProcessCustomService（流程前置拦截器）

**文件位置：** `mldong-core/mldong-wf-core/src/main/java/com/mldong/modules/wf/flow/interceptors/PreProcessCustomService.java`

```java
@Component
@RequiredArgsConstructor
public class PreProcessCustomService implements CustomDictService {
    private DictModel dictModel;
    private final FlowInterceptorScanner flowInterceptorScanner;
    
    @Override
    public DictModel getDictModel() {
        if(dictModel!=null) return dictModel;
        dictModel = new DictModel();
        dictModel.setName("PreProcessCustomService|流程前置拦截器");
        dictModel.setDictKey("wf_flow_interceptor_pre_process");
        List<DictItemModel> items = new ArrayList<>();
        dictModel.setItems(items);
        
        // 从扫描器获取所有前置拦截器
        List<FlowInterceptor> flowInterceptors = flowInterceptorScanner.getFlowInterceptors();
        flowInterceptors.sort(Comparator.comparingInt(FlowInterceptor::getOrder));
        flowInterceptors.stream()
            .filter(item->item.getClass().getSimpleName().contains("Pre"))
            .forEach(item->{
                DictItemModel dictItem = new DictItemModel();
                dictItem.setName(item.getMessage());
                dictItem.setDictItemKey(item.getClass().getName());
                dictItem.setDictItemValue(item.getClass().getName());
                items.add(dictItem);
            });
        return dictModel;
    }

    @Override
    public DictModel getByDictKey(Map<String, Object> args) {
        if ("wf_flow_interceptor_pre_process".equalsIgnoreCase(Convert.toStr(args.get("dictType")))){
            return getDictModel();
        }
        return null;
	}
}
```

**使用场景：** 为工作流配置前置拦截器

**同类样例：** `PostProcessCustomService`（流程后置拦截器）

---

### 自定义字典服务实现步骤

**用户需求：** "创建一个自定义字典服务，用于获取部门列表"

**执行步骤：**

#### 1. 创建自定义字典服务类

```java
package com.mldong.modules.sys.service;

import cn.hutool.core.convert.Convert;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.mldong.dict.CustomDictService;
import com.mldong.dict.model.DictItemModel;
import com.mldong.dict.model.DictModel;
import com.mldong.modules.sys.entity.Dept;
import com.mldong.modules.sys.mapper.DeptMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 部门字典服务
 * @author mldong
 */
@Component
@RequiredArgsConstructor
public class DeptCustomDictService implements CustomDictService {
    private final DeptMapper deptMapper;
    private DictModel dictModel;

    @Override
    public DictModel getDictModel() {
        if(dictModel!=null) return dictModel;
        
        dictModel = new DictModel();
        dictModel.setName("DeptCustomDictService|部门列表");
        dictModel.setDictKey("dept_list");
        List<DictItemModel> items = new ArrayList<>();
        dictModel.setItems(items);
        
        // 查询所有启用的部门
        List<Dept> deptList = deptMapper.selectList(
            Wrappers.lambdaQuery(Dept.class)
                .eq(Dept::getEnabled, 1)
                .orderByAsc(Dept::getSort)
        );
        
        deptList.forEach(dept -> {
            DictItemModel dictItem = new DictItemModel();
            dictItem.setName(dept.getName());
            dictItem.setDictItemKey(dept.getId().toString());
            dictItem.setDictItemValue(dept.getId().toString());
            items.add(dictItem);
        });
        
        return dictModel;
    }

    @Override
    public DictModel getByDictKey(Map<String, Object> args) {
        if ("dept_list".equalsIgnoreCase(Convert.toStr(args.get("dictType")))){
            return getDictModel();
        }
        return null;
    }
}
```

**关键点：**
- 添加 `@Component` 注解，让 Spring 自动扫描
- 实现 `CustomDictService` 接口
- `getDictModel()` 方法中构建字典模型
- `getByDictKey()` 方法根据 dictType 返回对应字典
- 使用缓存避免重复查询（`if(dictModel!=null) return dictModel;`）

#### 2. 前端使用

前端使用统一的 `ApiDict` 组件：

**表格列回显：**
```javascript
{
  field: 'deptId',
  title: '部门',
  minWidth: 120,
  cellRender: {
    name: 'ApiDict',
    props: {
      code: 'dept_list',  // 自定义字典服务的 dictKey
    },
  },
}
```

**表单选择：**
```javascript
{
  fieldName: 'deptId',
  label: '部门',
  component: 'ApiDict',
  componentProps: {
    placeholder: '请选择部门',
    allowClear: true,
    code: 'dept_list',  // 自定义字典服务的 dictKey
  },
  formItemClass: 'md:col-span-12 sm:col-span-1',
  rules: 'selectRequired',
}
```

**说明：** 自定义字典服务会自动被 `DictController.customDictList()` 接口扫描并返回。

---

## 三种方式对比总结

| 维度 | 枚举类字典 | 动态数据字典 | 自定义字典服务 |
|------|-----------|-------------|---------------|
| **数据存储** | 代码中 | 数据库表 | 动态获取 |
| **后台管理** | ❌ 不支持 | ✅ 支持 | ✅ 支持 |
| **修改方式** | 修改代码重新部署 | 后台界面操作 | 修改代码重新部署 |
| **适用场景** | 固定的业务状态 | 需要灵活配置的字典 | 动态扫描/外部系统 |
| **性能** | 最高（编译期确定） | 高（有缓存） | 中（取决于实现） |
| **维护成本** | 低 | 中 | 高 |
| **扩展性** | 低 | 高 | 最高 |

### 选择建议

1. **枚举类字典** - 优先选择，适用于：
   - 值固定不变（如：状态、类型、级别）
   - 不需要后台管理
   - 需要类型安全

2. **动态数据字典** - 适用于：
   - 需要后台管理界面
   - 值可能频繁变化
   - 业务人员需要自行配置

3. **自定义字典服务** - 适用于：
   - 需要动态扫描实现类
   - 需要查询外部系统
   - 需要组合多个数据源
   - 需要复杂的业务逻辑

---

## 字典表 Excel 导入导出实现（方式2扩展）

### 1. Param 添加 EasyPoi 注解

```java
@Getter
@Setter
@TableName("sys_dict")
@ApiModel(value = "DictParam对象", description = "字典")
@ExcelTarget("DictParam")
public class DictParam implements Serializable {
    
    @ApiModelProperty(value = "字典名称", required = true)
    @NotBlank(message = "字典名称不能为空")
    @Excel(name = "字典名称")
    private String name;

    @ApiModelProperty(value = "唯一编码", required = true)
    @NotBlank(message = "唯一编码不能为空")
    @Excel(name = "唯一编码")
    private String code;

    @ApiModelProperty(value = "数据类型(1:字符串；2：整型)")
    @Excel(name = "数据类型", dict = "sys_dict_data_type")
    private Integer dataType;

    @ApiModelProperty(value = "分组编码", required = true)
    @NotBlank(message = "分组编码不能为空")
    @Excel(name = "分组编码", dict = "sys_dict_group_code")
    private String groupCode;

    @ApiModelProperty(value = "是否启用")
    @Excel(name = "是否启用", dict = "yes_no")
    private Integer enabled;
    
    // 字典项列表（嵌套导出）
    @ExcelCollection(name = "字典项")
    private List<DictItemParam> dictItemList;
}
```

### 2. Service 实现导入导出

```java
@Service
@RequiredArgsConstructor
public class DictServiceImpl extends ServiceImpl<DictMapper, Dict> 
    implements DictService, IMyExcelExportServer<DictParam, DictPageParam> {
    
    private final DictItemService dictItemService;
    
    @Override
    public void importTo(InputStream inputStream) {
        // 使用 PoiUtil 导入 Excel
        List<DictParam> list = PoiUtil.importExcel(inputStream, DictParam.class, 2);
        list.forEach(dictParam -> {
            try {
                save(dictParam);  // 新增
            } catch (ServiceException e) {
                // 已存在则更新
                Dict dict = baseMapper.selectOne(
                    Wrappers.lambdaQuery(Dict.class).eq(Dict::getCode, dictParam.getCode())
                );
                dictParam.setId(dict.getId());
                update(dictParam);
            }
        });
    }
    
    @Override
    public List<DictParam> selectListForExcelExport(DictPageParam pageParam, int pageNum) {
        // 分页查询数据
        pageParam.setPageNum(pageNum);
        pageParam.setPageSize(1000);
        CommonPage<DictVO> commonPage = page(pageParam);
        
        List<DictParam> dictParamList = new ArrayList<>();
        commonPage.getRows().forEach(row -> {
            DictParam dictParam = BeanUtil.toBean(row, DictParam.class);
            // 关联查询字典项
            dictParam.setDictItemList(
                BeanUtil.copyToList(
                    dictItemService.getDictItemListByDictId(row.getId()), 
                    DictItemParam.class
                )
            );
            dictParamList.add(dictParam);
        });
        return dictParamList;
    }
}
```

### 3. Controller 添加导入导出接口

```java
@RestController
@Api(tags = "字典管理")
@RequiredArgsConstructor
public class DictController {
    private final DictService dictService;
    
    // 生成导出下载链接
    @PostMapping("/sys/dict/generateExportUrl")
    @ApiOperation(value = "构造字典导出下载链接")
    @SaCheckPermission(value = {"sys:dict:generateExportUrl","sys:dict:export"}, mode = SaMode.OR)
    public CommonResult<Dict> generateExportUrl() {
        QueryParamHolder.me().set("excelPojoClass", DictParam.class);
        return CommonResult.data(LowCodeServiceUtil.generateExportUrl("sys", "dict"));
    }
    
    // 导入字典数据
    @PostMapping("/sys/dict/importTo")
    @ApiOperation(value = "导入字典数据")
    @SaCheckPermission("sys:dict:importTo")
    public CommonResult<?> importTo(MultipartFile file) throws IOException {
        dictService.importTo(file.getInputStream());
        return CommonResult.ok();
    }
    
    // 清空字典缓存
    @PostMapping("/sys/dict/clearCache")
    @ApiOperation(value = "清空字典缓存")
    @SaCheckPermission("sys:dict:clearCache")
    public CommonResult<?> clearCache() {
        dictService.clearCache();
        return CommonResult.ok();
    }
}
```

---

## 检查清单

### 枚举类字典检查清单

创建枚举类时，逐项检查：

- [ ] 文件位置：`mldong-core/mldong-{module}-core/src/main/java/com/mldong/modules/{module}/enums/`
- [ ] 实现 `CodedEnum` 接口（`CodedEnum<Integer>` 或 `CodedEnum<String>`）
- [ ] 添加 `@DictEnum` 注解
- [ ] `@DictEnum` 的 `key` 格式为 `{表全名}_{字段名}`
- [ ] 使用 `message` 字段（非 `label`）
- [ ] 添加 `@JsonCreator` 注解
- [ ] 添加 `@JsonValue` 注解
- [ ] 提供 `forValue()` 静态方法
- [ ] 枚举值使用大写下划线命名（如 `MALE`、`FEMALE`）
- [ ] 构造函数为包级私有（不加 public）
- [ ] `getCode()` 方法添加 `@Override`
- [ ] 添加 `getMessage()` 方法并添加 `@Override`
- [ ] 类注释包含字段注释、作者、日期
- [ ] **数据类型正确**：`CodedEnum<Integer>` 对应 `dataType=2`，`CodedEnum<String>` 对应 `dataType=1`

### 动态数据字典检查清单

- [ ] 使用 `sys_dict` 和 `sys_dict_item` 表（不要自建表）
- [ ] **data_type 与业务表字段类型一致**：
  - 业务表字段是 `varchar/char` → `data_type = 1`（字符串）
  - 业务表字段是 `int/tinyint/bigint` → `data_type = 2`（整型）
- [ ] 执行 SQL 插入到数据库
- [ ] `dict.code` 唯一，前端通过此编码获取字典
- [ ] 通过 `/sys/dict/index` 后台管理界面维护
- [ ] Param 上添加 `@Excel` 注解支持导入导出
- [ ] 实现 `IMyExcelExportServer` 接口（如需复杂导出）

### 自定义字典服务检查清单

- [ ] 实现 `CustomDictService` 接口
- [ ] 添加 `@Component` 注解
- [ ] 实现 `getDictModel()` 方法
- [ ] 实现 `getByDictKey()` 方法
- [ ] 使用缓存避免重复查询
- [ ] `dictModel.setName()` 格式：`类名|说明`
- [ ] `dictModel.setDictKey()` 设置唯一键

---

## 常见枚举类型

### 系统通用枚举

系统已提供的通用枚举，无需重复创建：

```java
// 是否删除
public enum YesNoEnum implements CodedEnum {
    NO(1, "否"),
    YES(2, "是"),
    ;
    // ...
}

// 管理员类型
public enum AdminTypeEnum implements CodedEnum {
    SUPER_ADMIN(1, "超级管理员"),
    COMMON_ADMIN(2, "普通管理员"),
    ;
    // ...
}
```

### 业务枚举

根据业务需求创建的枚举：

| 枚举类 | 说明 | 示例值 |
|--------|------|--------|
| `StudentGenderEnum` | 学生性别 | 1:男, 2:女 |
| `StudentStatusEnum` | 学生状态 | 1:在读, 2:毕业, 3:休学, 4:退学 |
| `OrderStatusEnum` | 订单状态 | 1:待支付, 2:已支付, 3:已发货 |
| `PayMethodEnum` | 支付方式 | 1:微信, 2:支付宝, 3:银行卡 |
| `PriorityEnum` | 优先级 | 1:低, 2:中, 3:高, 4:紧急 |

---

## 总结

数据字典的核心价值：

### 静态枚举字典
1. **类型安全** - 编译期检查，避免魔术数字
2. **统一管理** - 集中管理所有固定选项值
3. **前后端一致** - 通过 `@DictEnum` 注解统一字典键
4. **自动序列化** - Jackson 自动转换枚举为数字
5. **反向解析** - `forValue()` 方法支持从数字解析枚举

### 动态数据字典
1. **灵活配置** - 无需修改代码即可调整选项
2. **后台管理** - 提供字典管理界面
3. **缓存优化** - 使用 DictCache 提升性能
4. **嵌套导出** - 支持主从表 Excel 导入导出
5. **值转换** - `toLabel()` 和 `toValue()` 方法

### 自定义字典服务
1. **动态扫描** - 自动扫描实现类（如：ExcelCustomDictService）
2. **灵活扩展** - 支持任意数据源
3. **业务逻辑** - 支持复杂的业务处理
4. **自动注册** - Spring 自动扫描 `@Component` 注解
5. **统一接口** - 通过 `enumDictList` 接口统一获取

**关键原则**：
- 固定选项值使用枚举，动态选项值使用数据字典表，动态扫描使用自定义服务
- 枚举必须实现 `CodedEnum` 接口
- 动态字典使用 `doc/sql/mldong-plus1.0.sql` 中的标准表
- 自定义字典服务必须实现 `CustomDictService` 接口
- 字典导入使用 `PoiUtil.importExcel()` 方法
- 字典导出实现 `IMyExcelExportServer` 接口
