package com.mldong.modules.wf.engine.core;

import cn.hutool.core.lang.Dict;
import cn.hutool.core.util.ArrayUtil;
import cn.hutool.core.util.ObjectUtil;
import cn.hutool.core.util.StrUtil;
import org.dromara.hutool.json.JSONUtil;
import com.mldong.exception.ServiceException;
import com.mldong.modules.wf.engine.FlowEngine;
import com.mldong.modules.wf.engine.FlowInterceptor;
import com.mldong.modules.wf.engine.cfg.Configuration;
import com.mldong.modules.wf.engine.event.ProcessEvent;
import com.mldong.modules.wf.engine.event.ProcessPublisher;
import com.mldong.modules.wf.engine.ex.JFlowException;
import com.mldong.modules.wf.engine.model.*;
import com.mldong.modules.wf.engine.parser.ModelParser;
import com.mldong.modules.wf.engine.util.FlowUtil;
import com.mldong.modules.wf.entity.ProcessDefine;
import com.mldong.modules.wf.entity.ProcessInstance;
import com.mldong.modules.wf.entity.ProcessTask;
import com.mldong.modules.wf.enums.FlowConst;
import com.mldong.modules.wf.enums.ProcessEventTypeEnum;
import com.mldong.modules.wf.enums.ProcessSubmitTypeEnum;
import com.mldong.modules.wf.enums.ProcessTaskPerformTypeEnum;
import com.mldong.modules.wf.enums.ProcessTaskStateEnum;
import com.mldong.modules.wf.enums.ReapplyModeEnum;
import com.mldong.modules.wf.enums.err.WfErrEnum;
import com.mldong.modules.wf.service.ProcessDefineService;
import com.mldong.modules.wf.service.ProcessInstanceService;
import com.mldong.modules.wf.service.ProcessTaskService;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Supplier;

/**
 *
 * 工作流引擎实现
 * @author mldong
 * @date 2023/5/29
 */
public class FlowEngineImpl implements FlowEngine {
    protected Configuration configuration;
    private ProcessDefineService processDefineService;
    private ProcessInstanceService processInstanceService;
    private ProcessTaskService processTaskService;
    /** 同实例串行化锁（汇合一次性放行、同一任务重复办理、退回与另一支汇合交错） */
    private static final ConcurrentHashMap<Long, ReentrantLock> INSTANCE_LOCKS = new ConcurrentHashMap<>();
    /** 事务模板：锁必须在事务外获取，否则 REPEATABLE READ 快照可能建立在对方提交前 */
    private TransactionTemplate txTemplate;
    @Override
    public FlowEngine configure(Configuration config) {
        this.configuration = config;
        processDefineService = ServiceContext.find(ProcessDefineService.class);
        processInstanceService = ServiceContext.find(ProcessInstanceService.class);
        processTaskService = ServiceContext.find(ProcessTaskService.class);
        try {
            PlatformTransactionManager txManager = ServiceContext.find(PlatformTransactionManager.class);
            if (txManager != null) {
                this.txTemplate = new TransactionTemplate(txManager);
            }
        } catch (Exception ignored) {
            // 非 Spring 上下文（单元/嵌入测试）不装配事务，调用方按普通方法执行
        }
        return this;
    }

    /** 事务内执行；锁由各办理入口在调用本方法之前获取（锁在事务外） */
    private <T> T inTx(Supplier<T> body) {
        return txTemplate == null ? body.get() : txTemplate.execute(status -> body.get());
    }

    @Override
    public ProcessDefineService processDefineService() {
        return processDefineService;
    }

    @Override
    public ProcessInstanceService processInstanceService() {
        return processInstanceService;
    }

    @Override
    public ProcessTaskService processTaskService() {
        return processTaskService;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ProcessInstance startProcessInstanceById(Long id, String operator, Dict args) {
        return startProcessInstanceById(id, operator, args, null, null);
    }

    @Override
    public ProcessInstance startProcessInstanceById(Long id, String operator, Dict args, Long parentId, String parentNodeName) {
        // 1. 根据流程定义ID查询流程定义文件
        ProcessDefine processDefine = processDefineService.getById(id);
        if(processDefine==null) {
            throw new JFlowException(WfErrEnum.NOT_FOUND_PROCESS_DEFINE);
        }
        // 2. 将流程定义文件转成流程模型
        ProcessModel processModel = processDefineService.processDefineToModel(processDefine);
        // 3. 根据流程定义对象创建流程实例
        ProcessInstance processInstance = processInstanceService.createProcessInstance(processDefine,operator, args, parentId, parentNodeName);
        // 20260504 增加抄送逻辑
        // 存在抄送
        Object ccUserIds = args.get(FlowConst.CC_ACTORS_START);
        if(ObjectUtil.isNotEmpty(ccUserIds)) {
            Long processInstanceId = processInstance.getId();
            // 抄送人列表
            if(ccUserIds instanceof String) {
                this.processInstanceService().createCCInstance(processInstanceId,operator,
                        ((String) ccUserIds).split(","));
            } else if(ccUserIds instanceof Collection) {
                this.processInstanceService().createCCInstance(processInstanceId,operator,
                        ArrayUtil.toArray((Collection) ccUserIds,String.class));
            }
        }
        // 4. 构建执行参数对象
        Execution execution = new Execution();
        execution.setProcessModel(processModel);
        execution.setProcessInstance(processInstance);
        execution.setProcessInstanceId(processInstance.getId());
        execution.setEngine(this);
        execution.setArgs(args);
        // 5. 拿到开始节点模型，调用其execute方法
        processModel.getStart().execute(execution);
        return processInstance;
    }

    @Override
    public List<ProcessTask> executeProcessTask(Long processTaskId, String operator, Dict args) {
        ReentrantLock lock = lockFor(processTaskId);
        lock.lock();
        try {
            return inTx(() -> doExecuteProcessTask(processTaskId, operator, args));
        } finally {
            lock.unlock();
        }
    }

    private List<ProcessTask> doExecuteProcessTask(Long processTaskId, String operator, Dict args) {
        ProcessTask snapshot = processTaskService.getById(processTaskId);
        if (snapshot != null && ProcessTaskStateEnum.DOING.getCode().equals(snapshot.getTaskState())
                && ReapplySupport.reapplyOf(snapshot) != null) {
            return executeReapply(snapshot, operator, args);
        }
        Execution execution = execute(processTaskId,operator,args);
        if(execution == null) return Collections.emptyList();
        ProcessModel processModel = execution.getProcessModel();
        // 7. 根据流程任务名称获取对应的任务节点模型
        NodeModel nodeModel = processModel.getNode(execution.getProcessTask().getTaskName());
        // 8. 调用节点模型执行方法
        nodeModel.execute(execution);
        return execution.getProcessTaskList();
    }

    @Override
    public List<ProcessTask> executeAndJumpTask(Long processTaskId, String operator, Dict args, String nodeName) {
        ReentrantLock lock = lockFor(processTaskId);
        lock.lock();
        try {
            ProcessTask snapshot = processTaskService.getById(processTaskId);
            rejectMarkedApplicant(snapshot, "跳转");
            // issues/243 甲案：「退回上一步」（nodeName 空 ⇒ 血缘腿）的两道守卫排在任何状态变更之前——
            // doExecuteAndJumpTask 里的 execute() 会 finishProcessTask 把当前行办结，而本引擎的
            // txTemplate 在拿不到 PlatformTransactionManager 时是 null（无回滚），守卫后置就留下
            // "报错但待办已被办结、又没有复活行"的半状态。与后加签写入口四判据同一规矩。
            if(StrUtil.isEmpty(nodeName)) {
                checkRollbackPossible(snapshot);
            } else {
                // issues/243 §8-2：命名跳转的「找不到节点模型」同族缺口，同一规矩前置
                checkJumpTargetExists(snapshot, nodeName);
            }
            return inTx(() -> doExecuteAndJumpTask(processTaskId, operator, args, nodeName));
        } finally {
            lock.unlock();
        }
    }

    /**
     * 退回上一步的写前置守卫（issues/243 甲案）：只做一件事——把
     * {@code ProcessTaskServiceImpl.checkRejectable} 的两道判据提到状态变更之前。
     * <b>不</b>在这里报「任务不在进行中／无权办理」（那两档由 execute() 报固定错，
     * 本来就在 finishProcessTask 之前，天然零写入），也不在这里发明第二套文案；
     * 取不到实例或定义时一律放行，交给 execute() 走它原有的形状。
     */
    private void checkRollbackPossible(ProcessTask current) {
        if(current == null || !ProcessTaskStateEnum.DOING.getCode().equals(current.getTaskState())) return;
        ProcessInstance processInstance = processInstanceService.getById(current.getProcessInstanceId());
        if(processInstance == null) return;
        ProcessDefine processDefine = processDefineService.getById(processInstance.getProcessDefineId());
        if(processDefine == null) return;
        processTaskService.checkRejectable(ModelParser.parse(processDefine.getContent()), current);
    }

    /**
     * 命名跳转的节点存在性前置守卫（issues/243 §8-2）：与 {@link #checkRollbackPossible} 同族同规矩。
     * 从前「根据节点名称[X]无法找到节点模型」是在 {@code execute()} 把当前行办结之后才抛的，
     * 内存/无事务调用方退不回去 ⇒ 节点名写错一次就把自己的待办弄丢。这里只读，
     * 抛的仍是原来那一句；取不到任务/实例/定义一律放行给 {@code execute()} 报它的既有固定错。
     */
    private void checkJumpTargetExists(ProcessTask current, String nodeName) {
        if(current == null || !ProcessTaskStateEnum.DOING.getCode().equals(current.getTaskState())) return;
        ProcessInstance processInstance = processInstanceService.getById(current.getProcessInstanceId());
        if(processInstance == null) return;
        ProcessDefine processDefine = processDefineService.getById(processInstance.getProcessDefineId());
        if(processDefine == null) return;
        if(ModelParser.parse(processDefine.getContent()).getNode(nodeName) == null) {
            ServiceException.throwBiz(99999999, "根据节点名称[" + nodeName + "]无法找到节点模型");
        }
    }

    private List<ProcessTask> doExecuteAndJumpTask(Long processTaskId, String operator, Dict args, String nodeName) {
        Execution execution = execute(processTaskId, operator, args);
        if(execution == null) return Collections.emptyList();
        ProcessModel model = execution.getProcessModel();
        if(StrUtil.isEmpty(nodeName)) {
            ProcessTask newTask = processTaskService.rejectTask(model, execution.getProcessTask());
            execution.addTask(newTask);
        } else {
            NodeModel nodeModel = model.getNode(nodeName);
            if(nodeModel == null) {
                ServiceException.throwBiz(99999999, "根据节点名称[" + nodeName + "]无法找到节点模型");
            }
            // 判断是否为第一个任务节点
            if(nodeModel instanceof TaskModel) {
                TaskModel taskModel = (TaskModel) nodeModel;
                if(FlowUtil.isFistTaskName(model,taskModel.getName())) {
                    // 第一个任务节点为申请节点，处理人等于流程发起人
                    taskModel.setAssignee(execution.getProcessInstance().getOperator());
                }
            }
            //动态创建转移对象，由转移对象执行execution实例
            TransitionModel tm = new TransitionModel();
            tm.setTarget(nodeModel);
            tm.setEnabled(true);
            tm.execute(execution);
        }
        return execution.getProcessTaskList();
    }

    @Override
    public List<ProcessTask> executeAndJumpToEnd(Long processTaskId, String operator, Dict args) {
        ReentrantLock lock = lockFor(processTaskId);
        lock.lock();
        try {
            rejectMarkedApplicant(processTaskService.getById(processTaskId), "拒绝");
            return inTx(() -> doExecuteAndJumpToEnd(processTaskId, operator, args));
        } finally {
            lock.unlock();
        }
    }

    private List<ProcessTask> doExecuteAndJumpToEnd(Long processTaskId, String operator, Dict args) {
        Execution execution = execute(processTaskId, operator, args);
        if(execution == null) return Collections.emptyList();
        ProcessModel model = execution.getProcessModel();
        // 拒绝结束：本节点未完成的加签任务一并废弃，不留孤儿待办（规范 04 · 后加签）
        AddSignSupport.abandonDoingOnNode(model, processTaskService, execution.getProcessInstanceId(),
                execution.getProcessTask().getTaskName(), operator);
        List<EndModel> endModelList = model.getModels(EndModel.class);
        endModelList.forEach(endModel -> {
            TransitionModel tm = new TransitionModel();
            tm.setTarget(endModel);
            tm.setEnabled(true);
            tm.execute(execution);
        });
        return execution.getProcessTaskList();
    }

    @Override
    public List<ProcessTask> executeAndJumpToFirstTaskNode(Long processTaskId, String operator, Dict args) {
        ReentrantLock lock = lockFor(processTaskId);
        lock.lock();
        try {
            ProcessTask snapshot = processTaskService.getById(processTaskId);
            rejectMarkedApplicant(snapshot, "再次退回");
            return inTx(() -> doExecuteAndJumpToFirstTaskNode(processTaskId, operator, args));
        } finally {
            lock.unlock();
        }
    }

    private List<ProcessTask> doExecuteAndJumpToFirstTaskNode(Long processTaskId, String operator, Dict args) {
        {
            ProcessTask snapshot = processTaskService.getById(processTaskId);
            ProcessModel model = null;
            TaskModel sourceNode = null;
            if (snapshot != null && ProcessTaskStateEnum.DOING.getCode().equals(snapshot.getTaskState())) {
                ProcessInstance instance = processInstanceService.getById(snapshot.getProcessInstanceId());
                if (instance != null) {
                    ProcessDefine define = processDefineService.getById(instance.getProcessDefineId());
                    if (define != null) {
                        model = processDefineService.processDefineToModel(define);
                        NodeModel node = model.getNode(snapshot.getTaskName());
                        if (node instanceof TaskModel) {
                            sourceNode = (TaskModel) node;
                        }
                    }
                }
            }
            // 校验放在任何状态变更之前：非法配置/不支持的形状不得先完成任务、先发通知
            boolean direct = sourceNode != null
                    && ReapplyModeEnum.RETURN_TO_SOURCE.equals(sourceNode.getReapplyMode());
            if (direct) {
                validateReturnToSource(model, sourceNode);
            }
            Execution execution = execute(processTaskId, operator, args);
            if(execution == null) return Collections.emptyList();
            model = execution.getProcessModel();
            // 退回发起人：本节点未完成的加签任务一并废弃，不留孤儿待办（规范 04 · 后加签）
            AddSignSupport.abandonDoingOnNode(model, processTaskService, execution.getProcessInstanceId(),
                    execution.getProcessTask().getTaskName(), operator);
            if (direct) {
                createReturnToSourceApplication(execution, sourceNode, snapshot);
            } else {
                StartModel startModel = model.getStart();
                startModel.getOutputs().forEach(transitionModel -> {
                    transitionModel.setEnabled(true);
                    // 调整参与者为流程发起人
                    if(transitionModel.getTarget() instanceof TaskModel) {
                        TaskModel taskModel = (TaskModel) transitionModel.getTarget();
                        taskModel.setAssignee(execution.getProcessInstance().getOperator());
                    }
                    transitionModel.execute(execution);
                });
            }
            return execution.getProcessTaskList();
        }
    }

    // 退回修改、重提直返

    /** 带直返上下文的进行中申请待办只接受 submitType=5，其他跳转/退回/拒绝在改状态前拒绝 */
    private void rejectMarkedApplicant(ProcessTask snapshot, String action) {
        if (snapshot != null && ProcessTaskStateEnum.DOING.getCode().equals(snapshot.getTaskState())
                && ReapplySupport.reapplyOf(snapshot) != null) {
            ServiceException.throwBiz(99999999,
                    "带重提直返标记的申请待办不允许" + action + "，只接受重新提交(submitType=5)");
        }
    }

    private void validateReturnToSource(ProcessModel model, TaskModel sourceNode) {
        if (ProcessTaskPerformTypeEnum.COUNTERSIGN.equals(sourceNode.getPerformType())) {
            ServiceException.throwBiz(99999999, "会签节点[" + sourceNode.getName() + "]不支持退回修改直返");
        }
        if (FlowUtil.isFistTaskName(model, sourceNode.getName())) {
            ServiceException.throwBiz(99999999, "申请节点[" + sourceNode.getName() + "]不能配置重提直返");
        }
        if (firstTaskModel(model) == null) {
            ServiceException.throwBiz(99999999, "流程定义缺少申请节点，无法退回发起人");
        }
    }

    private TaskModel firstTaskModel(ProcessModel model) {
        for (TaskModel t : model.getTasks()) {
            if (FlowUtil.isFistTaskName(model, t.getName())) {
                return t;
            }
        }
        return null;
    }

    private void createReturnToSourceApplication(Execution execution, TaskModel sourceNode, ProcessTask sourceTask) {
        ProcessInstance instance = execution.getProcessInstance();
        TaskModel applyModel = firstTaskModel(execution.getProcessModel());
        // 直返申请待办参与者固定为发起人：指定下一节点处理人/节点 assignee/assignmentHandler 一律不参与
        execution.getArgs().remove(FlowConst.NEXT_NODE_OPERATOR);
        applyModel.setAssignee(instance.getOperator());
        execution.setInheritedScopes(ReapplySupport.emptyScopes());
        execution.setProcessTaskId(sourceTask.getId());
        List<ProcessTask> created = processTaskService.createTask(applyModel, execution);
        execution.addTasks(created);
        ProcessTask appTask = created.get(0);
        Dict vars = ReapplySupport.varsOf(appTask);
        vars.put(ReapplySupport.VAR_REAPPLY_CTX, ReapplySupport.newReapplyContext(
                ReapplyModeEnum.RETURN_TO_SOURCE.name(), sourceTask.getId(), sourceNode.getName(),
                ReapplySupport.scopesOf(sourceTask)));
        appTask.setVariable(JSONUtil.toJsonStr(vars));
        processTaskService.updateProcessTask(appTask);
        // 与 CreateTaskHandler 同序：建单拦截器 + 任务开始事件；来源节点 post 拦截器保留语义
        afterCreateTasks(execution, created, applyModel);
        NodeModel completed = execution.getProcessModel().getNode(sourceNode.getName());
        if (completed != null) {
            completed.executePostInterceptors(execution);
        }
    }

    /** 建单拦截器与 TASK_START 事件（对齐 CreateTaskHandler），供直返两条建单路径复用 */
    private void afterCreateTasks(Execution execution, List<ProcessTask> created, TaskModel nodeModel) {
        execution.setNodeModel(nodeModel);
        ServiceContext.findList(FlowInterceptor.class).forEach(flowInterceptor -> flowInterceptor.intercept(execution));
        created.forEach(processTask -> ProcessPublisher.notify(ProcessEvent.builder()
                .eventType(ProcessEventTypeEnum.PROCESS_TASK_START).sourceId(processTask.getId()).build()));
    }

    private List<ProcessTask> executeReapply(ProcessTask applyTask, String operator, Dict args) {
        Integer submitType = args.getInt(FlowConst.SUBMIT_TYPE);
        if (submitType == null) {
            submitType = ProcessSubmitTypeEnum.RE_APPLY.getCode();
        }
        if (!ProcessSubmitTypeEnum.RE_APPLY.getCode().equals(submitType)) {
            ServiceException.throwBiz(99999999, "带重提直返标记的申请待办只接受重新提交(submitType=5)");
        }
        ProcessInstance instance = processInstanceService.getById(applyTask.getProcessInstanceId());
        if (instance == null) {
            ServiceException.throwBiz(99999999, "流程实例不存在");
        }
        ProcessDefine define = processDefineService.getById(instance.getProcessDefineId());
        ProcessModel model = processDefineService.processDefineToModel(define);
        Map<String, Object> ctx = ReapplySupport.reapplyOf(applyTask);
        Long sourceTaskId = ReapplySupport.requireSourceTaskId(ctx);
        ProcessTask source = processTaskService.getById(sourceTaskId);
        if (source == null || !ProcessTaskStateEnum.FINISHED.getCode().equals(source.getTaskState())
                || !applyTask.getProcessInstanceId().equals(source.getProcessInstanceId())) {
            ServiceException.throwBiz(99999999, "重提直返来源任务无效或未完成");
        }
        NodeModel sourceModel = model.getNode(source.getTaskName());
        if (!(sourceModel instanceof TaskModel)
                || !ReapplyModeEnum.RETURN_TO_SOURCE.equals(((TaskModel) sourceModel).getReapplyMode())) {
            ServiceException.throwBiz(99999999, "重提直返来源节点配置已变更，拒绝执行");
        }
        if (!FlowUtil.isFistTaskName(model, applyTask.getTaskName())) {
            ServiceException.throwBiz(99999999, "重提直返必须从申请待办发起");
        }
        Execution execution = execute(applyTask.getId(), operator, args);
        if (execution == null) return Collections.emptyList();
        // 遗留的下一节点指定人参数不得影响本次建单（历史记录不删）
        execution.getArgs().remove(FlowConst.NEXT_NODE_OPERATOR);
        execution.setInheritedScopes(ReapplySupport.branchOf(ctx));
        execution.setProcessTaskId(applyTask.getId());
        List<ProcessTask> created = processTaskService.createTask((TaskModel) sourceModel, execution);
        execution.addTasks(created);
        // 与 CreateTaskHandler 同序：建单拦截器 + 任务开始事件；申请节点 post 拦截器保留语义
        afterCreateTasks(execution, created, (TaskModel) sourceModel);
        NodeModel applyNode = execution.getProcessModel().getNode(applyTask.getTaskName());
        if (applyNode != null) {
            applyNode.executePostInterceptors(execution);
        }
        return execution.getProcessTaskList();
    }

    private ReentrantLock lockFor(Long processTaskId) {
        Long instanceId = null;
        if (processTaskId != null) {
            ProcessTask task = processTaskService.getById(processTaskId);
            if (task != null) {
                instanceId = task.getProcessInstanceId();
            }
        }
        return INSTANCE_LOCKS.computeIfAbsent(instanceId == null ? 0L : instanceId, k -> new ReentrantLock());
    }

    /**
     * 生成执行对象
     * @param processTaskId
     * @param operator
     * @param args
     * @return
     */
    private Execution execute(Long processTaskId, String operator, Dict args) {
        // 1.1 根据id查询正在进行中的流程任务
        ProcessTask processTask = processTaskService.getById(processTaskId);
        if(processTask == null || !ProcessTaskStateEnum.DOING.getCode().equals(processTask.getTaskState())) {
            throw new JFlowException(WfErrEnum.NOT_FOUND_DOING_PROCESS_TASK);
        }
        // 1.2 判断是否可以执行任务
        if(!processTaskService.isAllowed(processTask,operator)) {
            // 当前参与者不能执行该流程任务
            throw new JFlowException(WfErrEnum.NOT_ALLOWED_EXECUTE);
        }
        // 2. 根据流程任务查询流程实例
        ProcessInstance processInstance = processInstanceService.getById(processTask.getProcessInstanceId());
        // 3. 根据流程实例查询流程定义
        ProcessDefine processDefine = processDefineService.getById(processInstance.getProcessDefineId());
        // 4. 将流程定义文件转成流程模型
        ProcessModel processModel = ModelParser.parse(processDefine.getContent());
        // 5. 将流程任务状态修改为已完成（引擎控制键不接受客户端写入）
        Dict cleanArgs = ReapplySupport.stripReserved(args);
        // 后加签写入口校验（规范 04 · 后加签）：必须排在 finishProcessTask 之前——
        // 报错时不得留下已完成的任务行（"报错且无写入"是这条链的硬要求）。
        AddSignSupport.validateSubmission(processModel, processTask, cleanArgs, operator);
        processTaskService.finishProcessTask(processTaskId,operator,cleanArgs);
        processTask.setTaskState(ProcessTaskStateEnum.FINISHED.getCode());
        // 6. 根据流程定义、实例、任务构建执行参数对象
        Execution execution = new Execution();
        execution.setProcessModel(processModel);
        execution.setProcessInstance(processInstance);
        execution.setProcessInstanceId(processInstance.getId());
        execution.setProcessTask(processTask);
        execution.setProcessTaskId(processTaskId);
        execution.setOperator(operator);
        execution.setEngine(this);
        Dict processInstanceVariable = JSONUtil.toBean(processInstance.getVariable(),Dict.class);
        Dict newArgs = Dict.create();
        newArgs.putAll(processInstanceVariable);
        newArgs.putAll(cleanArgs);
        execution.setArgs(newArgs);
        // 加签人取"本次请求"的值显式带上，不让处理器读合并后的 args（判据与病因见
        // Execution#addSignOperators 的注释——args 里混着实例变量，会把先前的 tf_ 控制键复活）。
        execution.setAddSignOperators(AddSignSupport.operators(cleanArgs));
        // 如果提交参数中存在f_前辍参数，则更新到流程实例变量中
        // ⚠ 这里刻意只收 f_ 数据类键：控制类 tf_*（审批意见、抄送人、下一节点处理人、后加签指定人）
        //   一律不得并进实例变量，否则上一轮的控制键会跨请求复活（规范 04「流程变量约定」末注）。
        //   任务行留痕不受影响——finishProcessTask 仍收整包 cleanArgs。
        Dict addArgs = Dict.create();
        cleanArgs.forEach((key,value)->{
            if(key.startsWith(FlowConst.FORM_DATA_PREFIX)) {
                addArgs.put(key,value);
            }
        });
        if(ObjectUtil.isNotEmpty(addArgs)) {
            processInstanceService.addVariable(processInstance.getId(), addArgs);
        }
        return execution;
    }


}
