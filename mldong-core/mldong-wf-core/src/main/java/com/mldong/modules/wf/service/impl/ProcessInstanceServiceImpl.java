package com.mldong.modules.wf.service.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.convert.Convert;
import cn.hutool.core.lang.Dict;
import cn.hutool.core.util.ObjectUtil;
import cn.hutool.core.util.ReflectUtil;
import cn.hutool.core.util.StrUtil;
import com.mldong.modules.wf.engine.util.WfExpressionUtil;
import cn.hutool.extra.spring.SpringUtil;
import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.baomidou.mybatisplus.extension.toolkit.SqlHelper;
import com.mldong.base.CommonPage;
import com.mldong.base.LabelValueVO;
import com.mldong.base.YesNoEnum;
import com.mldong.modules.wf.api.WfUserApi;
import com.mldong.modules.wf.dto.ProcessInstancePageParam;
import com.mldong.modules.wf.dto.ProcessInstanceParam;
import com.mldong.modules.wf.engine.DecisionHandler;
import com.mldong.modules.wf.engine.FlowEngine;
import com.mldong.modules.wf.engine.core.Execution;
import com.mldong.modules.wf.engine.core.ServiceContext;
import com.mldong.modules.wf.engine.handlers.impl.MergeBranchHandler;
import com.mldong.modules.wf.engine.model.*;
import com.mldong.modules.wf.engine.util.FlowUtil;
import com.mldong.modules.wf.entity.ProcessCcInstance;
import com.mldong.modules.wf.entity.ProcessDefine;
import com.mldong.modules.wf.entity.ProcessInstance;
import com.mldong.modules.wf.entity.ProcessTask;
import com.mldong.modules.wf.enums.CountersignTypeEnum;
import com.mldong.modules.wf.enums.FlowConst;
import com.mldong.modules.wf.enums.ProcessInstanceStateEnum;
import com.mldong.modules.wf.enums.ProcessSubmitTypeEnum;
import com.mldong.modules.wf.enums.ProcessTaskPerformTypeEnum;
import com.mldong.modules.wf.enums.ProcessTaskStateEnum;
import com.mldong.modules.wf.mapper.ProcessCcInstanceMapper;
import com.mldong.modules.wf.mapper.ProcessInstanceMapper;
import com.mldong.modules.wf.mapper.ProcessTaskMapper;
import com.mldong.modules.wf.service.ProcessDefineService;
import com.mldong.modules.wf.service.ProcessInstanceService;
import com.mldong.modules.wf.service.ProcessTaskService;
import com.mldong.modules.wf.vo.HighLightVO;
import com.mldong.modules.wf.vo.NodeProgressMemberVO;
import com.mldong.modules.wf.vo.NodeProgressVO;
import com.mldong.modules.wf.vo.ProcessInstanceVO;
import com.mldong.modules.wf.vo.ProcessTaskVO;
import com.mldong.web.LoginUserHolder;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

/**
 * <p>
 * 流程实例 服务实现类
 * </p>
 *
 * @author mldong
 * @since 2023-09-26
 */
@Service
@RequiredArgsConstructor
public class ProcessInstanceServiceImpl extends ServiceImpl<ProcessInstanceMapper, ProcessInstance> implements ProcessInstanceService {
    private final ProcessTaskMapper processTaskMapper;
    private final ProcessCcInstanceMapper processCcInstanceMapper;
    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean save(ProcessInstanceParam param) {
        param.setId(null);
        ProcessInstance processInstance = new ProcessInstance();
        BeanUtil.copyProperties(param, processInstance);
        return super.save(processInstance);
    }

    @Override
    public boolean update(ProcessInstanceParam param) {
        ProcessInstance processInstance = new ProcessInstance();
        BeanUtil.copyProperties(param, processInstance);
        return super.updateById(processInstance);
    }

    @Override
    public CommonPage<ProcessInstanceVO> page(ProcessInstancePageParam param) {
        if(StrUtil.isEmpty(param.getOrderBy())) {
            // 按id即时间倒序
            param.setOrderBy("t.id desc");
        }
        IPage<ProcessInstanceVO> page = param.buildMpPage();
        QueryWrapper queryWrapper = param.buildQueryWrapper();
        Long userId = LoginUserHolder.getUserId();
        if(YesNoEnum.YES.equals(param.getIsCC())) {
            // 我的抄送实例
            queryWrapper.exists("select * from wf_process_cc_instance cc where cc.process_instance_id=t.id and cc.actor_id="+userId);
        } else {
            // 当前用户发起的流程
            queryWrapper.eq("t.operator", userId);
        }
        List<ProcessInstanceVO> list = baseMapper.selectCustom(page, queryWrapper);
        page.setRecords(list);
        return CommonPage.toPage(page);
    }
    @Override
    public ProcessInstanceVO findById(Long id) {
        ProcessInstanceVO vo = baseMapper.findById(id);
        if(vo!=null) {
            vo.setJsonObject(SpringUtil.getBean(ProcessDefineService.class).getDefineJsonObject(vo.getProcessDefineId()));
            // 增加当前流程实例待办任务列表
            List<ProcessTask> processTaskList = SpringUtil.getBean(ProcessTaskService.class).getDoingTaskList(id, new String[]{});
            vo.setActiveTaskList(BeanUtil.copyToList(processTaskList, ProcessTaskVO.class));
        }
        return vo;
    }
    @Transactional(rollbackFor = Exception.class)
    @Override
    public void finishProcessInstance(Long processInstanceId) {
        ProcessInstance processInstance = new ProcessInstance();
        processInstance.setId(processInstanceId);
        processInstance.setState(ProcessInstanceStateEnum.FINISHED.getCode());
        baseMapper.updateById(processInstance);
    }

    @Override
    public void rejectProcessInstance(Long processInstanceId) {
        ProcessInstance processInstance = new ProcessInstance();
        processInstance.setId(processInstanceId);
        processInstance.setState(ProcessInstanceStateEnum.REJECT.getCode());
        baseMapper.updateById(processInstance);
    }

    @Override
    public ProcessInstance createProcessInstance(ProcessDefine processDefine, String operator, Dict args) {
        return createProcessInstance(processDefine, operator, args, null, null);
    }

    @Override
    public ProcessInstance createProcessInstance(ProcessDefine processDefine, String operator, Dict args, Long parentId, String parentNodeName) {
        ProcessInstance processInstance = new ProcessInstance();
        processInstance.setParentId(parentId);
        processInstance.setParentNodeName(parentNodeName);
        processInstance.setProcessDefineId(processDefine.getId());
        processInstance.setOperator(operator);
        processInstance.setState(ProcessInstanceStateEnum.DOING.getCode());
        // 业务流水号从流程变量中获取
        processInstance.setBusinessNo(args.getStr(FlowConst.BUSINESS_NO));
        // 追加用户信息到参数
        FlowUtil.addUserInfoToArgs(operator,args);
        // 追加自动构造标题
        FlowUtil.addAutoGenTitle(processDefine.getDisplayName(),args);
        processInstance.setVariable(JSONUtil.toJsonStr(args));
        ProcessModel processModel = SpringUtil.getBean(ProcessDefineService.class).processDefineToModel(processDefine);
        String expireTime = processModel.getExpireTime();
        if(StrUtil.isNotEmpty(expireTime)) {
            processInstance.setExpireTime(FlowUtil.processTime(expireTime,args));
        }
        saveProcessInstance(processInstance);
        return processInstance;
    }

    @Override
    public void addVariable(Long processDefineId, Dict args) {
        ProcessInstance processInstance = baseMapper.selectById(processDefineId);
        Dict newDict = Dict.create();
        newDict.putAll(JSONUtil.toBean(processInstance.getVariable(),Dict.class));
        newDict.putAll(args);
        ProcessInstance up = new ProcessInstance();
        up.setId(processDefineId);
        up.setVariable(JSONUtil.toJsonStr(newDict));
        baseMapper.updateById(up);
    }

    @Override
    public void removeVariable(Long processDefineId, String... keys) {
        ProcessInstance processInstance = baseMapper.selectById(processDefineId);
        Dict oldDict = JSONUtil.toBean(processInstance.getVariable(),Dict.class);
        for (int i = 0; i < keys.length; i++) {
            oldDict.remove(keys[i]);
        }
        ProcessInstance up = new ProcessInstance();
        up.setId(processDefineId);
        up.setVariable(JSONUtil.toJsonStr(oldDict));
        baseMapper.updateById(up);
    }

    @Override
    public void saveProcessInstance(ProcessInstance processInstance) {
        Date now = new Date();
        processInstance.setCreateTime(now);
        processInstance.setUpdateTime(now);
        baseMapper.insert(processInstance);
    }


    @Override
    public void interrupt(Long processInstanceId, String operator) {
        Date now = new Date();
        // 1. 将该流程实例产生的任务状态修改为终止
        ProcessTask processTask = new ProcessTask();
        processTask.setTaskState(ProcessTaskStateEnum.INTERRUPT.getCode());
        processTask.setUpdateTime(now);
        processTask.setUpdateUser(operator);
        processTaskMapper.update(processTask,
                Wrappers.lambdaUpdate(ProcessTask.class)
                        .eq(ProcessTask::getProcessInstanceId,processInstanceId)
                        .eq(ProcessTask::getTaskState, ProcessTaskStateEnum.DOING.getCode())
        );
        // 2. 将该流程实例状态修改为终止
        ProcessInstance processInstance = new ProcessInstance();
        processInstance.setState(ProcessInstanceStateEnum.INTERRUPT.getCode());
        processInstance.setUpdateTime(now);
        processInstance.setUpdateUser(operator);
        baseMapper.update(processInstance,
                Wrappers.lambdaUpdate(ProcessInstance.class)
                        .eq(ProcessInstance::getId,processInstanceId)
                        .eq(ProcessInstance::getState,ProcessInstanceStateEnum.DOING.getCode())
        );
    }

    @Override
    public void resume(Long processInstanceId, String operator) {
        Date now = new Date();
        ProcessInstance processInstance = baseMapper.selectById(processInstanceId);
        // 1. 更新流程实例状态为进行中
        processInstance.setUpdateTime(now);
        processInstance.setUpdateUser(operator);
        processInstance.setState(ProcessInstanceStateEnum.DOING.getCode());
        baseMapper.updateById(processInstance);
        // 2.被终止的任务状态修改为进行中
        ProcessTask processTask = new ProcessTask();
        processTask.setUpdateUser(operator);
        processTask.setUpdateTime(now);
        processTask.setTaskState(ProcessTaskStateEnum.DOING.getCode());
        processTaskMapper.update(processTask,
                Wrappers.lambdaQuery(ProcessTask.class)
                        .eq(ProcessTask::getProcessInstanceId,processInstance)
                        .eq(ProcessTask::getTaskState, ProcessTaskStateEnum.INTERRUPT.getCode()));
    }

    @Override
    public void pending(Long processInstanceId, String operator) {
        Date now = new Date();
        // 1. 将该流程实例产生的任务状态修改为挂起
        ProcessTask processTask = new ProcessTask();
        processTask.setTaskState(ProcessTaskStateEnum.PENDING.getCode());
        processTask.setUpdateTime(now);
        processTask.setUpdateUser(operator);
        processTaskMapper.update(processTask,
                Wrappers.lambdaUpdate(ProcessTask.class)
                        .eq(ProcessTask::getProcessInstanceId,processInstanceId)
                        .eq(ProcessTask::getTaskState, ProcessTaskStateEnum.DOING.getCode())
        );
        // 2. 将该流程实例状态修改为挂起
        ProcessInstance processInstance = new ProcessInstance();
        processInstance.setState(ProcessInstanceStateEnum.PENDING.getCode());
        processInstance.setUpdateTime(now);
        processInstance.setUpdateUser(operator);
        baseMapper.update(processInstance,
                Wrappers.lambdaUpdate(ProcessInstance.class)
                        .eq(ProcessInstance::getId,processInstanceId)
                        .eq(ProcessInstance::getState,ProcessInstanceStateEnum.DOING.getCode())
        );
    }

    @Override
    public void activate(Long processInstanceId, String operator) {
        Date now = new Date();
        ProcessInstance processInstance = baseMapper.selectById(processInstanceId);
        // 1. 更新流程实例状态为进行中
        processInstance.setUpdateTime(now);
        processInstance.setUpdateUser(operator);
        processInstance.setState(ProcessInstanceStateEnum.DOING.getCode());
        baseMapper.updateById(processInstance);
        // 2.被终止的任务状态修改为进行中
        ProcessTask processTask = new ProcessTask();
        processTask.setUpdateUser(operator);
        processTask.setUpdateTime(now);
        processTask.setTaskState(ProcessTaskStateEnum.DOING.getCode());
        processTaskMapper.update(processTask,
                Wrappers.lambdaQuery(ProcessTask.class)
                        .eq(ProcessTask::getProcessInstanceId,processInstance)
                        .eq(ProcessTask::getTaskState, ProcessTaskStateEnum.INTERRUPT.getCode()));
    }


    @Override
    public void updateProcessInstance(ProcessInstance processInstance) {
        processInstance.setUpdateTime(new Date());
        baseMapper.updateById(processInstance);
    }

    @Override
    public ProcessInstance getById(Long id) {
        return baseMapper.selectById(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Dict startAndExecute(Long processDefineId, Dict args) {
        Dict res = Dict.create();
        String operator = LoginUserHolder.getUserId().toString();
        FlowEngine flowEngine = SpringUtil.getBean(FlowEngine.class);
        ProcessInstance processInstance = flowEngine.startProcessInstanceById(processDefineId,operator,args);
        res.put(FlowConst.PROCESS_INSTANCE_ID_KEY, processInstance.getId());
        List<ProcessTask> processTaskList = flowEngine.processTaskService().getDoingTaskList(processInstance.getId(),new String[]{});
        // 取任务自动执行
        processTaskList.forEach(processTask -> {
            args.put(FlowConst.SUBMIT_TYPE, ProcessSubmitTypeEnum.APPLY.getCode());
            if(ObjectUtil.isNotEmpty(args.get(FlowConst.PROCESS_START_NEXT_NODE_OPERATOR))){
                args.put(FlowConst.NEXT_NODE_OPERATOR,args.get(FlowConst.PROCESS_START_NEXT_NODE_OPERATOR));
            }
            flowEngine.executeProcessTask(processTask.getId(),FlowConst.AUTO_ID,args);
        });
        return res;
    }

    @Override
    public HighLightVO highLight(Long processInstanceId) {
        HighLightVO vo = new HighLightVO();
        ProcessInstanceVO processInstance = findById(processInstanceId);
        FlowEngine flowEngine = SpringUtil.getBean(FlowEngine.class);
        if(processInstance!=null) {
            ProcessModel processModel = flowEngine.processDefineService().getProcessModel(processInstance.getProcessDefineId());
            // 拿到正在进行中的任务==>活跃节点
            List<ProcessTaskVO> processTaskList = processInstance.getActiveTaskList();
            // 拿到历史任务-按更新时间倒序
            List<ProcessTask> hisProcessTaskList = flowEngine.processTaskService().list(
                    Wrappers.lambdaQuery(ProcessTask.class)
                    .eq(ProcessTask::getProcessInstanceId,processInstanceId)
                    .orderByDesc(ProcessTask::getUpdateTime)
            );
            processTaskList.forEach(task -> {
                if (!vo.getActiveNodeNames().contains(task.getTaskName())) {
                    vo.getActiveNodeNames().add(task.getTaskName());
                    recursionModel(processModel.getStart(), processInstance, processTaskList,hisProcessTaskList, task.getTaskName(), vo);
                }
            });
            // 拿到非正常结束的流程实例状态值
            List<Integer> orderStatusList = Arrays.stream(ProcessInstanceStateEnum.values()).filter(item -> {
                return !item.equals(ProcessInstanceStateEnum.DOING) && !item.equals(ProcessInstanceStateEnum.FINISHED);
            }).map(item -> {
                return item.getCode();
            }).collect(Collectors.toList());
            // 非正常结束，需要进行特殊处理
            if (orderStatusList.contains(processInstance.getState())) {
                if(CollectionUtil.isNotEmpty(hisProcessTaskList)) {
                    // 列表是 orderByDesc(updateTime)，`size()-1` 取到的是**最早**那条，本档要的是
                    // "最后办理"那条 ⇒ 取 0；旧字面会让被撤回/拒绝/强终的实例只点亮前半截。
                    ProcessTask lastProcessTask = hisProcessTaskList.get(0);
                    NodeModel nodeModel = processModel.getNode(lastProcessTask.getTaskName());
                    recursionModel(processModel.getStart(), processInstance, processTaskList, hisProcessTaskList, nodeModel.getOutputs().get(0).getTo(), vo);
                }
            } else {
                List<EndModel> endModels = processModel.getModels(EndModel.class);
                if (endModels != null) {
                    endModels.forEach(endModel -> {
                        recursionModel(processModel.getStart(), processInstance, processTaskList, hisProcessTaskList,endModel.getName(), vo);
                    });
                }
            }
            // 节点成员进度（钉钉模式设计器成员回显）
            buildNodeProgress(processInstance, processTaskList, hisProcessTaskList, processModel, vo);
        }
        return vo;
    }

    /**
     * 组装节点成员进度 nodeProgress（钉钉模式设计器成员回显：✓已处理 / ▶当前轮到 / ·未处理）
     *
     * 算法与 jeeflow 三语言统一（issue 41）：
     * - 会签节点：实例变量 csv_{taskName}_operatorList 提供完整办理人列表（动态参与人无此变量则走分支3 fallback）
     *   - done：该节点下已完成任务（非 DOING/WITHDRAW/ABANDON）的办理人，逐人标记
     *   - active：进行中任务办理人首位（顺序会签即当前位）
     *   - type：流程定义节点属性 countersignType（引擎创建任务时 performType 未落任务表，取模型为准）
     * - 会签 fallback：csv 变量缺失的会签节点（旧实例/特殊路径），按任务 actor 表并集组装成员（对齐 jeeflow-java）
     * - 普通任务节点：进行中任务办理人首位 active；已完成任务办理人 done
     * - 动态参与人（角色/处理类）任务创建时已解析落 actor 表，上述分支天然覆盖；仅任务未创建或解析为空时无成员
     *
     * @param processInstance 流程实例（含 variable）
     * @param activeTaskList 进行中任务
     * @param hisTaskList 全量任务（含进行中，done 判断需过滤状态）
     * @param processModel 流程定义模型（取会签类型）
     * @param vo 结果
     */
    private void buildNodeProgress(ProcessInstance processInstance, List<ProcessTaskVO> activeTaskList,
                                   List<ProcessTask> hisTaskList, ProcessModel processModel, HighLightVO vo) {
        if (processInstance == null || vo.getNodeProgress() == null) return;
        Map<String, NodeProgressVO> nodeProgressMap = vo.getNodeProgress();
        WfUserApi wfUserApi = ServiceContext.find(WfUserApi.class);
        ProcessTaskService processTaskService = ServiceContext.find(ProcessTaskService.class);
        final Dict variables;
        if (StrUtil.isNotBlank(processInstance.getVariable())) {
            variables = JSONUtil.toBean(processInstance.getVariable(), Dict.class);
        } else {
            variables = Dict.create();
        }
        String csvPrefix = FlowConst.COUNTERSIGN_VARIABLE_PREFIX;
        // 1. 会签节点：csv_{taskName}_operatorList 提供完整办理人列表
        variables.keySet().stream()
                .filter(k -> k.startsWith(csvPrefix) && k.endsWith(FlowConst.COUNTERSIGN_OPERATOR_LIST))
                .forEach(k -> {
                    String taskName = k.substring(csvPrefix.length(), k.length() - FlowConst.COUNTERSIGN_OPERATOR_LIST.length() - 1);
                    List<String> operatorList = Convert.toList(String.class, variables.get(k));
                    if (CollectionUtil.isEmpty(operatorList)) return;
                    // 会签类型：优先流程定义节点属性，其次全局 csv_countersignType，缺省并行
                    String countersignType = resolveCountersignType(processModel, variables, csvPrefix, taskName);
                    // done：该节点已完成任务办理人并集；active：进行中任务办理人首位
                    Set<String> doneActors = collectTaskActors(processTaskService, hisTaskList, taskName, false);
                    Set<String> activeActors = new LinkedHashSet<>();
                    for (ProcessTaskVO t : activeTaskList) {
                        if (!taskName.equals(t.getTaskName())) continue;
                        activeActors.addAll(processTaskService.getTaskActors(t.getId()));
                    }
                    NodeProgressVO nodeProgress = new NodeProgressVO();
                    nodeProgress.setType(countersignType);
                    boolean activeMarked = false;
                    for (String actorId : operatorList) {
                        NodeProgressMemberVO member = new NodeProgressMemberVO();
                        member.setId(actorId);
                        member.setName(wfUserApi.getRealName(actorId));
                        member.setDone(doneActors.contains(actorId));
                        if (!activeMarked && activeActors.contains(actorId)) {
                            member.setActive(true);
                            activeMarked = true;
                        }
                        nodeProgress.getMembers().add(member);
                    }
                    nodeProgressMap.put(taskName, nodeProgress);
                });
        // 2. 会签 fallback：csv 变量缺失的会签节点，按任务 actor 表并集组装成员（对齐 jeeflow-java，覆盖旧实例/特殊路径）
        Map<String, List<ProcessTask>> csTaskGroup = new LinkedHashMap<>();
        for (ProcessTask task : hisTaskList) {
            NodeModel nodeModel = processModel.getNode(task.getTaskName());
            if (!(nodeModel instanceof TaskModel)) continue;
            if (!ProcessTaskPerformTypeEnum.COUNTERSIGN.equals(((TaskModel) nodeModel).getPerformType())) continue;
            csTaskGroup.computeIfAbsent(task.getTaskName(), k -> new ArrayList<>()).add(task);
        }
        csTaskGroup.forEach((taskName, tasks) -> {
            if (nodeProgressMap.containsKey(taskName)) return;
            // done 成员：已完成任务办理人并集（保序）
            Set<String> doneActors = collectTaskActors(processTaskService, tasks, taskName, false);
            Set<String> activeActors = collectTaskActors(processTaskService, tasks, taskName, true);
            String countersignType = resolveCountersignType(processModel, variables, csvPrefix, taskName);
            boolean sequential = CountersignTypeEnum.SEQUENTIAL.toString().equalsIgnoreCase(countersignType);
            Set<String> members = new LinkedHashSet<>(doneActors);
            if (sequential) {
                // 串行：仅当前轮到一人（进行中任务办理人首位），未轮到者无任务记录不可知
                if (!activeActors.isEmpty()) members.add(activeActors.iterator().next());
            } else {
                // 并行：每人一个进行中任务，全部纳入
                members.addAll(activeActors);
            }
            if (members.isEmpty()) return;
            NodeProgressVO nodeProgress = new NodeProgressVO();
            nodeProgress.setType(countersignType);
            boolean activeMarked = false;
            for (String actorId : members) {
                NodeProgressMemberVO member = new NodeProgressMemberVO();
                member.setId(actorId);
                member.setName(wfUserApi.getRealName(actorId));
                member.setDone(doneActors.contains(actorId));
                if (activeActors.contains(actorId) && (!sequential || !activeMarked)) {
                    member.setActive(true);
                    activeMarked = true;
                }
                nodeProgress.getMembers().add(member);
            }
            nodeProgressMap.put(taskName, nodeProgress);
        });
        // 3. 普通任务节点：进行中任务办理人首位 active；已完成任务办理人 done（跳过会签节点）
        for (ProcessTaskVO task : activeTaskList) {
            String taskName = task.getTaskName();
            if (nodeProgressMap.containsKey(taskName)) continue;
            List<String> actorIds = processTaskService.getTaskActors(task.getId());
            if (CollectionUtil.isEmpty(actorIds)) continue;
            NodeProgressVO np = nodeProgressMap.computeIfAbsent(taskName, k -> new NodeProgressVO());
            for (String actorId : actorIds) {
                NodeProgressMemberVO member = new NodeProgressMemberVO();
                member.setId(actorId);
                member.setName(wfUserApi.getRealName(actorId));
                member.setActive(true);
                np.getMembers().add(member);
            }
        }
        for (ProcessTask task : hisTaskList) {
            String taskName = task.getTaskName();
            if (nodeProgressMap.containsKey(taskName)) continue;
            if (ProcessTaskStateEnum.DOING.getCode().equals(task.getTaskState())
                    || ProcessTaskStateEnum.WITHDRAW.getCode().equals(task.getTaskState())
                    || ProcessTaskStateEnum.ABANDON.getCode().equals(task.getTaskState())) {
                continue;
            }
            List<String> actorIds = processTaskService.getTaskActors(task.getId());
            if (CollectionUtil.isEmpty(actorIds)) continue;
            NodeProgressVO np = nodeProgressMap.computeIfAbsent(taskName, k -> new NodeProgressVO());
            for (String actorId : actorIds) {
                // 去重：同一节点同一人只保留一条（已存在标记过的不再追加）
                boolean exists = np.getMembers().stream().anyMatch(m -> m.getId().equals(actorId));
                if (exists) continue;
                NodeProgressMemberVO member = new NodeProgressMemberVO();
                member.setId(actorId);
                member.setName(wfUserApi.getRealName(actorId));
                member.setDone(true);
                np.getMembers().add(member);
            }
        }
    }

    /**
     * 解析会签类型：优先流程定义节点属性 countersignType，其次全局 csv_countersignType，缺省并行
     */
    private String resolveCountersignType(ProcessModel processModel, Dict variables, String csvPrefix, String taskName) {
        NodeModel nodeModel = processModel != null ? processModel.getNode(taskName) : null;
        if (nodeModel instanceof TaskModel) {
            CountersignTypeEnum ct = ((TaskModel) nodeModel).getCountersignType();
            if (ct != null) return ct.toString();
        }
        String csType = variables.getStr(csvPrefix + FlowConst.COUNTERSIGN_TYPE);
        return StrUtil.isNotBlank(csType) ? csType : CountersignTypeEnum.PARALLEL.toString();
    }

    /**
     * 收集指定节点的任务办理人并集
     * @param processTaskService 任务服务
     * @param taskList 任务列表
     * @param taskName 节点名
     * @param onlyDoing 仅收集进行中任务（active 语义）
     */
    private Set<String> collectTaskActors(ProcessTaskService processTaskService, List<ProcessTask> taskList,
                                          String taskName, boolean onlyDoing) {
        Set<String> actors = new LinkedHashSet<>();
        if (CollectionUtil.isEmpty(taskList)) return actors;
        for (ProcessTask task : taskList) {
            if (!taskName.equals(task.getTaskName())) continue;
            if (onlyDoing) {
                if (!ProcessTaskStateEnum.DOING.getCode().equals(task.getTaskState())) continue;
            } else {
                if (ProcessTaskStateEnum.DOING.getCode().equals(task.getTaskState())
                        || ProcessTaskStateEnum.WITHDRAW.getCode().equals(task.getTaskState())
                        || ProcessTaskStateEnum.ABANDON.getCode().equals(task.getTaskState())) {
                    continue;
                }
            }
            actors.addAll(processTaskService.getTaskActors(task.getId()));
        }
        return actors;
    }

    @Override
    public List<ProcessTaskVO> approvalRecord(Long processInstanceId) {
        List<ProcessTask> processTaskList = processTaskMapper.selectList(
                Wrappers.lambdaQuery(ProcessTask.class)
                .eq(ProcessTask::getProcessInstanceId,processInstanceId)
                // issues/235 R94①：行集合＝实例全部任务行（不按状态过滤），与 jeeflow 八引擎同口径。
                // 此前 notIn 三态会把「转办后、办结前」那条 submitType=7 的行滤掉，前端看不到转办记录。
                // issues/154①：与 jeeflow 八栈并成 id ASC（雪花 id 单调，同秒并发插入时比 update_time 确定）
                .orderByAsc(ProcessTask::getId)
        );
        List<ProcessTaskVO> res = new ArrayList<>();
        processTaskList.forEach(processTask -> {
            ProcessTaskVO vo = BeanUtil.toBean(processTask,ProcessTaskVO.class);
            res.add(vo);
        });
        return res;
    }

    @Override
    public void withdraw(Long processInstanceId, String operator) {
        Date now = new Date();
        // 1. 将该流程实例状态修改为撤回
        ProcessInstance processInstance = new ProcessInstance();
        processInstance.setState(ProcessInstanceStateEnum.WITHDRAW.getCode());
        processInstance.setUpdateTime(now);
        processInstance.setUpdateUser(operator);
        int count = baseMapper.update(processInstance,
                Wrappers.lambdaUpdate(ProcessInstance.class)
                        .eq(ProcessInstance::getId,processInstanceId)
                        .eq(ProcessInstance::getState,ProcessInstanceStateEnum.DOING.getCode())
        );
        if(SqlHelper.retBool(count)) {
            // 2. 将该流程实例产生的任务状态修改为撤回
            ProcessTask processTask = new ProcessTask();
            processTask.setTaskState(ProcessTaskStateEnum.WITHDRAW.getCode());
            processTask.setUpdateTime(now);
            processTask.setUpdateUser(operator);
            // 撤回单要进撤回人的已办：doneList 按 t.operator 过滤——audit8 R109
            processTask.setOperator(operator);
            processTaskMapper.update(processTask,
                    Wrappers.lambdaUpdate(ProcessTask.class)
                            .eq(ProcessTask::getProcessInstanceId, processInstanceId)
                            .eq(ProcessTask::getTaskState,ProcessTaskStateEnum.DOING)
            );
        }
    }

    /**
     * 递归模型处理历史节点与历史边
     *
     * @param nodeModel    下一个节点
     * @param processInstance 历史实例
     * @param processTaskList 正在进行的任务
     * @param hisProcessTaskList 正在进行的任务
     * @param taskName     当前任务节点名称（递归停止标识）
     * @param vo           结果
     */
    private void recursionModel(NodeModel nodeModel, ProcessInstance processInstance, List<ProcessTaskVO> processTaskList,List<ProcessTask> hisProcessTaskList, String taskName, HighLightVO vo) {
        if (nodeModel.getName().equals(taskName)) {
            if (nodeModel instanceof EndModel) {
                vo.getHistoryNodeNames().add(nodeModel.getName());
            }
            return;
        }
        if (!vo.getHistoryNodeNames().contains(nodeModel.getName())) {
            vo.getHistoryNodeNames().add(nodeModel.getName());
            List<TransitionModel> outputs;
            if (nodeModel instanceof JoinModel) {
                // 合并节点
                boolean isMerged = MergeBranchHandler.isMerged(processInstance.getId(), nodeModel);
                if (!isMerged) {
                    // 未能合并，要把已加入历史的节点和边删除
                    vo.getHistoryNodeNames().remove(nodeModel.getName());
                    nodeModel.getInputs().forEach(input -> vo.getHistoryEdgeNames().remove(input.getName()));
                }
                outputs = isMerged ? nodeModel.getOutputs() : Collections.emptyList();
            } else if (nodeModel instanceof DecisionModel) {
                // issues/241：表达式结果与任务行佐证矛盾时以任务行为准（直返重提后实例变量已改）
                outputs = selectDecisionOutputs((DecisionModel) nodeModel, processInstance, processTaskList, hisProcessTaskList);
            } else {
                outputs = nodeModel.getOutputs();
            }
            for (TransitionModel transitionModel : outputs) {
                if (!vo.getHistoryEdgeNames().contains(transitionModel.getName())) {
                    vo.getHistoryEdgeNames().add(transitionModel.getName());
                    recursionModel(transitionModel.getTarget(), processInstance, processTaskList,hisProcessTaskList, taskName, vo);
                }
            }
        }
    }

    /**
     * issues/241：决策节点选边——先按表达式求值（旧口径），**当表达式给出的非空结果与任务行佐证
     * 相矛盾时，以任务行为准**；求值失败/零命中时保持既有降级面。
     *
     * 直返单（reapplyMode=RETURN_TO_SOURCE）重提后实例变量已按新值落库，来源节点之前的条件分支
     * 按契约不重算；按当前变量重放会选出没走过的分支，走过的分支在任务表里有行（活跃目标也算）。
     */
    private List<TransitionModel> selectDecisionOutputs(DecisionModel nodeModel, ProcessInstance processInstance,
                                                        List<ProcessTaskVO> processTaskList, List<ProcessTask> hisProcessTaskList) {
        // 默认取决策节点前面第一个节点为任务节点-待优化
        NodeModel defaultDecisionInputModel = nodeModel.getInputs().get(0).getSource();
        ProcessTask historyTask = hisProcessTaskList.stream().filter(hisTask ->
                defaultDecisionInputModel.getName().equals(hisTask.getTaskName())).findFirst().orElse(null);
        Map<String, Object> args = new HashMap<>();
        args.putAll(JSONUtil.parseObj(processInstance.getVariable()));
        if (historyTask != null) {
            args.putAll(JSONUtil.parseObj(historyTask.getVariable()));
        }
        List<TransitionModel> selected = new ArrayList<>();
        for (TransitionModel output : nodeModel.getOutputs()) {
            if (StrUtil.isNotEmpty(output.getExpr())) {
                if (Convert.toBool(WfExpressionUtil.eval(output.getExpr(), args))) {
                    selected.add(output);
                }
                continue;
            }
            String expr = nodeModel.getExpr();
            String handleClass = nodeModel.getHandleClass();
            if (StrUtil.isNotEmpty(expr)) {
                String nextNodeName = Convert.toStr(WfExpressionUtil.eval(expr, args));
                if (output.getTo().equals(nextNodeName)) selected.add(output);
            } else if (StrUtil.isNotEmpty(handleClass)) {
                DecisionHandler decisionHandler = ReflectUtil.newInstance(handleClass);
                Execution execution = new Execution();
                execution.setProcessInstanceId(processInstance.getId());
                execution.setProcessInstance(processInstance);
                execution.setNodeModel(nodeModel);
                execution.setArgs(BeanUtil.toBean(args, Dict.class));
                String nextNodeName = decisionHandler.decide(execution);
                if (output.getTo().equals(nextNodeName)) selected.add(output);
            }
        }
        if (selected.isEmpty()) return selected;
        for (TransitionModel output : selected) {
            if (isActiveNode(processTaskList, output.getTo()) || isHistoryTask(hisProcessTaskList, output.getTo())) {
                return selected; // 表达式与执行事实一致，维持原口径
            }
        }
        List<TransitionModel> activeHits = new ArrayList<>();
        List<TransitionModel> evidenced = new ArrayList<>();
        for (TransitionModel output : nodeModel.getOutputs()) {
            if (isActiveNode(processTaskList, output.getTo())) {
                activeHits.add(output);
            } else if (isHistoryTask(hisProcessTaskList, output.getTo())) {
                evidenced.add(output);
            }
        }
        if (!activeHits.isEmpty()) return activeHits;
        if (!evidenced.isEmpty()) return evidenced;
        return selected;
    }

    private static boolean isActiveNode(List<ProcessTaskVO> processTaskList, String nodeName) {
        for (ProcessTaskVO t : processTaskList) {
            if (nodeName.equals(t.getTaskName())) return true;
        }
        return false;
    }

    private static boolean isHistoryTask(List<ProcessTask> hisProcessTaskList, String nodeName) {
        for (ProcessTask t : hisProcessTaskList) {
            if (nodeName.equals(t.getTaskName())) return true;
        }
        return false;
    }

    @Override
    public void updateCountersignVariable(TaskModel taskModel, Execution execution, List<String> taskActors) {
        /**
         * ● nrOfActivateInstances：当前活动的实例数量，即还没有完成的实例数量
         * ● loopCounter ：循环计数器，办理人在列表中的索引
         * ● nrOfInstances：会签中总共的实例数
         * ● nrOfCompletedInstances：已经完成的实例数量
         * ● operatorList：会签办理人列表
         */
        String taskName = taskModel.getName();
        Long processInstanceId = execution.getProcessInstanceId();
        // 会签任务变量，csv_{taskName}_为前辍
        String prefix = FlowConst.COUNTERSIGN_VARIABLE_PREFIX +taskName+"_";
        Dict addVariable = Dict.create();
        // 更新会签总实例数，nrOfInstances
        addVariable.put(prefix+FlowConst.NR_OF_INSTANCES,taskActors.size());
        // 更新会签当前活动实例数，nrOfActivateInstances
        addVariable.put(prefix+FlowConst.NR_OF_ACTIVATE_INSTANCES, execution.getDoingTaskList().size());
        // 更新会签已完的实例数，nrOfCompletedInstances
        addVariable.put(prefix + FlowConst.NR_OF_COMPLETED_INSTANCES, execution.getArgs().get(prefix+FlowConst.NR_OF_COMPLETED_INSTANCES));
        // 更新会签操作人列表countersignOperatorList
        addVariable.put(prefix+FlowConst.COUNTERSIGN_OPERATOR_LIST,taskActors);
        ProcessInstanceService processInstanceService = SpringUtil.getBean(ProcessInstanceService.class);
        processInstanceService.addVariable(processInstanceId, addVariable);
    }

    @Override
    public void createCCInstance(Long processInstanceId, String creator, String... actorIds) {
        ProcessInstance processInstance = baseMapper.selectById(processInstanceId);
        if(processInstance==null) {
            return;
        }
        Date now = new Date();
        Arrays.stream(actorIds).filter(actorId->{
            return ObjectUtil.notEqual(actorId, processInstance.getOperator());
        }).forEach(actorId->{
            long count = processCcInstanceMapper.selectCount(
                    Wrappers.lambdaQuery(ProcessCcInstance.class)
                    .eq(ProcessCcInstance::getProcessInstanceId,processInstanceId)
                    .eq(ProcessCcInstance::getActorId,actorId)
            );
            if(count==0) {
                // 同一条流程实例下，同一个人，只允许有一条抄送
                ProcessCcInstance processCcInstance = new ProcessCcInstance();
                processCcInstance.setProcessInstanceId(processInstanceId);
                processCcInstance.setActorId(actorId);
                processCcInstance.setState(YesNoEnum.NO.getCode());
                processCcInstance.setCreateUser(creator);
                processCcInstance.setCreateTime(now);
                processCcInstance.setUpdateUser(creator);
                processCcInstance.setUpdateTime(now);
                processCcInstanceMapper.insert(processCcInstance);
            }
        });

    }

    @Override
    public void updateCCStatus(Long processInstanceId, String actorId) {
        ProcessCcInstance processCcInstance = new ProcessCcInstance();
        processCcInstance.setState(YesNoEnum.YES.getCode());
        processCcInstance.setUpdateTime(new Date());
        processCcInstance.setUpdateUser(actorId);
        processCcInstanceMapper.update(processCcInstance, Wrappers.<ProcessCcInstance>lambdaQuery()
                .eq(ProcessCcInstance::getProcessInstanceId,processInstanceId)
                .eq(ProcessCcInstance::getActorId,actorId));
    }

    @Override
    public CommonPage<ProcessInstanceVO> ccInstancePage(ProcessInstancePageParam param) {
        param.setIsCC(YesNoEnum.YES);
        return page(param);
    }

    @Override
    public List<LabelValueVO> getAssigneeTextData(Long processInstanceId, Boolean includeNodeName) {
        List<ProcessTask> hisProcessTaskList = processTaskMapper.selectList(
                Wrappers.lambdaQuery(ProcessTask.class)
                        .eq(ProcessTask::getProcessInstanceId,processInstanceId)
                        .notIn(ProcessTask::getTaskState,ProcessTaskStateEnum.DOING,ProcessTaskStateEnum.WITHDRAW,ProcessTaskStateEnum.ABANDON)
                        .orderByAsc(ProcessTask::getUpdateTime)
        );
        if(CollectionUtil.isEmpty(hisProcessTaskList)) return Collections.emptyList();
        // 历史任务：使用 LinkedHashMap 保持顺序并去重
        Map<String, Set<String>> hisTaskToUniqueActors = new LinkedHashMap<>();
        for (ProcessTask task : hisProcessTaskList) {
            String taskName = task.getTaskName();
            Dict dict = JSONUtil.toBean(task.getVariable(), Dict.class);
            String realName = dict.getStr(FlowConst.USER_REAL_NAME);
            if(Boolean.TRUE.equals(includeNodeName)){
                realName = StrUtil.format("{}\n({})", task.getDisplayName(), realName);
            }
            // 初始化或获取当前taskName对应的Set
            hisTaskToUniqueActors.computeIfAbsent(taskName, k -> new LinkedHashSet<>()).add(realName);
        }
        // 处理正在进行节点
        List<ProcessTask> doingProcessTaskList = processTaskMapper.selectList(
                Wrappers.lambdaQuery(ProcessTask.class)
                        .eq(ProcessTask::getProcessInstanceId,processInstanceId)
                        .eq(ProcessTask::getTaskState,ProcessTaskStateEnum.DOING)
        );
        // 正在进行中的任务：使用 LinkedHashMap 保持顺序并去重
        Map<String, Set<String>> taskToUniqueActors = new LinkedHashMap<>();
        ProcessTaskService processTaskService = ServiceContext.find(ProcessTaskService.class);
        WfUserApi wfUserApi = ServiceContext.find(WfUserApi.class);
        for (ProcessTask task : doingProcessTaskList) {
            String taskName = task.getTaskName();
            List<String> realNameList = new ArrayList<>();
            List<String> actorIds = processTaskService.getTaskActors(task.getId());
            actorIds.forEach(actorId->{
                String realName = wfUserApi.getRealName(actorId);
                if(StrUtil.isNotEmpty(realName)) {
                    realNameList.add(realName);
                }
            });
            String realNames = realNameList.stream().distinct().collect(Collectors.joining(","));
            if(Boolean.TRUE.equals(includeNodeName)){
                realNames = StrUtil.format("{}\n({})", task.getDisplayName(), realNames);
            }
            // 初始化或获取当前taskName对应的Set
            taskToUniqueActors.computeIfAbsent(taskName, k -> new LinkedHashSet<>()).add(realNames);
        }
        // 追加到his中，重复key则覆盖
        hisTaskToUniqueActors.putAll(taskToUniqueActors);
        // 转换为LabelValueVO列表
        List<LabelValueVO> result = hisTaskToUniqueActors.entrySet().stream()
                .map(entry -> {
                    // 使用StrUtil.join来避免空指针异常，当集合为空时返回空字符串
                    String actorsJoined = StrUtil.join( ",", entry.getValue());
                    return LabelValueVO.builder().value(entry.getKey()).label(actorsJoined).build();
                })
                .collect(Collectors.toList());
        return result;
    }
}
