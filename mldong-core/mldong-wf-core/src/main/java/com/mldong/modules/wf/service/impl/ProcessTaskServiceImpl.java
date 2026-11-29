package com.mldong.modules.wf.service.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.convert.Convert;
import cn.hutool.core.lang.Dict;
import cn.hutool.core.util.ObjectUtil;
import cn.hutool.core.util.StrUtil;
import com.mldong.badge.BadgeDataProvider;
import com.mldong.badge.MenuBadgeConfig;
import org.dromara.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.mldong.base.CommonPage;
import com.mldong.base.LabelValueVO;
import com.mldong.exception.ServiceException;
import com.mldong.modules.sys.api.UserApi;
import com.mldong.modules.wf.dto.ProcessTaskPageParam;
import com.mldong.modules.wf.dto.ProcessTaskParam;
import com.mldong.modules.wf.engine.core.AddSignSupport;
import com.mldong.modules.wf.engine.core.Execution;
import com.mldong.modules.wf.engine.core.TaskActorSupport;
import com.mldong.modules.wf.engine.core.TransferSupport;
import com.mldong.modules.wf.engine.event.ProcessEvent;
import com.mldong.modules.wf.engine.event.ProcessPublisher;
import com.mldong.modules.wf.engine.model.CustomModel;
import com.mldong.modules.wf.engine.model.NodeModel;
import com.mldong.modules.wf.engine.model.ProcessModel;
import com.mldong.modules.wf.engine.model.TaskModel;
import com.mldong.modules.wf.engine.util.FlowUtil;
import com.mldong.modules.wf.flow.handlers.CandidateSupport;
import com.mldong.modules.wf.entity.Candidate;
import com.mldong.modules.wf.entity.ProcessInstance;
import com.mldong.modules.wf.entity.ProcessTask;
import com.mldong.modules.wf.entity.ProcessTaskActor;
import com.mldong.modules.wf.enums.*;
import com.mldong.modules.wf.mapper.ProcessInstanceMapper;
import com.mldong.modules.wf.mapper.ProcessTaskActorMapper;
import com.mldong.modules.wf.mapper.ProcessTaskMapper;
import com.mldong.modules.wf.service.ProcessDefineService;
import com.mldong.modules.wf.service.ProcessInstanceService;
import com.mldong.modules.wf.service.ProcessTaskService;
import com.mldong.modules.wf.vo.ProcessTaskVO;
import com.mldong.web.LoginUserHolder;
import lombok.RequiredArgsConstructor;
import org.dromara.hutool.extra.spring.SpringUtil;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;
/**
 * <p>
 * 流程任务 服务实现类
 * </p>
 *
 * @author mldong
 * @since 2023-09-26
 */
@Service
@RequiredArgsConstructor
public class ProcessTaskServiceImpl extends ServiceImpl<ProcessTaskMapper, ProcessTask> implements ProcessTaskService, BadgeDataProvider {
    private final ProcessTaskActorMapper processTaskActorMapper;
    private final ProcessInstanceMapper processInstanceMapper;
    private final UserApi userApi;
    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean save(ProcessTaskParam param) {
        param.setId(null);
        ProcessTask processTask = new ProcessTask();
        BeanUtil.copyProperties(param, processTask);
        return super.save(processTask);
    }

    @Override
    public boolean update(ProcessTaskParam param) {
        ProcessTask processTask = new ProcessTask();
        BeanUtil.copyProperties(param, processTask);
        return super.updateById(processTask);
    }

    @Override
    public CommonPage<ProcessTaskVO> page(ProcessTaskPageParam param) {
        IPage<ProcessTaskVO> page = param.buildMpPage();
        QueryWrapper queryWrapper = param.buildQueryWrapper();
        List<ProcessTaskVO> list = baseMapper.selectCustom(page, queryWrapper);
        page.setRecords(list);
        return CommonPage.toPage(page);
    }
    @Override
    public ProcessTaskVO findById(Long id) {
        ProcessTaskVO vo = baseMapper.findById(id);
        if(vo!=null) {
            // 参与人员
            vo.setTaskActorIdList(getTaskActors(vo.getId()));
            // 是否可执行
            vo.setExecutable(vo.getTaskActorIdList().contains(LoginUserHolder.getUserId().toString()));
            // 追加节点定义信息
            ProcessInstance processInstance = processInstanceMapper.findById(vo.getProcessInstanceId());
            ProcessDefineService processDefineService = SpringUtil.getBean(ProcessDefineService.class);
            ProcessModel processModel = processDefineService.getProcessModel(processInstance.getProcessDefineId());
            TaskModel taskModel = (TaskModel) processModel.getNode(vo.getTaskName());
            vo.setTaskModel(taskModel);
            // 动态会签投影（issues/247）＋动态协办投影（issues/253）：都从行关系现算不落新存储；
            // 前端 pending 置灰与进度列表以此为取数依据。协办无节点开关，任何主办行都可能带协办行。
            List<ProcessTask> rows = new ArrayList<>(
                    getDoingTaskList(vo.getProcessInstanceId(), new String[]{}));
            rows.addAll(getDoneTaskList(vo.getProcessInstanceId(), new String[]{}));
            if (taskModel != null && taskModel.isDynamicCountersign()) {
                Map<String, Object> collect = com.mldong.modules.wf.engine.core.DynamicCountersignSupport
                        .buildProjection(rows, vo, this);
                if (collect != null && vo.getExt() != null) {
                    vo.getExt().set("dynamicCountersign", collect);
                }
            }
            Map<String, Object> aidant = com.mldong.modules.wf.engine.core.AidantSupport
                    .buildProjection(rows, vo, this);
            if (aidant != null && vo.getExt() != null) {
                vo.getExt().set("aidant", aidant);
            }
        }
        return vo;
    }
    @Transactional(rollbackFor = Exception.class)
    @Override
    public void saveProcessTask(ProcessTask processTask) {
        baseMapper.insert(processTask);
    }

    @Override
    public void updateProcessTask(ProcessTask processTask) {
        baseMapper.updateById(processTask);
    }

    @Override
    public List<ProcessTask> getDoingTaskList(Long processInstanceId, String[] taskNames) {
        LambdaQueryWrapper<ProcessTask> queryWrapper = Wrappers.lambdaQuery(ProcessTask.class)
                .eq(ProcessTask::getProcessInstanceId,processInstanceId)
                .eq(ProcessTask::getTaskState, ProcessTaskStateEnum.DOING.getCode());
        if(ObjectUtil.isNotEmpty(taskNames)) {
            queryWrapper.in(ProcessTask::getTaskName,taskNames);
        }
        List<ProcessTask> processTaskList = baseMapper.selectList(queryWrapper);
        return processTaskList;
    }

    @Override
    public List<ProcessTask> getTaskList(Long processInstanceId) {
        QueryWrapper<ProcessTask> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq("process_instance_id", processInstanceId);
        return baseMapper.selectList(queryWrapper);
    }

    private void applyBranchCtx(ProcessTask task, TaskModel taskModel, Execution execution) {
        Dict vars = FlowUtil.variableToDict(task.getVariable());
        if (vars == null) vars = Dict.create();
        List<Map<String, Object>> scopes = execution.getInheritedScopes() != null
                ? execution.getInheritedScopes()
                : com.mldong.modules.wf.engine.core.ReapplySupport.buildScopes(
                        execution.getProcessTask(), execution.getProcessModel(), taskModel.getName(), task.getId());
        com.mldong.modules.wf.engine.core.ReapplySupport.putScopes(vars, scopes);
        boolean changed = com.mldong.modules.wf.engine.core.ReapplySupport.fillRootSelf(vars, task.getId());
        if (changed || !scopes.isEmpty()) {
            task.setVariable(JSONUtil.toJsonStr(vars));
            baseMapper.updateById(task);
        }
    }

    @Override
    public List<ProcessTask> getDoneTaskList(Long processInstanceId, String[] taskNames) {
        LambdaQueryWrapper<ProcessTask> queryWrapper = Wrappers.lambdaQuery(ProcessTask.class)
                .eq(ProcessTask::getProcessInstanceId,processInstanceId)
                .ne(ProcessTask::getTaskState, ProcessTaskStateEnum.DOING.getCode());
        if(ObjectUtil.isNotEmpty(taskNames)) {
            queryWrapper.in(ProcessTask::getTaskName,taskNames);
        }
        List<ProcessTask> processTaskList = baseMapper.selectList(queryWrapper);
        return processTaskList;
    }

    @Override
    public void finishProcessTask(Long processTaskId,String operator,Dict args) {
        ProcessTask his = baseMapper.selectById(processTaskId);
        ProcessTask processTask = new ProcessTask();
        processTask.setId(processTaskId);
        processTask.setTaskState(ProcessTaskStateEnum.FINISHED.getCode());
        processTask.setUpdateTime(new Date());
        processTask.setUpdateUser(operator);
        processTask.setOperator(operator);
        processTask.setFinishTime(new Date());
        Dict newArgs = Dict.create();
        newArgs.putAll(FlowUtil.variableToDict(his.getVariable()));
        newArgs.putAll(args);
        if(FlowConst.AUTO_ID.equalsIgnoreCase(operator)) {
            FlowUtil.addUserInfoToArgs(LoginUserHolder.getUserId().toString(), newArgs);
        } else {
            FlowUtil.addUserInfoToArgs(operator, newArgs);
        }
        processTask.setVariable(JSONUtil.toJsonStr(newArgs));
        // 并发保护：DOING → FINISHED 的原子认领。同一任务的两个并发办理里，后到者匹配 0 行即失败，
        // 避免"先查 DOING 再普通 UPDATE"在 REPEATABLE READ 下双双通过。
        int claimed = baseMapper.update(processTask, Wrappers.<ProcessTask>lambdaUpdate()
                .eq(ProcessTask::getId, processTaskId)
                .eq(ProcessTask::getTaskState, ProcessTaskStateEnum.DOING.getCode()));
        if (claimed == 0) {
            ServiceException.throwBiz(99999999, "流程任务已被处理，请刷新后重试");
        }
        // 发布流程任务结束事件
        ProcessPublisher.notify(ProcessEvent.builder().eventType(ProcessEventTypeEnum.PROCESS_TASK_END).sourceId(processTaskId).build());
    }

    @Override
    public void abandonProcessTask(Long processTaskId, String operator, Dict args) {
        ProcessTask his = baseMapper.selectById(processTaskId);
        ProcessTask processTask = new ProcessTask();
        processTask.setId(processTaskId);
        processTask.setTaskState(ProcessTaskStateEnum.ABANDON.getCode());
        processTask.setUpdateTime(new Date());
        processTask.setUpdateUser(operator);
        processTask.setOperator(operator);
        processTask.setFinishTime(new Date());
        Dict newArgs = Dict.create();
        newArgs.putAll(FlowUtil.variableToDict(his.getVariable()));
        newArgs.putAll(args);
        if(FlowConst.AUTO_ID.equalsIgnoreCase(operator)) {
            FlowUtil.addUserInfoToArgs(LoginUserHolder.getUserId().toString(), newArgs);
        } else {
            FlowUtil.addUserInfoToArgs(operator, newArgs);
        }
        processTask.setVariable(JSONUtil.toJsonStr(newArgs));
        baseMapper.updateById(processTask);
        // 发布流程任务结束事件
        ProcessPublisher.notify(ProcessEvent.builder().eventType(ProcessEventTypeEnum.PROCESS_TASK_END).sourceId(processTaskId).build());
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public List<ProcessTask> createTask(TaskModel taskModel, Execution execution) {
        List<ProcessTask> processTaskList = new ArrayList<>();
        Date now = new Date();
        ProcessTask processTask = new ProcessTask();
        processTask.setPerformType(ProcessTaskPerformTypeEnum.NORMAL.getCode());
        processTask.setTaskName(taskModel.getName());
        processTask.setDisplayName(taskModel.getDisplayName());
        processTask.setTaskState(ProcessTaskStateEnum.DOING.getCode());
        processTask.setTaskType(taskModel.getTaskType().getCode());
        processTask.setFormKey(taskModel.getForm());
        processTask.setProcessInstanceId(execution.getProcessInstanceId());
        execution.getArgs().put(FlowConst.IS_FIRST_TASK_NODE,FlowUtil.isFistTaskName(execution.getProcessModel(),taskModel.getName()));
        // 增加是否为第一个任务节点标识
        processTask.setVariable(JSONUtil.toJsonStr(execution.getArgs()));
        processTask.setCreateTime(now);
        processTask.setUpdateTime(now);
        processTask.setTaskParentId(Convert.toLong(execution.getProcessTaskId(),0L));
        String expireTime = taskModel.getExpireTime();
        if(StrUtil.isNotEmpty(expireTime)) {
            processTask.setExpireTime(FlowUtil.processTime(expireTime,execution.getArgs()));
        }
        baseMapper.insert(processTask);
        applyBranchCtx(processTask, taskModel, execution);
        execution.setProcessTask(processTask);
        System.out.println("创建任务："+processTask.getTaskName()+","+processTask.getDisplayName());
        processTaskList.add(processTask);
        addTaskActor(processTask.getId(),getTaskActors(taskModel,execution));
        return processTaskList;
    }

    @Override
    public ProcessTask getById(Long id) {
        return baseMapper.selectById(id);
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public List<ProcessTask> createAddSignTask(TaskModel taskModel, Execution execution, List<String> actors, int round) {
        List<ProcessTask> processTaskList = new ArrayList<>();
        if (CollectionUtil.isEmpty(actors)) {
            return processTaskList;
        }
        String node = taskModel.getName();
        execution.getArgs().put(FlowConst.IS_FIRST_TASK_NODE,
                FlowUtil.isFistTaskName(execution.getProcessModel(), node));
        // 轮次记在任务变量上（新键，不复用会签的 loopCounter——后者退回复活时会被剔掉）
        execution.getArgs().put(FlowConst.ADD_SIGN_ROUND + "_" + node, round);
        for (String actor : actors) {
            Date now = new Date();
            ProcessTask processTask = new ProcessTask();
            // 加签任务是普通任务：不进会签池、不写 csv_/loopCounter/nrOfInstances 簿记
            processTask.setPerformType(ProcessTaskPerformTypeEnum.NORMAL.getCode());
            processTask.setTaskName(node);
            processTask.setDisplayName(taskModel.getDisplayName());
            processTask.setTaskState(ProcessTaskStateEnum.DOING.getCode());
            processTask.setTaskType(taskModel.getTaskType().getCode());
            processTask.setFormKey(taskModel.getForm());
            processTask.setProcessInstanceId(execution.getProcessInstanceId());
            processTask.setVariable(JSONUtil.toJsonStr(execution.getArgs()));
            processTask.setCreateTime(now);
            processTask.setUpdateTime(now);
            // 血缘 parent＝刚办结那条，加签链串成链
            processTask.setTaskParentId(Convert.toLong(execution.getProcessTaskId(), 0L));
            String expireTime = taskModel.getExpireTime();
            if (StrUtil.isNotEmpty(expireTime)) {
                processTask.setExpireTime(FlowUtil.processTime(expireTime, execution.getArgs()));
            }
            baseMapper.insert(processTask);
            applyBranchCtx(processTask, taskModel, execution);
            processTaskList.add(processTask);
            addTaskActor(processTask.getId(), CollectionUtil.newArrayList(actor));
            // 这里刻意不回写 execution.setProcessTask(新行)（普通建单与会签续建都回写）：
            // 同圈多人的分支归属必须以"刚办结那条"为血缘父，逐次回写会让第二个人挂到第一个人身上。
            System.out.println("创建加签任务：" + processTask.getTaskName() + "," + processTask.getDisplayName() + "," + actor);
        }
        return processTaskList;
    }

    /**
     * 动态协办（issues/253）：同节点为每位协办人各建一条 task_type=1 子行。
     * 形状照 createAddSignTask（普通参与、不写会签/加签簿记），差别在 taskType=SECONDARY、
     * 不写加签轮次键；血缘 parent＝主办行（execution.processTaskId 由引擎设为主办行 id）。
     * 与 boot2 是同一份逻辑的机械移植（判据/文案/键序逐字一致）。
     */
    @Transactional(rollbackFor = Exception.class)
    @Override
    public List<ProcessTask> createAidantTask(TaskModel taskModel, Execution execution, List<String> actors) {
        List<ProcessTask> processTaskList = new ArrayList<>();
        if (CollectionUtil.isEmpty(actors)) {
            return processTaskList;
        }
        String node = taskModel.getName();
        execution.getArgs().put(FlowConst.IS_FIRST_TASK_NODE,
                FlowUtil.isFistTaskName(execution.getProcessModel(), node));
        for (String actor : actors) {
            Date now = new Date();
            ProcessTask processTask = new ProcessTask();
            // 协办行一律普通参与：节点上配的 performType 可能是会签（规范 04 派生规则 1）
            processTask.setPerformType(ProcessTaskPerformTypeEnum.NORMAL.getCode());
            processTask.setTaskName(node);
            processTask.setDisplayName(taskModel.getDisplayName());
            processTask.setTaskState(ProcessTaskStateEnum.DOING.getCode());
            // task_type=1（SECONDARY）——与征询成员行（task_type=0）唯一的分辨判据
            processTask.setTaskType(ProcessTaskTypeEnum.SECONDARY.getCode());
            processTask.setFormKey(taskModel.getForm());
            processTask.setProcessInstanceId(execution.getProcessInstanceId());
            processTask.setVariable(JSONUtil.toJsonStr(execution.getArgs()));
            processTask.setCreateTime(now);
            processTask.setUpdateTime(now);
            // 血缘 parent＝主办行（主办不办结，多人同父，不串成链）
            processTask.setTaskParentId(Convert.toLong(execution.getProcessTaskId(), 0L));
            String expireTime = taskModel.getExpireTime();
            if (StrUtil.isNotEmpty(expireTime)) {
                processTask.setExpireTime(FlowUtil.processTime(expireTime, execution.getArgs()));
            }
            baseMapper.insert(processTask);
            applyBranchCtx(processTask, taskModel, execution);
            processTaskList.add(processTask);
            addTaskActor(processTask.getId(), CollectionUtil.newArrayList(actor));
            // 刻意不回写 execution.setProcessTask(新行)：多人派生的分支归属必须以主办行为血缘父，
            // 逐次回写会让第二个人挂到第一个人身上（照 createAddSignTask 同一课）
        }
        return processTaskList;
    }

    @Override
    public void mergeTaskVariables(Long processTaskId, Dict addVars) {
        if (processTaskId == null || CollectionUtil.isEmpty(addVars)) {
            return;
        }
        ProcessTask his = baseMapper.selectById(processTaskId);
        if (his == null) {
            return;
        }
        Dict newArgs = Dict.create();
        newArgs.putAll(FlowUtil.variableToDict(his.getVariable()));
        newArgs.putAll(addVars);
        ProcessTask up = new ProcessTask();
        up.setId(processTaskId);
        up.setVariable(JSONUtil.toJsonStr(newArgs));
        baseMapper.updateById(up);
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public void addTaskActor(Long processTaskId, List<String> actors) {
        if(CollectionUtil.isEmpty(actors)) return;
        List<String> dbActors = getTaskActors(processTaskId);
        actors.stream().filter(actor->{
            return !dbActors.contains(actor);
        }).forEach(actor->{
            ProcessTaskActor processTaskActor = new ProcessTaskActor();
            processTaskActor.setProcessTaskId(processTaskId);
            processTaskActor.setActorId(actor);
            processTaskActor.setCreateTime(new Date());
            System.out.println(StrUtil.format("给任务：{}，添加参与者：{}",processTaskId,actor));
            processTaskActorMapper.insert(processTaskActor);
        });
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void addCandidateActor(Long processTaskId, List<String> actors) {
        if(CollectionUtil.isEmpty(actors)) return;
        ProcessTask processTask = baseMapper.selectById(processTaskId);
        String prefix = FlowConst.COUNTERSIGN_VARIABLE_PREFIX +processTask.getTaskName()+"_";
        // 主要调整流程变量中的参与者
        ProcessInstance processInstance = processInstanceMapper.selectById(processTask.getProcessInstanceId());
        if(processInstance!=null) {
            Dict args = JSONUtil.toBean(processInstance.getVariable(),Dict.class);
            // 会签办理人列表（hutool6 JSON 解析需 FlowUtil.toStringList 避免元素带引号）
            List<String> operatorList = FlowUtil.toStringList(args.get(prefix+FlowConst.COUNTERSIGN_OPERATOR_LIST));
            if(operatorList == null) {
                operatorList = new ArrayList<>();
            }
            if(args!=null) {
                operatorList.addAll(actors);
                operatorList = operatorList.stream().distinct().collect(Collectors.toList());
                // 更新列表
                args.put(prefix+FlowConst.COUNTERSIGN_OPERATOR_LIST,operatorList);
                // 更新实例数
                args.put(prefix+FlowConst.NR_OF_INSTANCES, operatorList.size());
                ProcessInstance up = new ProcessInstance();
                up.setId(processInstance.getId());
                up.setVariable(JSONUtil.toJsonStr(args));
                processInstanceMapper.updateById(up);
            }
        }
        Dict taskArgs = JSONUtil.toBean(processTask.getVariable(),Dict.class);
        String countersignType = taskArgs.getStr(FlowConst.COUNTERSIGN_VARIABLE_PREFIX+FlowConst.COUNTERSIGN_TYPE);
        if(CountersignTypeEnum.PARALLEL.toString().equalsIgnoreCase(countersignType)) {
            // 并行会签，要直接创建会签任务
            actors.forEach(actor->{
                ProcessTask clone = BeanUtil.toBean(processTask,ProcessTask.class);
                clone.setId(null);
                clone.setCreateUser(null);
                clone.setCreateTime(null);
                clone.setUpdateTime(null);
                clone.setUpdateUser(null);
                baseMapper.insert(clone);
                addTaskActor(clone.getId(),CollectionUtil.newArrayList(actor));
            });

        }
    }

    @Override
    public void removeTaskActor(Long processTaskId, List<String> actors) {
        processTaskActorMapper.delete(
                Wrappers.lambdaQuery(ProcessTaskActor.class)
                        .eq(ProcessTaskActor::getProcessTaskId,processTaskId)
                        .in(ProcessTaskActor::getActorId,actors)
        );
    }

    /**
     * 转办（issues/115）：摘原办理人＋换新参与人，同一 taskId 不新建任务。
     * 语义逐条照 jeeflow 参考实现 {@code JeeflowFacade#taskTransfer}／spec 06 §processTask/transfer，
     * 文案与账本形状集中在 {@link com.mldong.modules.wf.engine.core.TransferSupport}。
     * 与 boot2 是同一份逻辑的机械移植（判据/文案/键序逐字一致），差异只在 hutool6 JSON 拆包装腿。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void transferTask(Long processTaskId, String fromActor, String toActor, String reason, String operator) {
        // ── 判据全排前，报错即零写入（与撤回/后加签同一规矩）──
        if(StrUtil.isBlank(operator)) {
            ServiceException.throwBiz(99999999, TransferSupport.MSG_OPERATOR_REQUIRED);
        }
        // issues/142 B 批（spec 06 §2.11）：fromActor/toActor 是归属值，入参先 trim 归一再用作
        // 删除与插入——否则 " userA " 与库里的 "userA" 判不成同一个人，转办直接办不成，
        // 侥幸办成的那条又把带空格的人钉进参与者表，与写侧判重错开成两行。
        String from = AddSignSupport.normalizeActor(fromActor);
        String to = AddSignSupport.normalizeActor(toActor);
        if(from == null) {
            ServiceException.throwBiz(99999999, TransferSupport.MSG_FROM_ACTOR_REQUIRED);
        }
        if(to == null) {
            ServiceException.throwBiz(99999999, TransferSupport.MSG_TO_ACTOR_REQUIRED);
        }
        ProcessTask task = processTaskId == null ? null : baseMapper.selectById(processTaskId);
        if(task == null) {
            ServiceException.throwBiz(99999999, TransferSupport.MSG_TASK_NOT_FOUND);
        }
        // 归属：只能转自己那一条待办，flow.admin/flow.auto 例外（忽略大小写，照 isAllowed 同口径）
        boolean privileged = FlowConst.ADMIN_ID.equalsIgnoreCase(operator)
                || FlowConst.AUTO_ID.equalsIgnoreCase(operator);
        if(!privileged && !operator.equals(from)) {
            ServiceException.throwBiz(99999999, TransferSupport.MSG_NO_PERMISSION);
        }
        // 前置态：仅进行中（DOING=10）任务可转办
        if(!ProcessTaskStateEnum.DOING.getCode().equals(task.getTaskState())) {
            ServiceException.throwBiz(99999999, TransferSupport.MSG_NOT_DOING);
        }
        // 以参与者表为判据（任务行上的聚合副本可能滞后于加签/转办的增量写入）
        List<String> actors = getTaskActors(processTaskId);
        if(!actors.contains(from)) {
            ServiceException.throwBiz(99999999, TransferSupport.MSG_FROM_NOT_ACTOR);
        }
        if(actors.contains(to)) {
            ServiceException.throwBiz(99999999, TransferSupport.MSG_TO_ALREADY_ACTOR);
        }
        // ── 判据全过，以下才允许写 ──
        // 摘原人（仅 fromActor 一行；会签节点其余成员不动）＋加新人（同一 taskId，不新建任务）
        removeTaskActor(processTaskId, Collections.singletonList(from));
        addTaskActor(processTaskId, Collections.singletonList(to));
        // 留痕三件（契约第 4 条）：当前槽位 submitType=7 ＋ 跨跳追加式账本 ＋ 单跳便捷键与末跳文案
        Dict vars = FlowUtil.variableToDict(task.getVariable());
        vars.set(FlowConst.TRANSFER_HISTORY,
                TransferSupport.appendTransferHistory(vars, from, to, reason, operator));
        vars.set(FlowConst.SUBMIT_TYPE, ProcessSubmitTypeEnum.TRANSFER.getCode());
        vars.set(FlowConst.TRANSFER_TO, to);
        vars.set(FlowConst.TRANSFER_REASON, TransferSupport.reasonOrEmpty(reason));
        vars.set(FlowConst.APPROVAL_COMMENT, TransferSupport.comment(from, to, reason));
        ProcessTask up = new ProcessTask();
        up.setId(processTaskId);
        up.setVariable(JSONUtil.toJsonStr(vars));
        // ⚠️ 严禁覆写任务 operator/actor_id 列（契约条款 4 的 ⚠️，jeeflow Node 实测纠偏）：
        // 进行中任务该列恒无值是本家族既有不变量，而 doneList 按 task_state <> 10 AND operator = ?
        // 过滤——把被摘走的原人写进这一列，该单一旦撤回/终止（离开 DOING 但列值留着）会凭空出现在
        // 他从没办过的「我已办」列表里。"办理人记谁"改由 updateUser（下行）＋账本 operator 承载。
        up.setUpdateUser(operator);
        up.setUpdateTime(new Date());
        baseMapper.updateById(up);
        // 码 13 TASK_TRANSFER：参与者被替换**并落库之后** fire 一次（sourceId＝同一任务行）。
        // 载荷带 spec 11 §11.3 码 7 的直传键，监听器免反查 tf_transferHistory；
        // 转办不新建任务行 ⇒ 不伴随码 3。
        ProcessPublisher.notify(ProcessEvent.builder()
                .eventType(ProcessEventTypeEnum.TASK_TRANSFER)
                .sourceId(processTaskId)
                .data(Dict.create()
                        .set("instanceId", task.getProcessInstanceId())
                        .set("taskId", processTaskId)
                        .set("fromActor", from)
                        .set("toActor", to)
                        .set("operator", operator))
                .build());
    }

    @Override
    public boolean isAllowed(ProcessTask task, String operator) {
        // 执行者为超级管理员或自动执行用户
        if(FlowConst.ADMIN_ID.equalsIgnoreCase(operator) || FlowConst.AUTO_ID.equalsIgnoreCase(operator)) {
            return true;
        }
        // 任务操作者==执行者
        if(ObjectUtil.equals(task.getOperator(),operator)) {
            return true;
        }
        // 任务参考者==执行者
        if(getTaskActors(task.getId()).contains(operator)) {
            return true;
        }
        return false;
    }

    @Override
    public List<String> getTaskActors(Long processTaskId) {
        List<ProcessTaskActor> processTaskActorList = processTaskActorMapper.selectList(
                Wrappers.lambdaQuery(ProcessTaskActor.class)
                        .eq(ProcessTaskActor::getProcessTaskId,processTaskId)
        );
        return processTaskActorList.stream().map(item->{
            return item.getActorId();
        }).collect(Collectors.toList());
    }

    @Override
    public CommonPage<ProcessTaskVO> todoList(ProcessTaskPageParam param) {
        if(StrUtil.isEmpty(param.getOrderBy())) {
            // 按id即时间倒序
            param.setOrderBy("t.id desc");
        }
        IPage<ProcessTaskVO> page = param.buildMpPage();
        QueryWrapper queryWrapper = param.buildQueryWrapper();
        queryWrapper.eq("t.task_state",ProcessTaskStateEnum.DOING);
        queryWrapper.eq("pta.actor_id",LoginUserHolder.getUserId());
        List<ProcessTaskVO> list = baseMapper.selectTodoList(page, queryWrapper);
        page.setRecords(list);
        return CommonPage.toPage(page);
    }

    @Override
    public CommonPage<ProcessTaskVO> doneList(ProcessTaskPageParam param) {
        if(StrUtil.isEmpty(param.getOrderBy())) {
            // 按id即时间倒序
            param.setOrderBy("t.id desc");
        }
        IPage<ProcessTaskVO> page = param.buildMpPage();
        QueryWrapper queryWrapper = param.buildQueryWrapper();
        // spec 06 §2.5：已办归属看 t.operator（我办理的），撤回(30)要进已办、不能两头消失——audit8 R109
        queryWrapper.ne("t.task_state",ProcessTaskStateEnum.DOING);
        queryWrapper.eq("t.operator",LoginUserHolder.getUserId());
        queryWrapper.ne("t.operator",FlowConst.AUTO_ID);
        List<ProcessTaskVO> list = baseMapper.selectDoneList(page, queryWrapper);
        page.setRecords(list);
        return CommonPage.toPage(page);
    }

    /**
     * 「退回上一步」两道守卫的唯一实现（issues/243 甲案）：只读判据，报错时一行都不写。
     * 引擎在 finishProcessTask <b>之前</b>调它（见 FlowEngineImpl.checkRollbackPossible）——
     * 修前顺序是先办结再判，内置引擎的 txTemplate 在拿不到 PlatformTransactionManager 时是 null
     * （无回滚），于是"点了退回、报错了、待办也没了"。
     */
    @Override
    public ProcessTask checkRejectable(ProcessModel model, ProcessTask currentTask) {
        Long taskParentId = currentTask.getTaskParentId();
        if(ObjectUtil.isEmpty(taskParentId) || taskParentId.equals(Long.valueOf(0))) {
            ServiceException.throwBiz(99999999,"上一步任务ID为空，无法驳回至上一步处理");
        }
        NodeModel current = model.getNode(currentTask.getTaskName());
        ProcessTask history = baseMapper.selectById(taskParentId);
        NodeModel parent = model.getNode(history.getTaskName());
        if(!NodeModel.canRejected(current, parent)) {
            ServiceException.throwBiz(99999999,"无法驳回至上一步处理，请确认上一步骤并非fork、join、suprocess以及会签任务");
        }
        return history;
    }

    @Override
    public ProcessTask rejectTask(ProcessModel model, ProcessTask currentTask) {
        // 判据只有一份：守卫在 checkRejectable（引擎已排在办结之前），这里只负责复活
        ProcessTask history = checkRejectable(model, currentTask);
        NodeModel current = model.getNode(currentTask.getTaskName());
        ProcessTask task = BeanUtil.toBean(history,ProcessTask.class);
        task.setId(null);
        task.setTaskState(ProcessTaskStateEnum.DOING.getCode());
        task.setCreateTime(null);
        task.setCreateUser(null);
        task.setUpdateTime(null);
        task.setUpdateUser(null);
        task.setFinishTime(null);
        String operator = history.getOperator();
        Dict hisVariable = FlowUtil.variableToDict(history.getVariable());
        if(hisVariable.get(FlowConst.IS_FIRST_TASK_NODE,false)){
            // 第一个节点的操作人从任务变量中获取
            operator = hisVariable.getStr(FlowConst.USER_USER_ID);
        }
        task.setVariable(JSONUtil.toJsonStr(hisVariable));
        task.setOperator(operator);
        String expireTime = ((TaskModel)current).getExpireTime();
        if(StrUtil.isNotEmpty(expireTime)) {
            task.setExpireTime(FlowUtil.processTime(expireTime,hisVariable));
        }
        saveProcessTask(task);
        addTaskActor(task.getId(),CollectionUtil.newArrayList(task.getOperator()));
        return task;
    }

    @Override
    public List<LabelValueVO> jumpAbleTaskNameList(Long processInstanceId) {
        List<String> taskNames = new ArrayList<>();
        List<LabelValueVO> res = new ArrayList<>();
        List<ProcessTask> processTaskList = getDoneTaskList(processInstanceId,new String[]{});
        processTaskList.stream().filter(processTask -> {
            // 不能跳转到会签节点
            return !ProcessTaskPerformTypeEnum.COUNTERSIGN.getCode().equals(processTask.getPerformType());
        }).forEach(processTask -> {
            String taskName = processTask.getTaskName();
            if(!taskNames.contains(taskName)) {
                taskNames.add(taskName);
                res.add(LabelValueVO.builder().label(processTask.getDisplayName()).value(taskName).build());
            }
        });
        return res;
    }

    @Override
    public CommonPage<Map<String,Object>> candidatePage(Dict query) {
        if (query == null) {
            query = Dict.create();
        }
        Long processTaskId = Convert.toLong(query.get(FlowConst.PROCESS_TASK_ID_KEY,Convert.toLong(query.get("id"))));
        ProcessTask processTask = null;
        ProcessInstance processInstance = null;
        ProcessModel processModel = null;
        if(processTaskId!=null) {
            processTask = baseMapper.selectById(processTaskId);
        }
        if(processTask!=null) {
            processInstance = processInstanceMapper.selectById(processTask.getProcessInstanceId());
        }
        if(processInstance!=null) {
            processModel = SpringUtil.getBean(ProcessDefineService.class).getProcessModel(processInstance.getProcessDefineId());
        }
        List<Candidate> candidateList = null;
        List<TaskModel> nextTasks = Collections.emptyList();
        if(processModel!=null) {
            nextTasks = processModel.getNextTaskModels(processTask.getTaskName());
            Dict args = FlowUtil.variableToDict(processInstance.getVariable());
            if (args == null) {
                args = Dict.create();
            }
            args.putAll(query);
            Execution execution = new Execution();
            execution.setProcessInstanceId(processInstance.getId());
            execution.setProcessTaskId(processTask.getId());
            execution.setProcessInstance(processInstance);
            execution.setProcessTask(processTask);
            execution.setProcessModel(processModel);
            execution.setArgs(args);
            String operator = StrUtil.trim(query.getStr("operator"));
            if (StrUtil.isEmpty(operator) && LoginUserHolder.me() != null
                    && LoginUserHolder.getUserId() != null) {
                operator = String.valueOf(LoginUserHolder.getUserId());
            }
            if (StrUtil.isEmpty(operator)) {
                operator = StrUtil.trim(processTask.getCreateUser());
            }
            if (StrUtil.isEmpty(operator)) {
                List<String> actors = getTaskActors(processTask.getId());
                if (CollectionUtil.isNotEmpty(actors)) {
                    operator = actors.get(0);
                }
            }
            execution.setOperator(operator);
            try {
                candidateList = processModel.getNextTaskModelCandidates(processTask.getTaskName(), execution);
            } catch (RuntimeException ignored) {
                // 已配置候选源但解析失败时返回空页，不回退全量用户。
            }
        }
        if(CollectionUtil.isNotEmpty(candidateList)) {
            List<Map<String,Object>> rows = new ArrayList<>();
            for (Candidate candidate : candidateList) {
                rows.add(candidateRow(candidate.getUserId(), findCandidateUser(candidate.getUserId())));
            }
            return candidateResult(rows);
        }
        if (nextTasks.stream().anyMatch(CandidateSupport::hasCandidateSource)) {
            return candidateResult(Collections.emptyList());
        }
        Page<Map<String,Object>> page = new Page<>();
        page.setCurrent(Convert.toLong(query.get("pageNum")));
        page.setSize(Convert.toLong(query.get("pageSize")));
        return userApi.page(page, query);
    }

    private Map<String,Object> findCandidateUser(String userId) {
        try {
            return userApi.findById(Convert.toLong(userId));
        } catch (RuntimeException ignored) {
            return null;
        }
    }

    /**
     * 模型候选行统一为前端 UserSelect 契约 {id, realName, userName?, deptName?}。
     */
    private Map<String,Object> candidateRow(String userId, Map<String,Object> source) {
        Map<String,Object> row = new LinkedHashMap<>();
        Object id = source == null ? null : source.get("id");
        if (id == null && source != null) {
            id = source.get("userId");
        }
        if (id == null) {
            id = userId;
        }
        row.put("id", String.valueOf(id));
        Object realName = source == null ? null : source.get("realName");
        row.put("realName", realName == null ? row.get("id") : realName);
        if (source != null && source.get("userId") != null) {
            row.put("userId", source.get("userId"));
        }
        if (source != null && source.get("userName") != null) {
            row.put("userName", source.get("userName"));
        }
        if (source != null && source.get("deptName") != null) {
            row.put("deptName", source.get("deptName"));
        }
        return row;
    }

    private CommonPage<Map<String,Object>> candidateResult(List<Map<String,Object>> rows) {
        CommonPage<Map<String,Object>> result = new CommonPage<>();
        result.setPageNum(1);
        result.setPageSize(10);
        result.setRecordCount(rows.size());
        result.setTotalPage(rows.isEmpty() ? 0 : 1);
        result.setRows(rows);
        result.setExt(Dict.create());
        return result;
    }

    /**
     * 根据Task模型的assignee、assignmentHandler属性以及运行时数据，确定参与者
     * @param model 任务模型
     * @param execution 流程执行对象
     * @return
     */
    private List<String> getTaskActors(TaskModel model, Execution execution) {
        return TaskActorSupport.resolveActors(model, execution);
    }
    @Override
    public List<ProcessTask> createCountersignTask(TaskModel taskModel, Execution execution) {
        List<ProcessTask> processTaskList = new ArrayList<>();
        List<String> taskActors = getTaskActors(taskModel,execution);
        List<String> createTaskActors = new ArrayList<>();
        if(CountersignTypeEnum.PARALLEL.equals(taskModel.getCountersignType())) {
            // 并行：一个参与者一个任务，同时创建
            createTaskActors.addAll(taskActors);
            // 追加会签类型参数
            execution.getArgs().put(FlowConst.COUNTERSIGN_VARIABLE_PREFIX+FlowConst.COUNTERSIGN_TYPE, CountersignTypeEnum.PARALLEL.toString());
        } else {
            // 串行：一个参与者一个任务，顺序创建，默认只创建第一个，其他等执行完一个后再创建
            String prefix = FlowConst.COUNTERSIGN_VARIABLE_PREFIX +taskModel.getName()+"_";
            // 获取循环计数器，默认值为-1
            int loopCounter = execution.getArgs().get(prefix+FlowConst.LOOP_COUNTER,-1);
            if(loopCounter == -1) {
                createTaskActors.add(taskActors.get(0));
            } else {
                createTaskActors.add(taskActors.get(loopCounter+1));
            }
            // 追加会签类型参数
            execution.getArgs().put(FlowConst.COUNTERSIGN_VARIABLE_PREFIX+FlowConst.COUNTERSIGN_TYPE, CountersignTypeEnum.SEQUENTIAL.toString());
        }
        createTaskActors.forEach(taskActor->{
            Date now = new Date();
            ProcessTask processTask = new ProcessTask();
            processTask.setPerformType(ProcessTaskPerformTypeEnum.COUNTERSIGN.getCode());
            processTask.setTaskName(taskModel.getName());
            processTask.setFormKey(taskModel.getForm());
            processTask.setDisplayName(taskModel.getDisplayName());
            processTask.setTaskState(ProcessTaskStateEnum.DOING.getCode());
            processTask.setTaskType(taskModel.getTaskType().getCode());
            processTask.setProcessInstanceId(execution.getProcessInstanceId());
            execution.getArgs().put(FlowConst.IS_FIRST_TASK_NODE,FlowUtil.isFistTaskName(execution.getProcessModel(),taskModel.getName()));
            processTask.setVariable(JSONUtil.toJsonStr(execution.getArgs()));
            processTask.setCreateTime(now);
            processTask.setUpdateTime(now);
            processTask.setTaskParentId(Convert.toLong(execution.getProcessTaskId(),0L));
            String expireTime = taskModel.getExpireTime();
            if(StrUtil.isNotEmpty(expireTime)) {
                processTask.setExpireTime(FlowUtil.processTime(expireTime,execution.getArgs()));
            }
            baseMapper.insert(processTask);
            applyBranchCtx(processTask, taskModel, execution);
            execution.setProcessTask(processTask);
            System.out.println("创建会签任务："+processTask.getTaskName()+","+processTask.getDisplayName());
            processTaskList.add(processTask);
            addTaskActor(processTask.getId(),CollectionUtil.newArrayList(taskActor));
        });
        ProcessInstanceService processInstanceService = SpringUtil.getBean(ProcessInstanceService.class);
        // 更新会签变量到流程实例参数中
        processInstanceService.updateCountersignVariable(taskModel,execution, taskActors);
        return processTaskList;
    }

    @Override
    public ProcessTask history(Execution execution, CustomModel model) {
        ProcessTask processTask = new ProcessTask();
        processTask.setProcessInstanceId(execution.getProcessInstanceId());
        Date now = new Date();
        processTask.setCreateTime(now);
        processTask.setFinishTime(now);
        processTask.setDisplayName(model.getDisplayName());
        processTask.setTaskName(model.getName());
        processTask.setTaskState(ProcessTaskStateEnum.FINISHED.getCode());
        processTask.setTaskType(ProcessTaskTypeEnum.RECORD.getCode());
        processTask.setTaskParentId(Convert.toLong(execution.getProcessTaskId(),0L));
        processTask.setVariable(JSONUtil.toJsonStr(execution.getArgs()));
        baseMapper.insert(processTask);
        return processTask;
    }

    @Override
    public ProcessTaskVO latest(Long processInstanceId) {
        LambdaQueryWrapper<ProcessTask> queryWrapper = Wrappers.lambdaQuery(ProcessTask.class)
                .select(ProcessTask::getId)
                .eq(ProcessTask::getProcessInstanceId,processInstanceId)
                .eq(ProcessTask::getTaskState, ProcessTaskStateEnum.DOING.getCode())
                .orderByDesc(ProcessTask::getId);
        List<ProcessTask> processTaskList = baseMapper.selectList(queryWrapper);
        if(processTaskList.isEmpty()){
            return null;
        }
        if(processTaskList.size()>1){
            List<Long> processTaskIds = processTaskList.stream().map(ProcessTask::getId).collect(Collectors.toList());
            ProcessTaskActor processTaskActor = processTaskActorMapper.selectList(
                    Wrappers.lambdaQuery(ProcessTaskActor.class)
                            .in(ProcessTaskActor::getProcessTaskId, processTaskIds)
            ).stream().filter(item->{
                return ObjectUtil.equals(LoginUserHolder.getUserId().toString(),item.getActorId());
            }).findAny().orElse(null);
            if(processTaskActor != null){
                return findById(processTaskActor.getProcessTaskId());
            }
        }
        return findById(processTaskList.get(0).getId());
    }



    @Override
    public List<MenuBadgeConfig> getBadgeConfigs() {
        // 查询当前用户的待办任务数量
        Long userId = LoginUserHolder.getUserId();
        Integer count = baseMapper.selectTodoCount(ProcessTaskStateEnum.DOING.getCode(), userId);

        List<MenuBadgeConfig> badgeConfigs = new ArrayList<>();

        // 如果有待办任务，则添加徽标配置
        if (count != null && count > 0) {
            MenuBadgeConfig config = new MenuBadgeConfig();
            config.setMenuCode("/wf/process-task/todo");
            config.setBadge(String.valueOf(count));
            config.setBadgeType("normal");
            config.setBadgeVariants("destructive"); // 使用红色标识紧急/重要任务
            badgeConfigs.add(config);
            // 子项存在，则父项也需要，工作流程
            MenuBadgeConfig parentConfig = new MenuBadgeConfig();
            parentConfig.setMenuCode("/wf/manager");
            parentConfig.setBadge("");
            parentConfig.setBadgeType("dot");
            parentConfig.setBadgeVariants("destructive"); // 使用红色标识紧急/重要任务
            badgeConfigs.add(parentConfig);
        } else {
            // 没有的话，要还原置空
            CollectionUtil.newArrayList("/wf/process-task/todo","/wf/manager")
                            .stream().forEach(menuCode -> {
                MenuBadgeConfig config = new MenuBadgeConfig();
                config.setMenuCode(menuCode);
                config.setBadge("");
                config.setBadgeType("normal");
                config.setBadgeVariants("");
                badgeConfigs.add(config);
            });
        }
        return badgeConfigs;
    }
}
