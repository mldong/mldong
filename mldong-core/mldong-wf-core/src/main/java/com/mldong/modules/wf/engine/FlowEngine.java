package com.mldong.modules.wf.engine;

import cn.hutool.core.lang.Dict;
import com.mldong.modules.wf.engine.cfg.Configuration;
import com.mldong.modules.wf.entity.ProcessInstance;
import com.mldong.modules.wf.entity.ProcessTask;
import com.mldong.modules.wf.service.ProcessDefineService;
import com.mldong.modules.wf.service.ProcessInstanceService;
import com.mldong.modules.wf.service.ProcessTaskService;

import java.util.List;

/**
 *
 * 流程引擎接口
 * @author mldong
 * @date 2023/5/29
 */
public interface FlowEngine {
    /**
     * 根据Configuration对象配置实现类
     * @param config 全局配置对象
     * @return FlowEngine 流程引擎
     */
    FlowEngine configure(Configuration config);

    /**
     * 获取流程定义服务
     * @return ProcessDefineService
     */
    ProcessDefineService processDefineService();

    /**
     * 获取流程实例服务
     * @return ProcessInstanceService
     */
    ProcessInstanceService processInstanceService();

    /**
     * 获取流程任务服务
     * @return ProcessTaskService
     */
    ProcessTaskService processTaskService();
    /**
     * 根据流程定义ID、操作人ID、启动流程参数启动流程实例
     * @param id 流程定义ID
     * @param operator 操作人ID
     * @param args 启动流程参数
     * @return ProcessInstance 流程实例
     */
    ProcessInstance startProcessInstanceById(Long id, String operator, Dict args);
    /**
     * 根据流程定义ID、操作人ID、启动流程参数启动流程实例
     * @param id 流程定义ID
     * @param operator 操作人ID
     * @param args 启动流程参数
     * @param parentId
     * @param parentNodeName
     * @return ProcessInstance 流程实例
     */
    ProcessInstance startProcessInstanceById(Long id, String operator, Dict args, Long parentId,String parentNodeName);

    /**
     * 启动后自动办理初始 DOING 任务（jeeflow startAndExecute 自办语义）。
     * 顶层发起与子流程启动共用：先把真实发起人加入初始任务参与者，再以 flow.auto + submitType=0 办理。
     * @param processInstance 已创建并已执行 Start 节点的实例
     * @param args 启动参数；会按既有 startAndExecute 契约写入 submitType 与下一节点处理人
     */
    void autoExecuteInitialTasks(ProcessInstance processInstance, Dict args);

    /**
     * 执行流程任务
     * @param processTaskId
     * @param operator
     * @param args
     * @return
     */
    List<ProcessTask> executeProcessTask(Long processTaskId, String operator, Dict args);

    /**
     * 执行流程任务并跳转
     * @param processTaskId
     * @param operator
     * @param args
     * @param nodeName
     * @return
     */
    List<ProcessTask> executeAndJumpTask(Long processTaskId, String operator, Dict args, String nodeName);

    /**
     * 执行流程任务并跳转到结束节点
     * @param processTaskId
     * @param operator
     * @param args
     * @return
     */
    List<ProcessTask> executeAndJumpToEnd(Long processTaskId, String operator, Dict args);
    /**
     * 执行流程任务并跳转到第一个任务节点
     * @param processTaskId
     * @param operator
     * @param args
     * @return
     */
    List<ProcessTask> executeAndJumpToFirstTaskNode(Long processTaskId, String operator, Dict args);

    /**
     * 已办撤回（issues/246，规范 04 · 已办撤回）：办理人撤回自己已办结的那一手，同实例内复活重办。
     * 判据全部排在任何状态变更之前（报错即零写入）；动作三件＝下游 DOING 行废弃＋原 FINISHED 行
     * 不改写盖 tf_recallHistory＋同节点新行复活（参与者＝原行名册，并入当时生效委托不摘原人）。
     * @param processTaskId 要撤回的任务行 id（必须 FINISHED）
     * @param operator 操作人
     * @return 复活的新行（DOING，唯一活待办）
     */
    ProcessTask recallTask(Long processTaskId, String operator);

    /**
     * 动态会签发起分流（issues/247，规范 04 · 动态会签）：征询节点带 tf_addSignOperators 的提交＝
     * 只建成员行、<b>不办结主办行</b>；返回响应 marker（data.dynamicCountersign），
     * 非征询提交返回 null 走普通流转。判据全排前（互斥/参与人/加给自己/重复/上限），报错即零写入。
     */
    Dict tryDynamicCountersign(Long processTaskId, String operator, Dict args);

    /**
     * 撤回动态会签（issues/247，规范 06 §processTask/revokeDynamicCountersign）：废弃主办行下
     * 全部未答成员行，账本追加撤回条目；已交意见行原样保留；闸门自然恢复；轮次不消耗。
     * 独立 action，不进 execute 参数空间（撤回不是办结动作）。
     * @return 被撤的操作人列表
     */
    List<String> revokeDynamicCountersign(Long processTaskId, String operator, String reason);

    /**
     * 动态协办（issues/253，规范 04 · 动态协办）：主办把"这活"交给别人干——按人派生
     * {@code task_type=1} 协办子行（parent＝主办行、同节点同名、performType=NORMAL），
     * <b>主办行原样保留 DOING</b>，节点推进仍由主办行办结触发；协办行办结不驱动流程。
     * 判据全排前（operator/actorIds 必填、任务存在、禁递归、DOING、名册鉴权、逐人去重），
     * 报错即零写入；{@code waitCompletion=true} 时主办行办结前加等待闸。
     * @param processTaskId 主办行任务 id
     * @param actorIds 协办人（每人一行子任务）
     * @param reason 派生原因（选填，进账本＋协办行戳）
     * @param waitCompletion 缺省 false＝主办不等协办办结即可推进
     * @param operator 操作人（名册内参与人，flow.auto/flow.admin 例外）
     * @return 新建的协办行集合
     */
    List<ProcessTask> aidantTask(Long processTaskId, List<String> actorIds, String reason,
                                 boolean waitCompletion, String operator);

}
