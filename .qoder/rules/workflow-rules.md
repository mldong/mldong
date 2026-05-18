---
name: workflow-rules
description: 工作流扩展开发规范。在实现 AssignmentHandler、FlowInterceptor 等扩展点时使用。
tags: [workflow, extension, assignment, interceptor]
trigger: glob
glob:
  - mldong-core/mldong-wf-core/**/*.java
---

# 工作流扩展开发规范

> 面向 mldong 工作流引擎扩展开发，后端工程只有一个分支（不分基础分支和工作流分支）。

> 📖 **版本提示：** 如果你的项目是 SpringBoot3 版本，请先查看 [版本差异规则](version-diff.md)

## 核心原则

mldong 工作流引擎已内置完整的流程设计、部署、执行能力，开发者**不需要重写流程引擎**，只需按规范扩展关键接口。

**关键扩展点：**
- `AssignmentHandler` - 动态分配任务参与者（**最常用**）
- `FlowInterceptor` - 节点执行拦截器
- `DecisionHandler` - 条件路由决策
- `CustomModel` + `IHandler` - 自定义节点执行逻辑
- `ProcessEventListener` - 流程事件监听

---

## 1. AssignmentHandler - 参与者处理类（核心）

### 1.1 用途
在流程设计器中为任务节点动态分配审批人/处理人，替代静态配置。

### 1.2 已有实现（7 个，供参考）

| 类名 | getMessage() | getOrder() | 使用场景 |
|------|-------------|-----------|---------|
| `OperatorAssignmentHandler` | 流程发起人 | -9999 | 返回流程发起人自己 |
| `ApplicantDeptLeaderAssignmentHandler` | 发起人所属部门经理 | 10 | 获取发起人的部门领导 |
| `ApplicantDeptMainLeaderAssignmentHandler` | 发起人所属部门主管 | 20 | 获取发起人的部门主管 |
| `DeptLeaderAssignmentHandler` | 当前用户所属部门经理 | 30 | 获取当前登录用户的部门领导 |
| `DeptMainLeaderAssignmentHandler` | 当前用户所属部门主管 | 40 | 获取当前登录用户的部门主管 |
| `FormFieldAssigneeHandler` | 根据表单字段值分配参与者 | 50 | 从表单字段中读取审批人ID |
| `TaskRoleAssigneeHandler` | 根据任务节点编码关联角色 | 60 | 根据节点名称匹配角色，获取该角色下的所有用户 |

**文件位置：** `mldong-wf-core/src/main/java/com/mldong/modules/wf/flow/handlers/`

### 1.3 实现步骤

**架构约束说明（重要！）**

由于 `AssignmentHandler` 接口定义在 `mldong-wf-core` 层（未放在 API 层），根据 mldong 模块解耦规范：
- ❌ 业务模块（如 `mldong-biz-core`）**不能直接实现** `AssignmentHandler` 接口
- ✅ 所有 Handler 实现类必须放在 `mldong-wf-core` 模块中
- ✅ 业务逻辑通过 **API 调用** 委托给业务模块

**第一步：在 mldong-wf-core 中创建实现类**

```java
package com.mldong.modules.wf.flow.handlers;

import cn.hutool.core.util.ObjectUtil;
import cn.hutool.extra.spring.SpringUtil;
import com.mldong.modules.wf.engine.AssignmentHandler;
import com.mldong.modules.wf.engine.core.Execution;
import com.mldong.modules.wf.engine.model.TaskModel;
import com.mldong.modules.biz.api.XxxApi;  // 通过 API 调用业务模块

import java.util.ArrayList;
import java.util.List;

/**
 * [业务描述]参与者处理类
 * @author your-name
 * @date 2025/xx/xx
 */
public class [YourBiz]AssignmentHandler implements AssignmentHandler {

    @Override
    public List<String> assign(TaskModel model, Execution execution) {
        List<String> userIds = new ArrayList<>();
        
        // 通过 API 调用业务模块获取参与者
        XxxApi xxxApi = SpringUtil.getBean(XxxApi.class);
        
        // 方式1：从表单字段获取
        Object fieldValue = execution.getArgs().get("[fieldKey]");
        if (ObjectUtil.isNotEmpty(fieldValue)) {
            // 调用业务 API 处理
            userIds = xxxApi.getApproverIds(fieldValue.toString());
        }
        
        // 方式2：从流程实例获取发起人
        // String operator = execution.getProcessInstance().getOperator();
        // userIds = xxxApi.getDeptLeaderIds(operator);
        
        return userIds;
    }

    @Override
    public String getMessage() {
        return "[显示在流程设计器下拉中的名称]";
    }

    @Override
    public int getOrder() {
        return 100;  // 排序权重，数字越小越靠前
    }
}
```

**第二步：无需手动注册！**

系统通过 `AssignmentHandlerScanner` 自动扫描：
- 扫描范围：`com.mldong` 包下所有类
- 注册为数据字典：`wf_assignment_handler`
- 流程设计器自动从数据字典读取，显示在下拉框中

### 1.4 使用方式

在流程设计器中配置任务节点：
```json
{
  "id": "task1",
  "type": "snaker:task",
  "properties": {
    "assignmentHandler": "com.mldong.modules.[your-module].flow.handlers.[YourBiz]AssignmentHandler"
  }
}
```

前端流程设计器会从数据字典 `wf_assignment_handler` 读取所有可用的 AssignmentHandler 供选择。

### 1.5 扩展示例

**场景：项目审批需要根据项目表中的项目经理ID分配任务**

```java
package com.mldong.modules.biz.flow.handlers;

import cn.hutool.core.util.ObjectUtil;
import cn.hutool.extra.spring.SpringUtil;
import com.mldong.modules.biz.api.ProjectApi;
import com.mldong.modules.wf.engine.AssignmentHandler;
import com.mldong.modules.wf.engine.core.Execution;
import com.mldong.modules.wf.engine.model.TaskModel;

import java.util.ArrayList;
import java.util.List;

/**
 * 项目经理审批人处理类
 * 根据表单中的项目ID，查询项目表获取项目经理作为审批人
 * @author developer
 * @date 2025/01/01
 */
public class ProjectManagerAssignmentHandler implements AssignmentHandler {

    @Override
    public List<String> assign(TaskModel model, Execution execution) {
        List<String> userIds = new ArrayList<>();
        
        // 从表单获取项目ID
        Object projectId = execution.getArgs().get("projectId");
        if (ObjectUtil.isEmpty(projectId)) {
            return userIds;
        }
        
        // 调用业务 API 查询项目信息
        ProjectApi projectApi = SpringUtil.getBean(ProjectApi.class);
        String managerId = projectApi.getProjectManagerId(projectId.toString());
        
        if (ObjectUtil.isNotEmpty(managerId)) {
            userIds.add(managerId);
        }
        
        return userIds;
    }

    @Override
    public String getMessage() {
        return "项目经理审批";
    }

    @Override
    public int getOrder() {
        return 100;
    }
}
```

**配合的 API 定义（在 mldong-biz-api 中）：**
```java
package com.mldong.modules.biz.api;

/**
 * 项目管理 API
 */
public interface ProjectApi {
    /**
     * 根据项目ID获取项目经理ID
     * @param projectId 项目ID
     * @return 项目经理用户ID
     */
    String getProjectManagerId(String projectId);
}
```

**API 实现（在 mldong-biz-core 中）：**
```java
package com.mldong.modules.biz.provider;

import cn.hutool.core.util.ObjectUtil;
import com.mldong.modules.biz.api.ProjectApi;
import com.mldong.modules.biz.mapper.ProjectMapper;
import org.springframework.stereotype.Component;

/**
 * 项目 API 提供者
 * @author developer
 * @date 2025/01/01
 */
@Component
public class ProjectProvider implements ProjectApi {
    
    private final ProjectMapper projectMapper;
    
    public ProjectProvider(ProjectMapper projectMapper) {
        this.projectMapper = projectMapper;
    }
    
    @Override
    public String getProjectManagerId(String projectId) {
        // 查询项目表，获取项目经理ID
        Project project = projectMapper.selectById(projectId);
        if (ObjectUtil.isNotEmpty(project)) {
            return project.getManagerId();
        }
        return null;
    }
}
```

### 1.6 注意事项

1. **必须有public无参构造函数** - Scanner 通过反射实例化
2. **实现三个方法**：`assign()`, `getMessage()`, `getOrder()`
3. **返回用户ID列表** - 支持多个审批人（会签/或签由 TaskModel 的 performType 控制）
4. **跨模块调用使用 API** - 如 `DeptApi`, `UserApi`, `ProjectApi`，禁止直接依赖其他模块的 Service
5. **使用 api-provider 技能** - 当需要跨模块调用时，先使用 api-provider 技能创建 API 接口
6. **API 实现命名规范**：
   - 命名：`{模块名}Provider`（如 `ProjectProvider`、`LeaveApprovalProvider`）
   - 包位置：`com.mldong.modules.{module}.provider`
   - 注解：使用 `@Component`（不是 `@Service`）
   - 依赖注入：使用 `private final` + 构造函数

---

## 2. FlowInterceptor - 节点拦截器

### 2.1 用途
在节点执行前后拦截，进行数据处理、日志记录、权限校验等。

### 2.2 拦截器类型

**三种拦截器：**

| 类型 | 配置方式 | 触发时机 | 作用范围 | 实现方式 |
|------|---------|---------|---------|---------|
| **节点拦截器** | 流程设计器配置（节点属性） | 节点执行前后 | 单个节点 | 反射实例化，从 JSON 解析 |
| **流程拦截器** | 流程设计器配置（流程属性） | 所有节点执行前后 | 全局（所有节点） | 反射实例化，从 JSON 解析 |
| **任务拦截器** | Spring `@Component` 注解 | 创建任务时 | 全局（所有任务） | Spring 容器管理，从 ServiceContext 获取 |

**优先级规则：**
- ✅ 节点配置了拦截器 → 使用节点的，流程的不生效
- ✅ 节点未配置拦截器 → 继承流程的拦截器
- ✅ 任务拦截器始终生效（与节点/流程拦截器独立）

**任务拦截器使用场景：**
- 发送消息通知（短信、邮件、系统消息）
- 追加操作日志
- 任务创建时的业务处理
- 给参与者发送待办提醒

### 2.3 已有实现（3 个）

| 类名 | getMessage() | 用途 |
|------|-------------|------|
| `PersistPreInterceptor` | 持久化前置拦截器 | 节点执行前保存数据 |
| `PersistPostInterceptor` | 持久化后置拦截器 | 节点执行后保存数据 |
| `SurrogateInterceptor` | 委托拦截器 | 处理任务委托逻辑 |

**文件位置：** `mldong-wf-core/src/main/java/com/mldong/modules/wf/flow/interceptors/`

### 2.4 实现步骤

```java
package com.mldong.modules.[your-module].flow.interceptors;

import com.mldong.modules.wf.engine.FlowInterceptor;
import com.mldong.modules.wf.engine.core.Execution;
import lombok.extern.slf4j.Slf4j;

/**
 * [业务描述]拦截器
 * @author your-name
 * @date 2025/xx/xx
 */
@Slf4j
public class [YourBiz]Interceptor implements FlowInterceptor {

    @Override
    public void intercept(Execution execution) {
        // 拦截逻辑
        // execution.getArgs() - 表单数据
        // execution.getProcessTask() - 当前任务
        // execution.getNodeModel() - 当前节点模型
        
        log.info("[YourBiz]Interceptor 执行: {}", execution.getArgs());
    }

    @Override
    public String getMessage() {
        return "[显示在流程设计器中的名称]";
    }

    @Override
    public int getOrder() {
        return 100;  // 排序权重
    }
}
```

**自动注册：** `FlowInterceptorScanner` 自动扫描，无需手动注册。

**⚠️ 重要：后置拦截器防重复执行**

由于工作流引擎执行链的特殊性，**后置拦截器可能被多次触发，且 `execution.nodeModel` 会被更新**：

```
执行顺序：
1. 节点A execute()
2. 转移 → 节点B execute()
3. 转移 → 结束节点 execute()
4. 结束节点后置拦截器触发
   → execution.nodeModel = EndModel ✅
   → 判断：是结束节点，执行业务逻辑
   
5. 节点B 后置拦截器触发
   → execution.nodeModel = EndModel ⚠️（已经被更新成结束节点了！）
   → 判断：也认为是结束节点，又执行业务逻辑 ❌ 重复！
   
6. 节点A 后置拦截器触发
   → execution.nodeModel = EndModel ⚠️（还是 EndModel！）
   → 判断：还认为是结束节点，再次执行业务逻辑 ❌ 又重复！
```

**典型场景（PersistPostInterceptor）：**
- 本意：只在结束节点持久化数据一次
- 问题：所有节点的后置拦截器都判断 `instanceof EndModel` 为 true
- 结果：数据被重复插入多次

**防重复执行示例（参考 PersistPostInterceptor）：**

```java
@Override
public void intercept(Execution execution) {
    // 防重复标记：使用流程实例ID作为key
    String key = StrUtil.format("__my_interceptor_executed_{}", execution.getProcessInstanceId());
    if(execution.getArgs().get(key, false)){
        return;  // 已执行，直接返回
    }
    execution.getArgs().put(key, true);  // 标记已执行
    
    // 业务逻辑（安全执行，只会执行一次）
    // ...
}
```

### 2.6 任务拦截器（特殊）

任务拦截器用于在**创建任务时**执行全局拦截逻辑，与节点/流程拦截器不同：

**实现方式：**
```java
package com.mldong.modules.wf.flow.interceptors;

import com.mldong.modules.wf.engine.FlowInterceptor;
import com.mldong.modules.wf.engine.core.Execution;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * 全局任务创建拦截器
 * 在创建任务时触发，用于发送消息、记录日志等
 * @author developer
 * @date 2025/01/01
 */
@Slf4j
@Component  // 必须使用 @Component 注解
public class TaskCreateInterceptor implements FlowInterceptor {

    @Override
    public void intercept(Execution execution) {
        // 在创建任务时执行
        execution.getProcessTaskList().forEach(processTask -> {
            log.info("创建任务: {} - {}", processTask.getTaskName(), processTask.getDisplayName());
            
            // 可以执行：
            // - 发送消息通知
            // - 记录操作日志
            // - 发送待办提醒
        });
    }
}
```

**关键区别：**
1. **必须使用 `@Component`** - 由 Spring 容器管理
2. **不在流程 JSON 中配置** - 自动全局生效
3. **触发时机** - 在 `CreateTaskHandler` 创建任务后调用
4. **获取方式** - 通过 `ServiceContext.findList(FlowInterceptor.class)` 获取所有实例

**适用场景：**
- 全局消息通知（短信、邮件、系统消息）
- 任务创建日志记录
- 待办提醒推送

### 2.5 使用方式

**节点拦截器配置（针对单个节点）：**
- 配置位置：流程设计器 → 点击节点 → 常规配置 → 节点拦截器
- 配置方式：**文本填写类全路径**（未注册为数据字典）

```json
{
  "id": "task1",
  "type": "snaker:task",
  "properties": {
    "preInterceptors": "com.mldong.modules.biz.flow.interceptors.FormValidationInterceptor",
    "postInterceptors": "com.mldong.modules.biz.flow.interceptors.DataSyncInterceptor"
  }
}
```

**流程拦截器配置（全局生效）：**
- 配置位置：流程设计器 → 点击画布空白处 → 流程属性 → 节点前置/后置拦截器
- 配置方式：**下拉框选择**（已注册为数据字典）
  - 前置拦截器：`wf_flow_interceptor_pre_process`
  - 后置拦截器：`wf_flow_interceptor_post_process`

```json
{
  "type": "snaker:process",
  "properties": {
    "preInterceptors": "com.mldong.modules.wf.flow.interceptors.PersistPreInterceptor",
    "postInterceptors": "com.mldong.modules.wf.flow.interceptors.PersistPostInterceptor"
  },
  "nodes": [
    // ...
  ]
}
```

**多个拦截器（英文逗号分隔）：**
```json
{
  "properties": {
    "preInterceptors": "com.mldong.interceptor.Interceptor1,com.mldong.interceptor.Interceptor2"
  }
}
```

---

## 3. DecisionHandler - 条件路由决策

### 3.1 用途
根据表单数据或业务规则，动态决定流程走向哪个分支节点。

### 3.2 实现方式

```java
package com.mldong.modules.[your-module].flow.decisions;

import com.mldong.modules.wf.engine.DecisionHandler;
import com.mldong.modules.wf.engine.core.Execution;

/**
 * [业务描述]决策处理器
 */
public class [YourBiz]DecisionHandler implements DecisionHandler {

    @Override
    public String decide(Execution execution) {
        // 根据表单数据决定走向
        Object days = execution.getArgs().get("days");
        int dayCount = Integer.parseInt(days.toString());
        
        if (dayCount <= 3) {
            return "部门审批";  // 返回下一节点的 name
        } else {
            return "总经理审批";
        }
    }
}
```

### 3.3 JSON 配置

**当前实现（文本填写类名）：**

在流程设计器中，决策节点的 `decisionHandler` 属性通过文本填写类全路径：

```json
{
  "id": "decision1",
  "type": "snaker:decision",
  "properties": {
    "decisionHandler": "com.mldong.modules.biz.flow.decisions.LeaveDecisionHandler"
  }
}
```

**未来优化（参考拦截器扫描机制）：**

后续可能会像 `AssignmentHandlerScanner` 一样，将 `DecisionHandler` 扫描注册为数据字典，流程设计器通过下拉框选择，而不是手动填写类名。

---

## 4. 包结构规范

**重要：所有 Handler/Interceptor 必须放在 mldong-wf-core 模块中**

```
mldong-wf-core/src/main/java/com/mldong/modules/wf/flow
├── handlers/          # AssignmentHandler 实现（统一放这里）
│   ├── DeptLeaderAssignmentHandler.java        # 部门领导
│   ├── FormFieldAssigneeHandler.java           # 表单字段
│   └── [YourBiz]AssignmentHandler.java         # 业务自定义
├── interceptors/      # FlowInterceptor 实现
│   ├── PersistPreInterceptor.java
│   └── [YourBiz]Interceptor.java
└── decisions/         # DecisionHandler 实现
    └── [YourBiz]DecisionHandler.java
```

**业务模块如何扩展：**
1. 在 `mldong-biz-api` 中定义业务接口（如 `LeaveApprovalApi.getApproverIds()`）
2. 在 `mldong-biz-core` 中实现该接口
3. 在 `mldong-wf-core` 中创建 Handler，调用业务 API

**命名规范：**
- AssignmentHandler：`{业务}AssignmentHandler` 或 `{业务}AssigneeHandler`
- FlowInterceptor：`{业务}Interceptor`
- DecisionHandler：`{业务}DecisionHandler`

---

## 5. 在业务代码中发起流程

### 5.1 通过 API 发起流程

业务模块通过 `WfFlowEngineApi` 发起流程：

```java
package com.mldong.modules.biz.service.impl;

import cn.hutool.core.lang.Dict;
import com.mldong.modules.biz.service.LeaveApplyService;
import com.mldong.modules.wf.api.WfFlowEngineApi;
import com.mldong.modules.wf.enums.FlowConst;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class LeaveApplyServiceImpl implements LeaveApplyService {
    
    private final WfFlowEngineApi wfFlowEngineApi;
    
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void submitLeaveApply(LeaveApplyParam param) {
        // 1. 保存业务数据
        LeaveApply leaveApply = new LeaveApply();
        leaveApply.setDays(param.getDays());
        leaveApply.setReason(param.getReason());
        leaveApplyMapper.insert(leaveApply);
        
        // 2. 发起流程
        Dict args = Dict.create();
        // 表单数据必须使用 f_ 前缀
        args.put("f_days", param.getDays());
        args.put("f_reason", param.getReason());
        args.put("f_applyId", leaveApply.getId());
        
        // 通过流程名称发起（推荐使用最新版本）
        Dict result = wfFlowEngineApi.startAndExecute("leave_apply", args);
        
        // 或通过流程定义ID发起
        // Dict result = wfFlowEngineApi.startAndExecute(processDefineId, args);
    }
}
```

**重要：`startAndExecute` 的执行逻辑**

流程设计时，**第一个任务节点默认是发起人节点**，会自动执行：

```
开始节点 → 发起人节点（自动执行） → 审批节点 → 结束节点
```

- `start` - 启动流程实例
- `Execute` - 自动执行第一个任务节点（发起人节点），无需人工操作
- 流程会自动从发起人节点流转到下一个审批节点

**业务模块发起流程时，只需调用 `startAndExecute` 即可，不需要手动执行第一个节点。**

### 5.2 参数说明

**args 参数格式：**

| 参数名 | 类型 | 必填 | 说明 | 示例 |
|-------|------|------|------|------|
| `f_xxx` | Object | 否 | 表单数据（必须使用 `f_` 前缀） | `f_days`, `f_reason` |
| `f_nextNodeOperator` | String | 否 | 指定下一步操作人（多个用逗号分隔） | `"userId1,userId2"` |
| `f_ccActors` | String | 否 | 指定抄送人（多个用逗号分隔） | `"userId1,userId2"` |
| `processDefineId` | Long | 条件 | 流程定义ID（通过ID发起时必填） | `123456` |
| `processDefineName` | String | 条件 | 流程名称（通过名称发起时必填） | `"leave_apply"` |
| `submitType` | Integer | 否 | 提交类型（10：同意） | `ProcessSubmitTypeEnum.AGREE.getCode()` |

**返回值：**
```java
Dict result = wfFlowEngineApi.startAndExecute("leave_apply", args);

// 返回内容
result.getLong("processInstanceId");  // 流程实例ID
result.getLong("processTaskId");      // 当前任务ID
```

### 5.3 指定下一步操作人

如果需要指定下一步的操作人：

```java
Dict args = Dict.create();
args.put("f_days", 5);
args.put("f_reason", "请假");

// 指定下一步操作人（推荐使用常量）
args.put(FlowConst.PROCESS_START_NEXT_NODE_OPERATOR, "userId1,userId2");

wfFlowEngineApi.startAndExecute("leave_apply", args);
```

**注意：** 
- 流程启动时使用 `FlowConst.PROCESS_START_NEXT_NODE_OPERATOR`（值为 `f_nextNodeOperator`）
- 任务执行时使用 `FlowConst.NEXT_NODE_OPERATOR`（值为 `tf_nextNodeOperator`）
- **推荐使用常量，不要硬编码字符串**

### 5.4 常见场景

**场景1：定时任务自动发起流程**
```java
package com.mldong.modules.biz.tasks;

import cn.hutool.core.lang.Dict;
import com.mldong.modules.wf.api.WfFlowEngineApi;
import com.mldong.timer.TimerTaskRunner;
import com.mldong.web.LoginUser;
import com.mldong.web.LoginUserHolder;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 每月自动发起报销流程
 */
@Component
@RequiredArgsConstructor
public class MonthlyExpenseTaskRunner implements TimerTaskRunner {
    
    private final WfFlowEngineApi wfFlowEngineApi;
    
    @Override
    public void action() {
        try {
            // 定时任务没有登录上下文，需要临时设置系统用户
            LoginUser systemUser = new LoginUser();
            systemUser.setId(0L);  // 0表示系统自动
            systemUser.setUserName("system_auto");
            systemUser.setRealName("系统自动");
            LoginUserHolder.set(systemUser);
            
            Dict args = Dict.create();
            args.put("f_month", "2025-01");
            args.put("f_amount", calculateAmount());
            
            wfFlowEngineApi.startAndExecute("monthly_expense", args);
        } finally {
            // 重要：清除用户上下文，避免内存泄漏
            LoginUserHolder.remove();
        }
    }
    
    @Override
    public String getCron() {
        // 每月1号凌晨1点执行
        return "0 0 1 1 * ?";
    }
    
    @Override
    public boolean isXxlJob() {
        return false;
    }
    
    @Override
    public String getName() {
        return "每月自动报销流程";
    }
    
    private BigDecimal calculateAmount() {
        // 计算报销金额
        return BigDecimal.ZERO;
    }
}
```

**注意：** 定时任务中没有登录上下文，`LoginUserHolder.getUserId()` 会返回 `0L`（系统用户）。如果需要指定具体用户，可以在 `action()` 方法中临时设置：
```java
try {
    LoginUser user = new LoginUser();
    user.setId(1L);  // 指定用户ID
    user.setUserName("admin");
    user.setRealName("管理员");
    LoginUserHolder.set(user);
    
    // 发起流程
    wfFlowEngineApi.startAndExecute("process_name", args);
} finally {
    LoginUserHolder.remove();  // 必须清除
}
```

**场景2：其他系统回调触发流程**
```java
@RestController
public class PaymentCallbackController {
    
    @Autowired
    private WfFlowEngineApi wfFlowEngineApi;
    
    @PostMapping("/payment/callback")
    public void onPaymentSuccess(@RequestBody PaymentCallback callback) {
        Dict args = Dict.create();
        args.put("f_orderId", callback.getOrderId());
        args.put("f_amount", callback.getAmount());
        
        wfFlowEngineApi.startAndExecute("delivery_process", args);
    }
}
```

---

## 6. 前端流程设计器集成

### 6.1 数据字典自动注册

**AssignmentHandler：**

系统启动时，`AssignmentHandlerScanner` 会将所有实现类注册为数据字典：

```java
// 字典标识
dictModel.setDictKey("wf_assignment_handler");

// 字典项
dictItem.setName(item.getMessage());              // 显示名称：流程发起人
dictItem.setDictItemValue(item.getClass().getName()); // 值：com.mldong...OperatorAssignmentHandler
```

**FlowInterceptor：**

系统启动时，通过 `PreProcessCustomService` 和 `PostProcessCustomService` 分别注册**流程拦截器**：

| 服务类 | 数据字典 Key | 过滤规则 | 配置方式 |
|-------|-------------|----------|----------|
| `PreProcessCustomService` | `wf_flow_interceptor_pre_process` | 类名包含 "Pre" | 下拉框选择（画布右键 → 流程属性） |
| `PostProcessCustomService` | `wf_flow_interceptor_post_process` | 类名包含 "Post" | 下拉框选择（画布右键 → 流程属性） |

**注意：**
1. **流程拦截器**（画布右键配置）：已注册为数据字典，通过下拉框选择
2. **节点拦截器**（节点属性配置）：**未注册**为数据字典，需文本填写类全路径
3. 拦截器命名时必须包含 `Pre` 或 `Post`（如 `PersistPreInterceptor`、`PersistPostInterceptor`）

---

## 7. 执行顺序说明

### 7.1 getOrder() 的作用

- **AssignmentHandler**：数字越小，在下拉框中越靠前
- **FlowInterceptor**：数字越小，越先执行
- **DecisionHandler**：无 getOrder() 方法

### 7.2 建议排序

- 系统内置 Handler：-9999 ~ 99
- 业务自定义 Handler：100+
- 避免冲突：使用 100、200、300 等间隔

---

## 8. 调试技巧

### 8.1 查看已注册的 Handler

```java
@Autowired
private AssignmentHandlerScanner scanner;

// 查看列表
List<AssignmentHandler> handlers = scanner.getAssignmentHandlerList();
handlers.forEach(h -> {
    log.info("{} - {} - {}", h.getClass().getName(), h.getMessage(), h.getOrder());
});
```

### 8.2 流程执行日志

```properties
logging.level.com.mldong.modules.wf=DEBUG
```

---

## 9. 常见错误

### 9.1 Handler 未出现在流程设计器

- 检查是否在 `com.mldong` 包下
- 检查是否有 public 无参构造函数
- 检查是否实现了 AssignmentHandler 接口
- 重启应用触发 Scanner

### 9.2 跨模块依赖错误

```
错误：Cannot resolve symbol 'SomeService'
原因：直接依赖了其他模块的 Service
解决：使用 API 接口，如 DeptApi、UserApi
```

---

## 相关文档

- [mldong工作流引擎核心设计文档](https://doc.mldong.com/mldong/wf/wf_base.html)
