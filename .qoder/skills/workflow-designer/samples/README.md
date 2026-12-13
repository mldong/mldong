# 工作流设计器样例库

本目录包含可直接导入流程设计器的完整 JSON 样例，供 AI 学习和参考。

## 样例列表

| 文件名 | 流程名称 | 使用场景 | 关键特性 |
|--------|---------|---------|---------|  
| `01-simple-approval.json` | 简单审批流 | 单一审批节点 | 基础结构，OperatorAssignmentHandler |
| `02-condition-branch.json` | 条件分支流 | 根据表单数据走不同分支 | DecisionNode + SpEL表达式 |
| `03-countersign.json` | 会签审批流 | 多人会签，全部同意才通过 | performType=1 |
| `04-reimbursement.json` | 报销审批流程 | 金额条件分支 + 角色分配 | TaskRoleAssigneeHandler + 条件决策 + 数据持久化 |
| `05-work-order.json` | 工单处理流程 | 问题分类 + 多路径处理 | 完整工单流程示例 |
| `06-parallel-approval.json` | 并行审批流程 | fork/join 并行分支 | 多任务同时执行的并行流程 |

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
- **会签配置**：`performType: 1`
- **适用**：需要多人同时审批，全部同意才通过

### 04-reimbursement.json - 报销审批流程
- **流程**：开始 → 填写申请 → 部门经理审批 → 决策(金额>5000) → 财务总监审批 → 财务打款 → 结束
- **参与者**：
  - OperatorAssignmentHandler（发起人）
  - ApplicantDeptLeaderAssignmentHandler（部门经理）
  - TaskRoleAssigneeHandler（财务总监、财务打款）
- **数据持久化**：配置 PersistPostInterceptor
- **__schema__**：包含报销表单字段信息，可直接复制到前端 generate-schema 技能使用
- **适用**：完整的报销流程，展示多种 AssignmentHandler 的组合使用

### 05-work-order.json - 工单处理流程
- **流程**：开始 → 提交工单 → 客服受理 → 问题分类 → (技术问题:技术支持 → 测试验证 → 是否需补充测试[decision]) / (咨询问题:咨询处理) / (投诉问题:升级处理) → 最终结案 → 结束
- **决策表达式**：`#f_type=='TECH'`、`#f_type=='CONSULT'`、`#f_type=='COMPLAINT'`；测试复核 decision 用 `#f_testRequired==1` 回技术支持，默认 `true` 进最终结案
- **参与者**：
  - OperatorAssignmentHandler（发起人）
  - TaskRoleAssigneeHandler（客服受理、技术支持、咨询处理、测试验证）
  - ApplicantDeptLeaderAssignmentHandler（升级处理）
- **数据持久化**：配置 PersistPostInterceptor
- **__schema__**：包含工单表单字段信息，可直接复制到前端 generate-schema 技能使用
- **适用**：复杂的多路径分支流程，展示决策节点的多出口路由

### 06-parallel-approval.json - 并行审批流程
- **流程**：开始 → 填写申请 → 分支(fork) → 部门审批 + 财务审批（并行） → 合并(join) → 结束
- **参与者**：
  - OperatorAssignmentHandler（发起人）
  - ApplicantDeptLeaderAssignmentHandler（部门审批）
  - TaskRoleAssigneeHandler（财务审批）
- **关键特性**：使用 fork/join 节点实现多任务并行执行，两个审批同时进行，都完成后才继续
- **__schema__**：包含并行申请表单字段信息
- **适用**：需要多个部门同时审批的业务场景

## SQL 建表语句

**位置：** `samples/sql/`

需要数据持久化的流程样例，提供了对应的建表语句：

| SQL 文件 | 对应流程 JSON | 表名 | 说明 |
|---------|--------------|------|------|
| `04-biz_reimbursement.sql` | `04-reimbursement.json` | `biz_reimbursement` | 报销申请表 |
| `05-biz_work_order.sql` | `05-work-order.json` | `biz_work_order` | 工单申请表 |
| `06-biz_parallel_apply.sql` | `06-parallel-approval.json` | `biz_parallel_apply` | 并行申请表 |

**使用流程：**
1. 导入流程 JSON 到流程设计器
2. 执行对应的 SQL 文件创建业务表
3. 复制 `__schema__` 到前端 generate-schema 技能生成表单

## 边简化说明

样例中的边已简化，只保留基本字段：

```json
{
  "id": "edge_1",
  "type": "snaker:transition",
  "properties": {},
  "sourceNodeId": "start",
  "targetNodeId": "apply"
}
```

`startPoint`、`endPoint`、`pointsList` 已省略，前端会自动调整连线位置。

## __schema__ 字段说明

`04-reimbursement.json` 中包含 `__schema__` 字段，用于生成前端表单：

```json
"__schema__": {
  "name": "报销申请",
  "tableName": "biz_reimbursement",
  "columns": [...]
}
```

可直接复制 `__schema__` 内容到前端工程的 `generate-schema` 技能中使用。
