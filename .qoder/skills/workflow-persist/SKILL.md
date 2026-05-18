---
name: workflow-persist
description: 配置工作流流程数据自动持久化到业务表。指导如何配置 relTableName、理解 PersistPostInterceptor 工作原理、表单字段映射规则。当用户提到流程数据入库、申请单入库、持久化、relTableName、自动保存表单数据时使用。
version: ['boot2', 'boot3']
platform: ['qoder', 'cursor', 'trae', 'copilot', 'windsurf']
module: ['wf']
company: ['public', 'private']
jdk: ['8', '17']
priority: medium
---

# 工作流数据持久化

> 📖 **版本提示：** 如果你的项目是 SpringBoot3 版本，请先查看 [版本差异规则](../../rules/version-diff.md)

## 工作原理

流程结束时，`PersistPostInterceptor` 自动将表单数据持久化到业务表：

```
流程结束 → 触发 PersistPostInterceptor → 获取 relTableName → 过滤字段 → 插入数据
```

## 使用场景

### 场景1：简单表单直接入库（无需开发）

**适用条件：**
- 表单字段与业务表字段完全一致
- 不需要额外的数据转换逻辑
- 不需要关联多张表

**配置步骤：**

1. **创建业务表**（使用 `create-table` 技能）
   ```sql
   CREATE TABLE `biz_leave_apply` (
     `id` BIGINT NOT NULL COMMENT '主键ID',
     `days` INT DEFAULT NULL COMMENT '请假天数',
     `reason` VARCHAR(500) DEFAULT NULL COMMENT '请假原因',
     `process_instance_id` BIGINT DEFAULT NULL COMMENT '流程实例ID',
     `apply_user_id` BIGINT DEFAULT NULL COMMENT '发起人用户ID',
     `apply_dept_id` BIGINT DEFAULT NULL COMMENT '发起人部门ID',
     `create_time` DATETIME DEFAULT NULL COMMENT '创建时间',
     `create_user` BIGINT DEFAULT NULL COMMENT '创建人ID',
     `update_time` DATETIME DEFAULT NULL COMMENT '更新时间',
     `update_user` BIGINT DEFAULT NULL COMMENT '更新人ID',
     `is_deleted` TINYINT DEFAULT 0 COMMENT '删除标识（0：未删除，1：已删除）',
     PRIMARY KEY (`id`)
   ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='请假申请表';
   ```

**表名获取逻辑：**

流程结束时，`PersistPostInterceptor` 按以下优先级获取表名：

1. **优先使用 `relTableName`**（流程属性中配置）
2. **如果 `relTableName` 为空，则使用流程 `name`**

```java
String tableName = execution.getProcessModel().getName();
if(StrUtil.isNotEmpty(execution.getProcessModel().getRelTableName())){
    tableName = execution.getProcessModel().getRelTableName();
}
```

**配置建议：**
- ✅ 推荐在流程属性中明确配置 `relTableName`
- ✅ 表名规范：`{模块前缀}_{业务名称}`（如 `biz_leave_apply`）
- ❌ 不能使用 `sys_` 前缀的表

2. **流程设计时配置 relTableName**
   - 流程设计器 → 点击画布空白 → 流程属性
   - 设置 `relTableName = "biz_leave_apply"`

3. **配置持久化后置拦截器**
   - 流程设计器 → 点击画布空白 → 流程属性 → 节点后置拦截器
   - 选择 `持久化后置拦截器`（`com.mldong.modules.wf.flow.interceptors.PersistPostInterceptor`）

**自动入库的字段：**

| 字段名 | 来源 | 说明 |
|-------|------|------|
| 表单字段（f_xxx） | 流程表单 | 自动映射到业务表同名字段 |
| `process_instance_id` | 流程引擎 | 流程实例ID |
| `apply_user_id` | 流程引擎 | 发起人用户ID |
| `apply_dept_id` | 流程引擎 | 发起人部门ID |
| `create_time` | 系统自动 | 创建时间 |
| `create_user` | 系统自动 | 创建人ID |
| `update_time` | 系统自动 | 更新时间 |
| `update_user` | 系统自动 | 更新人ID |
| `is_deleted` | 系统自动 | 删除标识（0） |

**注意事项：**
- ✅ 表单字段名必须与业务表字段名一致
- ✅ 系统字段会自动追加，无需在表单中定义
- ❌ 不能插入 `sys_` 前缀的表
- ⚠️ 防重复执行：同一个流程实例只会入库一次

### 场景2：需要数据转换（自定义拦截器）

**适用条件：**
- 需要转换字段名或数据格式
- 需要关联多张表
- 需要调用其他业务 API

**实现步骤：**

1. **创建自定义拦截器**（使用 `workflow-extension` 技能）

```java
package com.mldong.modules.biz.flow.interceptors;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.lang.Dict;
import cn.hutool.core.util.StrUtil;
import cn.hutool.extra.spring.SpringUtil;
import com.mldong.modules.biz.api.LeaveApplyApi;
import com.mldong.modules.wf.engine.FlowInterceptor;
import com.mldong.modules.wf.engine.core.Execution;
import com.mldong.modules.wf.engine.model.EndModel;
import com.mldong.modules.wf.enums.FlowConst;
import com.mldong.modules.wf.enums.ProcessSubmitTypeEnum;
import com.mldong.modules.wf.vo.ProcessInstanceVO;
import lombok.extern.slf4j.Slf4j;

/**
 * 请假申请数据持久化拦截器
 */
@Slf4j
public class LeaveApplyPersistInterceptor implements FlowInterceptor {

    @Override
    public void intercept(Execution execution) {
        if (!(execution.getNodeModel() instanceof EndModel)) {
            return;
        }
        
        Integer submitType = execution.getArgs().get(FlowConst.SUBMIT_TYPE, 
            ProcessSubmitTypeEnum.AGREE.getCode());
        if (!ProcessSubmitTypeEnum.AGREE.getCode().equals(submitType)) {
            return;
        }
        
        // 防重复执行
        String key = StrUtil.format("__leave_apply_persist_{}", 
            execution.getProcessInstanceId());
        if (execution.getArgs().get(key, false)) {
            return;
        }
        execution.getArgs().put(key, true);
        
        // 执行自定义持久化逻辑
        persist(execution);
    }
    
    private void persist(Execution execution) {
        ProcessInstanceVO processInstance = BeanUtil.toBean(
            execution.getEngine().processInstanceService()
                .getById(execution.getProcessInstanceId()), 
            ProcessInstanceVO.class
        );
        
        Dict formData = BeanUtil.toBean(processInstance.getFormData(), Dict.class);
        
        // 数据转换示例
        Dict bizData = Dict.create();
        bizData.put("leaveDays", formData.get("f_days"));  // 字段名转换
        bizData.put("leaveReason", formData.get("f_reason"));
        bizData.put("processInstanceId", execution.getProcessInstanceId());
        bizData.put("applyUserId", processInstance.getOperator());
        
        // 调用业务 API 保存
        LeaveApplyApi leaveApplyApi = SpringUtil.getBean(LeaveApplyApi.class);
        leaveApplyApi.saveLeaveApply(bizData);
        
        log.info("请假申请数据已保存: {}", bizData);
    }

    @Override
    public String getMessage() {
        return "请假申请持久化拦截器";
    }

    @Override
    public int getOrder() {
        return 100;
    }
}
```

2. **配置自定义拦截器**
   - 流程设计器 → 流程属性 → 节点后置拦截器
   - 文本填写类全路径：`com.mldong.modules.biz.flow.interceptors.LeaveApplyPersistInterceptor`

## 防重复执行机制

由于工作流执行链的特殊性，后置拦截器可能被多次触发。必须添加防重复标记：

```java
// 防重复标记
String key = StrUtil.format("__my_persist_{}", execution.getProcessInstanceId());
if (execution.getArgs().get(key, false)) {
    return;  // 已执行，直接返回
}
execution.getArgs().put(key, true);  // 标记已执行
```

## 字段过滤逻辑

`PersistPostInterceptor` 会通过 `SchemaApi.filterTableFields()` 过滤字段：
- 只保留业务表中实际存在的字段
- 自动过滤表单中多余字段
- 确保插入数据与表结构匹配

## 常见问题

**Q1: 表单字段与表字段名不一致怎么办？**
- 使用自定义拦截器进行字段映射

**Q2: 需要保存到多张表怎么办？**
- 使用自定义拦截器，分别调用不同表的保存逻辑

**Q3: 如何调试持久化是否成功？**
- 查看日志：`保存数据后置拦截器:{表单数据}`
- 查询业务表是否有新记录

## 扩展场景：过程跟踪持久化

> **注意：** 以下为设计思路参考，系统暂未提供通用实现。如需使用，请根据业务需求自定义拦截器。

### 场景对比

| 场景 | 时机 | 用途 | 当前实现 |
|------|------|------|----------|
| **归档类** | 流程结束后 | 数据归档、备份 | ✅ `PersistPostInterceptor` |
| **过程类** | 流程启动 + 节点更新 | 实时跟踪、进度查询 | ❌ 需自定义 |

### 设计思路

**1. 流程启动时入库**

创建节点前置拦截器，在流程启动时插入初始记录：

```java
/**
 * 流程启动入库拦截器
 */
public class StartPersistInterceptor implements FlowInterceptor {
    
    @Override
    public void intercept(Execution execution) {
        if (!(execution.getNodeModel() instanceof StartModel)) {
            return;
        }
        
        // 防重复
        String key = "__start_persist_" + execution.getProcessInstanceId();
        if (execution.getArgs().get(key, false)) return;
        execution.getArgs().put(key, true);
        
        // 插入初始记录（状态：进行中）
        Dict data = Dict.create();
        data.put("processInstanceId", execution.getProcessInstanceId());
        data.put("state", "DOING");  // 进行中
        data.put("currentNode", "开始");
        data.put("createTime", new Date());
        
        // 插入业务表
        LowCodeServiceUtil.tableInsert("biz_approval_track", data);
    }
}
```

**2. 重要节点更新状态**

创建节点后置拦截器，在关键节点执行后更新状态：

```java
/**
 * 节点状态更新拦截器
 */
public class NodeUpdatePersistInterceptor implements FlowInterceptor {
    
    @Override
    public void intercept(Execution execution) {
        if (!(execution.getNodeModel() instanceof TaskModel)) {
            return;
        }
        
        TaskModel taskModel = (TaskModel) execution.getNodeModel();
        
        // 更新业务表状态
        Dict updateData = Dict.create();
        updateData.put("processInstanceId", execution.getProcessInstanceId());
        updateData.put("currentNode", taskModel.getName());
        updateData.put("updateTime", new Date());
        
        // 根据节点类型更新状态
        if ("department_approve".equals(taskModel.getName())) {
            updateData.put("state", "部门审批中");
        } else if ("manager_approve".equals(taskModel.getName())) {
            updateData.put("state", "总经理审批中");
        }
        
        // 更新业务表
        LowCodeServiceUtil.tableUpdate("biz_approval_track", 
            "processInstanceId", execution.getProcessInstanceId(), 
            updateData);
    }
}
```

**3. 表结构设计示例**

```sql
CREATE TABLE `biz_approval_track` (
  `id` BIGINT NOT NULL COMMENT '主键ID',
  `process_instance_id` BIGINT NOT NULL COMMENT '流程实例ID',
  `business_id` BIGINT DEFAULT NULL COMMENT '业务ID',
  `state` VARCHAR(50) DEFAULT NULL COMMENT '状态（进行中/部门审批中/总经理审批中/已完成/已撤回）',
  `current_node` VARCHAR(100) DEFAULT NULL COMMENT '当前节点',
  `current_approver` VARCHAR(200) DEFAULT NULL COMMENT '当前审批人',
  `create_time` DATETIME DEFAULT NULL COMMENT '创建时间',
  `update_time` DATETIME DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_process_instance` (`process_instance_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='审批流程跟踪表';
```

### 配置方式

在流程设计器中配置多个拦截器组合：

```json
{
  "type": "snaker:process",
  "properties": {
    "preInterceptors": "com.mldong.modules.biz.interceptors.StartPersistInterceptor",
    "postInterceptors": "com.mldong.modules.biz.interceptors.NodeUpdatePersistInterceptor,com.mldong.modules.wf.interceptors.PersistPostInterceptor"
  }
}
```

**执行顺序：**
1. 流程启动 → `StartPersistInterceptor` 插入初始记录
2. 节点执行 → `NodeUpdatePersistInterceptor` 更新状态
3. 流程结束 → `PersistPostInterceptor` 归档数据

### 注意事项

- ⚠️ 过程跟踪需要处理并发更新问题
- ⚠️ 需要明确哪些节点需要更新状态
- ⚠️ 建议配合消息推送实现实时通知
- ⚠️ 防重复执行机制必不可少

## 相关文档

- [工作流扩展开发规范](../../rules/workflow-rules.md) - 规则会在编辑 mldong-wf-core 模块代码时自动触发
- [工作流扩展技能](../workflow-extension/SKILL.md) - 创建 Handler/Interceptor 扩展类
- [mldong工作流引擎核心设计文档](https://doc.mldong.com/mldong/wf/wf_base.html)
