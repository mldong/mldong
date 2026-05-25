---
name: workflow-extension
description: 生成符合 mldong 工作流引擎规范的 AssignmentHandler、FlowInterceptor、DecisionHandler 扩展类。当用户需要创建工作流扩展类、自定义参与者处理、拦截器、决策处理器时使用。
version: ['boot2', 'boot3']
platform: ['qoder', 'cursor', 'trae', 'copilot', 'windsurf']
module: ['wf']
company: ['public', 'private']
jdk: ['8', '17']
priority: medium
---

# 工作流扩展开发技能

> 生成符合 mldong 工作流引擎规范的 AssignmentHandler、FlowInterceptor、DecisionHandler 扩展类。

## 使用场景

当用户需要：
- 为流程任务节点动态分配参与者
- 在节点执行前后添加拦截逻辑
- 根据表单数据动态决定流程走向
- 扩展工作流引擎的参与者处理机制

## 架构约束（重要！）

由于 `AssignmentHandler`、`FlowInterceptor` 接口定义在 `mldong-wf-core` 层（不在 API 层）：
- ❌ 业务模块（如 `mldong-biz-core`）**不能直接实现**这些接口
- ✅ 所有 Handler/Interceptor 必须放在 `mldong-wf-core` 模块中
- ✅ 业务逻辑通过 **API 调用** 委托给业务模块

**扩展流程：**
1. 在 `mldong-{biz}-api` 中定义业务接口（如 `LeaveApprovalApi.getApproverIds()`）
2. 在 `mldong-{biz}-core` 中实现该接口
3. 在 `mldong-wf-core` 中创建 Handler，调用业务 API

## 技能说明

mldong 工作流引擎已实现自动扫描注册机制，开发者只需按规范实现接口，系统自动将其注册为数据字典供流程设计器使用。

### 系统已实现的 7 个 AssignmentHandler

**在创建新的 AssignmentHandler 之前，先检查是否可以使用已有的处理类！**

| 处理类 | getMessage() | 使用场景 |
|--------|-------------|----------|
| `OperatorAssignmentHandler` | 流程发起人 | 发起人节点（第一个任务节点） |
| `ApplicantDeptLeaderAssignmentHandler` | 发起人所属部门经理 | 根据**发起人**的部门找经理 |
| `ApplicantDeptMainLeaderAssignmentHandler` | 发起人所属部门主管 | 根据**发起人**的部门找主管 |
| `DeptLeaderAssignmentHandler` | 当前用户所属部门经理 | 根据**当前审批人**的部门找经理 |
| `DeptMainLeaderAssignmentHandler` | 当前用户所属部门主管 | 根据**当前审批人**的部门找主管 |
| `FormFieldAssigneeHandler` | 根据表单字段值分配参与者 | 表单中有“指定审批人”字段 |
| `TaskRoleAssigneeHandler` | 根据任务节点编码关联角色 | 节点名称=角色编码 |

**核心原则：优先使用已有的处理类，只在业务逻辑特殊时才创建新的！**

## 代码模板

### AssignmentHandler 模板

**完整示例：基于表单字段分配参与者**

```java
package com.mldong.modules.wf.flow.handlers;

import cn.hutool.core.util.ObjectUtil;
import cn.hutool.extra.spring.SpringUtil;
import com.mldong.modules.wf.engine.AssignmentHandler;
import com.mldong.modules.wf.engine.core.Execution;
import com.mldong.modules.wf.engine.model.TaskModel;
import com.mldong.modules.biz.api.[Xxx]Api;  // 调用业务模块 API

import java.util.ArrayList;
import java.util.List;

/**
 * [业务描述]参与者处理类
 * @author [author]
 * @date [date]
 */
public class [Name]AssignmentHandler implements AssignmentHandler {

    @Override
    public List<String> assign(TaskModel model, Execution execution) {
        List<String> userIds = new ArrayList<>();
        
        // 调用业务 API 获取参与者
        [Xxx]Api xxxApi = SpringUtil.getBean([Xxx]Api.class);
        
        // 方式1：从表单字段获取
        Object fieldValue = execution.getArgs().get("[fieldKey]");
        if (ObjectUtil.isNotEmpty(fieldValue)) {
            userIds = xxxApi.getApproverIds(fieldValue.toString());
        }
        
        // 方式2：从流程实例获取发起人
        // String operator = execution.getProcessInstance().getOperator();
        // userIds = xxxApi.getDeptLeaderIds(operator);
        
        // 方式3：调用 API 查询用户
        // DeptApi deptApi = SpringUtil.getBean(DeptApi.class);
        // Dict dept = deptApi.findById(deptId);
        // String leaderIds = dept.getStr("leaderIds");
        // if (ObjectUtil.isNotEmpty(leaderIds)) {
        //     userIds.addAll(CollectionUtil.newArrayList(leaderIds.split(",")));
        // }
        
        return userIds;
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

**命名规范：**
- 类名：`{业务}AssignmentHandler` 或 `{业务}AssigneeHandler`
- 包名：**必须**是 `com.mldong.modules.wf.flow.handlers`（在 mldong-wf-core 中）

**关键点：**
1. 必须有 public 无参构造函数
2. 返回用户ID列表（String类型）
3. `getMessage()` 返回显示名称
4. `getOrder()` 返回排序权重（建议 100+，避免与系统内置冲突）

### FlowInterceptor 模板

```java
package com.mldong.modules.wf.flow.interceptors;

import com.mldong.modules.wf.engine.FlowInterceptor;
import com.mldong.modules.wf.engine.core.Execution;
import lombok.extern.slf4j.Slf4j;

/**
 * [业务描述]拦截器
 * @author [author]
 * @date [date]
 */
@Slf4j
public class [Name]Interceptor implements FlowInterceptor {

    @Override
    public void intercept(Execution execution) {
        // 拦截逻辑
        log.info("[Name]Interceptor 执行: {}", execution.getArgs());
        
        // 可访问：
        // execution.getArgs() - 表单数据
        // execution.getProcessTask() - 当前任务
        // execution.getNodeModel() - 当前节点模型
    }

    @Override
    public String getMessage() {
        return "[显示在流程设计器中的名称]";
    }

    @Override
    public int getOrder() {
        return 100;
    }
}
```

**⚠️ 后置拦截器防重复执行（重要！）**

由于工作流执行链的特殊性，后置拦截器可能被多次触发，且 `execution.nodeModel` 会被更新为最后执行的节点：

```
结束节点 execute()
  → 结束节点后置拦截器（nodeModel = EndModel）✅
  → 审批节点后置拦截器（nodeModel = EndModel）⚠️ 被更新了！
  → 开始节点后置拦截器（nodeModel = EndModel）⚠️ 被更新了！
```

如果通过 `instanceof EndModel` 判断，**所有节点都会认为自己是结束节点**，导致业务逻辑重复执行！

必须添加防重复标记：

```java
@Override
public void intercept(Execution execution) {
    // 防重复标记
    String key = StrUtil.format("__my_interceptor_executed_{}", execution.getProcessInstanceId());
    if(execution.getArgs().get(key, false)){
        return;  // 已执行，直接返回
    }
    execution.getArgs().put(key, true);  // 标记已执行
    
    // 业务逻辑（安全执行，只会执行一次）
}
```

**配置方式：**
- **节点拦截器**：流程设计器 → 点击节点 → 常规配置 → 节点拦截器 → **文本填写类全路径**
- **流程拦截器**：流程设计器 → 点击画布空白 → 流程属性 → 节点前置/后置拦截器 → **下拉框选择**
- 多个拦截器用英文逗号分隔
- 节点拦截器优先级高于流程拦截器

**注意：**
- 流程拦截器已注册为数据字典，通过下拉框选择
  - 前置：`wf_flow_interceptor_pre_process`（类名需包含 "Pre"）
  - 后置：`wf_flow_interceptor_post_process`（类名需包含 "Post"）
- 节点拦截器未注册数据字典，需手动填写类全路径

**任务拦截器（特殊）：**
任务拦截器在创建任务时触发，用于全局消息通知、日志记录等。

```java
package com.mldong.modules.wf.flow.interceptors;

import com.mldong.modules.wf.engine.FlowInterceptor;
import com.mldong.modules.wf.engine.core.Execution;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * 全局任务创建拦截器
 * @author [author]
 * @date [date]
 */
@Slf4j
@Component  // 必须使用 @Component
public class [Name]Interceptor implements FlowInterceptor {

    @Override
    public void intercept(Execution execution) {
        // 在创建任务时执行
        execution.getProcessTaskList().forEach(processTask -> {
            log.info("创建任务: {}", processTask.getTaskName());
            // 发送消息、记录日志等
        });
    }
}
```

**拦截器类型对比：**
- **节点拦截器**：流程设计器配置，节点执行时触发
- **流程拦截器**：流程设计器配置，全局节点执行时触发
- **任务拦截器**：`@Component` 注解，创建任务时触发

### DecisionHandler 模板

```java
package com.mldong.modules.wf.flow.decisions;

import com.mldong.modules.wf.engine.DecisionHandler;
import com.mldong.modules.wf.engine.core.Execution;

/**
 * [业务描述]决策处理器
 * @author [author]
 * @date [date]
 */
public class [Name]DecisionHandler implements DecisionHandler {

    @Override
    public String decide(Execution execution) {
        // 根据表单数据决定走向
        Object field = execution.getArgs().get("[fieldKey]");
        
        if ([condition]) {
            return "[下一节点name]";
        } else {
            return "[另一节点name]";
        }
    }

    @Override
    public String getMessage() {
        return "[决策处理器说明]";
    }

    @Override
    public int getOrder() {
        return 100;
    }
}
```

**JSON 配置：**

当前通过文本填写类全路径：
```json
{
  "id": "decision1",
  "type": "snaker:decision",
  "properties": {
    "decisionHandler": "com.mldong.modules.biz.flow.decisions.[Name]DecisionHandler"
  }
}
```

后续可能会扫描注册为数据字典，通过下拉框选择。

## 使用示例

### 示例1：创建项目审批人处理器

**用户输入：**
> 帮我创建一个项目审批的 AssignmentHandler，根据表单中的项目ID查询项目经理作为审批人

**生成代码：**

**第一步：使用 api-provider 技能创建 API 接口**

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

**第二步：创建 AssignmentHandler**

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

### 示例2：创建表单数据校验拦截器

**用户输入：**
> 创建一个在提交前校验表单必填字段的拦截器

**生成代码：**

```java
package com.mldong.modules.biz.flow.interceptors;

import cn.hutool.core.util.ObjectUtil;
import com.mldong.modules.wf.engine.FlowInterceptor;
import com.mldong.modules.wf.engine.core.Execution;
import lombok.extern.slf4j.Slf4j;

/**
 * 表单数据校验拦截器
 * @author developer
 * @date 2025/01/01
 */
@Slf4j
public class FormValidationInterceptor implements FlowInterceptor {

    @Override
    public void intercept(Execution execution) {
        // 校验必填字段
        String reason = execution.getArgs().getStr("reason");
        if (ObjectUtil.isEmpty(reason)) {
            throw new RuntimeException("请假事由不能为空");
        }
        
        log.info("表单数据校验通过");
    }

    @Override
    public String getMessage() {
        return "表单数据校验";
    }

    @Override
    public int getOrder() {
        return 50;  // 前置执行
    }
}
```

## 注意事项

1. **自动注册机制** - 无需手动注册，系统启动时自动扫描
2. **包位置要求** - 必须在 `com.mldong` 包下
3. **跨模块调用** - 使用 API 接口，禁止直接依赖其他模块的 Service
4. **使用 api-provider 技能** - 当需要跨模块调用时，先使用 api-provider 技能创建 API 接口
5. **API 实现命名规范** - API 实现类命名为 `{模块名}Provider`，放在 `provider` 包下，使用 `@Component` 注解
6. **反射实例化** - 必须有无参构造函数
7. **返回类型** - `assign()` 必须返回 `List<String>`（用户ID列表）

## 已有实现参考

**AssignmentHandler（7个）：**
- `OperatorAssignmentHandler` - 流程发起人
- `ApplicantDeptLeaderAssignmentHandler` - 发起人所属部门经理
- `ApplicantDeptMainLeaderAssignmentHandler` - 发起人所属部门主管
- `DeptLeaderAssignmentHandler` - 当前用户所属部门经理
- `DeptMainLeaderAssignmentHandler` - 当前用户所属部门主管
- `FormFieldAssigneeHandler` - 根据表单字段值分配
- `TaskRoleAssigneeHandler` - 根据节点编码关联角色

**FlowInterceptor（3个）：**
- `PersistPreInterceptor` - 持久化前置拦截器
- `PersistPostInterceptor` - 持久化后置拦截器
- `SurrogateInterceptor` - 委托拦截器

**文件位置：** `mldong-wf-core/src/main/java/com/mldong/modules/wf/flow/`

## 相关文档

- [工作流扩展开发规范](../../rules/workflow-rules.md) - 规则会在编辑 mldong-wf-core 模块代码时自动触发
- [工作流设计器技能](../workflow-designer/SKILL.md) - 生成流程定义 JSON
- [工作流数据持久化技能](../workflow-persist/SKILL.md) - 配置流程数据入库
- [API Provider 技能](../api-provider/SKILL.md) - 跨模块 API 接口定义
