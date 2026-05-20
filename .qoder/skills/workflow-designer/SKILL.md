---
name: workflow-designer
description: 生成可直接导入 mldong 流程设计器的完整 JSON 定义文件。根据业务场景生成包含节点、边、参与者配置、拦截器、决策表达式的流程定义。当用户提到生成流程定义、创建工作流JSON、设计审批流程、流程设计器导入文件时使用。
version: ['boot2', 'boot3']
platform: ['qoder', 'cursor', 'trae', 'copilot', 'windsurf']
module: ['wf']
company: ['public', 'private']
jdk: ['8', '17']
priority: medium
---

# 工作流设计器 JSON 生成

## 工作流程

1. **分析用户需求** - 理解业务流程（审批、会签、条件分支等）
2. **参考样例库** - 查看 `samples/` 目录中的样例，选择最接近的流程结构
3. **修改节点配置** - 替换节点名称、参与者、条件表达式
4. **输出完整 JSON** - 生成可直接导入的流程定义文件

## 样例库

**位置：** `.qoder/skills/workflow-designer/samples/`

本技能提供 4 个完整样例，可直接导入流程设计器：

| 样例 | 流程名称 | 关键特性 |
|------|---------|----------|
| `01-simple-approval.json` | 简单审批流 | 基础结构，OperatorAssignmentHandler |
| `02-condition-branch.json` | 条件分支流 | DecisionNode + SpEL表达式 |
| `03-countersign.json` | 会签审批流 | performType=ALL |
| `04-reimbursement.json` | 报销审批流程 | TaskRoleAssigneeHandler + 条件决策 + 数据持久化 |

**生成新流程时，优先参考这些样例的坐标布局和配置方式。**

## 流程定义 JSON 格式

### 顶层结构

```json
{
  "nodes": [],                    // 节点数组
  "edges": [],                    // 边数组
  "name": "",                     // 流程唯一编码（英文+下划线）
  "displayName": "",              // 流程显示名称
  "type": "snaker:process",       // 流程类型
  "expireTime": "",               // 过期时间（常量或变量）
  "instanceUrl": "SchemaWfForm",      // 表单路由标识（元数据表单/自定义表单）
  "instanceNoClass": "",          // 流程实例流水号生成类
  "preInterceptors": "",          // 流程前置拦截器
  "postInterceptors": "",         // 流程后置拦截器
  "relTableName": "",             // 关联业务表名
  "enableFieldPerm": 1,           // 是否启用字段权限（1=启用，0=禁用）
  "selectUserOnInitiate": 1,      // 发起时是否选择用户（1=是，0=否）
  "selectUserApi": "/sys/user/select"  // 选人接口（POST请求，返回label/value格式）
}
```

**`selectUserOnInitiate` 和 `selectUserApi` 配套使用：**

用于在发起流程时选择**下一个节点的处理人**（通常是申请节点后的第一个审批节点）。

- **`selectUserOnInitiate`**：控制发起时是否显示选人控件
  - `1` - 显示选人控件，发起人可以选择下一个节点的审批人
  - `0` - 不显示，由系统自动分配（通过 AssignmentHandler 等）

- **`selectUserApi`**：指定选人接口的地址
  - 仅支持 POST 请求
  - 与通用下拉接口规范一致
  - 默认值为 `/sys/user/select`
  - 返回格式：`[{label: "用户名", value: "用户ID"}]`
  - **非必填**，如果不填则使用默认值 `/sys/user/select`

**使用场景：**
```json
// 场景1：发起人可以指定审批人（如选择谁来审批自己的申请）
{
  "selectUserOnInitiate": 1,
  "selectUserApi": "/sys/user/select"  // 使用默认选人接口
}

// 场景2：系统自动分配审批人（通过 AssignmentHandler）
{
  "selectUserOnInitiate": 0
  // selectUserApi 可以不填
}
```

**`instanceUrl` 表单路由标识说明：**

用于指定流程绑定的表单类型，支持两种方式：

**方式1：元数据表单（推荐）**
```json
{
  "instanceUrl": "SchemaWfForm"
}
```
- **说明**：使用在线开发模块的元数据表单
- **要求**：流程名称（`name` 字段）必须与“在线开发 -> 数据模型”中的表名称（唯一编码）保持一致
- **前端表现**：流程设计器中为下拉框选择，选择 `SchemaWfForm` 即可
- **适用场景**：绝大多数业务表单，通过元数据配置生成

**方式2：自定义 Vue 表单**
```json
{
  "instanceUrl": "LeaveWfForm"
}
```
- **说明**：使用自定义开发的 Vue 组件表单
- **要求**：
  - `instanceUrl` 对应组件的 `name` 属性（PascalCase）
  - 前端工程中必须存在对应的 `.vue` 文件
  - 文件位置：`mldong-vben5/apps/web-antd/src/views/wf/process-define/wf-form/`
  - 例如：`instanceUrl: "LeaveWfForm"` 对应组件 `name: 'LeaveWfForm'`
- **组件规范**：
  ```vue
  <script setup lang="ts">
  defineOptions({
    name: 'LeaveWfForm',        // 组件名称（PascalCase），与 instanceUrl 一致
    title: '请假表单',           // 表单标题（显示在流程设计器下拉框中）
  });
  defineProps({
    processDefine: { type: Object, default: () => {} },     // 流程定义
    processInstance: { type: Object, default: () => {} },   // 流程实例
    processTask: { type: Object, default: () => {} },       // 当前任务
    view: { type: Boolean, default: false },                // 是否查看模式
  });
  // ... 表单配置
  </script>
  ```
- **前端表现**：流程设计器中为下拉框选择，显示 `title` 值（如"请假表单"）
- **适用场景**：复杂业务逻辑、特殊交互需求的表单
- **参考示例**：`mldong-vben5/apps/web-antd/src/views/wf/process-define/wf-form/leave-wf-form.vue`

**注意事项：**
- 使用元数据表单时，流程 `name` 必须与数据模型表名一致，否则无法正确加载表单
- 前端会根据 `instanceUrl` 动态加载对应的表单组件

### 节点类型

| 类型 | type 值 | 说明 |
|------|---------|------|
| 开始节点 | `snaker:start` | 流程起点 |
| 任务节点 | `snaker:task` | 审批/处理任务 |
| 决策节点 | `snaker:decision` | 条件分支 |
| 结束节点 | `snaker:end` | 流程终点 |

### 节点连通性约束（必须遵守）

生成流程时必须严格遵循以下边的连通性规则：

| 节点类型 | 输入边（作为 target） | 输出边（作为 source） | 说明 |
|---------|---------------------|---------------------|------|
| 开始节点 (`snaker:start`) | **不允许** | **有且仅有一条** | 流程唯一入口，不能有边指向它 |
| 任务节点 (`snaker:task`) | 一条或多条 | 一条或多条 | 可以有汇聚和分支 |
| 决策节点 (`snaker:decision`) | 一条或多条 | **至少两条** | 分支节点，出口路由由 `expr` 或自定义决策类决定 |
| 结束节点 (`snaker:end`) | 一条或多条 | **不允许** | 流程终点，不能有边离开它 |

**验证清单（生成后必须逐条检查）：**
- [ ] 开始节点：`edges` 中不存在 `targetNodeId == 开始节点ID` 的边
- [ ] 开始节点：`edges` 中 `sourceNodeId == 开始节点ID` 的边有且仅有一条
- [ ] 结束节点：`edges` 中不存在 `sourceNodeId == 结束节点ID` 的边
- [ ] 结束节点：`edges` 中 `targetNodeId == 结束节点ID` 的边至少有一条
- [ ] 决策节点：`edges` 中 `sourceNodeId == 决策节点ID` 的边至少有两张。每条要么配 `expr`，要么决策节点配置了自定义决策类（`decisionHandler`）

### 开始节点示例

```json
{
  "id": "start",
  "type": "snaker:start",
  "x": 340,
  "y": 160,
  "properties": {
    "width": "120",
    "height": "80"
  },
  "text": {
    "x": 340,
    "y": 200,
    "value": "开始"
  }
}
```

### 任务节点示例（完整版）

```json
{
  "id": "dept_approve",
  "type": "snaker:task",
  "x": 740,
  "y": 160,
  "properties": {
    "assignee": "",                          // 参与人ID（多个用逗号）
    "assignmentHandler": "",                 // 参与者处理类（全路径）
    "taskType": "Major",                     // 任务类型（Major=主办，Assist=协办）
    "performType": "ANY",                    // 参与类型（ANY=普通，ALL=会签）
    "autoExecute": "N",                      // 自动执行（Y/N）
    "width": 120,
    "height": 80,
    "field": {},                             // 字段权限配置
    "candidateUsers": "",                    // 候选用户
    "candidateGroups": "",                   // 候选组
    "candidateHandler": "",                  // 候选人处理类
    "countersignType": "",                   // 会签类型
    "countersignCompletionCondition": "",    // 会签完成条件
    "reminderTime": "",                      // 提醒时间
    "reminderRepeat": "",                    // 重复提醒间隔
    "expireTime": "",                        // 期待任务完成时间变量
    "callback": "",                          // 自动执行回调类
    "form": "",                              // 表单标识
    "preInterceptors": "",                   // 节点前置拦截器
    "postInterceptors": "",                  // 节点后置拦截器
    "actionBtns": [                          // 操作按钮
      "AGREE",                               // 同意
      "REJECT",                              // 拒绝
      "ROLLBACK",                            // 驳回
      "ROLLBACK_TO_OPERATOR",                // 驳回到发起人
      "JUMP"                                 // 跳转
    ]
  },
  "text": {
    "x": 740,
    "y": 160,
    "value": "部门领导审批"
  }
}
```

### 决策节点示例

```json
{
  "id": "decision_1",
  "type": "snaker:decision",
  "x": 740,
  "y": 340,
  "properties": {
    "width": "120",
    "height": "80"
  }
}
```

### 结束节点示例

```json
{
  "id": "end",
  "type": "snaker:end",
  "x": 1080,
  "y": 160,
  "properties": {
    "width": "120",
    "height": "80"
  },
  "text": {
    "x": 1080,
    "y": 196,
    "value": "结束"
  }
}
```

### 边（Transition）示例

```json
{
  "id": "edge_uuid",
  "type": "snaker:transition",
  "properties": {
    "expr": "#f_day<3"  // 决策边的条件表达式（SpEL）
  },
  "sourceNodeId": "decision_1",
  "targetNodeId": "end",
  "startPoint": {"x": 764, "y": 339},
  "endPoint": {"x": 1080, "y": 178},
  "text": {
    "x": 922,
    "y": 339,
    "value": "请假天数小于3"
  },
  "pointsList": [
    {"x": 764, "y": 339},
    {"x": 1080, "y": 339},
    {"x": 1080, "y": 178}
  ]
}
```

## 决策表达式语法

**使用 SpEL（Spring Expression Language）：**

```
#f_fieldName 运算符 值
```

**常用表达式：**

| 表达式 | 说明 |
|--------|------|
| `#f_day<3` | 天数小于3 |
| `#f_day>=3` | 天数大于等于3 |
| `#f_amount>100000` | 金额大于10万 |
| `#f_type=='URGENT'` | 类型为紧急 |
| `#f_status==1` | 状态等于1 |

## 参与者配置（重点！）

### 优先使用已有的 7 个 AssignmentHandler

**核心原则：尽可能使用系统已有的处理类，不要硬编码用户ID！**

| 处理类 | getMessage() | 使用场景 | 示例 |
|--------|-------------|---------|------|
| `OperatorAssignmentHandler` | 流程发起人 | 发起人节点（第一个任务节点） | 填写申请、发起审批 |
| `ApplicantDeptLeaderAssignmentHandler` | 发起人所属部门经理 | 需要根据**发起人**的部门找经理 | 部门经理审批（审批发起人的申请） |
| `ApplicantDeptMainLeaderAssignmentHandler` | 发起人所属部门主管 | 需要根据**发起人**的部门找主管 | 部门主管审批（审批发起人的申请） |
| `DeptLeaderAssignmentHandler` | 当前用户所属部门经理 | 需要根据**当前审批人**的部门找经理 | 多级审批中，每级都需要当前人的经理审批 |
| `DeptMainLeaderAssignmentHandler` | 当前用户所属部门主管 | 需要根据**当前审批人**的部门找主管 | 多级审批中，每级都需要当前人的主管审批 |
| `FormFieldAssigneeHandler` | 根据表单字段值分配参与者 | 表单中有“指定审批人”字段 | 申请人可以选择审批人 |
| `TaskRoleAssigneeHandler` | 根据任务节点编码关联角色 | 节点名称=角色编码，动态获取该角色下的用户 | 财务审批、人事审批（按角色分配） |

### 使用场景判断规则

**场景1：发起人节点**
```json
{
  "assignmentHandler": "com.mldong.modules.wf.flow.handlers.OperatorAssignmentHandler"
}
```

**场晦2：部门审批（审批发起人的申请）**
```json
{
  "assignmentHandler": "com.mldong.modules.wf.flow.handlers.ApplicantDeptLeaderAssignmentHandler"
}
```

**场晦3：多级审批（需要当前审批人的领导）**
```json
{
  "assignmentHandler": "com.mldong.modules.wf.flow.handlers.DeptLeaderAssignmentHandler"
}
```

**场晦4：按角色分配（财务、人事等）**
```json
{
  "assignmentHandler": "com.mldong.modules.wf.flow.handlers.TaskRoleAssigneeHandler"
}
```
> 注意：节点名称必须等于角色编码（如节点ID为 `finance_approve`，则需要有 `finance_approve` 角色）

**场晦5：表单指定审批人**
```json
{
  "assignmentHandler": "com.mldong.modules.wf.flow.handlers.FormFieldAssigneeHandler"
}
```
> 注意：表单字段名需要与节点名称一致（如节点ID为 `approval`，表单需要有 `approval` 字段）

### 何时使用固定用户ID？

**只有以下情况才使用固定ID：**
- 测试环境临时配置
- 特定人员固定审批（如公司老板，不随部门变化）

```json
{
  "assignee": "1714545752097366017"
}
```

**错误做法：**
```json
{
  "assignee": "1714545752097366017"  // ❌ 不要硬编码部门领导ID
}
```

**正确做法：**
```json
{
  "assignmentHandler": "com.mldong.modules.wf.flow.handlers.ApplicantDeptLeaderAssignmentHandler"  // ✅ 动态获取
}
```

## 字段权限配置

**field 对象中的权限值：**
- `1` - 只读
- `2` - 可编辑
- `3` - 隐藏

```json
{
  "field": {
    "PERMISSION_f_reasonType": 2,    // 可编辑
    "PERMISSION_f_startTime": 2,     // 可编辑
    "PERMISSION_f_attachment": 3     // 隐藏
  }
}
```

## 常用流程模板

### 模板1：简单审批流

```
开始 → 任务（审批） → 结束
```

### 模板2：条件分支流

```
开始 → 任务 → 决策 → (条件1) → 任务A → 结束
                        → (条件2) → 任务B → 结束
```

### 模板3：会签审批流

```
开始 → 任务1（部门审批） → 任务2（会签） → 结束
                         ↑ 多用户同时审批，全部同意才通过
```

### 模板4：完整请假流程（参考样例）

见用户提供的样例 JSON，包含：
- 发起人申请
- 部门领导审批
- 条件决策（天数<3 直接结束，>=3 需要公司领导审批）
- 流程结束并持久化

## 坐标布局建议

### 节点坐标规则

**简单规则：**
- 从左到右排列，X 轴递增
- 同级节点保持相同 Y 坐标
- 决策节点放在下方（Y 轴增加）
- 节点间距 150-200px

**示例坐标：**
```
开始: x=340, y=160
任务1: x=506, y=160
任务2: x=740, y=160
决策: x=740, y=340
任务3: x=900, y=480
结束: x=1080, y=160
```

### ⚠️ 文本坐标验证清单（必须严格遵守）

生成 JSON 后，**必须验证**以下坐标规则，否则导入流程设计器后文本会错位：

**节点文本坐标：**
- [ ] 节点的 `text.x` == 节点的 `x`
- [ ] 节点的 `text.y` == 节点的 `y`

**边的文本坐标：**
- [ ] 边的 `text.x` = (startPoint.x + endPoint.x) / 2
- [ ] 边的 `text.y` = (startPoint.y + endPoint.y) / 2

**示例：**
```json
// 节点：text 坐标与节点坐标一致
{
  "id": "apply",
  "x": 506,
  "y": 160,
  "text": {
    "x": 506,    // ✅ 必须等于节点 x
    "y": 160     // ✅ 必须等于节点 y
  }
}

// 边：text 坐标为起点和终点的中点
{
  "id": "edge-1",
  "sourceNodeId": "start",
  "targetNodeId": "apply",
  "startPoint": { "x": 380, "y": 160 },
  "endPoint": { "x": 456, "y": 160 },
  "text": {
    "x": 418,    // ✅ (380 + 456) / 2 = 418
    "y": 160     // ✅ (160 + 160) / 2 = 160
  }
}
```

## 生成规则

1. ✅ **必须包含的字段**：id, type, x, y, properties, text
2. ✅ **节点 ID** - 使用有意义的英文（如 `dept_approve`、`boss_approve`）
3. ✅ **边 ID** - 使用 UUID（可以用 `uuid-1`、`uuid-2` 占位）
4. ✅ **坐标简化** - 可以简化 `pointsList`，前端会自动调整
5. ✅ **拦截器** - 如需持久化，配置 `postInterceptors`
6. ✅ **参与者** - 明确指定 `assignee` 或 `assignmentHandler`
7. ✅ **决策路由** - 决策节点出口有两种路由方式：① 每条出边配 `expr` 表达式（SpEL）；② 决策节点配置 `decisionHandler` 自定义决策类（此时各出口可不配 `expr`，由类返回目标节点名）
8. ✅ **节点连通性** - 开始节点无输入边、仅一条输出边；结束节点无输出边、至少一条输入边；决策节点至少两条输出边（路由方式见规则7）

## 输出格式

生成时直接输出完整 JSON，格式：

````markdown
以下是可以直接导入流程设计器的 JSON 定义：

```json
{
  "nodes": [...],
  "edges": [...],
  ...
}
```

**配置说明：**
- 流程名称：xxx
- 节点数量：x 个
- 包含决策：是/否
- 持久化配置：已配置/未配置
````

## 相关文档

- [工作流扩展开发规范](../../rules/workflow-rules.md) - 规则会在编辑 mldong-wf-core 模块代码时自动触发
- [版本差异规则](../../rules/version-diff.md)
- [工作流扩展技能](../workflow-extension/SKILL.md) - 创建 Handler/Interceptor 扩展类
- [工作流数据持久化技能](../workflow-persist/SKILL.md) - 配置流程数据入库
