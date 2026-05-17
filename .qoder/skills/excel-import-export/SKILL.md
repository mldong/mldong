---
name: excel-import-export
description: 生成基于 EasyPoi 的 Excel 导入导出代码，包括注解配置、Controller接口、Service实现、自定义列处理器。在需要为业务模块添加导入导出功能时使用。
version: ['boot2', 'boot3']
platform: ['qoder', 'cursor', 'trae', 'copilot', 'windsurf']
module: ['sys', 'biz']
company: ['public', 'private']
jdk: ['8', '17']
priority: medium
---

# mldong Excel 导入导出技能

## 适用场景
- 需要为业务**模块**添加 Excel 导出功能
- 需要为业务**模块**添加 Excel 导入功能
- 需要自定义导出列和格式
- 需要处理导入数据校验和批量保存
- 需要主从表嵌套导入导出（如字典+字典项）
- 需要通过低代码接口实现通用导入导出

## ⚠️ 用语规范

**推荐问法**：
- ✅ "为 Student **模块**添加 Excel 导入导出功能"
- ✅ "为学生管理**模块**添加 Excel 导入导出功能"
- ✅ "为 biz_student **表**添加 Excel 导入导出功能"

**不推荐问法**：
- ❌ "为 Student **实体**添加 Excel 导入导出功能" ← 会误解为修改 Entity 类
- ❌ "给 Student **类**加 Excel 导出" ← 会误解为修改 Entity 类

## ⚠️ 核心规范（必读）

### 1. 实体类保护原则
- ❌ **绝对不能在 Entity 实体类上手动添加 @Excel 注解**
- ✅ Excel 注解只能加在 **Param 类** 或独立的 **XxxExcel 类** 上
- 📌 Entity 由 CodeGenerator 自动生成，手动修改会在重新生成时丢失

### 2. 导入导出功能差异
| 功能 | 是否需要手写代码 | 说明 |
|------|----------------|------|
| **导入** | ✅ 必须手写 | 需定义 Param + Controller.importTo + Service.importTo |
| **导出 - 方式1** | ❌ 零代码 | 前端配置 excelColumns，框架自动处理 |
| **导出 - 方式2** | ✅ 少量代码 | 只需 generateExportUrl + Service 实现接口 |

### 3. 类选择原则
- **导入导出字段相似** → 复用同一个 Param 类
- **导入导出字段差异大** → 新建独立的 `XxxExcel` 类
- `excelPojoClass` 必须与 `selectListForExcelExport` 返回类型**一致**

### 4. 方法命名规范
| 功能 | 方法名 | 参数 | 返回值 |
|------|--------|------|--------|
| Excel 导入 | `importTo` | `InputStream` | `void` |
| Excel 导出 | `selectListForExcelExport` | `PageParam, int` | `List<Param/Excel>` |
| 生成导出链接 | `generateExportUrl` | 无 | `CommonResult<Dict>` |

## Excel 扩展体系

框架提供了完整的 Excel 扩展机制，支持自定义列处理器：

```
IExcelColumnHandler (接口)
  ├── DefaultExcelColumnHandler (默认处理器，Order=0)
  ├── ApiDictExcelColumnHandler (字典处理器，Order=10)
  ├── DateExcelColumnHandler (日期处理器，Order=15)
  └── RelIdExcelColumnHandler (关联ID处理器，Order=20)

DefaultExcelDictHandler (字典处理适配器)
  └── 调用 IExcelColumnHandler 进行列值转换（支持缓存）

ExcelCustomDictService (自定义字典服务)
  └── 将所有 IExcelColumnHandler 注册为字典供前端选择
```

## 两种导入导出实现方式

### 方式 1：完全通用导出（零代码）⭐

**适用场景**：
- 单表数据导出（80% 的场景）
- 需要快速实现导出功能
- 导出列需要前端灵活配置

**实现方式**：
- ✅ **无需编写任何代码**
- ✅ 前端通过 `excelColumns` 动态配置导出列
- ✅ 框架已有 `generateExportUrl` 和 `export` 接口
- ✅ 使用 **VO 对象** 导出

**工作流程**：
```
1. 前端配置 excelColumns
   ↓
2. 调用 POST /{module}/{table}/generateExportUrl（框架已有）
   ↓
3. 访问导出 URL（框架自动处理）
   ↓
4. 反射调用 service.page() 获取 VO 数据
   ↓
5. 根据 excelColumns 配置转换数据
   ↓
6. 导出 Excel
```

**优点**：
- ✅ 零代码实现
- ✅ 支持自定义列处理器
- ✅ 前端灵活配置

---

### 方式 2：基于 Param/Excel 类导出（少量代码）

**适用场景**：
- 需要固定导出格式
- 需要自定义导出查询逻辑
- 导入导出字段相似或不同

**实现方式**：
- ✅ 在 **Param** 或 **XxxExcel** 类上添加 `@Excel` 注解
- ✅ Service 实现 `IMyExcelExportServer<Param/Excel, PageParam>` 接口
- ✅ Controller 只需添加 `generateExportUrl` 接口
- ❌ **不需要**写 `/export` 接口（框架自动处理）

**工作流程**：
```
1. 在 Param 或 XxxExcel 上添加 @Excel 注解
   ↓
2. Service 实现 IMyExcelExportServer 接口
   → 实现 selectListForExcelExport() 方法
   → 返回 List<Param/Excel>（与 excelPojoClass 一致）
   ↓
3. Controller 添加 generateExportUrl 接口
   → 设置 QueryParamHolder.me().set("excelPojoClass", XxxExcel.class)
   → 调用 LowCodeServiceUtil.generateExportUrl()
   ↓
4. 前端调用 generateExportUrl 获取导出链接
   ↓
5. 前端访问导出 URL
   ↓
6. LowCodeController.export()
   → 判断 Service 是否实现 IMyExcelExportServer
   → 是：调用 service.selectListForExcelExport()
   → 根据 Param/Excel 上的 @Excel 注解导出
```

**类选择策略**：

**场景 A：导入导出字段相似 → 复用 Param**
```java
// Param 类同时用于导入和导出
@Getter
@Setter
@ExcelTarget("StudentParam")
public class StudentParam implements Serializable {
    @Excel(name = "姓名", width = 20)
    private String name;
    
    @Excel(name = "学号", width = 20)
    private String studentNo;
}
```

**场景 B：导入导出字段差异大 → 新建 XxxExcel**
```java
// 导入用 StudentParam（带必填校验）
@Getter
@Setter
public class StudentParam implements Serializable {
    @NotBlank(message = "姓名不能为空")
    private String name;
}

// 导出用 StudentExcel（带更多展示字段）
@Getter
@Setter
@ExcelTarget("StudentExcel")
public class StudentExcel implements Serializable {
    @Excel(name = "姓名", width = 20)
    private String name;
    
    @Excel(name = "班级名称", width = 20)  // 关联表字段
    private String className;
    
    @Excel(name = "状态", width = 15, dict = "biz_student_status")
    private Integer status;
}
```

## 技术栈
- **EasyPoi 4.2.0** - Excel 处理框架
- **文件存储** - x-file-storage-spring 2.1.0

---

## 核心组件说明

### 1. IExcelColumnHandler 接口

自定义列处理器的核心接口：

```java
public interface IExcelColumnHandler {
    /**
     * 处理调整 excelExportEntity 配置
     * 主要作用：将 MyExcelExportEntity 转换为 JSON 存入 dict 字段
     */
    default void handle(MyExcelExportEntity excelExportEntity) {
        excelExportEntity.setDict(JSONUtil.toJsonStr(excelExportEntity));
    }

    /**
     * 导出时专用：值 → 显示名称
     * @param excelExportEntity 字典配置项，包含 componentProps 等参数
     * @param value 数据值
     * @return 显示名称
     */
    String toName(MyExcelExportEntity excelExportEntity, Object value);

    /**
     * 导入时专用：显示名称 → 值
     * @param excelExportEntity 字典配置项
     * @param value 显示名称
     * @return 数据值
     */
    String toValue(MyExcelExportEntity excelExportEntity, Object value);

    /**
     * 获取处理器显示名称（用于前端字典展示）
     */
    default String getMessage() {
        return this.getClass().getSimpleName();
    }

    /**
     * 获取处理器排序（越小越优先）
     */
    default int getOrder() {
        return Integer.MIN_VALUE;
    }

    /**
     * 获取组件属性（处理 ApiSelect 等请求参数）
     */
    default Dict getComponentProps(MyExcelExportEntity excelExportEntity) {
        Dict dict = excelExportEntity.getComponentProps();
        String paramsJson = dict.getStr("params");
        if (JSONUtil.isTypeJSON(paramsJson)) {
            Dict params = JSONUtil.toBean(paramsJson, Dict.class);
            params.forEach((key, value) -> {
                if (!dict.containsKey(key)) {
                    dict.put(key, value);
                }
            });
        }
        return dict;
    }

    /**
     * 是否做缓存（默认开启，同一导出任务中缓存 1 分钟）
     */
    default boolean cache() {
        return true;
    }
}
```

### 2. 系统内置的列处理器

| 处理器 | 说明 | Order | 缓存 | 使用场景 |
|--------|------|-------|------|---------|
| **DefaultExcelColumnHandler** | 默认处理器 | 0 | ❌ | 不做任何转换，直接返回值 |
| **ApiDictExcelColumnHandler** | 字典处理器 | 10 | ✅ | 字典值 ↔ 标签转换 |
| **DateExcelColumnHandler** | 日期处理器 | 15 | ❌ | 日期格式化导出 |
| **RelIdExcelColumnHandler** | 关联ID处理器 | 20 | ✅ | 关联表 ID → 名称转换 |

### 3. MyExcelExportEntity 实体

扩展 EasyPoi 的 `ExcelExportEntity`：

```java
@Data
public class MyExcelExportEntity extends ExcelExportEntity {
    // 组件名称（如：ApiSelect, Input, DatePicker）
    private String component;
    
    // 处理类型（对应 IExcelColumnHandler 的 Bean 名称，首字母小写）
    private String handlerType;
    
    // 处理参数（传递给处理器的配置）
    private Dict componentProps = Dict.create();
}
```

### 4. 通用导出工作流程

```
1. 前端请求 /{module}/{table}/generateExportUrl
   ↓
2. LowCodeController.defaultGenerateExportUrl()
   ↓
3. LowCodeServiceUtil.generateExportUrl()
   - 生成 token 存入 Redis（3分钟有效）
   - 返回导出 URL: /{module}/{table}/export?token=xxx
   ↓
4. 前端访问导出 URL
   ↓
5. LowCodeController.export()
   ↓
6. LowCodeServiceUtil.export()
   - 从 Redis 获取 QueryParamHolder（包含 excelColumns 配置）
   - 判断 Service 是否实现 IMyExcelExportServer
     - 是：调用 service.selectListForExcelExport()
     - 否：反射调用 service.page() 方法
   ↓
7. PoiUtil.exportExcelBigWithStream()
   - 遍历 excelColumns，调用 IExcelColumnHandler.handle()
   - 设置 DictHandler 为 DefaultExcelDictHandler
   - 流式写入 Excel（支持大数据量）
```

---

## 导入功能实现（必须手写）

### 步骤 1：在 Param 上添加 EasyPoi 注解

```java
@Getter
@Setter
@ExcelTarget("StudentParam")
public class StudentParam implements Serializable {
    
    @ApiModelProperty("姓名")
    @Excel(name = "姓名", width = 20)
    private String name;
    
    @ApiModelProperty("学号")
    @Excel(name = "学号", width = 20)
    private String studentNo;
    
    @ApiModelProperty("状态(1:启用,2:禁用)")
    @Excel(name = "状态", width = 15, dict = "biz_student_status")
    private Integer status;
}
```

### 步骤 2：Controller 添加 importTo 接口

**接口路径格式**：`POST /{module}/{entityPath}/importTo`

```java
@PostMapping("/biz/student/importTo")
@ApiOperation(value = "导入学生数据")
@SaCheckPermission("biz:student:importTo")
public CommonResult<?> importTo(@RequestParam("file") MultipartFile file) throws IOException {
    studentService.importTo(file.getInputStream());
    return CommonResult.ok();
}
```

### 步骤 3：Service 实现 importTo 方法

```java
@Service
public class StudentServiceImpl extends ServiceImpl<StudentMapper, Student> 
    implements StudentService {
    
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void importTo(InputStream inputStream) {
        // 使用 PoiUtil 导入 Excel
        List<StudentParam> list = PoiUtil.importExcel(inputStream, StudentParam.class, 1);
        
        list.forEach(param -> {
            // 数据校验
            if (param.getName() == null || param.getName().trim().isEmpty()) {
                throw new ServiceException("姓名不能为空");
            }
            
            // 保存数据
            Student student = new Student();
            BeanUtil.copyProperties(param, student);
            save(student);
        });
    }
}
```

### 步骤 4：添加权限配置

在权限管理中添加：
```
biz:student:importTo    # 导入权限
```

---

## 导出功能实现

### 方式 1：完全通用导出（零代码）

#### 步骤 1：无需编写任何代码

框架已提供通用接口（LowCodeController）：

```java
// 获取导出下载链接
POST /{module}/{tableName}/generateExportUrl

// 导出数据（自动调用）
GET /{module}/{tableName}/export?token=xxx
```

#### 步骤 2：前端配置导出列

前端通过 schema 配置导出列：

```javascript
{
  excelColumns: [
    {
      name: '姓名',
      key: 'name',
      width: 20
    },
    {
      name: '状态',
      key: 'status',
      width: 15,
      handlerType: 'apiDictExcelColumnHandler',  // 使用字典处理器
      componentProps: {
        code: 'biz_student_status'
      }
    }
  ]
}
```

#### 步骤 3：添加权限配置

```
{module}:{tableName}:export          # 导出权限
{module}:{tableName}:generateExportUrl  # 生成导出链接权限
```

---

### 方式 2：基于 Param/Excel 类导出（少量代码）

#### 步骤 1：在 Param 或 XxxExcel 上添加 EasyPoi 注解

**场景 A：复用 Param（导入导出字段相似）**

```java
@Getter
@Setter
@ExcelTarget("StudentParam")
public class StudentParam implements Serializable {
    
    @ApiModelProperty("姓名")
    @Excel(name = "姓名", width = 20)
    private String name;
    
    @ApiModelProperty("学号")
    @Excel(name = "学号", width = 20)
    private String studentNo;
}
```

**场景 B：新建 XxxExcel（导入导出字段差异大）**

```java
@Getter
@Setter
@ExcelTarget("StudentExcel")
public class StudentExcel implements Serializable {
    
    @ApiModelProperty("姓名")
    @Excel(name = "姓名", width = 20)
    private String name;
    
    @ApiModelProperty("班级名称")
    @Excel(name = "班级名称", width = 20)
    private String className;
    
    @ApiModelProperty("状态(1:启用,2:禁用)")
    @Excel(name = "状态", width = 15, dict = "biz_student_status")
    private Integer status;
    
    @ApiModelProperty("创建时间")
    @Excel(name = "创建时间", width = 25)
    private Date createTime;
}
```

#### 步骤 2：Service 实现 IMyExcelExportServer 接口

```java
@Service
public class StudentServiceImpl extends ServiceImpl<StudentMapper, Student> 
    implements StudentService, IMyExcelExportServer<StudentExcel, StudentPageParam> {
    
    // 导入方法（如果需要）
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void importTo(InputStream inputStream) {
        List<StudentParam> list = PoiUtil.importExcel(inputStream, StudentParam.class, 1);
        list.forEach(param -> {
            Student student = new Student();
            BeanUtil.copyProperties(param, student);
            save(student);
        });
    }
    
    // 导出方法
    @Override
    public List<StudentExcel> selectListForExcelExport(StudentPageParam pageParam, int pageNum) {
        // 分页查询数据
        pageParam.setPageNum(pageNum);
        pageParam.setPageSize(1000);
        CommonPage<StudentVO> commonPage = page(pageParam);
        
        // 转换为 StudentExcel
        return commonPage.getRows().stream()
            .map(vo -> BeanUtil.toBean(vo, StudentExcel.class))
            .collect(Collectors.toList());
    }
}
```

**⚠️ 重要约束**：
- `selectListForExcelExport` 的返回类型必须与 `excelPojoClass` **完全一致**
- 本例中：`excelPojoClass = StudentExcel.class`，返回类型 = `List<StudentExcel>`

#### 步骤 3：Controller 只需添加 generateExportUrl 接口

**接口路径格式**：`POST /{module}/{entityPath}/generateExportUrl`

```java
@RestController
@Api(tags = "学生管理")
@RequiredArgsConstructor
public class StudentController {
    private final StudentService studentService;
    
    // 只需一个接口：生成导出下载链接
    @PostMapping("/biz/student/generateExportUrl")
    @ApiOperation(value = "构造导出下载链接")
    @SaCheckPermission(value = {"biz:student:generateExportUrl","biz:student:export"}, mode = SaMode.OR)
    public CommonResult<Dict> generateExportUrl() {
        // 设置 excelPojoClass（必须与 Service 返回类型一致）
        QueryParamHolder.me().set("excelPojoClass", StudentExcel.class);
        return CommonResult.data(LowCodeServiceUtil.generateExportUrl("biz", "student"));
    }
    
    // 导入接口（如果需要）
    @PostMapping("/biz/student/importTo")
    @ApiOperation(value = "导入数据")
    @SaCheckPermission("biz:student:importTo")
    public CommonResult<?> importTo(@RequestParam("file") MultipartFile file) throws IOException {
        studentService.importTo(file.getInputStream());
        return CommonResult.ok();
    }
}
```

**⚠️ 关键说明**：
- ✅ **不需要**写 `/biz/student/export` 接口
- ✅ 框架自动处理导出逻辑
- ✅ 只需提供 `generateExportUrl` 接口设置 `excelPojoClass`

#### 步骤 4：添加权限配置

```
biz:student:export          # 导出权限
biz:student:generateExportUrl  # 生成导出链接权限
biz:student:importTo        # 导入权限（如果需要）
```

---

## 自定义列处理器（核心扩展点）

### 使用场景

当内置的字典转换、日期格式化无法满足需求时，可以自定义列处理器：

- 关联表名称转换（如：部门ID → 部门名称）
- 复杂业务逻辑转换
- 特殊格式化处理

### 实现步骤

#### 步骤 1：创建自定义处理器类

**示例 1：日期格式化处理器**

```java
package com.mldong.modules.sys.excel;

import cn.hutool.core.date.DateUtil;
import cn.hutool.core.lang.Dict;
import com.mldong.excel.IExcelColumnHandler;
import com.mldong.excel.MyExcelExportEntity;
import org.springframework.stereotype.Component;

import java.util.Date;

/**
 * 日期转换处理器
 * @author mldong
 */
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

    @Override
    public boolean cache() {
        return false;  // 日期不缓存
    }
}
```

**示例 2：字典值转换处理器**

```java
package com.mldong.modules.sys.excel;

import cn.hutool.core.lang.Dict;
import com.mldong.base.CommonConstant;
import com.mldong.excel.IExcelColumnHandler;
import com.mldong.excel.MyExcelExportEntity;
import com.mldong.modules.sys.service.DictService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 字典转换处理器
 * @author mldong
 */
@Component
@RequiredArgsConstructor
public class ApiDictExcelColumnHandler implements IExcelColumnHandler {
    
    private final DictService dictService;
    
    @Override
    public String toName(MyExcelExportEntity excelExportEntity, Object value) {
        Dict props = getComponentProps(excelExportEntity);
        String code = props.getStr("code");
        
        // 查询字典列表
        List<Dict> dictList = dictService.getByDictType(code);
        
        // 查找匹配的字典项
        Dict dictObj = dictList.stream()
            .filter(dict -> dict.getStr(CommonConstant.VALUE).equals(value))
            .findFirst()
            .orElse(Dict.create());
        
        return dictObj.getStr(CommonConstant.LABEL);
    }

    @Override
    public String toValue(MyExcelExportEntity excelExportEntity, Object value) {
        Dict props = getComponentProps(excelExportEntity);
        String code = props.getStr("code");
        
        List<Dict> dictList = dictService.getByDictType(code);
        
        Dict dictObj = dictList.stream()
            .filter(dict -> dict.getStr(CommonConstant.LABEL).equals(value))
            .findFirst()
            .orElse(Dict.create());
        
        return dictObj.getStr(CommonConstant.VALUE);
    }

    @Override
    public int getOrder() {
        return 10;
    }

    @Override
    public String getMessage() {
        return "字典处理类";
    }
}
```

**示例 3：关联ID转换处理器**

```java
package com.mldong.modules.sys.excel;

import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.convert.Convert;
import cn.hutool.core.lang.Dict;
import cn.hutool.core.util.StrUtil;
import cn.hutool.extra.spring.SpringUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.service.IService;
import com.mldong.excel.IExcelColumnHandler;
import com.mldong.excel.MyExcelExportEntity;
import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.util.ReflectUtil;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * 关联ID转换处理器
 * 例：部门ID "1,2,3" → 部门名称 "技术部,市场部,销售部"
 * @author mldong
 */
@Component
public class RelIdExcelColumnHandler implements IExcelColumnHandler {
    
    @Override
    public String toName(MyExcelExportEntity excelExportEntity, Object value) {
        Dict props = getComponentProps(excelExportEntity);
        String api = props.getStr("api");
        if (StrUtil.isEmpty(api)) return value.toString();
        
        // 从 API 路径提取服务名
        // 例：/biz/demo/select → demoService
        String[] apiArr = api.split("/");
        if (apiArr.length < 3) return value.toString();
        
        String serviceName = apiArr[2] + "ServiceImpl";
        IService<?> service = SpringUtil.getBean(serviceName);
        
        List<String> valueList = new ArrayList<>();
        String[] valueArr = value.toString().split(",");
        String labelField = props.get("labelKey", "name");
        
        for (String val : valueArr) {
            Object object = service.getById(Convert.toLong(val));
            if (object != null) {
                String v = StrUtil.toString(
                    ReflectUtil.getFieldValue(object, StrUtil.toCamelCase(labelField))
                );
                valueList.add(v);
            }
        }
        
        return CollectionUtil.join(valueList, ",");
    }

    @Override
    public String toValue(MyExcelExportEntity excelExportEntity, Object value) {
        Dict props = getComponentProps(excelExportEntity);
        String api = props.getStr("api");
        if (StrUtil.isEmpty(api)) return value.toString();
        
        String[] apiArr = api.split("/");
        if (apiArr.length < 3) return value.toString();
        
        String serviceName = apiArr[3] + "ServiceImpl";
        IService<?> service = SpringUtil.getBean(serviceName);
        
        List<String> valueList = new ArrayList<>();
        String[] valueArr = value.toString().split(",");
        String valueField = props.get("valueKey", "id");
        String labelField = props.get("labelKey", "name");
        
        for (String val : valueArr) {
            LambdaQueryWrapper<?> wrapper = Wrappers.lambdaQuery();
            wrapper.eq(labelField, val);
            Object object = service.getOne(wrapper);
            
            if (object != null) {
                String v = StrUtil.toString(
                    ReflectUtil.getFieldValue(object, StrUtil.toCamelCase(valueField))
                );
                valueList.add(v);
            }
        }
        
        return CollectionUtil.join(valueList, ",");
    }

    @Override
    public int getOrder() {
        return 20;
    }

    @Override
    public String getMessage() {
        return "关联ID处理类";
    }
}
```

#### 步骤 2：自动注册为字典服务

所有实现 `IExcelColumnHandler` 的类会自动被 `ExcelCustomDictService` 扫描并注册为字典，供前端选择：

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
        
        // 按 Order 排序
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

#### 步骤 3：在导出配置中使用自定义处理器

**低代码方式（通过 excelColumns 配置）**：

```javascript
{
  excelColumns: [
    {
      name: '状态',
      key: 'status',
      handlerType: 'apiDictExcelColumnHandler',
      componentProps: {
        code: 'sys_status'
      }
    },
    {
      name: '创建时间',
      key: 'createTime',
      handlerType: 'dateExcelColumnHandler',
      componentProps: {
        valueFormat: 'yyyy-MM-dd'
      }
    },
    {
      name: '所属部门',
      key: 'deptId',
      handlerType: 'relIdExcelColumnHandler',
      componentProps: {
        api: '/sys/dept/select',
        labelKey: 'name'
      }
    }
  ]
}
```

**Param 注解方式**：

```java
@Getter
@Setter
public class DemoParam implements Serializable {
    
    // 使用日期处理器
    @Excel(name = "创建时间", dict = "{\"handlerType\":\"dateExcelColumnHandler\",\"componentProps\":{\"valueFormat\":\"yyyy-MM-dd\"}}")
    private Date createTime;
    
    // 使用字典处理器
    @Excel(name = "状态", dict = "{\"handlerType\":\"apiDictExcelColumnHandler\",\"componentProps\":{\"code\":\"sys_status\"}}")
    private Integer status;
    
    // 使用关联ID处理器
    @Excel(name = "部门", dict = "{\"handlerType\":\"relIdExcelColumnHandler\",\"componentProps\":{\"api\":\"/sys/dept/select\",\"labelKey\":\"name\"}}")
    private String deptIds;
}
```

---

## 字典表完整参考示例

### 字典导入导出完整实现

#### DictParam（包含嵌套字典项）

```java
@Getter
@Setter
@TableName("sys_dict")
@ExcelTarget("DictParam")
public class DictParam implements Serializable {
    
    @ApiModelProperty(value = "字典ID")
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @NotNull(message = "字典ID不能为空", groups = {Groups.Update.class})
    private Long id;

    @ApiModelProperty(value = "字典名称")
    @NotBlank(message = "字典名称不能为空")
    @Excel(name = "字典名称")
    private String name;

    @ApiModelProperty(value = "唯一编码")
    @NotBlank(message = "唯一编码不能为空")
    @Excel(name = "唯一编码")
    private String code;

    @ApiModelProperty(value = "数据类型(1:字符串；2：整型)")
    @Excel(name = "数据类型", dict = "sys_dict_data_type")
    private Integer dataType;

    @ApiModelProperty(value = "分组编码")
    @NotBlank(message = "分组编码不能为空")
    @Excel(name = "分组编码", dict = "sys_dict_group_code")
    private String groupCode;

    @ApiModelProperty(value = "排序")
    @Excel(name = "排序")
    private Long sort;

    @ApiModelProperty(value = "是否启用")
    @Excel(name = "是否启用", dict = "yes_no")
    private Integer enabled;

    @ApiModelProperty(value = "备注")
    @Excel(name = "备注")
    private String remark;
    
    // 嵌套导出字典项
    @ExcelCollection(name = "字典项")
    private List<DictItemParam> dictItemList;
}
```

#### DictServiceImpl

```java
@Service
@RequiredArgsConstructor
public class DictServiceImpl extends ServiceImpl<DictMapper, Dict> 
    implements DictService, IMyExcelExportServer<DictParam, DictPageParam> {
    
    private final DictItemService dictItemService;
    
    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean save(DictParam param) {
        param.setId(null);
        LowCodeServiceUtil.checkUnique(baseMapper, "code", param.getCode(), null, "唯一编码已存在");
        
        Dict dict = new Dict();
        BeanUtil.copyProperties(param, dict);
        boolean success = super.save(dict);
        
        // 保存字典项
        if (success && CollectionUtil.isNotEmpty(param.getDictItemList())){
            param.getDictItemList().forEach(item -> {
                item.setDictId(dict.getId());
                dictItemService.save(item);
            });
        }
        return success;
    }
    
    @Override
    public void importTo(InputStream inputStream) {
        // 导入 Excel，标题行数为 2（因为嵌套列表有 2 行标题）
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
        // 分页查询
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

---

## @Excel 注解属性

| 属性 | 类型 | 说明 | 示例 |
|------|------|------|------|
| `name` | String | 列名 | `@Excel(name = "用户名")` |
| `width` | double | 列宽 | `@Excel(width = 20)` |
| `orderNum` | String | 列顺序 | `@Excel(orderNum = "1")` |
| `replace` | String[] | 值替换（导出） | `@Excel(replace = {"男_1", "女_2"})` |
| `databaseFormat` | String | 数据库时间格式 | `@Excel(databaseFormat = "yyyy-MM-dd HH:mm:ss")` |
| `format` | String | 导出时间格式 | `@Excel(format = "yyyy-MM-dd")` |
| `type` | int | 字段类型（1:文本,2:图片,3:函数,10:数字） | `@Excel(type = 10)` |
| `suffix` | String | 文字后缀 | `@Excel(suffix = "元")` |
| `isStatistics` | boolean | 是否统计 | `@Excel(isStatistics = true)` |
| `isHyperlink` | boolean | 是否超链接 | `@Excel(isHyperlink = true)` |
| `dict` | String | 字典编码或JSON配置 | `@Excel(dict = "sys_status")` |

---

## 注意事项

### 1. 性能优化

**大数据量导出**：
- 低代码方式：`selectListForExcelExport()` 每页 1000 条
- 自定义方式：分页查询，避免一次性加载

### 2. 导入限制

**文件大小限制**：
```yaml
spring:
  servlet:
    multipart:
      max-file-size: 10MB
      max-request-size: 10MB
```

**数据量限制**：
```java
if (list.size() > 10000) {
    throw new ServiceException("单次导入不能超过10000条");
}
```

### 3. 事务管理

导入操作必须添加事务：
```java
@Override
@Transactional(rollbackFor = Exception.class)
public void importTo(InputStream inputStream) {
    // 导入逻辑
}
```

### 4. 缓存策略

- 字典处理器：开启缓存（同一导出任务中字典只查询一次）
- 日期处理器：关闭缓存（每次格式化可能不同）
- 关联ID处理器：开启缓存（减少数据库查询）

### 5. 低代码导出配置传递

```java
// 方式1：通过 QueryParamHolder 传递
QueryParamHolder.me().set("excelColumns", excelColumns);
QueryParamHolder.me().set("excelPojoClass", UserParam.class);

// 方式2：通过 PageParam 传递
pageParam.setExcelColumns(excelColumns);
pageParam.setExcelPojoClass(UserParam.class);
```

---

## 检查清单

### 低代码方式检查
- [ ] 无需编写 Controller 接口（使用 LowCodeController）
- [ ] 配置 excelColumns（前端或后端）
- [ ] 指定 handlerType 使用自定义处理器
- [ ] 设置 componentProps 传递处理器参数
- [ ] 添加权限配置（export, importTo 等）

### 自定义方式检查
- [ ] 在 Param 上添加 `@Excel` 注解（非 Entity）
- [ ] 设置合理的列宽（`width`）
- [ ] 字典值字段使用 `dict` 属性
- [ ] 敏感字段不添加 `@Excel` 注解
- [ ] Service 实现 `IMyExcelExportServer` 接口
- [ ] 导入方法添加 `@Transactional` 事务注解

### 自定义处理器检查
- [ ] 实现 `IExcelColumnHandler` 接口
- [ ] 添加 `@Component` 注解
- [ ] 实现 `toName()` 和 `toValue()` 方法
- [ ] 设置合理的 `getOrder()` 排序
- [ ] 配置 `cache()` 缓存策略
- [ ] 实现 `getMessage()` 返回显示名称

---

## 总结

Excel 导入导出的核心流程：

### 低代码方式（推荐）
1. **配置导出列** - 通过 excelColumns 配置（前端或后端）
2. **指定处理器** - 使用 handlerType 选择列处理器
3. **自动处理** - LowCodeController 统一处理导入导出
4. **零代码实现** - 无需编写 Controller 接口

### 自定义方式
1. **Param 添加注解** - 使用 `@Excel` 标注需要导出的字段
2. **Service 实现逻辑** - 实现 `IMyExcelExportServer` 接口
3. **Controller 提供接口** - 调用 `LowCodeServiceUtil.generateExportUrl()`
4. **自定义处理器** - 实现 `IExcelColumnHandler` 处理复杂转换

**关键原则**：
- 优先使用低代码方式，快速实现基础功能
- 复杂场景使用自定义方式，灵活控制
- 导出时注意数据量和性能
- 导入时做好数据校验和错误处理
- 敏感字段不要导出
- 导入操作必须添加事务

**扩展能力**：
- 框架已内置 4 种处理器（默认、字典、日期、关联ID）
- 可通过实现 `IExcelColumnHandler` 接口自定义处理器
- 所有处理器自动注册为字典，供前端配置使用
- 支持缓存优化，提升导出性能
- 低代码方式支持动态配置导出列
