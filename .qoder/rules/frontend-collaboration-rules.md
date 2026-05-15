---
trigger: always_on
---
# 前后端协作规范

> 本文档定义 mldong 后端项目与 mldong-vben5 前端项目的协作规范
> 前端工程：`../mldong-vben5`（相对于后端项目根目录）
> 前端技术栈：Vue 3.5.13 + Vite 6.3.5 + TypeScript 5.8.3 + Ant Design Vue 4.2.6 + Vben5

## 📋 核心原则

### 职责分离
- **后端职责**：提供 API 接口、业务逻辑、数据访问
- **前端职责**：页面展示、用户交互、组件实现
- **协作边界**：通过 API 接口和低代码元数据对接

### 前后端对齐
- API 路径格式一致
- 权限标识格式一致
- 数据格式统一
- 低代码元数据消费方式统一

---

## 🌐 API 接口协作规范

### 1. 接口路径规范

**格式**：`/{module}/{entity}/{action}`

| 操作 | 后端路径 | 前端路径 | 示例 |
|------|---------|---------|------|
| 分页查询 | `@PostMapping("/{module}/{entity}/page")` | `'/ {module}/{entity}/page'` | `/sys/role/page` |
| 列表查询 | `@PostMapping("/{module}/{entity}/list")` | `'/ {module}/{entity}/list'` | `/sys/dept/list` |
| 树形查询 | `@PostMapping("/{module}/{entity}/tree")` | `'/ {module}/{entity}/tree'` | `/sys/dept/tree` |
| 新增 | `@PostMapping("/{module}/{entity}/save")` | `'/ {module}/{entity}/save'` | `/sys/role/save` |
| 修改 | `@PostMapping("/{module}/{entity}/update")` | `'/ {module}/{entity}/update'` | `/sys/role/update` |
| 删除 | `@PostMapping("/{module}/{entity}/remove")` | `'/ {module}/{entity}/remove'` | `/sys/role/remove` |
| 详情 | `@PostMapping("/{module}/{entity}/detail")` | `'/ {module}/{entity}/detail'` | `/sys/role/detail` |

### 2. 请求方式

**统一使用 POST 请求**：
- ✅ 后端：所有接口使用 `@PostMapping`
- ✅ 前端：所有接口使用 `requestClient.post()`
- ❌ 禁止使用 GET、DELETE、PUT 等其他方法

### 3. 参数传递

**后端**：
```java
@PostMapping("/sys/role/page")
public CommonResult<CommonPage<RoleVO>> page(@RequestBody RolePageParam param) {
    // ...
}
```

**前端**：
```typescript
/**
 * 分页查询角色列表
 * @param data
 */
export async function sysRolePage(data: any) {
  return requestClient.post<any>('/sys/role/page', data);
}
```

**关键规则**：
- ✅ 前端参数统一使用 `data: any`
- ✅ 后端使用 `@RequestBody` 接收
- ✅ 列表查询前端使用 `post<any>`，其他使用 `post`
- ✅ 前端函数之间无空行（紧凑风格）

### 4. 函数命名规范

**前端命名**：`{module}{Entity}{Action}`

| 操作 | 命名规则 | 示例 |
|------|---------|------|
| 分页查询 | `{module}{Entity}Page` | `sysRolePage`、`sysUserPage` |
| 列表查询 | `{module}{Entity}List` | `sysDeptList`、`sysMenuList` |
| 树形查询 | `{module}{Entity}Tree` | `sysDeptTree`、`sysMenuTree` |
| 新增 | `{module}{Entity}Save` | `sysRoleSave`、`sysUserSave` |
| 修改 | `{module}{Entity}Update` | `sysRoleUpdate`、`sysUserUpdate` |
| 删除 | `{module}{Entity}Remove` | `sysRoleRemove`、`sysUserRemove` |
| 详情 | `{module}{Entity}Detail` | `sysRoleDetail`、`sysUserDetail` |

**特殊操作**（无模块前缀，驼峰命名）：
```typescript
export async function grantDataScope(data: any) {}
export async function resetPassword(data: any) {}
export async function batchImport(data: any) {}
```

### 5. 返回值格式

**后端统一返回**：
```java
// 成功-无数据
return CommonResult.ok();

// 成功-带数据
return CommonResult.data(userService.findById(param.getId()));
return CommonResult.data(userService.page(param));
return CommonResult.data(deptService.tree(param));  // 树形数据

// 失败
return CommonResult.fail("操作失败");
```

**前端接收**：
```typescript
// 列表查询（有泛型）
export async function sysRolePage(data: any) {
  return requestClient.post<any>('/sys/role/page', data);
}

// 树形查询（返回数组）
export async function sysDeptTree(data: any) {
  return requestClient.post<any>('/sys/dept/tree', data);
}

// 其他操作（无泛型）
export async function sysRoleSave(data: any) {
  return requestClient.post('/sys/role/save', data);
}
```

---

## 🌳 树型模块特殊规范

### 1. 适用场景

以下模块通常需要树型接口：
- ✅ **菜单管理**（Menu）- 树形菜单结构
- ✅ **部门管理**（Dept）- 树形组织结构
- ✅ **字典类型**（DictType）- 分类层级
- ✅ **其他树形数据** - 任何需要层级展示的数据

### 2. 接口规范

**树型模块标准接口（7个）**：
```
POST /{module}/{entity}/save      - 新增
POST /{module}/{entity}/update    - 修改
POST /{module}/{entity}/remove    - 删除
POST /{module}/{entity}/detail    - 详情
POST /{module}/{entity}/page      - 分页查询
POST /{module}/{entity}/list      - 列表查询（不分页）
POST /{module}/{entity}/tree      - 树形查询
```

### 3. `list` 接口规范

**后端实现**：
```java
@PostMapping("/sys/dept/list")
@ApiOperation(value = "查询部门列表")
@SaCheckPermission("sys:dept:list")
public CommonResult<List<Dept>> list(@RequestBody DeptPageParam param) {
    if(StrUtil.isEmpty(param.getOrderBy())){
        param.setOrderBy("sort asc");  // 默认按排序字段
    }
    return CommonResult.data(deptService.list(param.buildQueryWrapper()));
}
```

**前端实现**：
```typescript
export async function sysDeptList(data: any) {
  return requestClient.post<any>('/sys/dept/list', data);
}
```

**用途**：
- 下拉选择器数据源（ApiSelect）
- 树形组件数据源（未构建树）
- 导出全部数据

### 4. `tree` 接口规范

**后端实现**：
```java
@PostMapping("/sys/dept/tree")
@ApiOperation(value = "查询部门树")
@SaCheckPermission("sys:dept:tree")
public CommonResult<List<DeptVO>> tree(@RequestBody DeptPageParam param) {
    return CommonResult.data(deptService.tree(param));
}
```

**前端实现**：
```typescript
export async function sysDeptTree(data: any) {
  return requestClient.post<any>('/sys/dept/tree', data);
}
```

**用途**：
- 树形组件展示（Tree）
- 级联选择器（Cascader）
- 组织结构展示

### 5. 树形 VO 结构

```java
public class DeptVO extends Dept {
    /**
     * 子节点列表
     */
    private List<DeptVO> children;
}
```

**Service 层构建树**：
```java
public List<DeptVO> tree(DeptPageParam param) {
    // 1. 查询列表
    List<DeptVO> list = baseMapper.selectList(param.buildQueryWrapper());
    
    // 2. 构建树形结构
    return buildTree(list, 0L);  // 0 为根节点 parentId
}

private List<DeptVO> buildTree(List<DeptVO> list, Long parentId) {
    List<DeptVO> tree = new ArrayList<>();
    for (DeptVO node : list) {
        if (parentId.equals(node.getParentId())) {
            node.setChildren(buildTree(list, node.getId()));
            tree.add(node);
        }
    }
    return tree;
}
```

---

## 🔐 权限标识协作规范

### 1. 权限标识格式

**格式**：`{module}:{entityPath}:{action}`

| 元素 | 说明 | 示例 |
|------|------|------|
| module | 模块名 | `sys`、`biz`、`dev` |
| entityPath | 实体路径（小写驼峰） | `user`、`role`、`dept` |
| action | 操作类型 | `save`、`update`、`remove`、`page`、`detail` |

### 2. 后端使用

```java
@PostMapping("/sys/role/save")
@SaCheckPermission("sys:role:save")
public CommonResult<?> save(@RequestBody RoleParam param) {
    // ...
}
```

### 3. 前端使用

```vue
<template>
  <TableAction
    :actions="[
      {
        label: '新增',
        type: 'primary',
        icon: 'ant-design:plus-outlined',
        auth: ['admin', 'sys:role:save'],  // 权限标识
        onClick: handleAdd,
      },
      {
        label: '删除',
        type: 'link',
        size: 'small',
        danger: true,
        icon: 'ant-design:delete-outlined',
        auth: ['admin', 'sys:role:remove'],
        onClick: () => handleDelete(row),
      },
    ]"
  />
</template>
```

**关键规则**：
- ✅ 前后端权限标识完全一致
- ✅ 前端 `auth` 数组可包含多个权限（如 `['admin', 'sys:role:save']`）
- ✅ `admin` 表示超级管理员跳过权限验证

---

## 📊 低代码元数据协作规范

### 1. 元数据表结构

后端 `dev/schema` 和 `dev/schema_field` 表存储元数据，前端消费生成 `schemas/index.ts`。

### 2. 字段推断规则

后端 `SchemaFieldInferUtil` 根据字段名、数据类型自动推断前端组件配置：

| 字段特征 | 推断组件 | 配置说明 |
|---------|---------|---------|
| 包含 `_id` 结尾 | `ApiSelect` | 关联表下拉选择 |
| 包含 `status`、`type` | `ApiDict` | 字典选择 |
| 包含 `yes_no` | `ApiDict` | 布尔字典 |
| 包含 `date`、`time` | `DatePicker` | 日期选择器 |
| 包含 `image`、`img` | `Upload` | 图片上传 |
| 包含 `file` | `Upload` | 文件上传 |

### 3. 前端 Schemas 结构

```typescript
// schemas/index.ts
export const {entity}Schemas = {
  // 表格列配置
  columns: [
    {
      field: 'fieldName',
      title: '字段标题',
      // ... 其他配置
    }
  ],
  
  // 搜索表单配置
  searchSchemas: [
    {
      field: 'fieldName',
      component: 'Input',
      // ... 其他配置
    }
  ],
  
  // 表单配置
  formSchemas: [
    {
      field: 'fieldName',
      component: 'Input',
      componentProps: {
        placeholder: '请输入'
      },
      // ... 其他配置
    }
  ]
}
```

### 4. 组件类型映射

| 后端 dataType | 前端 component | 说明 |
|--------------|---------------|------|
| VARCHAR、TEXT | `Input` | 文本输入 |
| INT、BIGINT | `InputNumber` | 数字输入 |
| DECIMAL | `InputNumber` | 金额输入 |
| DATE、DATETIME | `DatePicker` | 日期选择 |
| TINYINT(1) | `Switch` 或 `ApiDict` | 布尔/字典 |
| 关联 ID | `ApiSelect` | 下拉选择 |

---

## 🎨 前端组件使用规范（后端需知）

### 1. 弹窗和抽屉

**后端生成的代码应支持**：
- 前端使用 `useVbenModal()` 弹窗
- 前端使用 `useVbenDrawer()` 抽屉
- 通过 `modalApi.getData()` 传递数据
- 通过 `modalApi.setState({ loading: true })` 控制加载状态

### 2. 表格操作

**后端生成的 API 应支持**：
- 前端使用 `<TableAction>` 组件
- `auth` 数组配置权限
- `onClick` 调用后端 API
- 支持 `dropdownActions` 下拉菜单

### 3. 表单组件

**后端元数据应支持前端组件**：
- `Input` - 文本输入
- `InputNumber` - 数字输入
- `Select` / `ApiSelect` - 下拉选择
- `DatePicker` - 日期选择
- `Switch` - 开关
- `ApiDict` - 字典选择
- `Upload` - 文件上传
- `Textarea` - 多行文本

---

## 📁 文件组织结构

### 后端（本项目）

```
mldong-admin/
├── src/main/java/com/mldong/modules/{module}/controller/
│   └── {Entity}Controller.java          # 控制器

mldong-core/mldong-{module}-core/
├── src/main/java/com/mldong/modules/{module}/
│   ├── dto/
│   │   ├── {Entity}Param.java           # 增删改参数
│   │   └── {Entity}PageParam.java       # 分页查询参数
│   ├── entity/
│   │   └── {Entity}.java                # 实体类
│   ├── mapper/
│   │   └── {Entity}Mapper.java          # Mapper 接口
│   ├── service/
│   │   ├── {Entity}Service.java         # Service 接口
│   │   └── impl/{Entity}ServiceImpl.java # Service 实现
│   └── vo/
│       └── {Entity}VO.java              # 视图对象
```

### 前端（mldong-vben5）

```
src/
├── api/
│   ├── sys/              # 系统模块
│   │   ├── user.ts
│   │   ├── role.ts
│   │   └── menu.ts
│   └── biz/              # 业务模块
│       └── order.ts
├── views/
│   ├── sys/
│   │   └── role/
│   │       ├── index.vue          # 列表页
│   │       ├── form.vue           # 表单页
│   │       └── schemas/
│   │           └── index.ts       # 元数据配置
│   └── biz/
│       └── order/
│           └── ...
```

---

## 🔗 前后端对应关系速查表

| 后端 | 前端 | 说明 |
|------|------|------|
| `@PostMapping("/{module}/{entity}/page")` | `requestClient.post<any>('/ {module}/{entity}/page', data)` | 分页查询 |
| `@SaCheckPermission("sys:role:save")` | `auth: ['admin', 'sys:role:save']` | 权限控制 |
| `CommonResult.data()` | `requestClient.post<any>()` | 数据返回 |
| `CommonPage<VO>` | 分页数据结构 | 分页格式 |
| `dev/schema` 元数据 | `schemas/index.ts` | 低代码配置 |
| `{Entity}Param` | `data: any` | 参数传递 |
| `{Entity}VO` | 表格/表单数据 | 视图对象 |

---

## ✅ 后端生成代码检查清单

生成后端代码时，确保：

### API 接口
- [ ] 所有接口使用 `@PostMapping`
- [ ] 路径格式：`/{module}/{entity}/{action}`
- [ ] 添加 `@SaCheckPermission` 权限注解
- [ ] 权限标识格式：`{module}:{entityPath}:{action}`
- [ ] 使用 `CommonResult<?>` 封装返回值

### DTO/VO
- [ ] Param 不包含系统字段（createTime、createUser 等）
- [ ] PageParam 继承 `PageParam<Entity>`
- [ ] VO 继承 Entity
- [ ] 使用分组校验（`Groups.Save.class`、`Groups.Update.class`）

### 低代码元数据
- [ ] 字段推断包含 `storageType`、`targetTable`、`foreignKey`
- [ ] 组件类型映射正确（Input、Select、DatePicker 等）
- [ ] 字典配置正确（`ApiDict` 组件）
- [ ] 关联查询配置正确（`ApiSelect` 组件）

---

## 📝 使用场景

### 场景 1：生成完整 CRUD

1. **后端生成**：Entity、Param、VO、Mapper、Service、Controller
2. **前端生成**：index.vue、form.vue、schemas/index.ts、api/{module}/{entity}.ts
3. **对接验证**：
   - API 路径一致
   - 权限标识一致
   - 数据格式匹配

### 场景 2：优化低代码元数据

1. **后端推断**：使用 `SchemaFieldInferUtil` 推断字段配置
2. **前端消费**：生成 `schemas/index.ts`
3. **验证**：组件类型、字典配置、关联查询正确

### 场景 3：权限配置

1. **后端配置**：`@SaCheckPermission("sys:role:save")`
2. **前端配置**：`auth: ['admin', 'sys:role:save']`
3. **验证**：前后端权限标识完全一致

---

## 💡 注意事项

1. **禁止混用 HTTP 方法**：前后端统一使用 POST
2. **禁止权限标识不一致**：前后端必须完全匹配
3. **禁止返回格式不统一**：后端必须使用 `CommonResult` 封装
4. **禁止元数据不完整**：必须包含 storageType、targetTable 等关联配置
5. **保持职责分离**：后端不修改前端代码，前端不修改后端代码

---

## 🔗 相关文档

- **前端工程**：`../mldong-vben5`（相对路径）
- **前端 API 规范**：`../mldong-vben5/.qoder/rules/api-standards.md`
- **前端组件规范**：`../mldong-vben5/.qoder/rules/component-usage.md`
- **后端 Controller 规范**：`.qoder/rules/controller-rules.md`
- **后端 DTO/VO 规范**：`.qoder/rules/dto-vo-rules.md`
