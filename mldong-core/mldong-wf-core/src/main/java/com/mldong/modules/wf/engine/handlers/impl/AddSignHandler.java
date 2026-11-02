package com.mldong.modules.wf.engine.handlers.impl;

import cn.hutool.core.lang.Dict;
import com.mldong.modules.wf.engine.FlowInterceptor;
import com.mldong.modules.wf.engine.core.AddSignSupport;
import com.mldong.modules.wf.engine.core.Execution;
import com.mldong.modules.wf.engine.core.ServiceContext;
import com.mldong.modules.wf.engine.event.ProcessEvent;
import com.mldong.modules.wf.engine.event.ProcessPublisher;
import com.mldong.modules.wf.engine.handlers.IHandler;
import com.mldong.modules.wf.engine.model.TaskModel;
import com.mldong.modules.wf.engine.util.FlowUtil;
import com.mldong.modules.wf.entity.ProcessTask;
import com.mldong.modules.wf.enums.FlowConst;
import com.mldong.modules.wf.enums.ProcessEventTypeEnum;

import java.util.List;
import java.util.Map;

/**
 * 后加签（可重复）处理器——决定本节点的推进闸（isMerged），并在点了人时同节点续建任务。
 *
 * <p>判据顺序不可反（规范 04 · 后加签）：</p>
 * <ol>
 *   <li>本次给了加签人 → 同节点建单，{@code isMerged=false}；</li>
 *   <li>没给但本节点还有未完成任务（多选时同圈的兄弟待办）→ {@code isMerged=false}；</li>
 *   <li>两者皆否 → {@code isMerged=true}，由 {@link TaskModel#exec} 放行出边。</li>
 * </ol>
 *
 * <p>形状基准＝串行会签的续建腿（{@code ProcessTaskServiceImpl#createCountersignTask}）：
 * 逐参与者一行任务、{@code task_parent_id}＝刚办结那条、到期时间按节点表达式同尺、
 * 分支归属走 {@code applyBranchCtx} 同一条腿。差别只在 {@code performType=NORMAL}
 * ——加签任务是普通任务，不进会签池、不写会签簿记。</p>
 *
 * <p>报错类判据不在此（互斥／开关未开／加给自己／超上限由
 * {@link AddSignSupport#validateSubmission} 在改动状态之前拦下）——
 * 进到这里的提交都已判定合法。</p>
 *
 * @author mldong
 */
public class AddSignHandler implements IHandler {

    private final TaskModel taskModel;

    public AddSignHandler(TaskModel taskModel) {
        this.taskModel = taskModel;
    }

    @Override
    public void handle(Execution execution) {
        String node = taskModel.getName();
        // 只认本次请求点名的办理人（Execution#addSignOperators 由引擎从请求参数带入，
        // 不读 execution.getArgs()——那里混着实例变量，会把上一轮的 tf_addSignOperators 复活）
        List<String> operators = execution.getAddSignOperators();

        if (operators == null || operators.isEmpty()) {
            // 停止条件即本判据本身：没点人且本节点再无未完成待办 ⇒ 放行出边
            execution.setMerged(!AddSignSupport.hasDoingOnNode(
                    execution.getEngine().processTaskService(), execution.getProcessInstanceId(), node));
            return;
        }

        ProcessTask completed = execution.getProcessTask();
        int round = AddSignSupport.roundOf(completed, node) + 1;
        List<ProcessTask> created = execution.getEngine().processTaskService()
                .createAddSignTask(taskModel, execution, operators, round);
        execution.addTasks(created);

        // 留痕：账本只追加不覆盖，落在刚办结那条的行变量上
        // （tf_ 前缀使退回复活那条腿天然剔掉它，账本不污染新待办）
        ProcessTask completedRow = execution.getEngine().processTaskService().getById(completed.getId());
        Dict completedVars = FlowUtil.variableToDict(
                completedRow == null ? completed.getVariable() : completedRow.getVariable());
        List<Map<String, Object>> history = AddSignSupport.appendHistory(
                completedVars, execution.getOperator(), operators, round);
        execution.getEngine().processTaskService().mergeTaskVariables(
                completed.getId(), Dict.create().set(FlowConst.ADD_SIGN_HISTORY, history));

        // 与 CreateTaskHandler 同序：建单拦截器 + 任务开始事件，不新造时序
        ServiceContext.findList(FlowInterceptor.class).forEach(flowInterceptor ->
                flowInterceptor.intercept(execution));
        created.forEach(processTask -> ProcessPublisher.notify(ProcessEvent.builder()
                .eventType(ProcessEventTypeEnum.PROCESS_TASK_START).sourceId(processTask.getId()).build()));

        execution.setMerged(false);
    }
}
