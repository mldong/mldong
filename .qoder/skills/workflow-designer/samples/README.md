# 工作流设计器样例库

本目录包含可直接导入流程设计器的完整 JSON 样例，供 AI 学习和参考。

## 样例列表

| 文件名 | 流程名称 | 使用场景 | 关键特性 |
|--------|---------|---------|---------|
| 01-simple-approval.json | 简单审批流 | 单一审批节点 | 基础结构，OperatorAssignmentHandler |
| 02-condition-branch.json | 条件分支流 | 根据表单数据走不同分支 | DecisionNode + SpEL表达式 |
| 03-countersign.json | 会签审批流 | 多人会签，全部同意才通过 | performType=ALL |
| 04-reimbursement.json | 报销审批流程 | 金额条件分支 + 角色分配 | TaskRoleAssigneeHandler + 条件决策 |

## 样例特点说明

### 01-simple-approval.json - 简单审批流
- **流程**：开始 → 填写申请 → 部门审批 → 结束
- **参与者**：OperatorAssignmentHandler + ApplicantDeptLeaderAssignmentHandler
- **适用**：最简单的审批场景

### 02-condition-branch.json - 条件分支流
- **流程**：开始 → 申请 → 决策 → (金额>10000:总经理审批) → 结束
- **决策表达式**：`#f_amount>10000` 和 `#f_amount<=10000`
- **适用**：需要根据表单数据走不同审批路径

### 03-countersign.json - 会签审批流
- **流程**：开始 → 部门审批 → 会签节点 → 结束
- **会签配置**：`performType: "ALL"`
- **适用**：需要多人同时审批，全部同意才通过

### 04-reimbursement.json - 报销审批流程
- **流程**：开始 → 填写申请 → 部门经理审批 → 决策(金额>5000) → 财务总监审批 → 财务打款 → 结束
- **参与者**：
  - OperatorAssignmentHandler（发起人）
  - ApplicantDeptLeaderAssignmentHandler（部门经理）
  - TaskRoleAssigneeHandler（财务总监、财务打款）
- **数据持久化**：配置 PersistPostInterceptor
- **适用**：完整的报销流程，展示多种 AssignmentHandler 的组合使用

## 重要说明

### instanceUrl（表单路由标识）

所有样例都使用 `instanceUrl: "SchemaWfForm"`，表示使用**元数据表单**。

**元数据表单要求：**
- 流程 `name` 必须与“在线开发 -> 数据模型”中的表名称（唯一编码）保持一致
- 例如：`04-reimbursement.json` 的 `name` 为 `biz_reimbursement`，则数据模型中必须有一个表名为 `biz_reimbursement` 的数据模型

**如果使用自定义 Vue 表单：**
- 将 `instanceUrl` 修改为对应的 Vue 文件名（不含扩展名）
- 例如：`"instanceUrl": "leave-wf-form"` 对应 `leave-wf-form.vue`
- 文件位置：`mldong-vben5/apps/web-antd/src/views/wf/process-define/wf-form/{instanceUrl}.vue`
- 组件必须使用 `defineOptions` 定义 `name` 和 `title`
- 组件必须接收 props：`processDefine`、`processInstance`、`processTask`、`view`

## 命名规范

文件名格式：`{序号}-{流程类型}.json`

- 序号：01, 02, 03...（便于排序）
- 流程类型：英文短横线连接（如 simple-approval、condition-branch）

## 添加新样例

如需添加新样例：
1. 按照命名规范创建 JSON 文件
2. 在本文件中添加样例说明
3. 确保 JSON 可直接导入流程设计器
