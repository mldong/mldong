---
name: api-provider
description: 定义跨模块调用的 API 接口，实现 mldong-api 和 mldong-core 的依赖解耦。在需要为业务模块提供跨模块调用能力时使用。
version: ['boot2', 'boot3']
platform: ['qoder', 'cursor', 'trae', 'copilot', 'windsurf']
module: ['sys', 'biz', 'dev', 'wf']
company: ['public', 'private']
jdk: ['8', '17']
priority: high
---

# mldong API Provider 技能

## 适用场景
- 需要跨模块调用其他模块的功能（如 biz 模块调用 sys 模块）
- 需要提供统一的服务接口供其他模块使用
- 需要实现 Maven 多模块的依赖解耦
- 需要定义服务契约，实现接口与实现分离

## Maven 多模块架构

```
mldong-api/                          # API 接口层（只定义接口）
├── mldong-sys-api/                  # 系统模块 API
│   └── com.mldong.modules.sys.api/
│       ├── UserApi.java             # 用户 API
│       ├── DeptApi.java             # 部门 API
│       ├── DictApi.java             # 字典 API
│       ├── MessageApi.java          # 消息 API
│       └── TaskExecutionApi.java    # 任务执行 API
├── mldong-wf-api/                   # 工作流模块 API
│   └── com.mldong.modules.wf.config/
│       └── WfJeeflowConfig.java     # jeeflow 门面/引擎/仓储 Bean 装配
├── mldong-dev-api/                  # 开发模块 API
│   └── com.mldong.modules.dev.api/
│       └── SchemaApi.java           # 元数据 API
├── mldong-biz-api/                  # 业务模块 API（示例）
└── mldong-cms-api/                  # 内容管理模块 API（示例）

mldong-core/                         # 核心实现层
├── mldong-sys-core/                 # 系统模块实现
│   └── com.mldong.modules.sys.provider/
│       ├── UserProvider.java        # UserApi 实现
│       ├── DeptProvider.java        # DeptApi 实现
│       ├── DictProvider.java        # DictApi 实现
│       ├── MessageProvider.java     # MessageApi 实现
│       └── TaskExecutionProvider.java # TaskExecutionApi 实现
├── mldong-wf-core/                  # 工作流模块实现
│   ├── com.mldong.modules.wf.provider/
│   │   ├── JeeflowUserProvider.java / JeeflowOrgUserProvider.java
│   │   ├── JeeflowPostUserProvider.java / JeeflowUserSearchProvider.java
│   │   ├── MldongMetaProvider.java / WfProcessDictService.java
│   └── com.mldong.modules.wf.config/WfHandlerRegistryConfig.java
└── mldong-dev-core/                 # 开发模块实现
    └── com.mldong.modules.dev.provider/
        └── SchemaApiProvider.java
```

## 依赖关系

```
mldong-admin（Web 层）
  ├── 依赖 mldong-sys-core
  ├── 依赖 mldong-wf-core
  └── 依赖 mldong-dev-core

mldong-sys-core（实现层）
  ├── 依赖 mldong-sys-api（接口层）
  └── 依赖 mldong-framework（基础框架）

mldong-biz-core（业务实现层）
  ├── 依赖 mldong-biz-api（业务接口层）
  ├── 依赖 mldong-sys-api（系统接口层）← 跨模块调用
  └── 依赖 mldong-wf-api（工作流接口层）← 跨模块调用
```

**关键原则**：
- ✅ 业务模块只依赖 API 接口层，不依赖其他模块的实现层
- ✅ 实现层通过 `@Component` 注册到 Spring 容器
- ✅ 调用方通过接口注入实现跨模块调用

---

## 实现步骤

### 步骤 1：在 mldong-api 模块定义接口

在对应的 API 模块中创建接口文件：

**路径**：`mldong-api/mldong-{module}-api/src/main/java/com/mldong/modules/{module}/api/`

```java
package com.mldong.modules.{module}.api;

import cn.hutool.core.lang.Dict;

import java.util.List;

/**
 * {模块名称}接口
 * @author mldong
 * @date {date}
 */
public interface {Entity}Api {
    
    /**
     * 根据 ID 查询
     * @param id 主键 ID
     * @return 数据字典
     */
    Dict findById(Long id);
    
    /**
     * 查询列表
     * @param query 查询条件
     * @return 列表数据
     */
    List<Dict> list(Dict query);
    
    /**
     * 执行业务操作
     * @param param 业务参数
     * @return 操作结果
     */
    boolean doSomething(Dict param);
}
```

### 步骤 2：在 mldong-core 模块实现接口

在对应的 Core 模块中创建 Provider 实现类：

**路径**：`mldong-core/mldong-{module}-core/src/main/java/com/mldong/modules/{module}/provider/`

```java
package com.mldong.modules.{module}.provider;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.lang.Dict;
import com.mldong.modules.{module}.api.{Entity}Api;
import com.mldong.modules.{module}.entity.{Entity};
import com.mldong.modules.{module}.mapper.{Entity}Mapper;
import com.mldong.modules.{module}.service.{Entity}Service;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * {模块名称}接口实现
 * @author mldong
 * @date {date}
 */
@Component
@RequiredArgsConstructor
public class {Entity}Provider implements {Entity}Api {
    
    private final {Entity}Mapper {entityPath}Mapper;
    private final {Entity}Service {entityPath}Service;
    
    @Override
    public Dict findById(Long id) {
        {Entity} entity = {entityPath}Mapper.selectById(id);
        if (entity == null) {
            return null;
        }
        return BeanUtil.beanToDict(entity);
    }
    
    @Override
    public List<Dict> list(Dict query) {
        // 查询数据
        List<{Entity}> list = {entityPath}Mapper.selectList(query);
        
        // 转换为 Dict 列表
        return BeanUtil.copyToList(list, Dict.class);
    }
    
    @Override
    public boolean doSomething(Dict param) {
        // 执行业务逻辑
        // ...
        return true;
    }
}
```

### 步骤 3：在其他模块中调用 API

在需要跨模块调用的地方，直接注入 API 接口：

```java
package com.mldong.modules.biz.service.impl;

import cn.hutool.core.lang.Dict;
import com.mldong.jeeflow.facade.JeeflowFacade;
import com.mldong.modules.sys.api.UserApi;
import com.mldong.modules.sys.api.MessageApi;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 业务 Service 实现
 */
@Service
@RequiredArgsConstructor
public class BizServiceImpl implements BizService {
    
    // 注入系统模块 API
    private final UserApi userApi;
    private final MessageApi messageApi;
    
    // 注入工作流统一门面（mldong-wf-api 提供 Bean）
    private final JeeflowFacade jeeflowFacade;
    
    @Override
    public boolean doBusiness(Long userId) {
        // 1. 调用用户 API 查询用户信息
        Dict user = userApi.findById(userId);
        if (user == null) {
            return false;
        }
        
        // 2. 调用工作流门面启动流程（按流程定义ID；直调需显式传 operator）
        Map<String, Object> args = new LinkedHashMap<>();
        args.put("operator", userId.toString());
        args.put("f_userId", userId);
        Map<String, Object> flowResult =
            jeeflowFacade.flow("processDefine/startAndExecute", args);
        
        // 3. 调用消息 API 发送通知
        messageApi.sendMessage(
            userId,
            "业务通知",
            "您的业务已提交审批"
        );
        
        return true;
    }
}
```

---

## 完整示例

### 示例 1：UserApi（用户接口）

**接口定义**（mldong-sys-api）：

```java
package com.mldong.modules.sys.api;

import cn.hutool.core.lang.Dict;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.mldong.base.CommonPage;
import com.mldong.base.LabelValueVO;

import java.util.List;
import java.util.Map;

/**
 * 系统用户 API
 * @author mldong
 * @date 2023/10/7
 */
public interface UserApi {
    
    /**
     * 根据 ID 查询
     */
    Dict findById(Long id);
    
    /**
     * 分页查询用户信息
     */
    CommonPage<Map<String,Object>> page(Page<Map<String,Object>> page, Dict query);
    
    /**
     * 下拉选择用户
     */
    List<LabelValueVO> select(Dict dict);
    
    /**
     * 创建基本用户
     */
    Dict createBaseUser(Dict param, boolean isThrowExp);
    
    /**
     * 更新用户信息
     */
    boolean update(Dict param);
    
    /**
     * 通过手机号获取
     */
    Dict getByPhone(String phone);
    
    /**
     * 通过用户名获取
     */
    Dict getByUserName(String userName);
}
```

**接口实现**（mldong-sys-core）：

```java
package com.mldong.modules.sys.provider;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.lang.Dict;
import com.mldong.modules.sys.api.UserApi;
import com.mldong.modules.sys.entity.SysUser;
import com.mldong.modules.sys.service.SysUserService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 用户接口实现
 * @author mldong
 */
@Component
@RequiredArgsConstructor
public class UserProvider implements UserApi {
    
    private final SysUserService sysUserService;
    
    @Override
    public Dict findById(Long id) {
        SysUser user = sysUserService.getById(id);
        return user != null ? BeanUtil.beanToDict(user) : null;
    }
    
    @Override
    public Dict getByPhone(String phone) {
        SysUser user = sysUserService.getByPhone(phone);
        return user != null ? BeanUtil.beanToDict(user) : null;
    }
    
    @Override
    public Dict createBaseUser(Dict param, boolean isThrowExp) {
        // 创建用户逻辑
        SysUser user = sysUserService.createBaseUser(param, isThrowExp);
        return BeanUtil.beanToDict(user);
    }
    
    // 其他方法实现...
}
```

**跨模块调用**：

```java
@Service
@RequiredArgsConstructor
public class OrderServiceImpl implements OrderService {
    
    // 注入用户 API（跨模块调用）
    private final UserApi userApi;
    
    @Override
    public boolean createOrder(Long userId, OrderParam param) {
        // 1. 查询用户信息
        Dict user = userApi.findById(userId);
        if (user == null) {
            throw new RuntimeException("用户不存在");
        }
        
        // 2. 创建订单
        Order order = new Order();
        order.setUserId(userId);
        order.setUserName(user.getStr("userName"));
        // ...
        save(order);
        
        return true;
    }
}
```

---

### 示例 2：MessageApi（消息接口）⭐ 推荐参考

**接口定义**（mldong-sys-api）：

```java
package com.mldong.modules.sys.api;

import cn.hutool.core.lang.Dict;
import java.util.List;

/**
 * 通用站内信发送 API
 * 所有业务模块（工作流、订单、系统、用户模块）统一调用
 * @author mldong
 */
public interface MessageApi {
    
    /**
     * 1. 极简发送站内信（系统发送，仅需接收人+标题+内容）
     */
    void sendMessage(Long receiverUserId, String title, String content);
    
    /**
     * 2. 标准基础发送（带消息类型+业务类型）
     */
    void sendMessage(Long receiverUserId,
                     String title,
                     String content,
                     Integer msgType,
                     String bizType);
    
    /**
     * 3. 常用完整版（带业务ID+跳转链接，工作流常用）
     */
    void sendMessage(Long receiverUserId,
                     String title,
                     String content,
                     Integer msgType,
                     String bizType,
                     Long bizId,
                     String url);
    
    /**
     * 4. 完整企业版（最全参数，包含发送人+扩展JSON）
     */
    void sendMessage(Long receiverUserId,
                     String title,
                     String content,
                     Integer msgType,
                     String bizType,
                     Long bizId,
                     String url,
                     Long senderUserId,
                     String senderName,
                     Dict ext);
    
    /**
     * 5. 批量极简发送（多人接收，系统发送）
     */
    void batchSendMessage(List<Long> receiverUserIds, String title, String content);
    
    /**
     * 6. 批量标准发送（带消息类型+业务类型）
     */
    void batchSendMessage(List<Long> receiverUserIds,
                          String title,
                          String content,
                          Integer msgType,
                          String bizType);
    
    /**
     * 7. 批量完整版（推荐工作流批量通知使用）
     */
    void batchSendMessage(List<Long> receiverUserIds,
                          String title,
                          String content,
                          Integer msgType,
                          String bizType,
                          Long bizId,
                          String url);
    
    /**
     * 8. 批量终极企业版（全参数，支持扩展+发送人）
     */
    void batchSendMessage(List<Long> receiverUserIds,
                          String title,
                          String content,
                          Integer msgType,
                          String bizType,
                          Long bizId,
                          String url,
                          Long senderUserId,
                          String senderName,
                          Dict ext);
}
```

**接口实现**（mldong-sys-core）：

```java
package com.mldong.modules.sys.provider;

import cn.hutool.core.lang.Dict;
import com.mldong.modules.sys.api.MessageApi;
import com.mldong.modules.sys.entity.SysMessage;
import com.mldong.modules.sys.service.SysMessageService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 消息接口实现
 * @author mldong
 */
@Component
@RequiredArgsConstructor
public class MessageProvider implements MessageApi {
    
    private final SysMessageService sysMessageService;
    
    @Override
    public void sendMessage(Long receiverUserId, String title, String content) {
        sendMessage(receiverUserId, title, content, null, null, null, null, 
                    0L, "系统", null);
    }
    
    @Override
    public void sendMessage(Long receiverUserId,
                            String title,
                            String content,
                            Integer msgType,
                            String bizType) {
        sendMessage(receiverUserId, title, content, msgType, bizType, 
                    null, null, 0L, "系统", null);
    }
    
    @Override
    public void sendMessage(Long receiverUserId,
                            String title,
                            String content,
                            Integer msgType,
                            String bizType,
                            Long bizId,
                            String url) {
        sendMessage(receiverUserId, title, content, msgType, bizType, 
                    bizId, url, 0L, "系统", null);
    }
    
    @Override
    public void sendMessage(Long receiverUserId,
                            String title,
                            String content,
                            Integer msgType,
                            String bizType,
                            Long bizId,
                            String url,
                            Long senderUserId,
                            String senderName,
                            Dict ext) {
        SysMessage message = new SysMessage();
        message.setReceiverUserId(receiverUserId);
        message.setTitle(title);
        message.setContent(content);
        message.setMsgType(msgType);
        message.setBizType(bizType);
        message.setBizId(bizId);
        message.setUrl(url);
        message.setSenderUserId(senderUserId);
        message.setSenderName(senderName);
        message.setExt(ext != null ? JSONUtil.toJsonStr(ext) : null);
        
        sysMessageService.save(message);
    }
    
    @Override
    public void batchSendMessage(List<Long> receiverUserIds, 
                                  String title, 
                                  String content) {
        receiverUserIds.forEach(userId -> 
            sendMessage(userId, title, content)
        );
    }
    
    // 其他批量发送方法实现...
}
```

**跨模块调用**：

```java
@Service
@RequiredArgsConstructor
public class WfFlowServiceImpl implements WfFlowService {
    
    // 注入消息 API（跨模块调用）
    private final MessageApi messageApi;
    
    @Override
    public boolean submitApproval(Long processInstanceId, Long userId) {
        // 1. 提交审批
        // ...
        
        // 2. 发送待办通知给审批人
        messageApi.sendMessage(
            approverId,              // 接收人 ID
            "审批待办",               // 标题
            "您有新的审批任务待处理",  // 内容
            1,                       // 消息类型：1-待办
            "WORKFLOW",              // 业务类型
            processInstanceId,       // 业务 ID
            "/wf/approval/" + processInstanceId  // 跳转链接
        );
        
        return true;
    }
    
    @Override
    public boolean batchNotifyApprovers(List<Long> approverIds, 
                                         Long processInstanceId) {
        // 批量通知审批人
        messageApi.batchSendMessage(
            approverIds,
            "会签审批通知",
            "您有新的会签任务待处理",
            1,
            "WORKFLOW",
            processInstanceId,
            "/wf/approval/" + processInstanceId
        );
        
        return true;
    }
}
```

---

### 示例 3：TaskExecutionApi（任务执行接口）⭐ 推荐参考

**接口定义**（mldong-sys-api）：

```java
package com.mldong.modules.sys.api;

import cn.hutool.core.lang.Dict;
import com.mldong.modules.sys.dto.TaskExecutionQueueDTO;

import java.util.Date;
import java.util.List;

/**
 * 任务执行接口
 */
public interface TaskExecutionApi {
    
    /**
     * 添加任务到执行队列
     * @param taskName 任务名称
     * @param springBeanClass Spring Bean 类
     * @param bizId 业务 ID
     * @param allowMaxErrorCount 允许最大失败次数
     * @param ext 扩展属性
     * @return 任务 ID
     */
    Long addTaskToQueue(String taskName, Class<?> springBeanClass, Long bizId,
                       Integer allowMaxErrorCount, Dict ext);
    
    /**
     * 更新任务状态
     */
    boolean updateTaskState(Long taskId, Integer taskState, String errorReason);
    
    /**
     * 取消任务
     */
    boolean cancelTask(Long taskId, String cancelReason);
    
    /**
     * 根据业务 ID 取消任务
     */
    boolean cancelTaskByBizId(Long bizId, String cancelReason);
    
    /**
     * 增加任务错误计数
     */
    Integer incrementErrorCount(Long taskId);
    
    /**
     * 归档已完成任务到历史表
     */
    boolean archiveTaskToHistory(Long taskId, Integer finishedState, Date finishedTime);
    
    /**
     * 从历史归档恢复任务到执行队列
     */
    Long restoreTaskFromHistory(Long historyId, Integer newAllowMaxErrorCount);
    
    /**
     * 获取待执行任务列表
     */
    List<TaskExecutionQueueDTO> getPendingTasks(Class<?> springBeanClass, Integer count);
    
    /**
     * 重置悬挂的任务
     */
    int resetHangingTasks(int maxExecutionDurationMinutes);
}
```

**跨模块调用**（业务模块创建异步任务）：

```java
@Service
@RequiredArgsConstructor
public class OrderServiceImpl implements OrderService {
    
    // 注入任务执行 API（跨模块调用）
    private final TaskExecutionApi taskExecutionApi;
    
    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean payOrder(Long orderId, String payNo) {
        // 1. 更新订单状态
        Order order = new Order();
        order.setId(orderId);
        order.setStatus(OrderStatusEnum.PAID.getCode());
        updateById(order);
        
        // 2. 创建短信发送任务（异步）
        Dict ext = Dict.create();
        ext.put("phone", "13800138000");
        ext.put("template", "SMS_ORDER_PAY");
        
        taskExecutionApi.addTaskToQueue(
            "短信发送任务",                // 任务名称
            SmsSendTaskRunner.class,      // TaskRunner 类
            orderId,                      // 业务 ID
            3,                            // 最大重试次数
            ext                           // 扩展参数
        );
        
        return true;
    }
    
    @Override
    public boolean cancelOrder(Long orderId, String reason) {
        // 取消订单
        // ...
        
        // 取消相关的异步任务
        taskExecutionApi.cancelTaskByBizId(orderId, "订单已取消");
        
        return true;
    }
}
```

---

### 示例 4：JeeflowFacade（工作流统一门面）

2026-12-13 起工作流由 jeeflow 驱动，旧的 `WfFlowEngineApi` 已移除。`mldong-wf-api` 通过
`WfJeeflowConfig` 暴露 `JeeflowFacade` Bean，业务模块直接注入：

```java
@Service
@RequiredArgsConstructor
public class LeaveServiceImpl implements LeaveService {

    private final JeeflowFacade jeeflowFacade;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean submitLeave(LeaveParam param) {
        // 1. 保存请假单
        Leave leave = new Leave();
        BeanUtil.copyProperties(param, leave);
        save(leave);

        // 2. 启动审批流程（按流程定义ID；f_ 前缀为表单变量）
        Map<String, Object> args = new LinkedHashMap<>();
        args.put("operator", LoginUserHolder.getUserId().toString());
        args.put("processDefineId", leave.getProcessDefineId());
        args.put("f_leaveId", leave.getId());
        args.put("f_days", param.getDays());

        Map<String, Object> flowResult =
            jeeflowFacade.flow("processDefine/startAndExecute", args);

        // 3. 关联流程实例 ID（信封 {code,msg,data}，实例 ID 在 data 内）
        @SuppressWarnings("unchecked")
        Map<String, Object> data = (Map<String, Object>) flowResult.get("data");
        leave.setProcessInstanceId(data == null ? null : Convert.toLong(data.get("processInstanceId")));
        updateById(leave);

        return true;
    }
}
```

**门面约定：**
- 入参是 `Map<String,Object>`，返回 `{code, msg, data}`；成功取 `data.processInstanceId`。
- HTTP 入口 `/wf/**` 由 `WfFlowController` 注入 `operator`；业务直调必须自己传。
- 发起只支持 `processDefineId`（不支持按名称）；其余 action 清单与权限码见 `JeeflowFacade` / jeeflow 规范。

---

### 示例 5：SchemaApi（元数据接口）

**接口定义**（mldong-dev-api）：

```java
package com.mldong.modules.dev.api;

import cn.hutool.core.lang.Dict;

/**
 * 元数据 API
 * @author mldong
 */
public interface SchemaApi {
    
    /**
     * 获取元数据
     */
    Dict getSchema(Long id);
    
    Dict getSchema(String tableName);
    
    Dict getSchema(String tableName, boolean hasGroup);
    
    /**
     * 获取某张表的字段组件
     */
    String getSchemaFieldComponent(String tableName, String fieldName);
    
    /**
     * 验证表名
     */
    boolean validateTableName(String tableName);
    
    /**
     * 验证表字段
     */
    boolean validateTableField(String tableName, String... fieldName);
    
    /**
     * 过滤表单数据，只保留表中存在的字段
     */
    Dict filterTableFields(String tableName, Dict formData);
}
```

**跨模块调用**（低代码控制器使用）：

```java
@RestController
public class LowCodeController {
    
    // 注入元数据 API
    private final SchemaApi schemaApi;
    
    @PostMapping("/{module}/{tableName}/save")
    public CommonResult<?> save(@PathVariable String module,
                                @PathVariable String tableName,
                                @RequestBody Dict formData) {
        // 1. 验证表名
        if (!schemaApi.validateTableName(tableName)) {
            return CommonResult.error("表名不存在");
        }
        
        // 2. 过滤表单数据（只保留表中存在的字段）
        Dict filteredData = schemaApi.filterTableFields(tableName, formData);
        
        // 3. 保存数据
        // ...
        
        return CommonResult.ok();
    }
}
```

---

## API 设计规范

### 1. 方法命名规范

- **查询单个**：`findById`、`getByXxx`
- **查询列表**：`list`、`select`
- **分页查询**：`page`
- **新增/更新**：`save`、`update`、`createXxx`
- **删除**：`remove`、`delete`
- **业务操作**：`doXxx`、`handleXxx`

### 2. 参数类型规范

- **简单查询**：使用基本类型（Long、String）
- **复杂查询**：使用 `Dict` 或自定义 DTO
- **批量操作**：使用 `List<Long>`、`List<Dict>`
- **扩展参数**：使用 `Dict`（灵活传递键值对）

### 3. 返回值规范

- **单个对象**：返回 `Dict`（灵活，不暴露实体类）
- **列表数据**：返回 `List<Dict>`
- **分页数据**：返回 `CommonPage<Map<String,Object>>`
- **下拉选择**：返回 `List<LabelValueVO>`
- **操作结果**：返回 `boolean`、`Long`（ID）

### 4. 方法重载规范

提供多种参数组合的重载方法，方便调用方使用：

```java
// 极简版本
void sendMessage(Long receiverUserId, String title, String content);

// 标准版本
void sendMessage(Long receiverUserId, String title, String content, 
                 Integer msgType, String bizType);

// 完整版本
void sendMessage(Long receiverUserId, String title, String content, 
                 Integer msgType, String bizType, Long bizId, String url,
                 Long senderUserId, String senderName, Dict ext);
```

### 5. 事务管理规范

- Provider 实现类中需要事务的方法，使用 `@Transactional`
- 跨模块调用时，注意事务传播机制：

```java
@Override
@Transactional(propagation = Propagation.REQUIRES_NEW)
public boolean updateTaskState(Long taskId, Integer taskState, String errorReason) {
    // 独立事务，不受调用方事务影响
    // ...
}
```

---

## 注意事项

### 1. 避免循环依赖

```
❌ 错误：sys-core 依赖 wf-core，wf-core 依赖 sys-core
✅ 正确：sys-core 和 wf-core 都只依赖各自的 API 层
```

### 2. 不要暴露实体类

```java
// ❌ 错误：暴露实体类
public interface UserApi {
    SysUser findById(Long id);  // 暴露实体类
}

// ✅ 正确：使用 Dict 或 VO
public interface UserApi {
    Dict findById(Long id);  // 使用 Dict
}
```

### 3. Provider 必须添加 @Component

```java
// ❌ 错误：未注册到 Spring 容器
public class UserProvider implements UserApi {
    // 无法被注入
}

// ✅ 正确：注册为 Spring Bean
@Component
public class UserProvider implements UserApi {
    // 可以被注入
}
```

### 4. 使用构造器注入

```java
// ❌ 错误：字段注入
@Component
public class UserProvider implements UserApi {
    @Autowired
    private SysUserService sysUserService;
}

// ✅ 正确：构造器注入
@Component
@RequiredArgsConstructor
public class UserProvider implements UserApi {
    private final SysUserService sysUserService;
}
```

### 5. 接口文档注释

每个方法都必须有清晰的 JavaDoc 注释：

```java
/**
 * 根据 ID 查询用户
 * @param id 用户 ID
 * @return 用户信息（Dict 格式）
 */
Dict findById(Long id);
```

---

## 检查清单

### 接口定义检查
- [ ] 接口放在 mldong-api 模块
- [ ] 包路径：`com.mldong.modules.{module}.api`
- [ ] 接口命名：`{Entity}Api`
- [ ] 所有方法都有 JavaDoc 注释
- [ ] 使用 Dict 而非实体类作为返回值
- [ ] 提供方法重载（极简版、标准版、完整版）

### 接口实现检查
- [ ] 实现类放在 mldong-core 模块
- [ ] 包路径：`com.mldong.modules.{module}.provider`
- [ ] 类命名：`{Entity}Provider`
- [ ] 添加 `@Component` 注解
- [ ] 使用 `@RequiredArgsConstructor` 构造器注入
- [ ] 实现接口所有方法
- [ ] 需要事务的方法添加 `@Transactional`

### 跨模块调用检查
- [ ] 只依赖 API 接口层，不依赖实现层
- [ ] 使用构造器注入 API 接口
- [ ] 调用方法时传递正确的参数类型
- [ ] 处理返回值（判空、类型转换）

---

## 总结

API Provider 模式的核心价值：

### 1. 依赖解耦
- 业务模块只依赖 API 接口，不依赖其他模块的实现
- 支持独立编译、独立部署
- 降低模块间的耦合度

### 2. 服务契约
- 接口定义清晰的服务契约
- 调用方无需关心实现细节
- 支持接口版本升级

### 3. 统一调用
- 所有跨模块调用统一通过 API 接口
- 避免直接依赖 Service 或 Mapper
- 提高代码可维护性

### 4. 灵活扩展
- 接口可以添加新的实现
- 支持多种实现策略
- 便于单元测试和 Mock

**关键原则**：
- ✅ API 接口放在 mldong-api 模块
- ✅ 实现类（Provider）放在 mldong-core 模块
- ✅ Provider 必须添加 `@Component` 注解
- ✅ 使用 Dict 作为返回值，不暴露实体类
- ✅ 提供方法重载，方便调用方使用
- ✅ 清晰的方法命名和文档注释
- ✅ 使用构造器注入，避免字段注入

**典型使用场景**：
- 业务模块调用系统模块（用户、部门、字典）
- 业务模块调用工作流模块（启动流程、查询流程状态）
- 业务模块调用消息模块（发送通知）
- 业务模块调用任务队列模块（创建异步任务）
- 低代码模块调用元数据模块（获取表结构）
