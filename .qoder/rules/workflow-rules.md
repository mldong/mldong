---
name: workflow-rules
description: jeeflow 工作流扩展开发规范。在实现 AssignmentHandler、CandidateHandler、FlowInterceptor、DecisionHandler 或业务发起流程时使用。
tags: [workflow, extension, assignment, interceptor, jeeflow]
trigger: glob
glob:
  - mldong-core/mldong-wf-core/**/*.java
---

# 工作流扩展开发规范（jeeflow 版）

> 2026-12-13 起本分支工作流由 **jeeflow 集成版**（`jeeflow-java 1.8.66`）驱动，内置引擎已归档到
> gitee `archive/builtin-master-20261213` / `archive/builtin-boot3-20261213`。
> 旧内置类（`com.mldong.modules.wf.engine.*`、`AssignmentHandlerScanner`、`WfFlowEngineApi`）已不存在。

## 核心原则

流程引擎不重写，只扩展以下接口（均在 `com.mldong.jeeflow.interceptor`）：

| 接口 | 方法 | 用途 |
|------|------|------|
| `AssignmentHandler` | `String assign(Execution)` | 任务参与者（逗号分隔用户ID） |
| `CandidateHandler` | `List<Candidate> handle(TaskModel)` | 候选人 |
| `FlowInterceptor` | `void intercept(Execution)` | 节点/流程前后置拦截 |
| `DecisionHandler` | `String decide(Execution)` | 条件路由（返回目标节点 id） |

引擎按**类全限定名**反射加载，public 无参构造；Spring 注解不参与加载。

---

## 1. AssignmentHandler

### 1.1 复用内置实现（13 个）

前缀 `com.mldong.jeeflow.interceptor.impl.`：

| 类名 | 显示名 | 排序 |
|------|--------|------|
| `OperatorAssignmentHandler` | 流程发起人 | -9999 |
| `OrgUserAssignmentHandlers$ApplicantDeptLeaderAssignmentHandler` | 发起人所属部门经理 | 10 |
| `OrgUserAssignmentHandlers$ApplicantDeptMainLeaderAssignmentHandler` | 发起人所属部门分管领导 | 20 |
| `OrgUserAssignmentHandlers$DeptLeaderAssignmentHandler` | 当前用户所属部门经理 | 30 |
| `OrgUserAssignmentHandlers$DeptMainLeaderAssignmentHandler` | 当前用户所属部门分管领导 | 40 |
| `FormFieldAssigneeHandler` | 根据表单字段值分配参与者 | 50 |
| `OrgUserAssignmentHandlers$TaskRoleAssigneeHandler` | 根据任务节点唯一编码关联角色分配参与者 | 60 |
| `OrgUserAssignmentHandlers$TaskPostAssigneeHandler` | 根据任务节点唯一编码关联岗位分配参与者 | 65 |
| `FormUserDeptLeaderAssignmentHandler` | 表单指定用户所属部门经理 | 70 |
| `FormUserDeptMainLeaderAssignmentHandler` | 表单指定用户所属部门分管领导 | 80 |
| `FormDeptLeaderAssignmentHandler` | 表单指定部门负责人 | 90 |
| `FormDeptMainLeaderAssignmentHandler` | 表单指定部门分管领导 | 100 |
| `FormPostAssignmentHandler` | 表单指定岗位分配参与者 | 110 |

组织维度取数通过 `IOrgUserProvider` / `IPostUserProvider`（`mldong-wf-core` 的 `JeeflowOrgUserProvider` / `JeeflowPostUserProvider` 已实现），**业务方只实现数据 SPI，不再写部门/角色 handler**。

### 1.2 实现步骤

```java
package com.mldong.modules.wf.flow.handlers;

import cn.hutool.core.util.ObjectUtil;
import cn.hutool.extra.spring.SpringUtil;
import com.mldong.jeeflow.core.Execution;
import com.mldong.jeeflow.interceptor.AssignmentHandler;
import com.mldong.modules.biz.api.ProjectApi;

public class ProjectManagerAssignmentHandler implements AssignmentHandler {

    @Override
    public String assign(Execution execution) {
        Object projectId = execution.getArgs().get("f_projectId");
        if (ObjectUtil.isEmpty(projectId)) return null;
        String managerId = SpringUtil.getBean(ProjectApi.class)
                .getProjectManagerId(projectId.toString());
        return ObjectUtil.isEmpty(managerId) ? null : managerId;   // 多人逗号拼接
    }
}
```

**注册到设计器字典（可选）**：在**扩展类所在模块的 `@Configuration`** 里注册（wf-core 的 `WfHandlerRegistryConfig` 只注册 wf-core 内实现；扩展类在 biz 模块时不要把 biz 依赖带进 wf-core）：

```java
handlerRegistry.register(com.mldong.jeeflow.interceptor.AssignmentHandler.class,
        ProjectManagerAssignmentHandler.class.getName(), "项目经理审批", 100, null);
```

不注册也能用（节点里手填全类名），注册后设计器下拉可见。

### 1.3 使用方式

```json
{
  "id": "project_approve",
  "type": "snaker:task",
  "properties": {
    "assignmentHandler": "com.mldong.modules.wf.flow.handlers.ProjectManagerAssignmentHandler"
  }
}
```

---

## 2. FlowInterceptor

### 2.1 已有实现

| 类名 | 用途 |
|------|------|
| `com.mldong.jeeflow.persist.interceptor.PersistPostInterceptor` | 业务数据入库（ARCHIVE/SYNC） |
| `com.mldong.jeeflow.interceptor.impl.SurrogateInterceptor` | 委托 |

### 2.2 实现

```java
package com.mldong.modules.wf.flow.interceptors;

import com.mldong.jeeflow.core.Execution;
import com.mldong.jeeflow.interceptor.FlowInterceptor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
public class FormValidationInterceptor implements FlowInterceptor {
    @Override
    public void intercept(Execution execution) {
        // execution.getArgs()         - f_* / tf_*
        // execution.getNodeModel()    - 当前节点
        // execution.getProcessTask()  - 当前任务（可能 null）
        // execution.getProcessInstance()
        log.info("FormValidationInterceptor: {}", execution.getArgs());
    }
}
```

**后置拦截器防重复**：不要用 `instanceof EndModel` 判结束（nodeModel 可能已被更新）。用实例状态
`ProcessInstanceStateEnum.FINISHED.getCode().equals(instance.getState())` + 同链标记：

```java
String key = "__my_interceptor_executed_" + execution.getProcessInstanceId();
if (execution.getArgs().get(key) != null) return;
execution.getArgs().put(key, true);
```

**注册**：流程属性 `preInterceptors` / `postInterceptors` 写类全名（多个逗号分隔）；
要通过字典下拉选择，注册时给分组：

```java
handlerRegistry.register(com.mldong.jeeflow.interceptor.FlowInterceptor.class,
        FormValidationInterceptor.class.getName(), "表单校验", 100, "pre");   // 或 "post"
```

字典键：`wf_flow_interceptor_pre_process` / `wf_flow_interceptor_post_process`。

**任务级全局通知**不再用 `@Component` 扫描：集成层通过引擎事件监听实现，参考
`WfMessageProcessEventListener`（`mldong-wf-core/event`）。

---

## 3. DecisionHandler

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

```json
{
  "id": "decision1",
  "type": "snaker:decision",
  "properties": {
    "handleClass": "com.mldong.modules.wf.flow.decisions.LeaveDecisionHandler"
  }
}
```

---

## 4. 包结构规范

```
mldong-core/mldong-wf-core/src/main/java/com/mldong/modules/wf/
├── config/       WfHandlerRegistryConfig（engine SPI / writer / 字典注册）
├── event/        引擎事件监听（站内信等）
├── provider/     IUserProvider / IOrgUserProvider / IPostUserProvider / MetaProvider 实现
└── flow/         业务扩展（可选，按需新建）
    ├── handlers/      AssignmentHandler / CandidateHandler
    ├── interceptors/  FlowInterceptor
    └── decisions/     DecisionHandler
```

命名：`{业务}AssignmentHandler` / `{业务}Interceptor` / `{业务}DecisionHandler`。
跨模块调用走 `mldong-{biz}-api`，禁止直接依赖其他模块 Service。

---

## 5. 在业务代码中发起流程

统一门面 `JeeflowFacade`（`mldong-wf-api` 提供 Bean，业务模块直接注入）：

```java
@Service
@RequiredArgsConstructor
public class LeaveApplyServiceImpl implements LeaveApplyService {

    private final JeeflowFacade jeeflowFacade;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void submitLeaveApply(LeaveApplyParam param) {
        Map<String, Object> args = new LinkedHashMap<>();
        args.put("operator", LoginUserHolder.getUserId().toString());   // 直接调用必须显式传（缺省回落 user1）
        args.put("processDefineId", leaveApply.getProcessDefineId());    // 必填
        args.put("f_days", param.getDays());
        args.put("f_reason", param.getReason());
        args.put("f_applyId", leaveApply.getId());
        args.put("f_nextNodeOperator", "userId1,userId2");              // 可选：发起时指定下一节点办理人

        Map<String, Object> result = jeeflowFacade.flow("processDefine/startAndExecute", args);
        @SuppressWarnings("unchecked")
        Map<String, Object> data = (Map<String, Object>) result.get("data");
        Long instanceId = data == null ? null : Convert.toLong(data.get("processInstanceId"));
    }
}
```

**入参要点：**

| 键 | 说明 |
|----|------|
| `processDefineId` | **必填**（门面只按定义ID发起；不支持按 name 发起） |
| `operator` | 操作人用户ID；HTTP 入口由 `WfFlowController` 注入，业务直调必须自己传 |
| `f_*` | 表单变量（持久化时去掉 `f_` 前缀映射列名） |
| `f_nextNodeOperator` | 发起时指定下一节点办理人（逗号分隔） |
| `f_ccActors` | 抄送人（逗号分隔） |

**返回：** 信封 `{code, msg, data}`；`code=0` 时取 `data.processInstanceId`。

常用 action：发起 `processDefine/startAndExecute`、办理 `processTask/execute`、撤回 `processTask/recall`、
委托 `processSurrogate/save`、统计 `processInstance/stats/overview`。全量清单以 `JeeflowFacade` 现读为准。

---

## 6. 前端字典来源

设计器下拉不再依赖 `*Scanner`：`WfProcessDictService` 从 `HandlerRegistry` 投出

| 字典键 | 内容 |
|--------|------|
| `wf_assignment_handler` | AssignmentHandler 清单 |
| `wf_candidate_handler` | CandidateHandler 清单 |
| `wf_flow_interceptor_pre_process` | 前置拦截器（分组 pre） |
| `wf_flow_interceptor_post_process` | 后置拦截器（分组 post） |

---

## 7. 调试

- 引擎日志用 JDK logging（JUL）：`java.util.logging` 里给 `com.mldong.jeeflow` 配 DEBUG/ALL（Spring 的 `logging.level.*` 不作用于引擎内部日志）
- 查已注册实现：`HandlerRegistry#listHandlers(<接口>.class)`（字典接口同源）
- 节点未按预期取人：先看 `assignmentHandler` 全类名是否可 `Class.forName`、是否有 public 无参构造、SPI 数据（`IOrgUserProvider`）是否注册。

---

## 相关文档

- [jeeflow 规范](https://jeeflow-doc.mldong.com)
- [工作流设计器技能](../skills/workflow-designer/SKILL.md)
- [工作流扩展技能](../skills/workflow-extension/SKILL.md)
- [工作流持久化技能](../skills/workflow-persist/SKILL.md)
