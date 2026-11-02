package com.mldong.modules.wf.engine.core;

import cn.hutool.core.lang.Dict;
import com.mldong.modules.wf.engine.FlowEngine;
import com.mldong.modules.wf.enums.ProcessTaskStateEnum;
import com.mldong.modules.wf.engine.model.NodeModel;
import com.mldong.modules.wf.engine.model.ProcessModel;
import com.mldong.modules.wf.entity.ProcessInstance;
import com.mldong.modules.wf.entity.ProcessTask;
import lombok.Data;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 *
 * 执行对象参数
 * @author mldong
 * @date 2023/4/25
 */
@Data
public class Execution {
    // 流程实例ID
    private Long processInstanceId;
    // 当前流程任务ID
    private Long processTaskId;
    // 执行对象扩展参数
    private Dict args;
    // 当前流程模型
    private ProcessModel processModel;
    // 当前任务
    private ProcessTask processTask;
    // 当前流程实例
    private ProcessInstance processInstance;
    // 所有任务集合
    private List<ProcessTask> processTaskList = new ArrayList<>();
    // 是否可合并
    private boolean isMerged;
    // 流程引擎对象
    private FlowEngine engine;
    // 操作人
    private String operator;
    // 当前节点模型
    private NodeModel nodeModel;
    // 新建任务应写入的分支归属（重提直返路径显式传入；null 表示按父任务血缘推导）
    private java.util.List<java.util.Map<String, Object>> inheritedScopes;
    /**
     * <b>本次请求</b>点名的后加签办理人（已归一，没点人为空表）。
     *
     * <p>为什么不从 {@link #args} 读：{@code args} 是"实例变量 ← 本次参数"的合并结果
     * （见 {@code FlowEngineImpl#execute}），而实例变量来自发起时整包落进去的启动参数
     * （{@code ProcessInstanceServiceImpl#createProcessInstance}）⇒ 一旦有 {@code tf_} 控制键
     * 混在启动参数里，它就会跨请求复活，凭空多建一条本节点待办。
     * 控制类参数一律只认当次请求，这里用字段承载而不是靠剥键。</p>
     */
    private java.util.List<String> addSignOperators = new ArrayList<>();
    /**
     * 添加任务到任务集合
     * @param processTask
     */
    public void addTask(ProcessTask processTask) {
        this.processTaskList.add(processTask);
    }

    /** 加签人只认当次请求：null 归一成空表，判据腿不必再防 NPE。 */
    public void setAddSignOperators(java.util.List<String> addSignOperators) {
        this.addSignOperators = addSignOperators == null ? new ArrayList<String>() : addSignOperators;
    }

    /**
     * 添加任务集合
     * @param processTasks
     */
    public void addTasks(List<ProcessTask> processTasks) {
        this.processTaskList.addAll(processTasks);
    }
    /**
     * 获取正在进行中的任务列表
     * @return
     */
    public List<ProcessTask> getDoingTaskList() {
        return this.processTaskList.stream().filter(item->{
            return ProcessTaskStateEnum.DOING.getCode().equals(item.getTaskState());
        }).collect(Collectors.toList());
    }
 }