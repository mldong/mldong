package com.mldong.modules.wf.service;

import cn.hutool.core.lang.Dict;
import com.baomidou.mybatisplus.extension.service.IService;
import com.mldong.base.CommonPage;
import com.mldong.base.LabelValueVO;
import com.mldong.modules.wf.dto.ProcessTaskPageParam;
import com.mldong.modules.wf.dto.ProcessTaskParam;
import com.mldong.modules.wf.engine.core.Execution;
import com.mldong.modules.wf.engine.model.CustomModel;
import com.mldong.modules.wf.engine.model.ProcessModel;
import com.mldong.modules.wf.engine.model.TaskModel;
import com.mldong.modules.wf.entity.ProcessTask;
import com.mldong.modules.wf.vo.ProcessTaskVO;

import java.util.List;
import java.util.Map;

/**
 * <p>
 * 流程任务 服务类
 * </p>
 *
 * @author mldong
 * @since 2023-09-26
 */
public interface ProcessTaskService extends IService<ProcessTask> {
    /**
    * 添加流程任务
    * @param param
    * @return
    */
    boolean save(ProcessTaskParam param);

    /**
    * 更新流程任务
    * @param param
    * @return
    */
    boolean update(ProcessTaskParam param);

    /**
    * 自定义分页查询流程任务
    * @param param
    * @return
    */
    CommonPage<ProcessTaskVO> page(ProcessTaskPageParam param);
    /**
    * 通过id查询
    * @param id
    * @return
    */
    ProcessTaskVO findById(Long id);
    /**
     * 保存流程任务
     * @param processTask
     */
    void saveProcessTask(ProcessTask processTask);

    /**
     * 更新流程任务
     * @param processTask
     */
    void updateProcessTask(ProcessTask processTask);

    /**
     * 根据流程实例ID获取正在进行的任务
     * @param processInstanceId 流程实例ID
     * @param taskNames 任务名称
     * @return
     */
    List<ProcessTask> getDoingTaskList(Long processInstanceId, String[] taskNames);
    /**
     * 根据流程实例ID获取已完成的任务
     * @param processInstanceId 流程实例ID
     * @param taskNames 任务名称
     * @return
     */
    List<ProcessTask> getDoneTaskList(Long processInstanceId, String[] taskNames);
    /**
     * 根据流程实例ID获取全部任务（含已办，用于分支归属与汇合判定）
     * @param processInstanceId 流程实例ID
     * @return 任务列表
     */
    List<ProcessTask> getTaskList(Long processInstanceId);
    /**
     * 将流程任务修改为已完成
     * @param processTaskId
     * @param operator 任务处理人
     * @param args
     */
    void finishProcessTask(Long processTaskId, String operator, Dict args);

    /**
     * 废弃任务
     * @param processTaskId
     * @param operator
     * @param args
     */
    void abandonProcessTask(Long processTaskId, String operator, Dict args);

    /**
     * 根据任务模型和流程执行对象创建任务
     * @param taskModel
     * @param execution
     * @return
     */
    List<ProcessTask> createTask(TaskModel taskModel, Execution execution);

    /**
     * 后加签（可重复）：在<b>同一节点</b>为本次点名的每位办理人各建一条普通任务行。
     * 形状照 {@link #createCountersignTask}，差别只在 {@code performType=NORMAL}
     * 且不写会签簿记；{@code task_parent_id}＝刚办结那条（血缘串成链）。
     *
     * @param taskModel 节点模型
     * @param execution 执行对象（{@code processTask} 须仍是刚办结那条，作分支归属的血缘父）
     * @param actors    本次点名的加签办理人（已归一）
     * @param round     本圈轮次号，写进任务变量 {@code addSignRound_{节点名}}
     * @return 新建的任务行集合
     */
    List<ProcessTask> createAddSignTask(TaskModel taskModel, Execution execution, List<String> actors, int round);

    /**
     * 动态协办（issues/253）：在<b>同一节点</b>为每位协办人各建一条 {@code task_type=1} 子行。
     * 形状照 {@link #createAddSignTask}，差别在 {@code taskType=SECONDARY}、不写加签轮次键；
     * {@code task_parent_id}＝主办行（主办不办结，血缘父恒为主办行）。
     *
     * @param taskModel 节点模型
     * @param execution 执行对象（{@code processTask} 须是主办行，作分支归属的血缘父）
     * @param actors    协办人（已归一，每人一行）
     * @return 新建的协办行集合
     */
    List<ProcessTask> createAidantTask(TaskModel taskModel, Execution execution, List<String> actors);

    /**
     * 把增量变量并进指定任务行的附属变量 JSON（读行→合并→写回）。
     * 供后加签账本这类"办结之后还要补一笔留痕"的腿使用。
     *
     * @param processTaskId 任务行 ID
     * @param addVars       增量变量（同名键覆盖）
     */
    void mergeTaskVariables(Long processTaskId, Dict addVars);

    /**
     * 通过id获取流程任务
     * @param id
     * @return
     */
    ProcessTask getById(Long id);
    /**
     * 向指定的任务id添加参与者
     * @param processTaskId 任务id
     * @param actors 参与者
     */
    void addTaskActor(Long processTaskId, List<String> actors);
    /**
     * 向指定的任务id添加参与者
     * @param processTaskId 流程任务id
     * @param actors 参与者
     */
    void addCandidateActor(Long processTaskId, List<String> actors);

    /**
     * 向指定任务移除参与者
     * @param processTaskId 任务id
     * @param actors 参与者
     */
    void removeTaskActor(Long processTaskId, List<String> actors);

    /**
     * 转办（issues/115）：摘原办理人＋换新参与人，<b>同一 taskId 不新建任务</b>。
     * 与 {@link #addTaskActor}（surrogate 加签，只追加、原人保留可办）的分工写清楚：
     * 本方法把待办从 A 挪到 B；会签节点转的是"自己那一票"，只摘 fromActor 自己那行参与者，
     * 其余成员不受影响。
     *
     * <p>校验序与逐字文案照 jeeflow 参考实现 {@code JeeflowFacade#taskTransfer}／spec 06
     * §processTask/transfer：operator 必填 → fromActor/toActor 先 trim 归一再判必填 →
     * 任务存在 → 归属（operator==fromActor，或 flow.admin/flow.auto 忽略大小写）→
     * 仅 DOING(10) → 参与者表含 fromActor → 不含 toActor。判据全过才写，报错即零写入。</p>
     *
     * <p>留痕三件（写任务 variable JSON）：{@code submitType=7}、追加式账本
     * {@code tf_transferHistory}（每跳 {submitType,fromActor,toActor,reason,time,operator}）、
     * 单跳便捷键 {@code tf_transferTo}/{@code tf_transferReason} 与末跳可读文案
     * {@code tf_approvalComment}。<b>严禁覆写任务 operator/actor_id 列</b>（进行中任务该列恒无值
     * 是家族不变量，写入被摘走的人会在撤回/终止后污染其「我已办」列表）；办理人由
     * {@code updateUser}＋账本 operator 承载。</p>
     *
     * @param processTaskId 任务 id
     * @param fromActor     被摘走的原参与人（入参先 trim 归一，空白视为未传）
     * @param toActor       接手的新参与人（同上）
     * @param reason        转办原因（选填，无值账本写 ""）
     * @param operator      操作人（硬必填，不接受缺省）
     */
    void transferTask(Long processTaskId, String fromActor, String toActor, String reason, String operator);
    /**
     * 根据taskId、operator，判断操作人operator是否允许执行任务
     * @param task 任务对象
     * @param operator 操作人
     * @return boolean 是否允许操作
     */
    boolean isAllowed(ProcessTask task, String operator);

    /**
     * 根据任务ID获取参与者ID
     * @param processTaskId
     * @return
     */
    List<String> getTaskActors(Long processTaskId);
    /**
     * 查询待办列表
     * @param param
     * @return
     */
    CommonPage<ProcessTaskVO> todoList(ProcessTaskPageParam param);
    /**
     * 查询已办列表
     * @param param
     * @return
     */
    CommonPage<ProcessTaskVO> doneList(ProcessTaskPageParam param);
    /**
     * 根据当前任务对象驳回至上一步处理
     * @param model 流程定义模型，用以获取上一步模型对象
     * @param currentTask 当前任务对象
     * @return Task 任务对象
     */
    ProcessTask rejectTask(ProcessModel model, ProcessTask currentTask);

    /**
     * 「退回上一步」的两道守卫（issues/243 甲案）：<b>纯读判据，不写任何状态</b>。
     * 引擎把它排在 finishProcessTask 之前，报错即零写入；rejectTask 复用这一份实现。
     * @return 血缘前驱那条历史任务行
     */
    ProcessTask checkRejectable(ProcessModel model, ProcessTask currentTask);

    /**
     * 获取可跳转的任务节点名称
     * @param processInstanceId
     * @return
     */
    List<LabelValueVO> jumpAbleTaskNameList(Long processInstanceId);

    /**
     * 分页查询获取候选人
     * @param query
     * @return
     */
    CommonPage<Map<String,Object>> candidatePage(Dict query);
    /**
     * 创建会签任务
     * @param taskModel
     * @param execution
     * @return
     */
    List<ProcessTask> createCountersignTask(TaskModel taskModel, Execution execution);
    /**
     * 根据执行对象、自定义节点模型创建历史任务记录
     * @param execution 执行对象
     * @param model 自定义节点模型
     * @return 历史任务
     */
    ProcessTask history(Execution execution, CustomModel model);

    /**
     * 根据流程实例ID获取最新的进行中的任务
     * @param processInstanceId
     * @return
     */
    ProcessTaskVO latest(Long processInstanceId);
}
