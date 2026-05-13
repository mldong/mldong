---
name: task-scheduler
description: 创建基于 TimerTaskRunner 的定时任务，支持简单定时任务和异步任务队列两种模式。在需要为业务模块添加定时任务或异步任务处理时使用。
version: ['boot2', 'boot3']
platform: ['qoder', 'cursor', 'trae', 'copilot', 'windsurf']
module: ['sys', 'biz']
company: ['public', 'private']
jdk: ['8', '17']
priority: medium
---

# mldong 定时任务技能

## 适用场景
- 需要创建定时执行的任务（如数据清理、日志持久化）
- 需要异步处理耗时任务（如第三方回调、数据同步）
- 需要任务队列管理和重试机制
- 需要任务执行历史归档
- 需要后台动态控制任务启停

## 定时任务体系架构

框架提供两种定时任务实现模式：

```
TimerTaskRunner (接口)
  ├── 模式 1：简单定时任务
  │   ├── HangingTaskCleanerTaskRunner (悬挂任务清理)
  │   ├── WriteLogToDbTaskRunner (日志持久化)
  │   ├── RefreshConstantsTaskRunner (常量刷新)
  │   └── SseTaskRunner (SSE 消息推送)
  │
  └── 模式 2：异步任务队列（推荐用于复杂任务）
      └── AbstractTaskExecutionTaskRunner (抽象基类)
          └── ThirdPartyCallbackTaskRunner (第三方回调补偿)
```

## 核心组件

### 1. TimerTaskRunner 接口

所有定时任务必须实现此接口：

```java
public interface TimerTaskRunner {
    /**
     * 任务执行的具体内容
     */
    void action();
    
    /**
     * Cron 表达式（如：0 0/5 * * * ?）
     */
    String getCron();
    
    /**
     * 是否为 XXL-JOB 任务（false 表示使用框架内置定时器）
     */
    boolean isXxlJob();
    
    /**
     * 任务名称（用于后台管理显示）
     */
    String getName();
}
```

### 2. AbstractTaskExecutionTaskRunner 抽象基类

用于实现异步任务队列模式，提供完整的任务调度、执行、重试、归档逻辑：

```java
@Slf4j
@RequiredArgsConstructor
public abstract class AbstractTaskExecutionTaskRunner implements TimerTaskRunner {
    
    protected final TaskExecutionApi taskExecutionApi;
    
    // 异步线程池
    protected final ExecutorService taskExecutor = ThreadUtil.newExecutor();
    
    @Override
    public void action() {
        // 获取待执行任务
        List<TaskExecutionQueueDTO> pendingTasks = getPendingTasks();
        
        // 逐个执行任务
        for (TaskExecutionQueueDTO task : pendingTasks) {
            executeTask(task);
        }
    }
    
    /**
     * 获取待执行的任务列表（由子类实现）
     */
    protected abstract List<TaskExecutionQueueDTO> getPendingTasks();
    
    /**
     * 执行单个任务（异步方式）
     */
    protected void executeTask(TaskExecutionQueueDTO task) {
        // 1. 更新状态为执行中（防止重复调度）
        if (!taskExecutionApi.updateTaskState(task.getId(), 
            TaskExecutionQueueStateEnum.EXECUTING.getCode(), null)) {
            return;
        }
        
        // 2. 提交到异步线程池
        taskExecutor.submit(() -> {
            doExecuteTask(task);
        });
    }
    
    /**
     * 实际执行任务逻辑
     */
    private void doExecuteTask(TaskExecutionQueueDTO task) {
        // 1. 获取 Spring Bean
        Object bean = SpringUtil.getBean(task.getSpringBeanName());
        if (bean instanceof TaskExecutor) {
            TaskExecutor executor = (TaskExecutor) bean;
            
            // 2. 解析扩展参数
            Dict ext = JSONUtil.toBean(task.getVariable(), Dict.class);
            
            // 3. 执行任务
            boolean success = executor.execute(task.getBizId(), ext);
            
            // 4. 处理执行结果
            handleTaskResult(task, success);
        }
    }
    
    /**
     * 处理任务执行结果
     */
    private void handleTaskResult(TaskExecutionQueueDTO task, boolean success) {
        if (success) {
            // 成功：归档到历史表
            taskExecutionApi.archiveTaskToHistory(task.getId(), 
                TaskExecutionHistoryStateEnum.SUCCESS.getCode(), new Date());
        } else {
            // 失败：处理重试逻辑
            handleTaskFailure(task, "任务执行返回失败");
        }
    }
    
    /**
     * 处理任务失败
     */
    private void handleTaskFailure(TaskExecutionQueueDTO task, String errorMsg) {
        // 1. 增加错误计数
        int newErrorCount = taskExecutionApi.incrementErrorCount(task.getId());
        
        // 2. 判断是否超过最大重试次数
        if (newErrorCount >= task.getAllowMaxErrorCount()) {
            // 超过：归档为失败
            taskExecutionApi.archiveTaskToHistory(task.getId(), 
                TaskExecutionHistoryStateEnum.FAILED.getCode(), new Date());
        } else {
            // 未超过：标记为待重试
            taskExecutionApi.updateTaskState(task.getId(), 
                TaskExecutionHistoryStateEnum.FAILED.getCode(), errorMsg);
        }
    }
}
```

### 3. 任务队列和历史表

框架提供两张表管理任务生命周期：

**任务队列表（sys_task_execution_queue）**：
- 待执行任务
- 执行中任务
- 待重试任务

**任务历史表（sys_task_execution_history）**：
- 成功归档任务
- 失败归档任务
- 取消任务

### 4. TaskExecutor 接口

业务任务执行器接口：

```java
public interface TaskExecutor {
    /**
     * 执行任务
     * @param bizId 业务 ID
     * @param ext 扩展参数
     * @return 是否执行成功
     */
    boolean execute(Long bizId, Dict ext);
}
```

---

## 模式 1：简单定时任务

### 适用场景
- 轻量级任务（如清理数据、刷新缓存）
- 无需任务队列管理
- 无需重试机制
- 执行时间短

### 实现步骤

#### 步骤 1：创建 TaskRunner 类

实现 `TimerTaskRunner` 接口，添加 `@Component` 注解：

```java
package com.mldong.modules.{module}.tasks;

import com.mldong.timer.TimerTaskRunner;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * {任务名称}定时任务
 * @author mldong
 * @date {date}
 */
@Component
@RequiredArgsConstructor
public class {Entity}TaskRunner implements TimerTaskRunner {
    
    // 注入需要的 Service
    private final {Entity}Service {entityPath}Service;
    
    @Override
    public void action() {
        // 执行定时任务逻辑
        {entityPath}Service.doSomething();
    }

    @Override
    public String getCron() {
        // Cron 表达式
        return "0 0/5 * * * ?";  // 每 5 分钟执行一次
    }

    @Override
    public boolean isXxlJob() {
        // false 表示使用框架内置定时器
        return false;
    }

    @Override
    public String getName() {
        // 任务名称（用于后台管理显示）
        return "{任务名称}";
    }
}
```

#### 步骤 2：编写 Cron 表达式

常用 Cron 表达式示例：

| 表达式 | 说明 |
|--------|------|
| `0/3 * * * * ?` | 每 3 秒执行一次 |
| `0 0/5 * * * ?` | 每 5 分钟执行一次 |
| `0 0/30 * * * ?` | 每 30 分钟执行一次 |
| `0 0 */2 * * ?` | 每 2 小时执行一次 |
| `0 0 0 * * ?` | 每天凌晨 0 点执行 |
| `0 0 12 * * ?` | 每天中午 12 点执行 |
| `0 0 0 1 * ?` | 每月 1 号凌晨 0 点执行 |
| `0 0 0 ? * MON` | 每周一凌晨 0 点执行 |

#### 步骤 3：测试任务

启动应用后，任务会自动注册到定时器，可通过后台管理界面查看：

```
GET /sys/timer/page  // 查看任务列表
POST /sys/timer/stop  // 停止任务
POST /sys/timer/start  // 启动任务
POST /sys/timer/executeImmediate  // 立即执行
```

---

## 模式 2：异步任务队列（推荐）⭐

### 适用场景
- 需要任务队列管理
- 需要失败重试机制
- 需要任务执行历史
- 耗时任务（如第三方回调、数据同步）
- 需要并发执行

### 实现步骤

#### 步骤 1：创建 TaskRunner 类

继承 `AbstractTaskExecutionTaskRunner`，实现 `TaskExecutor` 接口：

```java
package com.mldong.modules.{module}.tasks;

import cn.hutool.core.lang.Dict;
import cn.hutool.core.util.ObjectUtil;
import cn.hutool.extra.spring.SpringUtil;
import com.mldong.modules.sys.api.TaskExecutionApi;
import com.mldong.modules.sys.dto.TaskExecutionQueueDTO;
import com.mldong.tasks.AbstractTaskExecutionTaskRunner;
import com.mldong.timer.TaskExecutor;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * {任务名称}任务执行器
 * @author mldong
 * @date {date}
 */
@Component
public class {Entity}TaskRunner extends AbstractTaskExecutionTaskRunner implements TaskExecutor {

    public {Entity}TaskRunner(TaskExecutionApi taskExecutionApi) {
        super(taskExecutionApi);
    }

    /**
     * 获取待执行的任务列表
     */
    @Override
    protected List<TaskExecutionQueueDTO> getPendingTasks() {
        // 从任务队列获取待执行任务（每次最多 100 条）
        return taskExecutionApi.getPendingTasks(this.getClass(), 100);
    }

    @Override
    public String getCron() {
        // 定时调度器执行频率（如：每 3 分钟检查一次任务队列）
        return "0 0/3 * * * ?";
    }

    @Override
    public boolean isXxlJob() {
        return false;
    }

    @Override
    public String getName() {
        return "{任务名称}";
    }

    /**
     * 执行具体的业务任务
     * @param bizId 业务 ID
     * @param ext 扩展参数
     * @return 是否执行成功
     */
    @Override
    public boolean execute(Long bizId, Dict ext) {
        // 1. 查询业务数据
        {Entity} entity = {entityPath}Service.findById(bizId);
        if (entity == null) {
            return true;  // 数据不存在，视为成功
        }
        
        // 2. 执行业务逻辑
        try {
            // 示例：调用第三方接口
            boolean success = {entityPath}Service.callThirdPartyApi(entity, ext);
            return success;
        } catch (Exception e) {
            log.error("执行任务失败，bizId: {}", bizId, e);
            return false;
        }
    }
}
```

#### 步骤 2：创建任务到队列

在业务代码中，将任务添加到队列：

```java
@Service
@RequiredArgsConstructor
public class {Entity}ServiceImpl extends ServiceImpl<{Entity}Mapper, {Entity}> 
    implements {Entity}Service {
    
    private final TaskExecutionApi taskExecutionApi;
    
    /**
     * 创建异步任务
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean createAsyncTask(Long bizId, Dict ext) {
        // 1. 保存业务数据
        {Entity} entity = new {Entity}();
        entity.setId(bizId);
        // ... 设置其他字段
        save(entity);
        
        // 2. 创建任务到队列
        taskExecutionApi.createTask(
            bizId,                          // 业务 ID
            {Entity}TaskRunner.class,       // TaskRunner 类
            JSONUtil.toJsonStr(ext),        // 扩展参数（JSON）
            3                               // 最大重试次数
        );
        
        return true;
    }
}
```

#### 步骤 3：任务自动执行

定时调度器会按照 Cron 表达式定期扫描任务队列：

1. **获取待执行任务** - 从 `sys_task_execution_queue` 表查询
2. **更新状态为执行中** - 防止重复调度
3. **提交到线程池** - 异步执行任务
4. **调用 TaskExecutor.execute()** - 执行业务逻辑
5. **处理执行结果**：
   - 成功 → 归档到历史表
   - 失败 → 增加错误计数
     - 未超过最大重试次数 → 标记为待重试
     - 超过最大重试次数 → 归档为失败

---

## 任务管理接口

框架提供完整的任务管理接口：

### TimerController（定时器管理）

```java
// 查看任务列表
POST /sys/timer/page

// 任务详情
POST /sys/timer/detail

// 启动任务
POST /sys/timer/start

// 停止任务
POST /sys/timer/stop

// 修改任务（Cron、备注）
POST /sys/timer/update

// 重置任务
POST /sys/timer/reset

// 立即执行
POST /sys/timer/executeImmediate
```

### TaskExecutionQueueController（任务队列管理）

```java
// 查看任务队列
POST /sys/taskExecutionQueue/page

// 任务详情
POST /sys/taskExecutionQueue/detail

// 取消任务
POST /sys/taskExecutionQueue/cancelTask
```

### TaskExecutionHistoryController（任务历史管理）

```java
// 查看任务历史
POST /sys/taskExecutionHistory/page

// 任务详情
POST /sys/taskExecutionHistory/detail

// 恢复任务到队列（重新执行）
POST /sys/taskExecutionHistory/restore
```

---

## 完整示例

## 完整示例

### 示例 1：日志持久化任务（简单模式）

```java
package com.mldong.modules.sys.tasks;

import cn.hutool.core.bean.BeanUtil;
import com.mldong.log.LogParam;
import com.mldong.log.impl.DefaultLogStore;
import com.mldong.modules.sys.entity.OpLog;
import com.mldong.modules.sys.service.OpLogService;
import com.mldong.timer.TimerTaskRunner;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.BlockingQueue;

/**
 * 日志持久化定时任务
 * 每 3 秒将内存中的日志批量写入数据库
 * @author mldong
 */
@Component
@RequiredArgsConstructor
public class WriteLogToDbTaskRunner implements TimerTaskRunner {
    
    private final DefaultLogStore logStore;
    private final OpLogService opLogService;
    
    @Override
    public void action() {
        BlockingQueue<LogParam> logQueue = logStore.getLogQueue();
        int batchSize = 500;  // 批量处理大小

        // 持续处理直到队列为空
        while (!logQueue.isEmpty()) {
            List<OpLog> batchLogs = new ArrayList<>(batchSize);
            int currentBatchSize = Math.min(logQueue.size(), batchSize);

            // 从队列中取出当前批次的日志
            for (int i = 0; i < currentBatchSize; i++) {
                LogParam logParam = logQueue.poll();
                if (logParam != null) {
                    OpLog log = convertToOpLog(logParam);
                    batchLogs.add(log);
                }
            }

            // 批量保存到数据库
            if (!batchLogs.isEmpty()) {
                opLogService.saveBatch(batchLogs);
            }

            // 如果当前批次小于设定的批次大小，说明已经处理完
            if (currentBatchSize < batchSize) {
                break;
            }
        }
    }

    @Override
    public String getCron() {
        return "0/3 * * * * ?";  // 每 3 秒执行一次
    }

    @Override
    public boolean isXxlJob() {
        return false;
    }

    @Override
    public String getName() {
        return "日志持久化";
    }
    
    private OpLog convertToOpLog(LogParam logParam) {
        OpLog log = new OpLog();
        BeanUtil.copyProperties(logParam, log);
        return log;
    }
}
```

### 示例 2：第三方回调补偿任务（异步队列模式）

```java
package com.mldong.modules.sys.tasks;

import cn.hutool.core.lang.Dict;
import cn.hutool.core.util.ObjectUtil;
import cn.hutool.extra.spring.SpringUtil;
import com.mldong.modules.sys.api.TaskExecutionApi;
import com.mldong.modules.sys.dto.TaskExecutionQueueDTO;
import com.mldong.modules.sys.entity.ThirdPartyCallback;
import com.mldong.modules.sys.enums.ThirdPartyCallbackHandleStatusEnum;
import com.mldong.modules.sys.service.ThirdPartyCallbackService;
import com.mldong.tasks.AbstractTaskExecutionTaskRunner;
import com.mldong.timer.TaskExecutor;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 第三方回调补偿任务执行器
 * 定时扫描待回调任务，调用第三方接口
 * 支持失败重试（最多 3 次）
 * @author mldong
 */
@Component
public class ThirdPartyCallbackTaskRunner extends AbstractTaskExecutionTaskRunner 
    implements TaskExecutor {

    public ThirdPartyCallbackTaskRunner(TaskExecutionApi taskExecutionApi) {
        super(taskExecutionApi);
    }

    @Override
    protected List<TaskExecutionQueueDTO> getPendingTasks() {
        // 获取待执行的回调任务（每次最多 100 条）
        return taskExecutionApi.getPendingTasks(this.getClass(), 100);
    }

    @Override
    public String getCron() {
        return "0 0/3 * * * ?";  // 每 3 分钟检查一次
    }

    @Override
    public boolean isXxlJob() {
        return false;
    }

    @Override
    public String getName() {
        return "第三方回调补偿任务";
    }

    @Override
    public boolean execute(Long bizId, Dict ext) {
        // 1. 获取 Spring Bean
        ThirdPartyCallbackService callbackService = SpringUtil.getBean(
            ThirdPartyCallbackService.class
        );
        
        // 2. 查询回调记录
        ThirdPartyCallback callback = callbackService.findById(bizId);
        if (callback == null) {
            return true;  // 数据不存在，视为成功
        }
        
        // 3. 检查是否已成功
        if (ThirdPartyCallbackHandleStatusEnum.SUCCESS.getCode()
            .equals(callback.getHandleStatus())) {
            return true;
        }
        
        // 4. 执行回调
        String handleResult = callbackService.handle(callback, false);
        
        // 5. 返回执行结果
        return ObjectUtil.equals(handleResult, "SUCCESS");
    }
}
```

**创建回调任务到队列**：

```java
@Service
@RequiredArgsConstructor
public class ThirdPartyCallbackServiceImpl 
    extends ServiceImpl<ThirdPartyCallbackMapper, ThirdPartyCallback> 
    implements ThirdPartyCallbackService {
    
    private final TaskExecutionApi taskExecutionApi;
    
    /**
     * 创建第三方回调任务
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean createCallback(Long bizId, Dict ext) {
        // 1. 保存回调记录
        ThirdPartyCallback callback = new ThirdPartyCallback();
        callback.setId(bizId);
        // ... 设置其他字段
        save(callback);
        
        // 2. 创建任务到队列
        taskExecutionApi.createTask(
            bizId,                              // 业务 ID
            ThirdPartyCallbackTaskRunner.class, // TaskRunner 类
            JSONUtil.toJsonStr(ext),            // 扩展参数
            3                                   // 最大重试次数
        );
        
        return true;
    }
}
```

---

### 示例 3：短信发送任务（异步队列模式）

**场景说明**：用户注册、订单状态变更等场景需要发送短信通知，直接发送会影响接口响应速度，使用异步任务队列可以保证用户体验。

```java
package com.mldong.modules.biz.tasks;

import cn.hutool.core.lang.Dict;
import cn.hutool.core.util.ObjectUtil;
import cn.hutool.extra.spring.SpringUtil;
import com.mldong.modules.sys.api.TaskExecutionApi;
import com.mldong.modules.sys.dto.TaskExecutionQueueDTO;
import com.mldong.modules.biz.entity.SmsSendRecord;
import com.mldong.modules.biz.enums.SmsSendStatusEnum;
import com.mldong.modules.biz.service.SmsSendRecordService;
import com.mldong.tasks.AbstractTaskExecutionTaskRunner;
import com.mldong.timer.TaskExecutor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 短信发送任务执行器
 * 定时扫描待发送的短信，调用短信网关发送
 * 支持失败重试（最多 3 次）
 * @author mldong
 */
@Slf4j
@Component
public class SmsSendTaskRunner extends AbstractTaskExecutionTaskRunner 
    implements TaskExecutor {

    public SmsSendTaskRunner(TaskExecutionApi taskExecutionApi) {
        super(taskExecutionApi);
    }

    @Override
    protected List<TaskExecutionQueueDTO> getPendingTasks() {
        // 获取待发送的短信任务（每次最多 50 条）
        return taskExecutionApi.getPendingTasks(this.getClass(), 50);
    }

    @Override
    public String getCron() {
        return "0/10 * * * * ?";  // 每 10 秒检查一次
    }

    @Override
    public boolean isXxlJob() {
        return false;
    }

    @Override
    public String getName() {
        return "短信发送任务";
    }

    @Override
    public boolean execute(Long bizId, Dict ext) {
        try {
            // 1. 获取 Spring Bean
            SmsSendRecordService smsService = SpringUtil.getBean(SmsSendRecordService.class);
            
            // 2. 查询短信记录
            SmsSendRecord smsRecord = smsService.findById(bizId);
            if (smsRecord == null) {
                log.warn("短信记录不存在，bizId: {}", bizId);
                return true;
            }
            
            // 3. 检查是否已发送成功
            if (SmsSendStatusEnum.SUCCESS.getCode().equals(smsRecord.getSendStatus())) {
                return true;
            }
            
            // 4. 调用短信网关发送
            String phone = smsRecord.getPhone();
            String templateCode = smsRecord.getTemplateCode();
            String templateParam = smsRecord.getTemplateParam();
            
            // 示例：调用阿里云短信 API
            boolean success = sendSmsViaAliyun(phone, templateCode, templateParam);
            
            if (success) {
                // 5. 更新发送状态为成功
                smsService.updateSendStatus(bizId, SmsSendStatusEnum.SUCCESS.getCode(), null);
                log.info("短信发送成功，phone: {}, bizId: {}", phone, bizId);
            } else {
                log.error("短信发送失败，phone: {}, bizId: {}", phone, bizId);
            }
            
            return success;
            
        } catch (Exception e) {
            log.error("短信发送异常，bizId: {}", bizId, e);
            return false;  // 触发重试
        }
    }
    
    /**
     * 调用短信网关发送短信
     */
    private boolean sendSmsViaAliyun(String phone, String templateCode, String templateParam) {
        // 实际项目中调用短信 API
        // 示例：return aliyunSmsClient.send(phone, templateCode, templateParam);
        return true;
    }
}
```

**创建短信发送任务**：

```java
@Service
@RequiredArgsConstructor
public class UserServiceImpl extends ServiceImpl<UserMapper, User> 
    implements UserService {
    
    private final TaskExecutionApi taskExecutionApi;
    private final SmsSendRecordService smsSendRecordService;
    
    /**
     * 用户注册
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean register(UserParam param) {
        // 1. 保存用户
        User user = new User();
        BeanUtil.copyProperties(param, user);
        save(user);
        
        // 2. 创建短信发送记录
        SmsSendRecord smsRecord = new SmsSendRecord();
        smsRecord.setPhone(user.getPhone());
        smsRecord.setTemplateCode("SMS_REGISTER");
        smsRecord.setTemplateParam(JSONUtil.toJsonStr(Dict.create()
            .set("code", "123456")));
        smsRecord.setSendStatus(SmsSendStatusEnum.PENDING.getCode());
        smsSendRecordService.save(smsRecord);
        
        // 3. 创建异步任务
        Dict ext = Dict.create();
        ext.put("phone", user.getPhone());
        ext.put("type", "register");
        
        taskExecutionApi.createTask(
            smsRecord.getId(),              // 业务 ID（短信记录 ID）
            SmsSendTaskRunner.class,        // TaskRunner 类
            JSONUtil.toJsonStr(ext),        // 扩展参数
            3                               // 最大重试次数
        );
        
        return true;
    }
}
```

---

### 示例 4：消息提醒任务（异步队列模式）

**场景说明**：订单超时提醒、审批待办提醒等场景，需要定时扫描并发送站内消息或推送通知。

```java
package com.mldong.modules.biz.tasks;

import cn.hutool.core.lang.Dict;
import cn.hutool.extra.spring.SpringUtil;
import com.mldong.modules.sys.api.TaskExecutionApi;
import com.mldong.modules.sys.dto.TaskExecutionQueueDTO;
import com.mldong.modules.biz.entity.MessageReminder;
import com.mldong.modules.biz.enums.ReminderStatusEnum;
import com.mldong.modules.biz.service.MessageReminderService;
import com.mldong.tasks.AbstractTaskExecutionTaskRunner;
import com.mldong.timer.TaskExecutor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 消息提醒任务执行器
 * 定时扫描待提醒的消息，发送站内消息或推送通知
 * @author mldong
 */
@Slf4j
@Component
public class MessageReminderTaskRunner extends AbstractTaskExecutionTaskRunner 
    implements TaskExecutor {

    public MessageReminderTaskRunner(TaskExecutionApi taskExecutionApi) {
        super(taskExecutionApi);
    }

    @Override
    protected List<TaskExecutionQueueDTO> getPendingTasks() {
        // 获取待发送的提醒任务（每次最多 100 条）
        return taskExecutionApi.getPendingTasks(this.getClass(), 100);
    }

    @Override
    public String getCron() {
        return "0 0/1 * * * ?";  // 每 1 分钟检查一次
    }

    @Override
    public boolean isXxlJob() {
        return false;
    }

    @Override
    public String getName() {
        return "消息提醒任务";
    }

    @Override
    public boolean execute(Long bizId, Dict ext) {
        try {
            // 1. 获取 Spring Bean
            MessageReminderService reminderService = SpringUtil.getBean(
                MessageReminderService.class
            );
            
            // 2. 查询提醒记录
            MessageReminder reminder = reminderService.findById(bizId);
            if (reminder == null) {
                return true;
            }
            
            // 3. 检查是否已提醒
            if (ReminderStatusEnum.SUCCESS.getCode()
                .equals(reminder.getReminderStatus())) {
                return true;
            }
            
            // 4. 根据提醒类型发送消息
            String reminderType = reminder.getReminderType();
            boolean success = false;
            
            switch (reminderType) {
                case "ORDER_TIMEOUT":
                    // 订单超时提醒
                    success = sendOrderTimeoutReminder(reminder);
                    break;
                case "APPROVAL_PENDING":
                    // 审批待办提醒
                    success = sendApprovalReminder(reminder);
                    break;
                case "TASK_ASSIGNED":
                    // 任务分配提醒
                    success = sendTaskAssignedReminder(reminder);
                    break;
                default:
                    log.warn("未知的提醒类型: {}", reminderType);
                    return true;
            }
            
            // 5. 更新提醒状态
            if (success) {
                reminderService.updateStatus(bizId, ReminderStatusEnum.SUCCESS.getCode());
            }
            
            return success;
            
        } catch (Exception e) {
            log.error("消息提醒异常，bizId: {}", bizId, e);
            return false;
        }
    }
    
    /**
     * 发送订单超时提醒
     */
    private boolean sendOrderTimeoutReminder(MessageReminder reminder) {
        Long userId = reminder.getUserId();
        String message = "您的订单 " + reminder.getBizNo() + " 即将超时，请尽快处理";
        
        // 发送站内消息
        // messageService.sendInboxMessage(userId, message);
        
        // 发送 WebSocket 推送
        // websocketService.pushMessage(userId, message);
        
        return true;
    }
    
    /**
     * 发送审批待办提醒
     */
    private boolean sendApprovalReminder(MessageReminder reminder) {
        Long userId = reminder.getUserId();
        String message = "您有新的审批待办：" + reminder.getTitle();
        
        // 发送站内消息
        // messageService.sendInboxMessage(userId, message);
        
        return true;
    }
    
    /**
     * 发送任务分配提醒
     */
    private boolean sendTaskAssignedReminder(MessageReminder reminder) {
        Long userId = reminder.getUserId();
        String message = "您被分配了新任务：" + reminder.getTitle();
        
        // 发送站内消息
        // messageService.sendInboxMessage(userId, message);
        
        return true;
    }
}
```

**创建消息提醒任务**：

```java
@Service
@RequiredArgsConstructor
public class OrderServiceImpl extends ServiceImpl<OrderMapper, Order> 
    implements OrderService {
    
    private final TaskExecutionApi taskExecutionApi;
    private final MessageReminderService reminderService;
    
    /**
     * 创建订单超时提醒
     */
    @Override
    public void createOrderTimeoutReminder(Long orderId) {
        Order order = getById(orderId);
        if (order == null) {
            return;
        }
        
        // 1. 创建提醒记录
        MessageReminder reminder = new MessageReminder();
        reminder.setUserId(order.getUserId());
        reminder.setBizNo(order.getOrderNo());
        reminder.setTitle("订单超时提醒");
        reminder.setReminderType("ORDER_TIMEOUT");
        reminder.setReminderStatus(ReminderStatusEnum.PENDING.getCode());
        reminderService.save(reminder);
        
        // 2. 创建异步任务
        Dict ext = Dict.create();
        ext.put("orderId", orderId);
        ext.put("orderNo", order.getOrderNo());
        
        taskExecutionApi.createTask(
            reminder.getId(),                 // 业务 ID
            MessageReminderTaskRunner.class,  // TaskRunner 类
            JSONUtil.toJsonStr(ext),          // 扩展参数
            2                                 // 最大重试次数
        );
    }
}
```

---

### 示例 5：跨库数据同步任务（异步队列模式）

**场景说明**：业务库（如 MySQL）需要定时同步到数据仓库（如 ClickHouse），但不能直接扫描业务库，通过任务队列记录需要同步的数据 ID，定时任务处理同步逻辑。

```java
package com.mldong.modules.biz.tasks;

import cn.hutool.core.lang.Dict;
import cn.hutool.extra.spring.SpringUtil;
import com.mldong.modules.sys.api.TaskExecutionApi;
import com.mldong.modules.sys.dto.TaskExecutionQueueDTO;
import com.mldong.modules.biz.entity.Order;
import com.mldong.modules.biz.service.OrderService;
import com.mldong.tasks.AbstractTaskExecutionTaskRunner;
import com.mldong.timer.TaskExecutor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 订单数据同步任务执行器
 * 将业务库的订单数据同步到数据仓库（ClickHouse）
 * 通过任务队列记录需要同步的订单 ID，避免直接扫描业务库
 * @author mldong
 */
@Slf4j
@Component
public class OrderSyncTaskRunner extends AbstractTaskExecutionTaskRunner 
    implements TaskExecutor {

    public OrderSyncTaskRunner(TaskExecutionApi taskExecutionApi) {
        super(taskExecutionApi);
    }

    @Override
    protected List<TaskExecutionQueueDTO> getPendingTasks() {
        // 获取待同步的订单任务（每次最多 200 条）
        return taskExecutionApi.getPendingTasks(this.getClass(), 200);
    }

    @Override
    public String getCron() {
        return "0 0/5 * * * ?";  // 每 5 分钟检查一次
    }

    @Override
    public boolean isXxlJob() {
        return false;
    }

    @Override
    public String getName() {
        return "订单数据同步任务";
    }

    @Override
    public boolean execute(Long bizId, Dict ext) {
        try {
            // 1. 获取 Spring Bean
            OrderService orderService = SpringUtil.getBean(OrderService.class);
            
            // 2. 查询订单数据
            Order order = orderService.findById(bizId);
            if (order == null) {
                log.warn("订单不存在，bizId: {}", bizId);
                return true;  // 数据不存在，视为成功
            }
            
            // 3. 同步到数据仓库
            boolean success = syncToDataWarehouse(order);
            
            if (success) {
                log.info("订单同步成功，orderId: {}", bizId);
            } else {
                log.error("订单同步失败，orderId: {}", bizId);
            }
            
            return success;
            
        } catch (Exception e) {
            log.error("订单同步异常，bizId: {}", bizId, e);
            return false;  // 触发重试
        }
    }
    
    /**
     * 同步订单到数据仓库
     */
    private boolean syncToDataWarehouse(Order order) {
        try {
            // 示例：调用 ClickHouse JDBC 插入数据
            // String sql = "INSERT INTO order_warehouse (...) VALUES (...)";
            // clickHouseJdbcTemplate.update(sql, ...);
            
            log.debug("同步订单到数据仓库: {}", order.getId());
            return true;
            
        } catch (Exception e) {
            log.error("同步到数据仓库失败", e);
            return false;
        }
    }
}
```

**创建数据同步任务**：

```java
@Service
@RequiredArgsConstructor
public class OrderServiceImpl extends ServiceImpl<OrderMapper, Order> 
    implements OrderService {
    
    private final TaskExecutionApi taskExecutionApi;
    
    /**
     * 订单支付成功后，创建同步任务
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean payOrder(Long orderId, String payNo) {
        // 1. 更新订单状态
        Order order = new Order();
        order.setId(orderId);
        order.setStatus(OrderStatusEnum.PAID.getCode());
        order.setPayNo(payNo);
        order.setPayTime(new Date());
        boolean success = updateById(order);
        
        if (success) {
            // 2. 创建数据同步任务（异步处理，不阻塞主流程）
            Dict ext = Dict.create();
            ext.put("orderId", orderId);
            ext.put("syncType", "PAYMENT");
            
            taskExecutionApi.createTask(
                orderId,                    // 业务 ID（订单 ID）
                OrderSyncTaskRunner.class,  // TaskRunner 类
                JSONUtil.toJsonStr(ext),    // 扩展参数
                3                           // 最大重试次数
            );
        }
        
        return success;
    }
    
    /**
     * 批量创建历史数据同步任务
     */
    @Override
    public void batchCreateSyncTasks(Date startTime, Date endTime) {
        // 查询需要同步的订单 ID 列表
        List<Long> orderIds = baseMapper.selectOrderIdsByTimeRange(startTime, endTime);
        
        // 批量创建同步任务
        orderIds.forEach(orderId -> {
            Dict ext = Dict.create();
            ext.put("orderId", orderId);
            ext.put("syncType", "HISTORY");
            
            taskExecutionApi.createTask(
                orderId,
                OrderSyncTaskRunner.class,
                JSONUtil.toJsonStr(ext),
                3
            );
        });
        
        log.info("批量创建同步任务成功，共 {} 条", orderIds.size());
    }
}
```

**优势说明**：
- ✅ **不阻塞主流程** - 支付成功后立即返回，同步任务异步执行
- ✅ **失败重试** - 同步失败自动重试，保证数据一致性
- ✅ **可控节奏** - 通过 Cron 控制同步频率，避免对业务库造成压力
- ✅ **可监控** - 通过任务队列和历史表监控同步状态
- ✅ **可恢复** - 失败任务可以从历史表恢复到队列重新执行

---

## 注意事项

### 1. 线程池配置

`AbstractTaskExecutionTaskRunner` 使用默认线程池，如需自定义：

```java
@Component
public class CustomTaskRunner extends AbstractTaskExecutionTaskRunner 
    implements TaskExecutor {
    
    // 覆盖线程池
    protected final ExecutorService taskExecutor = ThreadUtil.newExecutor(10);
    
    // ...
}
```

### 2. 任务幂等性

确保任务执行逻辑是幂等的，避免重复执行导致数据不一致：

```java
@Override
public boolean execute(Long bizId, Dict ext) {
    // 1. 查询任务状态
    {Entity} entity = {entityPath}Service.findById(bizId);
    if (entity == null || entity.getStatus() == COMPLETED) {
        return true;  // 已完成，直接返回成功
    }
    
    // 2. 执行业务逻辑
    // ...
}
```

### 3. 异常处理

任务执行时应捕获异常，返回 `false` 触发重试：

```java
@Override
public boolean execute(Long bizId, Dict ext) {
    try {
        // 执行业务逻辑
        return doSomething(bizId, ext);
    } catch (Exception e) {
        log.error("任务执行失败，bizId: {}", bizId, e);
        return false;  // 触发重试
    }
}
```

### 4. 扩展参数使用

通过 `ext` 参数传递任务所需的额外数据：

```java
// 创建任务时传递
Dict ext = Dict.create();
ext.put("callbackUrl", "https://example.com/callback");
ext.put("retryCount", 3);
taskExecutionApi.createTask(bizId, TaskRunner.class, 
    JSONUtil.toJsonStr(ext), 3);

// 执行任务时获取
@Override
public boolean execute(Long bizId, Dict ext) {
    String callbackUrl = ext.getStr("callbackUrl");
    int retryCount = ext.getInt("retryCount");
    // ...
}
```

### 5. 任务优先级

可通过调整 Cron 表达式或任务获取逻辑实现优先级：

```java
@Override
protected List<TaskExecutionQueueDTO> getPendingTasks() {
    // 优先获取高优先级任务
    return taskExecutionApi.getPendingTasksByPriority(
        this.getClass(), 100, "HIGH"
    );
}
```

---

## 检查清单

### 简单定时任务检查
- [ ] 实现 `TimerTaskRunner` 接口
- [ ] 添加 `@Component` 注解
- [ ] 实现 `action()` 方法
- [ ] 配置 `getCron()` 表达式
- [ ] 设置 `isXxlJob()` 为 false
- [ ] 设置 `getName()` 任务名称

### 异步任务队列检查
- [ ] 继承 `AbstractTaskExecutionTaskRunner`
- [ ] 实现 `TaskExecutor` 接口
- [ ] 实现 `getPendingTasks()` 方法
- [ ] 实现 `execute()` 方法
- [ ] 通过 `TaskExecutionApi.createTask()` 创建任务
- [ ] 确保任务幂等性
- [ ] 合理设置最大重试次数
- [ ] 捕获异常并返回 false 触发重试

### 任务管理检查
- [ ] 提供任务查看接口
- [ ] 提供任务启停接口
- [ ] 提供任务立即执行接口
- [ ] 提供任务取消接口
- [ ] 提供历史恢复接口

---

## 总结

定时任务的核心流程：

### 简单模式
1. **实现 TimerTaskRunner** - 创建定时任务类
2. **配置 Cron 表达式** - 设置执行频率
3. **自动注册** - 框架自动扫描并注册任务
4. **后台管理** - 通过接口控制任务启停

### 异步队列模式（推荐）
1. **继承 AbstractTaskExecutionTaskRunner** - 创建任务调度器
2. **实现 TaskExecutor** - 编写业务逻辑
3. **创建任务到队列** - 通过 `TaskExecutionApi.createTask()`
4. **自动调度执行** - 定时扫描队列，异步执行任务
5. **失败重试** - 自动重试，超过次数归档

**关键原则**：
- 轻量任务使用简单模式
- 复杂任务使用异步队列模式
- 确保任务幂等性
- 合理设置重试次数
- 做好异常处理
- 监控任务执行状态

**扩展能力**：
- 框架内置定时器支持 Cron 表达式
- 支持 XXL-JOB 集成（设置 `isXxlJob() = true`）
- 自动任务队列管理和重试
- 任务执行历史归档
- 后台动态控制任务启停
