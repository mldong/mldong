---
name: workflow-extension
description: 生成符合 jeeflow 引擎规范的 AssignmentHandler、CandidateHandler、FlowInterceptor、DecisionHandler 扩展类。当用户需要创建工作流扩展类、自定义参与者处理、候选人、拦截器、决策处理器时使用。
version: ['boot2', 'boot3']
platform: ['qoder', 'cursor', 'trae', 'copilot', 'windsurf']
module: ['wf']
company: ['public', 'private']
jdk: ['8', '17']
priority: medium
---

# 工作流扩展开发技能

> 2026-12-13 起本分支工作流由 **jeeflow 集成版**（`jeeflow-java 1.8.66`）驱动，内置引擎已归档。
> 扩展接口全部来自 `com.mldong.jeeflow.*`；旧的内置类（`com.mldong.modules.wf.engine.*`、`AssignmentHandlerScanner`）已不存在。

## 使用场景

当用户需要：
- 为流程任务节点动态分配参与者
- 定义任务候选办理人
- 在节点执行前后添加拦截逻辑
- 根据表单数据动态决定流程走向
- 扩展工作流引擎的参与者处理机制

## 架构约束（重要！）

- 引擎接口在 `jeeflow-java` 依赖里：`com.mldong.jeeflow.interceptor.{AssignmentHandler, CandidateHandler, FlowInterceptor, DecisionHandler}`。
- 扩展类放在**其依赖所在的模块**：需要调 biz API 就放 biz-core（推荐），纯引擎扩展可放 mldong-wf-core；引擎按**类全限定名反射加载**，不依赖 Spring 注解。
- 业务逻辑仍走 API 解耦：`mldong-{biz}-api` 定义接口 → `mldong-{biz}-core` 实现 → Handler 调 API。
- 必须 public 无参构造函数（模型级反射实例化）。

## 接口签名（jeeflow）

```java
public interface AssignmentHandler { String assign(Execution execution); }              // 逗号分隔的用户ID串
public interface CandidateHandler  { List<Candidate> handle(TaskModel model); }
public interface FlowInterceptor   { void intercept(Execution execution); }
public interface DecisionHandler   { String decide(Execution execution); }              // 返回目标节点 id
```

`Execution` 常用访问器：`getArgs()`（`FlowData`，表单 `f_*`/`tf_*`）、`getProcessInstance()`、`getProcessModel()`、`getNodeModel()`、`getProcessInstanceId()`、`getOperator()`、`getEngine()`。

## 已内置的处理类（优先复用）

**AssignmentHandler（字典 `wf_assignment_handler`，前缀 `com.mldong.jeeflow.interceptor.impl.`）：**

| 处理类 | 显示名 | 使用场景 |
|--------|--------|----------|
| `OperatorAssignmentHandler` | 流程发起人 | 发起人节点 |
| `OrgUserAssignmentHandlers$ApplicantDeptLeaderAssignmentHandler` | 发起人所属部门经理 | 按发起人部门取经理 |
| `OrgUserAssignmentHandlers$ApplicantDeptMainLeaderAssignmentHandler` | 发起人所属部门分管领导 | 按发起人部门取分管领导 |
| `OrgUserAssignmentHandlers$DeptLeaderAssignmentHandler` | 当前用户所属部门经理 | 按当前审批人部门取经理 |
| `OrgUserAssignmentHandlers$DeptMainLeaderAssignmentHandler` | 当前用户所属部门分管领导 | 按当前审批人部门取分管领导 |
| `FormFieldAssigneeHandler` | 根据表单字段值分配参与者 | 表单里指定审批人 |
| `OrgUserAssignmentHandlers$TaskRoleAssigneeHandler` | 根据任务节点唯一编码关联角色分配参与者 | 节点 id = 角色编码 |
| `OrgUserAssignmentHandlers$TaskPostAssigneeHandler` | 根据任务节点唯一编码关联岗位分配参与者 | 节点 id = 岗位编码 |
| `FormUserDeptLeaderAssignmentHandler` | 表单指定用户所属部门经理 | HR 代提交 |
| `FormUserDeptMainLeaderAssignmentHandler` | 表单指定用户所属部门分管领导 | HR 代提交 |
| `FormDeptLeaderAssignmentHandler` | 表单指定部门负责人 | 表单选部门 |
| `FormDeptMainLeaderAssignmentHandler` | 表单指定部门分管领导 | 表单选部门 |
| `FormPostAssignmentHandler` | 表单指定岗位分配参与者 | 表单选岗位 |

**CandidateHandler（字典 `wf_candidate_handler`）：** `GlobalCandidateHandler`、`PostCandidateHandler`、`DeptLeaderCandidateHandler`、`DeptMainLeaderCandidateHandler`、`SameAsAssigneeCandidateHandler`、`FormFieldCandidateHandler`。

**FlowInterceptor：** `com.mldong.jeeflow.persist.interceptor.PersistPostInterceptor`（业务数据入库）、`com.mldong.jeeflow.interceptor.impl.SurrogateInterceptor`（委托）。

## 代码模板

### AssignmentHandler

```java
package com.mldong.modules.biz.flow.handlers;

import cn.hutool.core.util.ObjectUtil;
import cn.hutool.extra.spring.SpringUtil;
import com.mldong.jeeflow.core.Execution;
import com.mldong.jeeflow.interceptor.AssignmentHandler;
import com.mldong.modules.biz.api.ProjectApi;

/**
 * 项目经理审批人处理类：按表单 projectId 查项目经理
 */
public class ProjectManagerAssignmentHandler implements AssignmentHandler {

    @Override
    public String assign(Execution execution) {
        Object projectId = execution.getArgs().get("f_projectId");
        if (ObjectUtil.isEmpty(projectId)) {
            return null;
        }
        ProjectApi projectApi = SpringUtil.getBean(ProjectApi.class);
        String managerId = projectApi.getProjectManagerId(projectId.toString());
        return ObjectUtil.isEmpty(managerId) ? null : managerId;   // 多人用英文逗号拼接
    }
}
```

**命名规范：** 类名 `{业务}AssignmentHandler` / `{业务}AssigneeHandler`；包名自定，但同仓保持一致（推荐 `com.mldong.modules.wf.flow.handlers`）。

### CandidateHandler

```java
package com.mldong.modules.wf.flow.candidates;

import com.mldong.jeeflow.domain.Candidate;
import com.mldong.jeeflow.interceptor.CandidateHandler;
import com.mldong.jeeflow.model.TaskModel;

import java.util.Collections;
import java.util.List;

public class ProjectCandidateHandler implements CandidateHandler {
    @Override
    public List<Candidate> handle(TaskModel taskModel) {
        // Candidate 形状见 jeeflow domain.Candidate（actorId/actorName/type）
        return Collections.emptyList();
    }
}
```

### FlowInterceptor

```java
package com.mldong.modules.wf.flow.interceptors;

import com.mldong.jeeflow.core.Execution;
import com.mldong.jeeflow.interceptor.FlowInterceptor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
public class FormValidationInterceptor implements FlowInterceptor {

    @Override
    public void intercept(Execution execution) {
        // execution.getArgs()          - 表单数据（f_* / tf_*）
        // execution.getProcessTask()   - 当前任务（可能为 null）
        // execution.getNodeModel()     - 当前节点模型
        // execution.getProcessInstance()
        log.info("FormValidationInterceptor 执行: {}", execution.getArgs());
    }
}
```

**⚠️ 后置拦截器防重复执行**

后置拦截器可能被多次触发，且 `execution.getNodeModel()` 可能已被更新为最后执行的节点。不要用 `instanceof EndModel` 判断结束；用实例状态与提交类型，并加同链标记：

```java
@Override
public void intercept(Execution execution) {
    if (execution.getProcessInstance() == null) return;
    if (!com.mldong.jeeflow.enums.ProcessInstanceStateEnum.FINISHED.getCode()
            .equals(execution.getProcessInstance().getState())) return;

    String key = "__my_interceptor_executed_" + execution.getProcessInstanceId();
    if (execution.getArgs().get(key) != null) return;
    execution.getArgs().put(key, true);

    // 业务逻辑（只会执行一次）
}
```

**配置方式：**
- 节点拦截器：流程设计器 → 节点 → 常规配置 → 节点拦截器 → 文本填写类全路径（多个英文逗号分隔）。
- 流程拦截器：流程设计器 → 画布空白 → 流程属性 → 前置/后置拦截器 → 从字典选择（`wf_flow_interceptor_pre_process` / `wf_flow_interceptor_post_process`）。
- 任务级全局消息不靠拦截器实现：集成层用引擎事件监听（参考 `WfMessageProcessEventListener`）。

### DecisionHandler

```java
package com.mldong.modules.wf.flow.decisions;

import com.mldong.jeeflow.core.Execution;
import com.mldong.jeeflow.interceptor.DecisionHandler;

public class LeaveDecisionHandler implements DecisionHandler {

    @Override
    public String decide(Execution execution) {
        Object days = execution.getArgs().get("f_days");
        int d = days == null ? 0 : Integer.parseInt(days.toString());
        return d <= 3 ? "dept_approve" : "gm_approve";   // 目标节点 id（不是 text/显示名）
    }
}
```

**JSON 配置：**

```json
{
  "id": "decision1",
  "type": "snaker:decision",
  "properties": {
    "handleClass": "com.mldong.modules.wf.flow.decisions.LeaveDecisionHandler"
  }
}
```

## 注册到设计器字典（可选但推荐）

引擎按类名加载，**不注册也能用**；要让设计器下拉出现该实现，把元数据注册进 `HandlerRegistry`。在**扩展类所在模块的 `@Configuration`** 里加一行（扩展类在 biz-core 就放 biz 的配置类；`WfHandlerRegistryConfig` 只注册 wf-core 内的实现，别为了一行注册把 biz-api 依赖带进 wf-core）：

```java
handlerRegistry.register(
    com.mldong.jeeflow.interceptor.AssignmentHandler.class,
    ProjectManagerAssignmentHandler.class.getName(),
    "项目经理审批",  // 显示名
    100,             // 排序，业务扩展建议 100+
    null);           // 分组：拦截器传 "pre"/"post"
```

候选人处理类用 `CandidateHandler.class`；拦截器用 `FlowInterceptor.class` 并给分组。

## 注意事项

1. 扩展类必须有 public 无参构造函数（反射实例化）。
2. `assign()` 返回**逗号分隔的用户ID串**（不是 List），无参与者返回 `null`。
3. 不再有 `getMessage()` / `getOrder()` 方法；显示名与排序走 `HandlerRegistry` 元数据。
4. 不再有自动扫描注册；设计器字典来源是 `HandlerRegistry`（`WfProcessDictService` 投出）。
5. 跨模块调用优先走 API 接口；API 实现类命名 `{模块名}Provider`、`@Component`、`private final` 构造注入。

## 相关文档

- [工作流扩展开发规范](../../rules/workflow-rules.md)
- [工作流设计器技能](../workflow-designer/SKILL.md) - 生成流程定义 JSON
- [工作流数据持久化技能](../workflow-persist/SKILL.md) - 配置流程数据入库
- [API Provider 技能](../api-provider/SKILL.md) - 跨模块 API 接口定义
