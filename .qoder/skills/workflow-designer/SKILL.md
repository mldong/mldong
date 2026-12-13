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

> 2026-12-13 起本分支工作流由 **jeeflow 集成版**（`jeeflow-java 1.8.66`）驱动，内置引擎已归档。
> 流程 JSON 的节点/边结构与导入入口不变；**参与者处理类全类名、任务类型枚举值**以 jeeflow 为准（见下）。

## 工作流程

1. **分析用户需求** - 理解业务流程（审批、会签、条件分支等）
2. **确定表名和字段** - 确认业务表名和数据字段（用于生成流程定义和 Schema）
3. **参考样例库** - 查看 `samples/` 目录中的样例，选择最接近的流程结构
4. **修改节点配置** - 替换节点名称、参与者、条件表达式
5. **输出完整 JSON** - 生成可直接导入的流程定义文件
6. **输出 Schema JSON** - 生成元数据表单的 Schema JSON（供前端使用）

## LogicFlow 数据规范

### TypeScript 接口定义

```typescript
interface GraphData {
  nodes: NodeData[];
  edges: EdgeData[];
  // 流程元数据
  name?: string;           // 流程唯一编码（英文+下划线）
  displayName?: string;   // 流程显示名称
  type?: string;          // 流程类型，默认 snaker:process
  [key: string]: any;
}

interface NodeData {
  id: string;
  type: string;           // 节点类型
  x: number;              // 中心点 X 坐标（必须是 number）
  y: number;              // 中心点 Y 坐标（必须是 number）
  properties?: {
    width?: number;       // 节点宽度（必须是 number）
    height?: number;      // 节点高度（必须是 number）
    [key: string]: any;
  };
  text?: {
    x?: number;           // 文本 X 坐标
    y?: number;           // 文本 Y 坐标
    value: string;        // 文本内容
  };
}

interface EdgeData {
  id: string;
  type: string;
  sourceNodeId: string;   // 源节点 ID
  targetNodeId: string;   // 目标节点 ID
  properties?: Record<string, any>;
  text?: {
    x?: number;
    y?: number;
    value: string;
  };
  startPoint?: { x: number; y: number };
  endPoint?: { x: number; y: number };
  pointsList?: { x: number; y: number }[];
}
```

### 节点类型映射

| 业务节点 | LogicFlow type | 说明 |
|---------|----------------|------|
| 开始节点 | `snaker:start` | CircleNodeModel，流程起点 |
| 结束节点 | `snaker:end` | CircleNodeModel，流程终点 |
| 用户任务 | `snaker:task` | RectResize.model，可缩放节点 |
| 自定义任务 | `snaker:custom` | RectResize.model，可缩放节点 |
| 子流程 | `snaker:subProcess` | RectResize.model，可缩放节点 |
| 条件判断 | `snaker:decision` | DiamondNodeModel，条件分支 |
| 分支 | `snaker:fork` | DiamondNodeModel，并行分支 |
| 合并 | `snaker:join` | DiamondNodeModel，并行合并 |
| 连线 | `snaker:transition` | 边类型，连接节点 |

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
  "instanceNoClass": "",          // 流程实例流水号生成类（引擎仅保留字段，当前版本不消费）
  "preInterceptors": "",          // 流程前置拦截器
  "postInterceptors": "",         // 流程后置拦截器
  "relTableName": "",             // 关联业务表名
  "enableFieldPerm": 1,           // 是否启用字段权限（1=启用，0=禁用）
  "selectUserOnInitiate": 1,      // 发起时是否选择用户（1=是，0=否）
  "selectUserApi": "/sys/user/select"  // 选人接口（POST请求，返回label/value格式）
}
```

**`selectUserOnInitiate` 和 `selectUserApi` 配套使用：**

> 说明：`selectUserOnInitiate` 已由 vben5-jeeflow 发起端消费；`selectUserApi` 在当前薄壳宿主配置中被忽略（以所用前端版本现读为准）。配置不影响流程解析。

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
  - 文件位置：`jeeflow-integrations/mldong-vben5-jeeflow/apps/web-antd/src/views/wf-jeeflow/wf-form/`
  - 例如：`instanceUrl: "LeaveWfForm"` 对应组件 `name: 'LeaveWfForm'`
- **组件规范**：
  ```vue
  <script setup lang="ts">
  defineOptions({
    name: 'LeaveWfForm',        // 组件名称（PascalCase），与 instanceUrl 一致
    title: '请假表单',           // 表单标题（显示在流程设计器下拉框中）
  });
  const props = defineProps({
    defineId: { type: [String, Number], default: '' },      // 流程定义ID
    instanceId: { type: [String, Number], default: '' },    // 流程实例ID
    view: { type: Boolean, default: false },                // 是否查看模式
    task: { type: Object, default: null },                  // 当前任务
  });
  const model = defineModel<Record<string, any>>({ default: () => ({}) });  // v-model 表单数据
  // ... 表单配置（字段名用 f_ 前缀）
  </script>
  ```
- **前端表现**：流程设计器中为下拉框选择，显示 `title` 值（如"请假表单"）
- **适用场景**：复杂业务逻辑、特殊交互需求的表单
- **参考示例**：`jeeflow-integrations/mldong-vben5-jeeflow/apps/web-antd/src/views/wf-jeeflow/wf-form/demo-wf-form.vue`

**注意事项：**
- 使用元数据表单时，流程 `name` 必须与数据模型表名一致，否则无法正确加载表单
- 前端会根据 `instanceUrl` 动态加载对应的表单组件

### 节点类型

| 类型 | type 值 | 说明 |
|------|---------|------|
| 开始节点 | `snaker:start` | CircleNodeModel，流程起点 |
| 结束节点 | `snaker:end` | CircleNodeModel，流程终点 |
| 用户任务 | `snaker:task` | RectResize.model，审批/处理任务 |
| 自定义任务 | `snaker:custom` | RectResize.model，自定义业务逻辑 |
| 子流程 | `snaker:subProcess` | RectResize.model，调用子流程 |
| 条件判断 | `snaker:decision` | DiamondNodeModel，条件分支 |
| 分支 | `snaker:fork` | DiamondNodeModel，并行分支 |
| 合并 | `snaker:join` | DiamondNodeModel，并行合并 |

### 开始节点示例

```json
{
  "id": "start",
  "type": "snaker:start",
  "x": 340,
  "y": 160,
  "properties": {
    "width": 120,
    "height": 80
  },
  "text": {
    "x": 340,
    "y": 160,
    "value": "开始"
  }
}
```

### 任务节点示例（完整版）

```json
{
  "id": "dept_approve",
  "type": "snaker:task",
  "x": 520,
  "y": 160,
  "properties": {
    "assignee": "",                          // 参与人ID（多个用逗号）
    "assignmentHandler": "",                 // 参与者处理类（jeeflow 全类名，见下节）
    "taskType": 0,                           // 任务类型（0=主办；节点上只允许 0，1=协办会在解析期被拒）
    "performType": 0,                        // 参与类型（0=普通参与，1=会签；兼容旧值 "ALL"）
    "autoExecute": "N",                      // 自动执行（Y/N）
    "width": 120,
    "height": 80,
    "field": {},                             // 字段权限配置
    "candidateUsers": "",                    // 候选用户
    "candidateGroups": "",                   // 候选组
    "candidateHandler": "",                 // 候选人处理类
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
    "x": 520,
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
    "width": 120,
    "height": 80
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
    "width": 120,
    "height": 80
  },
  "text": {
    "x": 1080,
    "y": 160,
    "value": "结束"
  }
}
```

### 边（Transition）示例

**简化方案（推荐）：**

可以省略 `startPoint`、`endPoint`、`pointsList`，前端会自动调整连线位置：

```json
{
  "id": "edge_1",
  "type": "snaker:transition",
  "properties": {},
  "sourceNodeId": "start",
  "targetNodeId": "apply"
}

// 带条件表达式的边（需要显示文本）
{
  "id": "edge_2",
  "type": "snaker:transition",
  "properties": {
    "expr": "#f_day<3"
  },
  "sourceNodeId": "decision_1",
  "targetNodeId": "end",
  "text": {
    "x": 970,
    "y": 160,
    "value": "请假天数小于3"
  }
}
```

**⚠️ text 坐标计算规则**
- `text.x` ≈ (源节点 x + 目标节点 x) / 2
- `text.y` ≈ (源节点 y + 目标节点 y) / 2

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

### 优先使用已有的 AssignmentHandler

**核心原则：尽可能使用系统已有的处理类，不要硬编码用户ID！**

jeeflow 内置参与者处理类（设计器下拉字典 `wf_assignment_handler` 由 `HandlerRegistry` 投出，全类名如下）：

| 处理类（`com.mldong.jeeflow.interceptor.impl.` 前缀） | 显示名 | 使用场景 |
|--------|-------------|---------|
| `OperatorAssignmentHandler` | 流程发起人 | 发起人节点（第一个任务节点） |
| `OrgUserAssignmentHandlers$ApplicantDeptLeaderAssignmentHandler` | 发起人所属部门经理 | 根据**发起人**的部门找经理 |
| `OrgUserAssignmentHandlers$ApplicantDeptMainLeaderAssignmentHandler` | 发起人所属部门分管领导 | 根据**发起人**的部门找分管领导 |
| `OrgUserAssignmentHandlers$DeptLeaderAssignmentHandler` | 当前用户所属部门经理 | 多级审批中按**当前审批人**的部门找经理 |
| `OrgUserAssignmentHandlers$DeptMainLeaderAssignmentHandler` | 当前用户所属部门分管领导 | 多级审批中按**当前审批人**的部门找分管领导 |
| `FormFieldAssigneeHandler` | 根据表单字段值分配参与者 | 表单中有“指定审批人”字段 |
| `OrgUserAssignmentHandlers$TaskRoleAssigneeHandler` | 根据任务节点唯一编码关联角色分配参与者 | 节点 id=角色编码 |
| `OrgUserAssignmentHandlers$TaskPostAssigneeHandler` | 根据任务节点唯一编码关联岗位分配参与者 | 节点 id=岗位编码 |
| `FormUserDeptLeaderAssignmentHandler` | 表单指定用户所属部门经理 | HR 代员工提交等 |
| `FormUserDeptMainLeaderAssignmentHandler` | 表单指定用户所属部门分管领导 | 同上 |
| `FormDeptLeaderAssignmentHandler` | 表单指定部门负责人 | 表单里选部门 |
| `FormDeptMainLeaderAssignmentHandler` | 表单指定部门分管领导 | 表单里选部门 |
| `FormPostAssignmentHandler` | 表单指定岗位分配参与者 | 表单里选岗位 |

候选人处理类（字典 `wf_candidate_handler`）：`GlobalCandidateHandler`（指定用户和角色）、`PostCandidateHandler`（指定岗位）、`DeptLeaderCandidateHandler` / `DeptMainLeaderCandidateHandler`（指定部门负责人/分管领导）、`SameAsAssigneeCandidateHandler`（与下一节点办理人一致）、`FormFieldCandidateHandler`（表单字段）。

### 使用场景判断规则

**场景1：发起人节点**
```json
{
  "assignmentHandler": "com.mldong.jeeflow.interceptor.impl.OperatorAssignmentHandler"
}
```

**场景2：部门审批（审批发起人的申请）**
```json
{
  "assignmentHandler": "com.mldong.jeeflow.interceptor.impl.OrgUserAssignmentHandlers$ApplicantDeptLeaderAssignmentHandler"
}
```

**场景3：多级审批（需要当前审批人的领导）**
```json
{
  "assignmentHandler": "com.mldong.jeeflow.interceptor.impl.OrgUserAssignmentHandlers$DeptLeaderAssignmentHandler"
}
```

**场景4：按角色分配（财务、人事等）**
```json
{
  "assignmentHandler": "com.mldong.jeeflow.interceptor.impl.OrgUserAssignmentHandlers$TaskRoleAssigneeHandler"
}
```
> 注意：节点名称必须等于角色编码（如节点ID为 `finance_approve`，则需要有 `finance_approve` 角色）

**场景5：表单指定审批人**
```json
{
  "assignmentHandler": "com.mldong.jeeflow.interceptor.impl.FormFieldAssigneeHandler"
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
  "assignmentHandler": "com.mldong.jeeflow.interceptor.impl.OrgUserAssignmentHandlers$ApplicantDeptLeaderAssignmentHandler"  // ✅ 动态获取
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

## 坐标计算规则

### 基础参数

```typescript
const LAYOUT_CONFIG = {
  START_X: 340,        // 第一个节点的 X
  START_Y: 160,        // 第一个节点的 Y
  NODE_WIDTH: 120,     // 节点默认宽度
  NODE_HEIGHT: 80,     // 节点默认高度
  H_GAP: 180,          // 水平间距 (节点中心到节点中心)
  V_GAP: 100,          // 垂直间距
};
```

### 层级布局算法

**BFS 层级布局原则：**

1. **构建入度表和邻接表** - 统计每个节点的入度和出边
2. **计算节点层级** - 从入度为 0 的节点开始 BFS，每个节点的层级 = max(所有前驱节点层级) + 1
3. **同层级垂直排列** - 同一层级的节点在垂直方向上排列（index 决定 y 坐标）
4. **计算坐标**：
   - `x = START_X + rank * H_GAP` (层级决定水平位置)
   - `y = START_Y + index * V_GAP` (同层内 index 决定垂直位置)

## 样例库

**位置：** `.qoder/skills/workflow-designer/samples/`

本技能提供 6 个完整样例，可直接导入流程设计器：

| 样例 | 流程名称 | 关键特性 |
|------|---------|----------|
| `01-simple-approval.json` | 简单审批流 | 基础结构，OperatorAssignmentHandler |
| `02-condition-branch.json` | 条件分支流 | DecisionNode + SpEL表达式 |
| `03-countersign.json` | 会签审批流 | performType=1 |
| `04-reimbursement.json` | 报销审批流程 | TaskRoleAssigneeHandler + 条件决策 + 数据持久化 |
| `05-work-order.json` | 工单处理流程 | 问题分类 + 多路径处理 |
| `06-parallel-approval.json` | 并行审批流程 | fork/join 并行分支 |

### 样例序号分配规范

**文件名格式：** `{序号}-{流程特性}.json`

**序号分配规则：**
1. **从 01 开始**，按创建时间顺序递增
2. **避免冲突**：创建新样例前，先检查 `samples/` 目录下已存在的序号，取最大序号 +1
3. **SQL 文件关联**：序号同时用于关联的 SQL 文件，如 `04-biz_reimbursement.sql`

**序号示例：**
```
01-simple-approval.json      ← 简单审批流
02-condition-branch.json     ← 条件分支流
03-countersign.json        ← 会签审批流
04-reimbursement.json      ← 报销审批流程
04-biz_reimbursement.sql   ← 对应建表SQL
05-work-order.json         ← 工单处理流程
05-biz_work_order.sql      ← 对应建表SQL
06-parallel-approval.json  ← 并行审批流程
```

**生成新流程时，优先参考这些样例的坐标布局和配置方式。**

## 生成规则

1. ✅ **必须包含的字段**：id, type, x, y, properties, text
2. ✅ **节点 ID** - 使用有意义的英文（如 `dept_approve`、`boss_approve`）
3. ✅ **边 ID** - 使用 `edge_1`、`edge_2` 等序号
4. ✅ **width/height 类型** - 必须使用 **number 类型**，不是字符串
5. ✅ **边简化** - 可以省略 `startPoint`、`endPoint`、`pointsList`，前端会自动调整
6. ✅ **拦截器** - 如需持久化，配置 `postInterceptors`
7. ✅ **参与者** - 明确指定 `assignee` 或 `assignmentHandler`
8. ✅ **决策路由** - 决策节点出口有两种路由方式：
   - 方式1：每条出边配 `expr` 表达式
   - 方式2：决策节点配置 `handleClass` 自定义决策类
9. ✅ **节点连通性** - 见上方连通性约束表
10. ✅ **text 坐标** - 节点 text 坐标与节点相同，边的 text 坐标为中点位置

## 生成后验证清单

生成 JSON 后，必须逐条检查以下规则：

### 连通性验证
- [ ] 开始节点：`edges` 中不存在 `targetNodeId == 开始节点ID` 的边
- [ ] 开始节点：`edges` 中 `sourceNodeId == 开始节点ID` 的边有且仅有一条
- [ ] 结束节点：`edges` 中不存在 `sourceNodeId == 结束节点ID` 的边
- [ ] 结束节点：`edges` 中 `targetNodeId == 结束节点ID` 的边至少有一条
- [ ] 决策节点：`edges` 中 `sourceNodeId == 决策节点ID` 的边至少有两张
- [ ] 分支节点：`edges` 中 `sourceNodeId == 分支节点ID` 的边至少有两张
- [ ] 合并节点：`edges` 中 `targetNodeId == 合并节点ID` 的边至少有两张

### 类型验证
- [ ] 所有节点的 `x`、`y` 是 number 类型
- [ ] 所有节点的 `properties.width`、`properties.height` 是 number 类型（不是字符串）
- [ ] 所有节点的 `text.x`、`text.y` 是 number 类型

### 坐标验证
- [ ] 节点的 `text.x` == 节点的 `x`
- [ ] 节点的 `text.y` == 节点的 `y`

### 引用验证
- [ ] 所有边的 `sourceNodeId` 对应的节点存在
- [ ] 所有边的 `targetNodeId` 对应的节点存在

## 输出格式

### 触发条件

当配置了 `postInterceptors`（持久化后置拦截器）时，需要同时输出：
1. **流程 JSON 文件** - 可直接导入流程设计器
2. **建表语句 DDL** - 用于创建业务表

### 文件1：流程 JSON

**规则：** `name` 和 `relTableName` 必须保持一致（或不填写 `relTableName`，系统会自动使用 `name`）

```json
{
  "nodes": [...],
  "edges": [...],
  "name": "biz_xxx",
  "displayName": "xxx流程",
  "relTableName": "biz_xxx",
  "postInterceptors": "com.mldong.jeeflow.persist.interceptor.PersistPostInterceptor",
  
  "__schema__": {
    "name": "xxx申请",
    "tableName": "biz_xxx",
    "remark": "xxx申请表单（工作流生成）",
    "ext": {
      "layout": "horizontal",
      "labelWidth": 100
    },
    "columns": [...]
  }
}
```

### 文件2：建表语句 DDL

**根据 `__schema__.columns` 自动生成：**

```sql
-- ----------------------------
-- 表结构：xxx申请
-- ----------------------------
DROP TABLE IF EXISTS `biz_xxx`;
CREATE TABLE `biz_xxx` (
  `id` bigint(20) NOT NULL COMMENT '主键',
  -- 业务字段（根据 __schema__.columns 生成）
  `amount` decimal(10,2) NULL COMMENT '金额',
  `type` varchar(64) NULL COMMENT '类型',
  `reason` varchar(500) NULL COMMENT '原因',
  `attachment` varchar(255) NULL COMMENT '附件',
  -- 系统字段
  `process_instance_id` bigint(20) NULL COMMENT '流程实例ID',
  `apply_user_id` bigint(20) NULL COMMENT '发起人用户ID',
  `apply_dept_id` bigint(20) NULL COMMENT '发起人部门ID',
  `create_time` datetime(3) NULL DEFAULT NULL COMMENT '创建时间',
  `create_user` bigint(20) NULL DEFAULT NULL COMMENT '创建用户',
  `update_time` datetime(3) NULL DEFAULT NULL COMMENT '更新时间',
  `update_user` bigint(20) NULL DEFAULT NULL COMMENT '更新用户',
  `is_deleted` tinyint(1) NULL DEFAULT 0 COMMENT '是否删除',
  PRIMARY KEY (`id`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_general_ci COMMENT = 'xxx申请' ROW_FORMAT = Dynamic;

-- ----------------------------
-- 字典数据（如有 ApiDict 组件需要先创建字典）
-- ----------------------------
INSERT INTO `sys_dict` VALUES (雪花ID, '字典名称', '字典编码', 1, 'biz', 排序, 1, '备注', NOW(), NULL, NOW(), NULL, 0);
INSERT INTO `sys_dict_item` VALUES (雪花ID+1, 雪花ID, '字典项名称', '字典项值', 排序, 1, NULL, NOW(), NULL, NOW(), NULL, 0);
```

**说明：**
- 边的 `startPoint`、`endPoint`、`pointsList` 可省略，前端会自动调整
- `__schema__` 字段包含数据模型信息，可直接复制到前端 `generate-schema` 技能使用
- 建表语句会自动追加系统字段：`process_instance_id`、`apply_user_id`、`apply_dept_id`

### 字典数据 INSERT 规范

**字典编码命名规则：** `表名_字段名`，下划线分隔，全部小写

| 场景 | 表名 | 字段名 | 字典编码 |
|------|------|--------|---------|
| 报销类型 | biz_reimbursement | type | biz_reimbursement_type |
| 工单类型 | biz_work_order | type | biz_work_order_type |
| 工单优先级 | biz_work_order | priority | biz_work_order_priority |

**sys_dict 表字段顺序：**
```
id, name, code, data_type, group_code, sort, enabled, remark, create_time, create_user, update_time, update_user, is_deleted
```

**sys_dict_item 表字段顺序：**
```
id, dict_id, name, code, sort, enabled, remark, create_time, create_user, update_time, update_user, is_deleted
```

**雪花 ID 生成规则：**
- 雪花ID结构：`189{补0(10位)}{机器ID(2位)}{序列号(4位)}`，共19位（下文示例按 19 位给出）
- **189**：固定前缀
- **补0**：10位，补0占位
- **机器ID**：直接使用文件序号（04、05、06...）
- **序列号**：顺序递增，每个字典项独立编号

**示例：**
```sql
-- 雪花ID格式：189{补0(10位)}{机器ID(2位)}{序列号(4位)}，共19位
-- 189 = 固定前缀
-- 文件04对应的机器ID：04

-- 字典（序列号从 0001 开始）
INSERT INTO `sys_dict` VALUES (1890000000000040001, '报销类型', 'biz_reimbursement_type', 1, 'default', 1, 1, '报销申请表单使用', NOW(), NULL, NOW(), NULL, 0);

-- 字典项（序列号顺序递增）
INSERT INTO `sys_dict_item` VALUES (18900000000040002, 1890000000000040001, '差旅报销', 'TRAVEL', 1, 1, NULL, NOW(), NULL, NOW(), NULL, 0);
INSERT INTO `sys_dict_item` VALUES (18900000000040003, 1890000000000040001, '办公用品', 'OFFICE', 2, 1, NULL, NOW(), NULL, NOW(), NULL, 0);
```

**注意：** 生成 JSON 时，`__schema__.columns` 中 ApiDict 组件的 `ApiDict_code` 必须与字典编码一致。

## 相关文档

- [工作流扩展开发规范](../../rules/workflow-rules.md) - 规则会在编辑 mldong-wf-core 模块代码时自动触发
- [版本差异规则](../../rules/version-diff.md)
- [工作流扩展技能](../workflow-extension/SKILL.md) - 创建 Handler/Interceptor 扩展类
- [工作流数据持久化技能](../workflow-persist/SKILL.md) - 配置流程数据入库

---

## 数据模型字段识别规范

### 字段智能识别规则

生成 `__schema__.columns` 时，根据字段名和标题自动识别组件类型：

| 字段名特征 | 标题关键词 | 组件类型 |
|-----------|-----------|----------|
| 包含 `Type`, `Status`, `Kind` | 类型、状态 | **ApiDict** |
| 包含 `Time`, `Date` | 时间、日期 | **DatePicker** |
| 包含 `Amount`, `Price`, `Money` | 金额、价格 | **InputNumber** |
| 包含 `Content`, `Desc`, `Reason`, `Remark` | 内容、描述、原因 | **Textarea** |
| 包含 `Id`（非主键） | 关联 | **ApiSelect** |
| 包含 `attachment`, `file`, `image` | 附件、图片 | **Upload** |
| 其他 | - | **Input** |

### 常用 ext 配置模板

```json
// 金额字段
{
  "fieldName": "amount",
  "remark": "金额",
  "component": "InputNumber",
  "ext": {
    "span": 12,
    "required": 1,
    "InputNumber_precision": 2
  }
}

// 字典字段
{
  "fieldName": "type",
  "remark": "类型",
  "component": "ApiDict",
  "ext": {
    "span": 12,
    "required": 1,
    "ApiDict_code": "业务类型字典编码"
  }
}

// 日期字段
{
  "fieldName": "apply_date",
  "remark": "申请日期",
  "component": "DatePicker",
  "ext": {
    "span": 12,
    "required": 1,
    "DatePicker_format": "YYYY-MM-DD"
  }
}

// 文本域
{
  "fieldName": "reason",
  "remark": "原因",
  "component": "Textarea",
  "ext": {
    "span": 24,
    "required": 1
  }
}

// 附件上传
{
  "fieldName": "attachment",
  "remark": "附件",
  "component": "Upload",
  "ext": {
    "span": 24
  }
}
```

### 字段命名转换

| 场景 | 原始字段 | 转换结果 |
|------|---------|----------|
| 数据库字段 | `user_name` | - |
| 引擎变量 | - | `f_userName`（自动转驼峰 + `f_` 前缀） |
| 条件表达式 | - | `#f_userName>0` |

### DDL 字段类型映射

生成建表语句时，根据组件类型映射数据库字段类型：

| 组件类型 | 数据库类型 | 说明 |
|---------|-----------|------|
| `Input` | `varchar(255)` | 单行文本 |
| `Textarea` | `varchar(500)` | 多行文本 |
| `InputNumber` | `decimal(10,2)` | 数字金额 |
| `DatePicker` | `datetime(3)` | 日期时间 |
| `ApiDict` | `varchar(64)` | 字典值 |
| `ApiSelect` | `bigint(20)` | 关联ID |
| `Upload` | `varchar(255)` | 附件URL |
| `Radio` | `tinyint(1)` | 是否类型 |
| `Switch` | `tinyint(1)` | 开关类型 |

### DDL 系统字段

**自动追加的持久化系统字段：**

| 字段名 | 类型 | 说明 |
|--------|------|------|
| `process_instance_id` | `bigint(20)` | 流程实例ID |
| `apply_user_id` | `bigint(20)` | 发起人用户ID |
| `apply_dept_id` | `bigint(20)` | 发起人部门ID |

**标准审计字段（始终包含）：**

| 字段名 | 类型 | 默认值 | 说明 |
|--------|------|--------|------|
| `id` | `bigint(20)` | - | 主键 |
| `create_time` | `datetime(3)` | `NULL` | 创建时间 |
| `create_user` | `bigint(20)` | `NULL` | 创建用户 |
| `update_time` | `datetime(3)` | `NULL` | 更新时间 |
| `update_user` | `bigint(20)` | `NULL` | 更新用户 |
| `is_deleted` | `tinyint(1)` | `0` | 是否删除 |
