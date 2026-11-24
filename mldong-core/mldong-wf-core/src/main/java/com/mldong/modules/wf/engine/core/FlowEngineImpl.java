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
import com.mldong.modules.wf.enums.ProcessInstanceStateEnum;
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

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Date;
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
    public void autoExecuteInitialTasks(ProcessInstance processInstance, Dict args) {
        if(processInstance == null) {
            return;
        }
        if(args == null) {
            args = Dict.create();
        }
        List<ProcessTask> initialTasks = processTaskService.getDoingTaskList(processInstance.getId(), new String[]{});
        for(ProcessTask processTask : initialTasks) {
            // 首任务可能配置了固定办理人；发起人必须加入名册，flow.auto 才能真正代其自办。
            if(StrUtil.isNotBlank(processInstance.getOperator())) {
                processTaskService.addTaskActor(processTask.getId(),
                        Collections.singletonList(processInstance.getOperator()));
            }
            args.put(FlowConst.SUBMIT_TYPE, ProcessSubmitTypeEnum.APPLY.getCode());
            if(ObjectUtil.isNotEmpty(args.get(FlowConst.PROCESS_START_NEXT_NODE_OPERATOR))) {
                args.put(FlowConst.NEXT_NODE_OPERATOR, args.get(FlowConst.PROCESS_START_NEXT_NODE_OPERATOR));
            }
            executeProcessTask(processTask.getId(), FlowConst.AUTO_ID, args);
        }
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
        // issues/253 推进闸：协办行（task_type=1）办结不产生执行对象、不跑输出变迁
        if (snapshot != null && ProcessTaskStateEnum.DOING.getCode().equals(snapshot.getTaskState())
                && AidantSupport.isAidantRow(snapshot)) {
            return completeAidantWithoutDrive(processTaskId, operator, args);
        }
        if (snapshot != null && ProcessTaskStateEnum.DOING.getCode().equals(snapshot.getTaskState())
                && ReapplySupport.reapplyOf(snapshot) != null) {
            return executeReapply(snapshot, operator, args);
        }
        validateSubProcessTarget(snapshot);
        Execution execution = execute(processTaskId,operator,args);
        if(execution == null) return Collections.emptyList();
        ProcessModel processModel = execution.getProcessModel();
        // 7. 根据流程任务名称获取对应的任务节点模型
        NodeModel nodeModel = processModel.getNode(execution.getProcessTask().getTaskName());
        // 8. 调用节点模型执行方法
        nodeModel.execute(execution);
        return execution.getProcessTaskList();
    }

    private void validateSubProcessTarget(ProcessTask task) {
        if(task == null || !ProcessTaskStateEnum.DOING.getCode().equals(task.getTaskState())) return;
        ProcessInstance instance = processInstanceService.getById(task.getProcessInstanceId());
        if(instance == null) return;
        ProcessDefine define = processDefineService.getById(instance.getProcessDefineId());
        if(define == null) return;
        NodeModel current = ModelParser.parse(define.getContent()).getNode(task.getTaskName());
        if(current == null) return;
        for(TransitionModel transition : current.getOutputs()) {
            if(transition.getTarget() instanceof SubProcessModel) {
                SubProcessModel sub = (SubProcessModel) transition.getTarget();
                if(processDefineService.getProcessDefineByVersion(sub.getProcessName(), sub.getVersion()) == null) {
                    throw new JFlowException("子流程" + sub.getProcessName() + "定义不存在");
                }
            }
        }
    }

    @Override
    public List<ProcessTask> executeAndJumpTask(Long processTaskId, String operator, Dict args, String nodeName) {
        ReentrantLock lock = lockFor(processTaskId);
        lock.lock();
        try {
            ProcessTask snapshot = processTaskService.getById(processTaskId);
            // issues/253 推进闸：两路同闸（照 snaker，别只堵 executeTask 一路）——协办行跳转/退回
            // 同样不驱动流程，且必须排在血缘/目标守卫之前，免得协办行被守卫的文案误拦。
            if (snapshot != null && ProcessTaskStateEnum.DOING.getCode().equals(snapshot.getTaskState())
                    && AidantSupport.isAidantRow(snapshot)) {
                return inTx(() -> completeAidantWithoutDrive(processTaskId, operator, args));
            }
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
        // issues/253：跳转/退回离开本节点 ⇒ 未办结协办行随废弃腿清场（账本记废弃）
        AidantSupport.abandonPendingOnNode(processTaskService, execution.getProcessInstanceId(),
                execution.getProcessTask().getTaskName(), operator);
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
            ProcessTask snapshot = processTaskService.getById(processTaskId);
            // issues/253 推进闸：协办行拒绝同样不驱动流程（任何 submitType 都只办结自己那一行）
            if (snapshot != null && ProcessTaskStateEnum.DOING.getCode().equals(snapshot.getTaskState())
                    && AidantSupport.isAidantRow(snapshot)) {
                return inTx(() -> completeAidantWithoutDrive(processTaskId, operator, args));
            }
            rejectMarkedApplicant(snapshot, "拒绝");
            return inTx(() -> doExecuteAndJumpToEnd(processTaskId, operator, args));
        } finally {
            lock.unlock();
        }
    }

    private List<ProcessTask> doExecuteAndJumpToEnd(Long processTaskId, String operator, Dict args) {
        Execution execution = execute(processTaskId, operator, args);
        if(execution == null) return Collections.emptyList();
        ProcessModel model = execution.getProcessModel();
        // issues/253：离开节点先清场未办结协办行（废弃＋账本记废弃），再走后加签/征询的既有废弃腿
        AidantSupport.abandonPendingOnNode(processTaskService, execution.getProcessInstanceId(),
                execution.getProcessTask().getTaskName(), operator);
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
            // issues/253 推进闸：协办行退回发起人同样不驱动流程
            if (snapshot != null && ProcessTaskStateEnum.DOING.getCode().equals(snapshot.getTaskState())
                    && AidantSupport.isAidantRow(snapshot)) {
                return inTx(() -> completeAidantWithoutDrive(processTaskId, operator, args));
            }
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
            // issues/253：退回发起人离开本节点 ⇒ 未办结协办行随废弃腿清场（账本记废弃）
            AidantSupport.abandonPendingOnNode(processTaskService, execution.getProcessInstanceId(),
                    execution.getProcessTask().getTaskName(), operator);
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

    // ═══ 已办撤回（issues/246）与动态会签（issues/247）═══

    /** 实例全量任务行（DOING ∪ 非 DOING）：窗口判据/成员行识别/投影的取数源；两腿纯查询，内存替身同可实现。 */
    private List<ProcessTask> instanceRows(Long processInstanceId) {
        List<ProcessTask> rows = new ArrayList<>(
                processTaskService.getDoingTaskList(processInstanceId, new String[]{}));
        rows.addAll(processTaskService.getDoneTaskList(processInstanceId, new String[]{}));
        return rows;
    }

    @Override
    public ProcessTask recallTask(Long processTaskId, String operator) {
        ProcessTask target = processTaskService.getById(processTaskId);
        if (target == null || !ProcessTaskStateEnum.FINISHED.getCode().equals(target.getTaskState())) {
            ServiceException.throwBiz(99999999, RecallSupport.MSG_NOT_FINISHED);
        }
        boolean privileged = FlowConst.AUTO_ID.equalsIgnoreCase(operator)
                || FlowConst.ADMIN_ID.equalsIgnoreCase(operator);
        // 参与人按原行名册判断（撤"自己已办结的那手"）
        if (!privileged && !processTaskService.getTaskActors(target.getId()).contains(operator)) {
            ServiceException.throwBiz(99999999, RecallSupport.MSG_NO_PERMISSION);
        }
        ProcessInstance instance = processInstanceService.getById(target.getProcessInstanceId());
        if (instance == null) {
            ServiceException.throwBiz(99999999, "流程实例不存在");
        }
        if (!ProcessInstanceStateEnum.DOING.getCode().equals(instance.getState())) {
            ServiceException.throwBiz(99999999, RecallSupport.MSG_INSTANCE_NOT_DOING);
        }
        ProcessDefine processDefine = processDefineService.getById(instance.getProcessDefineId());
        ProcessModel processModel = ModelParser.parse(processDefine.getContent());
        NodeModel node = processModel.getNode(target.getTaskName());
        if (!(node instanceof TaskModel) || !((TaskModel) node).isAllowRecall()) {
            ServiceException.throwBiz(99999999, String.format(RecallSupport.MSG_SWITCH_OFF, target.getTaskName()));
        }
        TaskModel targetNode = (TaskModel) node;
        // 窗口判据（owner 拍宽口径）：下游无任何 FINISHED；返回仍 DOING 的下游行供废弃
        List<ProcessTask> doingDescendants = RecallSupport.validateWindow(
                instanceRows(instance.getId()), target);
        // ── 判据全过，以下才允许写 ──
        // ① 下游全部 DOING 行废弃（后加签/征询成员行、并行分支多支都自然覆盖）
        for (ProcessTask t : doingDescendants) {
            processTaskService.abandonProcessTask(t.getId(), operator, Dict.create());
        }
        // ②/③ 复活行（owner 拍"新行复活"）：同节点、原行名册、血缘与到期时间同尺；变量基＝实例变量
        // （干净新行，不背旧轮 tf_ 留痕——旧轮意见/加签参数留在原 FINISHED 行上作审计）
        Dict freshVars = FlowUtil.variableToDict(instance.getVariable());
        if (freshVars == null) {
            freshVars = Dict.create();
        }
        freshVars.set(FlowConst.IS_FIRST_TASK_NODE, FlowUtil.isFistTaskName(processModel, targetNode.getName()));
        Date now = new Date();
        ProcessTask resurrected = new ProcessTask();
        resurrected.setPerformType(ProcessTaskPerformTypeEnum.NORMAL.getCode());
        resurrected.setTaskName(targetNode.getName());
        resurrected.setDisplayName(target.getDisplayName());
        resurrected.setTaskState(ProcessTaskStateEnum.DOING.getCode());
        resurrected.setTaskType(targetNode.getTaskType().getCode());
        resurrected.setFormKey(targetNode.getForm());
        resurrected.setProcessInstanceId(instance.getId());
        resurrected.setVariable(JSONUtil.toJsonStr(freshVars));
        resurrected.setCreateTime(now);
        resurrected.setUpdateTime(now);
        resurrected.setTaskParentId(target.getTaskParentId() == null ? 0L : target.getTaskParentId());
        String expireTime = targetNode.getExpireTime();
        if (StrUtil.isNotEmpty(expireTime)) {
            resurrected.setExpireTime(FlowUtil.processTime(expireTime, freshVars));
        }
        processTaskService.saveProcessTask(resurrected);
        processTaskService.addTaskActor(resurrected.getId(), processTaskService.getTaskActors(target.getId()));
        // 建单拦截器 + 任务开始事件（CreateTaskHandler 同序）：SurrogateInterceptor 只加不摘
        // ＝"复活行名册并入当时生效委托（不摘原人）"的 11-04 定档
        Execution resurrectExecution = new Execution();
        resurrectExecution.setProcessModel(processModel);
        resurrectExecution.setProcessInstance(instance);
        resurrectExecution.setProcessInstanceId(instance.getId());
        resurrectExecution.setEngine(this);
        resurrectExecution.setOperator(operator);
        resurrectExecution.setArgs(freshVars);
        afterCreateTasks(resurrectExecution, Collections.singletonList(resurrected), targetNode);
        // 账本排在复活行落库之后：recalledTaskId 要指向已分配 id 的那一行（原 FINISHED 行不改写其余内容）
        Dict targetVars = FlowUtil.variableToDict(processTaskService.getById(target.getId()).getVariable());
        List<Map<String, Object>> recallHistory = RecallSupport.appendRecallHistory(
                targetVars, operator, resurrected.getId());
        processTaskService.mergeTaskVariables(target.getId(), Dict.create().set(FlowConst.RECALL_HISTORY, recallHistory));
        // 码 12 TASK_RECALL：撤回事实落库之后 fire 一次（sourceId＝被撤回的旧行）
        ProcessPublisher.notify(ProcessEvent.builder()
                .eventType(ProcessEventTypeEnum.TASK_RECALL).sourceId(target.getId()).build());
        return resurrected;
    }

    @Override
    public Dict tryDynamicCountersign(Long processTaskId, String operator, Dict args) {
        ProcessTask host = processTaskService.getById(processTaskId);
        if (host == null || !ProcessTaskStateEnum.DOING.getCode().equals(host.getTaskState())) {
            return null;
        }
        List<String> operators = AddSignSupport.operators(args);
        if (operators == null || operators.isEmpty()) {
            return null;
        }
        ProcessInstance instance = processInstanceService.getById(host.getProcessInstanceId());
        if (instance == null) {
            return null;
        }
        ProcessDefine processDefine = processDefineService.getById(instance.getProcessDefineId());
        if (processDefine == null) {
            return null;
        }
        ProcessModel processModel = ModelParser.parse(processDefine.getContent());
        NodeModel node = processModel.getNode(host.getTaskName());
        if (!(node instanceof TaskModel) || !((TaskModel) node).isDynamicCountersign()) {
            return null;
        }
        TaskModel collectNode = (TaskModel) node;
        // 成员行不能冒充主办发起（拉人只限主办行）——放行给闸门腿报它的逐字文案
        List<ProcessTask> rows = instanceRows(instance.getId());
        if (DynamicCountersignSupport.isMemberRow(rows, host)) {
            return null;
        }
        // 互斥（与 tf_nextNodeOperator 同传＝死参数，报错不静默）
        Object nextOp = args == null ? null : args.get(FlowConst.NEXT_NODE_OPERATOR);
        if (nextOp != null && !String.valueOf(nextOp).trim().isEmpty()) {
            ServiceException.throwBiz(99999999, AddSignSupport.MSG_MUTEX);
        }
        if (!processTaskService.isAllowed(host, operator)) {
            throw new JFlowException(WfErrEnum.NOT_ALLOWED_EXECUTE);
        }
        Dict hostVars = FlowUtil.variableToDict(processTaskService.getById(host.getId()).getVariable());
        int round = DynamicCountersignSupport.lastRound(hostVars) + 1;
        if (collectNode.getAddSignMaxRounds() > 0 && round > collectNode.getAddSignMaxRounds()) {
            ServiceException.throwBiz(99999999, String.format(AddSignSupport.MSG_MAX_ROUNDS,
                    collectNode.getName(), collectNode.getAddSignMaxRounds()));
        }
        String reason = args == null ? null : args.getStr(FlowConst.ADD_SIGN_REASON);
        List<ProcessTask> existing = DynamicCountersignSupport.memberRows(rows, host);
        for (String op : operators) {
            if (op.equals(operator)) {
                ServiceException.throwBiz(99999999, AddSignSupport.MSG_SELF);
            }
            for (ProcessTask m : existing) {
                if (ProcessTaskStateEnum.DOING.getCode().equals(m.getTaskState())
                        && processTaskService.getTaskActors(m.getId()).contains(op)) {
                    ServiceException.throwBiz(99999999, String.format(
                            DynamicCountersignSupport.MSG_DUPLICATE, op, collectNode.getName()));
                }
            }
        }
        // ── 判据全过：建成员行（同节点同名、parent＝主办行、轮次/原因/分支归属三戳全复用加签建单腿）──
        Execution execution = new Execution();
        execution.setProcessModel(processModel);
        execution.setProcessInstance(instance);
        execution.setProcessInstanceId(instance.getId());
        execution.setEngine(this);
        execution.setOperator(operator);
        execution.setProcessTask(host);
        execution.setProcessTaskId(host.getId());
        Dict memberArgs = FlowUtil.variableToDict(instance.getVariable());
        if (memberArgs == null) {
            memberArgs = Dict.create();
        }
        if (reason != null && !reason.isEmpty()) {
            memberArgs.set(FlowConst.ADD_SIGN_REASON, reason);
        }
        execution.setArgs(memberArgs);
        List<ProcessTask> created = processTaskService.createAddSignTask(collectNode, execution, operators, round);
        // 主办行：账本追加（含 reason）＋轮次戳——征询下主办行未办结，合并序保证账本活到办结后
        List<Map<String, Object>> history = DynamicCountersignSupport.appendCollectHistory(
                hostVars, operator, operators, round, reason);
        processTaskService.mergeTaskVariables(host.getId(), Dict.create()
                .set(FlowConst.ADD_SIGN_HISTORY, history)
                .set(FlowConst.ADD_SIGN_ROUND + "_" + collectNode.getName(), round));
        // 逐成员行 fire 任务开始事件。jeeflow 同形：成员行不走建单拦截器（不并入委托——
        // 意见是个人凭证，撤回判据按名册，混入代理人会搅乱"谁交了谁没交"）
        created.forEach(processTask -> ProcessPublisher.notify(ProcessEvent.builder()
                .eventType(ProcessEventTypeEnum.PROCESS_TASK_START).sourceId(processTask.getId()).build()));
        int[] count = DynamicCountersignSupport.countMembers(instanceRows(instance.getId()), host);
        Dict dc = Dict.create()
                .set("round", round)
                .set("total", count[0])
                .set("submitted", count[1]);
        return Dict.create().set("dynamicCountersign", dc);
    }

    @Override
    public List<String> revokeDynamicCountersign(Long processTaskId, String operator, String reason) {
        ProcessTask host = processTaskService.getById(processTaskId);
        if (host == null) {
            ServiceException.throwBiz(99999999, "任务不存在");
        }
        boolean privileged = FlowConst.AUTO_ID.equalsIgnoreCase(operator)
                || FlowConst.ADMIN_ID.equalsIgnoreCase(operator);
        // 参与人判断不能用 isAllowed（它还认"任务 operator==执行者"，撤回语义只按名册）——
        // 主办行办结后 isAllowed 恒 false 会把合法撤回判成无权
        if (!privileged && !processTaskService.getTaskActors(host.getId()).contains(operator)) {
            ServiceException.throwBiz(99999999, DynamicCountersignSupport.MSG_NO_PERMISSION_REVOKE);
        }
        ProcessInstance instance = processInstanceService.getById(host.getProcessInstanceId());
        if (instance == null) {
            ServiceException.throwBiz(99999999, "流程实例不存在");
        }
        ProcessDefine processDefine = processDefineService.getById(instance.getProcessDefineId());
        ProcessModel processModel = ModelParser.parse(processDefine.getContent());
        NodeModel node = processModel.getNode(host.getTaskName());
        if (!(node instanceof TaskModel) || !((TaskModel) node).isDynamicCountersign()) {
            ServiceException.throwBiz(99999999, String.format(
                    DynamicCountersignSupport.MSG_NO_PENDING, host.getTaskName()));
        }
        List<ProcessTask> pending = DynamicCountersignSupport.pendingMembers(
                instanceRows(instance.getId()), host);
        if (pending.isEmpty()) {
            ServiceException.throwBiz(99999999, String.format(
                    DynamicCountersignSupport.MSG_NO_PENDING, host.getTaskName()));
        }
        List<String> revokedActors = new ArrayList<>();
        for (ProcessTask m : pending) {
            processTaskService.abandonProcessTask(m.getId(), operator, Dict.create());
            List<String> actors = processTaskService.getTaskActors(m.getId());
            revokedActors.add(actors == null || actors.isEmpty() ? null : actors.get(0));
        }
        // 账本追加撤回条目（round＝当前轮，轮次不消耗）；已提交的意见行原样保留
        Dict hostVars = FlowUtil.variableToDict(processTaskService.getById(host.getId()).getVariable());
        List<Map<String, Object>> history = DynamicCountersignSupport.appendRevokeHistory(
                hostVars, operator, revokedActors,
                DynamicCountersignSupport.lastRound(hostVars), reason);
        processTaskService.mergeTaskVariables(host.getId(), Dict.create().set(FlowConst.ADD_SIGN_HISTORY, history));
        return revokedActors;
    }

    // ═══ 动态协办（issues/253）═══

    /**
     * 动态协办（issues/253，规范 04 · 动态协办）：主办把"这活"交给别人干——按人派生
     * {@code task_type=1} 协办子行，<b>主办行原样保留 DOING</b>，节点推进仍由主办行办结触发。
     *
     * <p>判据全部排在任何状态变更之前（报错即零写入——与后加签/征询/撤回同一规矩）：
     * operator 必填 → actorIds 归一后必填 → 任务存在 → 禁递归（协办行不能再派生）→
     * 主办行 DOING → 名册鉴权（auto/admin 例外）→ 逐人去重（该人已有本主办行下未办结协办行）。
     * 落库顺序：协办行 createAidantTask → 主办行盖 wait 开关＋账本 → 建单拦截器（委托并入）＋码 3。</p>
     *
     * <p>建单形状照征询成员行腿（同节点同名、parent＝主办行、expire_time 按节点表达式同尺重算），
     * 另落 {@code task_type=1}／{@code performType=NORMAL}——节点上配的 performType 可能是会签，
     * 协办行一律普通参与（规范 04 派生规则 1）。委托并入走建单拦截器既有腿，不新增事件码。</p>
     */
    @Override
    public List<ProcessTask> aidantTask(Long processTaskId, List<String> actorIds, String reason,
                                        boolean waitCompletion, String operator) {
        ReentrantLock lock = lockFor(processTaskId);
        lock.lock();
        try {
            return inTx(() -> doAidantTask(processTaskId, actorIds, reason, waitCompletion, operator));
        } finally {
            lock.unlock();
        }
    }

    private List<ProcessTask> doAidantTask(Long processTaskId, List<String> actorIds, String reason,
                                           boolean waitCompletion, String operator) {
        if (StrUtil.isBlank(operator)) {
            ServiceException.throwBiz(99999999, AidantSupport.MSG_OPERATOR_REQUIRED);
        }
        List<String> actors = AddSignSupport.normalizeActorArg(actorIds);
        if (actors.isEmpty()) {
            ServiceException.throwBiz(99999999, AidantSupport.MSG_NO_ACTORS);
        }
        ProcessTask host = processTaskId == null ? null : processTaskService.getById(processTaskId);
        if (host == null) {
            ServiceException.throwBiz(99999999, AidantSupport.MSG_TASK_NOT_FOUND);
        }
        // 禁递归：协办行携带派生参数 ⇒ 报错（规范 04 派生规则 4）
        if (AidantSupport.isAidantRow(host)) {
            ServiceException.throwBiz(99999999, AidantSupport.MSG_NO_RECURSION);
        }
        if (!ProcessTaskStateEnum.DOING.getCode().equals(host.getTaskState())) {
            ServiceException.throwBiz(99999999, AidantSupport.MSG_NOT_DOING);
        }
        boolean privileged = FlowConst.AUTO_ID.equalsIgnoreCase(operator)
                || FlowConst.ADMIN_ID.equalsIgnoreCase(operator);
        // 以参与者表为判据（任务行上的聚合副本可能滞后于加签/转办的增量写入，与 transfer 同源）
        if (!privileged && !processTaskService.getTaskActors(host.getId()).contains(operator)) {
            ServiceException.throwBiz(99999999, AidantSupport.MSG_NO_PERMISSION);
        }
        ProcessInstance instance = processInstanceService.getById(host.getProcessInstanceId());
        if (instance == null) {
            ServiceException.throwBiz(99999999, "流程实例不存在");
        }
        ProcessDefine processDefine = processDefineService.getById(instance.getProcessDefineId());
        if (processDefine == null) {
            ServiceException.throwBiz(99999999, "流程定义不存在");
        }
        ProcessModel processModel = ModelParser.parse(processDefine.getContent());
        NodeModel node = processModel.getNode(host.getTaskName());
        if (!(node instanceof TaskModel)) {
            ServiceException.throwBiz(99999999, AidantSupport.MSG_NOT_DOING);
        }
        TaskModel taskNode = (TaskModel) node;
        // 去重：该人已有本主办行下**未办结**协办行 ⇒ 报错（规范 04 派生规则 5）
        List<ProcessTask> existing = AidantSupport.aidantRows(instanceRows(instance.getId()), host);
        for (String actor : actors) {
            for (ProcessTask t : existing) {
                if (ProcessTaskStateEnum.DOING.getCode().equals(t.getTaskState())
                        && processTaskService.getTaskActors(t.getId()).contains(actor)) {
                    ServiceException.throwBiz(99999999, AidantSupport.MSG_DUPLICATE);
                }
            }
        }
        // ── 判据全过，以下才允许写 ──
        Dict hostVars = FlowUtil.variableToDict(host.getVariable());
        int round = AidantSupport.lastRound(hostVars) + 1;
        Execution execution = new Execution();
        execution.setProcessModel(processModel);
        execution.setProcessInstance(instance);
        execution.setProcessInstanceId(instance.getId());
        execution.setEngine(this);
        execution.setOperator(operator);
        execution.setProcessTask(host);
        execution.setProcessTaskId(host.getId());
        // 变量基＝实例变量（照征询成员行腿）；原因戳只盖协办行，不占 tf_approvalComment
        Dict childArgs = FlowUtil.variableToDict(instance.getVariable());
        if (childArgs == null) {
            childArgs = Dict.create();
        }
        if (reason != null && !reason.isEmpty()) {
            childArgs.set(FlowConst.AIDANT_REASON, reason);
        }
        execution.setArgs(childArgs);
        List<ProcessTask> created = processTaskService.createAidantTask(taskNode, execution, actors);
        execution.addTasks(created);
        // 等待闸开关＋账本落主办行（主办不办结，finishProcessTask 的合并序保证账本活到办结后）
        List<Map<String, Object>> history = AidantSupport.appendAidantHistory(
                hostVars, operator, actors, round, reason);
        hostVars.set(FlowConst.AIDANT_WAIT, waitCompletion);
        ProcessTask up = new ProcessTask();
        up.setId(host.getId());
        up.setVariable(JSONUtil.toJsonStr(hostVars));
        // ⚠️ 严禁覆写任务 actor_id/operator 列（转办那条 ⚠️ 同尺）：进行中任务该列恒无值是家族不变量，
        // 派生协办不改主办行的办理人归属，审计由 updateUser＋账本 operator 承载。
        up.setUpdateUser(operator);
        up.setUpdateTime(new Date());
        processTaskService.updateProcessTask(up);
        // 建单拦截器（SurrogateInterceptor 委托并入只加不摘）＋任务开始事件码 3（CreateTaskHandler 同序）
        afterCreateTasks(execution, created, taskNode);
        return created;
    }

    /**
     * 协办行办结的<b>推进闸</b>（issues/253，规范 04「推进闸与等待闸」；参照 snaker
     * {@code SnakerEngineImpl.execute} 的「协办任务完成不产生执行对象」）：只完成任务行
     * （私有 execute() 内含 finishProcessTask＋既有结束事件），<b>不跑 nodeModel.execute、
     * 不跑输出变迁</b>，返回空的新任务表。execute/jump/reject/rollbackToOperator 四入口同闸
     * ——协办行任何 submitType 都不得驱动流程。
     */
    private List<ProcessTask> completeAidantWithoutDrive(Long processTaskId, String operator, Dict args) {
        Execution execution = execute(processTaskId, operator, args);
        if (execution == null) {
            return Collections.emptyList();
        }
        return execution.getProcessTaskList();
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
        // 动态会签闸门（issues/247）：征询节点上挡全部 submitType（含驳回），唯一出口＝撤回接口；
        // 成员行携带拉人参数也在此拦。排在后加签写入口校验之前（jeeflow 门面同序：分流→闸门→写入口），
        // 且在本私有 execute() 内挂一处即覆盖四条 submitType 分叉（它们全部汇到这里）。
        List<ProcessTask> rows = instanceRows(processInstance.getId());
        DynamicCountersignSupport.gate(processModel, processTask, rows, cleanArgs);
        // 后加签写入口校验（规范 04 · 后加签）：必须排在 finishProcessTask 之前——
        // 报错时不得留下已完成的任务行（"报错且无写入"是这条链的硬要求）。
        AddSignSupport.validateSubmission(processModel, processTask, cleanArgs, operator);
        // issues/253 等待闸：waitCompletion=true 的主办行办结前判"不存在 DOING 协办行"，
        // 未齐 ⇒ 逐字文案报错、零写入。同样必须排在 finishProcessTask 之前。
        // 协办行自身不受本闸约束（它办结本来就不驱动流程）；缺省 false 原样放行。
        AidantSupport.gateWait(rows, processTask);
        // issues/251：办理时把本节点的 allowRecall 开关快照进行变量（tf_ 前缀，实例合并
        // 只收 f_ 数据键、不传播）——execute() 是四条 submitType 分叉的唯一收敛点，一处
        // 盖键全路径覆盖。已办行置灰的"节点开关"预判从行上读，出口只搬运不解析定义；
        // 撤回校验仍以现读定义为权威。
        RecallSupport.stampAllowRecall(cleanArgs, processModel.getNode(processTask.getTaskName()));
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
