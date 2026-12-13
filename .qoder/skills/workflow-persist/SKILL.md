---
name: workflow-persist
description: 配置 jeeflow 流程数据自动持久化到业务表。指导 relTableName、persistMode（ARCHIVE/SYNC）、PersistPostInterceptor 工作原理与表单字段映射。当用户提到流程数据入库、申请单入库、持久化、relTableName、persistMode、自动保存表单数据时使用。
version: ['boot2', 'boot3']
platform: ['qoder', 'cursor', 'trae', 'copilot', 'windsurf']
module: ['wf']
company: ['public', 'private']
jdk: ['8', '17']
priority: medium
---

# 工作流数据持久化

> 2026-12-13 起本分支工作流由 **jeeflow 集成版**驱动。入库拦截器是
> `com.mldong.jeeflow.persist.interceptor.PersistPostInterceptor`；旧内置类
> （`com.mldong.modules.wf.flow.interceptors.PersistPostInterceptor`）已不存在。

## 工作原理

在流程定义 `postInterceptors` 配置该拦截器后，按流程 `persistMode` 分派：

| 模式 | 行为 |
|------|------|
| `ARCHIVE`（缺省） | 流程 `FINISHED` 且 `submitType=AGREE` 时 **INSERT** 业务表一次 |
| `SYNC` | 发起 INSERT → 任务节点 UPDATE（`f_*` 按字段权限过滤 + `tf_*` 冗余 + 状态列）→ 结束定稿 |

```
流程执行 → PersistPostInterceptor
  ├─ ARCHIVE：结束且同意 → 解析表名 → f_* 落库（幂等：同 process_instance_id 只插一次）
  └─ SYNC   ：每次节点推进 → 按字段权限更新业务表
```

集成层在 `WfHandlerRegistryConfig` 里把 writer（`MetaTableWriter` 包装 `JdbcDynamicTableWriter`）放进
`ServiceContext`，拦截器无参实例化后自行按类型取；未注册 writer 时静默跳过（不会报错）。

## 使用场景

### 场景1：简单表单直接入库（无需开发）

**适用条件：** 表单字段与业务表字段一致、无需转换、单表。

1. **创建业务表**（使用 `create-table` 技能），例如：
   ```sql
   CREATE TABLE `biz_leave_apply` (
     `id` BIGINT NOT NULL COMMENT '主键ID',
     `days` INT DEFAULT NULL COMMENT '请假天数',
     `reason` VARCHAR(500) DEFAULT NULL COMMENT '请假原因',
     `process_instance_id` BIGINT DEFAULT NULL COMMENT '流程实例ID',
     `apply_user_id` BIGINT DEFAULT NULL COMMENT '发起人用户ID',
     `apply_dept_id` BIGINT DEFAULT NULL COMMENT '发起人部门ID',
     `create_time` DATETIME DEFAULT NULL,
     `create_user` BIGINT DEFAULT NULL,
     `update_time` DATETIME DEFAULT NULL,
     `update_user` BIGINT DEFAULT NULL,
     `is_deleted` TINYINT DEFAULT 0,
     PRIMARY KEY (`id`)
   ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='请假申请表';
   ```

2. **流程属性配置 `relTableName`**（缺省回落流程 `name`）：
   ```json
   {
     "name": "biz_leave_apply",
     "relTableName": "biz_leave_apply",
     "postInterceptors": "com.mldong.jeeflow.persist.interceptor.PersistPostInterceptor"
   }
   ```

3. **需要过程同步时**在流程属性加 `"persistMode": "SYNC"`；缺省 `ARCHIVE`（结束归档一次）。

**自动写入的字段：**

| 字段名 | 来源 |
|-------|------|
| 表单 `f_xxx` → 同名列 `xxx` | 流程变量（仅业务表实际存在的列） |
| `process_instance_id` | 引擎实例ID |
| `apply_user_id` | 流程发起人 |
| `apply_dept_id` | 发起人部门（实例变量 `u_deptId`） |
| `create_time` / `create_user` / `update_time` / `update_user` / `is_deleted` | writer 系统字段 |

**注意：**
- 表单字段名与业务表列名一致；多余字段由 writer 按表结构过滤。
- 表名不要用 `sys_` 前缀。
- 幂等与同链防重由拦截器内部处理（`process_instance_id` 存在性 + 节点级标记），自定义逻辑不必重复实现。

### 场景2：需要数据转换（自定义拦截器）

适用：字段改名/格式转换、多表关联、调用业务 API。

```java
package com.mldong.modules.biz.flow.interceptors;

import cn.hutool.core.lang.Dict;
import cn.hutool.extra.spring.SpringUtil;
import cn.hutool.core.convert.Convert;
import com.mldong.jeeflow.core.Execution;
import com.mldong.jeeflow.domain.FlowData;
import com.mldong.jeeflow.domain.ProcessInstance;
import com.mldong.jeeflow.enums.FlowConst;
import com.mldong.jeeflow.enums.ProcessInstanceStateEnum;
import com.mldong.jeeflow.enums.ProcessSubmitTypeEnum;
import com.mldong.jeeflow.interceptor.FlowInterceptor;
import com.mldong.modules.biz.api.LeaveApplyApi;
import lombok.extern.slf4j.Slf4j;

@Slf4j
public class LeaveApplyPersistInterceptor implements FlowInterceptor {

    @Override
    public void intercept(Execution execution) {
        ProcessInstance instance = execution.getProcessInstance();
        if (instance == null) return;
        // 只在流程结束且“同意”时归档（post 拦截器每个节点都会触发）
        if (!ProcessInstanceStateEnum.FINISHED.getCode().equals(instance.getState())) return;
        Integer submitType = Convert.toInt(execution.getArgs().get(FlowConst.SUBMIT_TYPE));
        if (submitType == null || submitType != ProcessSubmitTypeEnum.AGREE.getCode()) return;
        // 跨请求幂等：业务表已有该实例记录就不再插
        LeaveApplyApi api = SpringUtil.getBean(LeaveApplyApi.class);
        if (api.existsByProcessInstanceId(instance.getInstanceId())) return;

        FlowData vars = instance.getVariables();
        Dict biz = Dict.create();
        biz.put("leaveDays", vars.get("f_days"));      // 字段名转换
        biz.put("leaveReason", vars.get("f_reason"));
        biz.put("processInstanceId", instance.getInstanceId());
        biz.put("applyUserId", instance.getOperator());

        api.saveLeaveApply(biz);
        log.info("请假申请已保存: {}", biz);
    }
}
```

**配置**：流程属性 `postInterceptors` 文本填写类全路径（与内置拦截器可逗号分隔组合）。

## 字段权限（SYNC 模式）

任务节点 `properties.field` 中 `PERMISSION_{字段名}`：`1`=只读、`2`=可编辑、`3`=隐藏。
非可编辑字段不参与 UPDATE；结束节点只定稿状态，不回写业务字段，避免覆盖只读/隐藏限制。

状态列：优先 `{节点ID}_{状态码}`，无则 `{节点ID}`（列存在才写；DOING=10，最终态取实例状态）。

## 常见问题

- **Q：字段名不一致？** 自定义拦截器做映射。
- **Q：多表？** 自定义拦截器分别写。
- **Q：怎么确认入库？** 查业务表是否有新记录；日志看自定义拦截器输出；SYNC 模式看节点推进时 UPDATE 行。
- **Q：拦截器不生效？** 确认 `postInterceptors` 是全类名、类有 public 无参构造、集成层已注册 writer。

## 相关文档

- [工作流扩展开发规范](../../rules/workflow-rules.md)
- [工作流扩展技能](../workflow-extension/SKILL.md) - 创建 Handler/Interceptor 扩展类
- [jeeflow 规范](https://jeeflow-doc.mldong.com)
