package com.mldong.modules.wf.engine.parser.impl;


import cn.hutool.core.convert.Convert;
import cn.hutool.core.lang.Dict;
import cn.hutool.core.util.ReflectUtil;
import com.mldong.exception.ServiceException;
import com.mldong.modules.wf.engine.model.NodeModel;
import com.mldong.modules.wf.engine.model.TaskModel;
import com.mldong.modules.wf.engine.model.logicflow.LfNode;
import com.mldong.modules.wf.engine.parser.AbstractNodeParser;
import com.mldong.modules.wf.enums.CountersignTypeEnum;
import com.mldong.modules.wf.enums.ProcessTaskPerformTypeEnum;
import com.mldong.modules.wf.enums.ProcessTaskTypeEnum;

/**
 *
 * 任务节点解析类
 * @author mldong
 * @date 2023/4/26
 */
public class TaskParser extends AbstractNodeParser {
    private static final String CANDIDATE_POSTS_KEY = "candidatePosts";
    private static final String CANDIDATE_DEPT_IDS_KEY = "candidateDeptIds";

    /**
     * 解析task节点特有属性
     * @param lfNode
     */
    @Override
    public void parseNode(LfNode lfNode) {
        TaskModel taskModel = (TaskModel)nodeModel;
        Dict properties = lfNode.getProperties();
        taskModel.setForm(properties.getStr(FORM_KEY));
        taskModel.setAssignee(properties.getStr(ASSIGNEE_KEY));
        taskModel.setAssignmentHandler(properties.getStr(ASSIGNMENT_HANDLE_KEY));
        // 节点级协办禁配（规范 02 §4.4，issues/252）：codeOf 折到 SECONDARY(1) 的输入形
        // （1／"1"／"协办"／"SECONDARY" 大小写不敏感）一律解析期报错——协办档只由运行期
        // processTask/aidant 派生（issues/253），节点级配置在 snaker 原义下是"流程悬挂"陷阱。
        // 其余不可识别值仍走 codeOf 既有静默回落主办，不扩成 fail-fast（issues/245 口径）。
        ProcessTaskTypeEnum taskType = ProcessTaskTypeEnum.codeOf(properties.get(TASK_TYPE_KEY));
        if (ProcessTaskTypeEnum.SECONDARY.equals(taskType)) {
            ServiceException.throwBiz(99999999,
                    "节点[" + taskModel.getName() + "]不允许配置协办任务类型（taskType=1）");
        }
        taskModel.setTaskType(taskType);
        taskModel.setPerformType(ProcessTaskPerformTypeEnum.codeOf(properties.get(PERFORM_TYPE_KEY)));
        taskModel.setReminderTime(properties.getStr(REMINDER_TIME_KEY));
        taskModel.setReminderRepeat(properties.getStr(REMINDER_REPEAT_KEY));
        taskModel.setExpireTime(properties.getStr(EXPIRE_TIME_KEY));
        taskModel.setAutoExecute(properties.getStr(AUTH_EXECUTE_KEY));
        taskModel.setCallback(properties.getStr(CALLBACK_KEY));
        // 退回发起人后的重提方式：缺省 NORMAL，非法值报配置错误
        taskModel.setReapplyMode(com.mldong.modules.wf.enums.ReapplyModeEnum.parse(
                properties.get(com.mldong.modules.wf.engine.core.ReapplySupport.PROP_REAPPLY_MODE), taskModel.getName()));
        // 后加签两开关（规范 02 §4.3）：缺省关／0＝不限，非法值解析期报配置错误，不得静默当缺省。
        // 声明成 TaskModel 字段后，下方"非模型字段的键镜像进 ext"那条腿不再收它们（双源就此断掉）。
        taskModel.setAllowAddSign(com.mldong.modules.wf.engine.core.AddSignSupport.parseAllow(
                properties.get(com.mldong.modules.wf.engine.core.AddSignSupport.PROP_ALLOW_ADD_SIGN), taskModel.getName()));
        taskModel.setAddSignMaxRounds(com.mldong.modules.wf.engine.core.AddSignSupport.parseMaxRounds(
                properties.get(com.mldong.modules.wf.engine.core.AddSignSupport.PROP_ADD_SIGN_MAX_ROUNDS), taskModel.getName()));
        // 已办撤回开关（issues/246）与动态会签开关（issues/247）：同一把 parseAllow 尺，
        // 非法值报属性名的配置错误；两者与 allowAddSign 的互斥/禁配在 ModelParser 解析期拦。
        taskModel.setAllowRecall(com.mldong.modules.wf.engine.core.AddSignSupport.parseAllow(
                properties.get(com.mldong.modules.wf.engine.core.RecallSupport.PROP_ALLOW_RECALL),
                taskModel.getName(), com.mldong.modules.wf.engine.core.RecallSupport.PROP_ALLOW_RECALL));
        taskModel.setDynamicCountersign(com.mldong.modules.wf.engine.core.AddSignSupport.parseAllow(
                properties.get(com.mldong.modules.wf.engine.core.DynamicCountersignSupport.PROP_DYNAMIC_COUNTERSIGN),
                taskModel.getName(), com.mldong.modules.wf.engine.core.DynamicCountersignSupport.PROP_DYNAMIC_COUNTERSIGN));
        // 解析候选人属性
        Object candidateUsers = properties.get(EXT_FIELD_CANDIDATE_USERS_KET);
        Object candidateGroups = properties.get(EXT_FIELD_CANDIDATE_GROUPS_KEY);
        taskModel.setCandidateUsersValue(candidateUsers);
        taskModel.setCandidateGroupsValue(candidateGroups);
        taskModel.setCandidateUsers(candidateUsers == null ? null : candidateUsers.toString());
        taskModel.setCandidateGroups(candidateGroups == null ? null : candidateGroups.toString());
        taskModel.setCandidateHandler(properties.getStr(EXT_FIELD_CANDIDATE_HANDLER_KEY));
        taskModel.setCandidatePosts(properties.get(CANDIDATE_POSTS_KEY));
        taskModel.setCandidateDeptIds(properties.get(CANDIDATE_DEPT_IDS_KEY));
        // 解析会签属性
        taskModel.setCountersignType(CountersignTypeEnum.codeOf(properties.getStr(EXT_FIELD_COUNTERSIGN_TYPE_KEY)));
        taskModel.setCountersignCompletionCondition(properties.getStr(EXT_FIELD_COUNTERSIGN_COMPLETION_CONDITION_KEY));
        // 自定义扩展属性
        Object field = properties.get(EXT_FIELD_KEY);
        if(field!=null) {
            Dict ext = Convert.convert(Dict.class, field);
            taskModel.setExt(ext);
            // 解析候选人属性
            candidateUsers = properties.get(EXT_FIELD_CANDIDATE_USERS_KET, ext.get(EXT_FIELD_CANDIDATE_USERS_KET));
            candidateGroups = properties.get(EXT_FIELD_CANDIDATE_GROUPS_KEY, ext.get(EXT_FIELD_CANDIDATE_GROUPS_KEY));
            taskModel.setCandidateUsersValue(candidateUsers);
            taskModel.setCandidateGroupsValue(candidateGroups);
            taskModel.setCandidateUsers(candidateUsers == null ? null : candidateUsers.toString());
            taskModel.setCandidateGroups(candidateGroups == null ? null : candidateGroups.toString());
            taskModel.setCandidateHandler(properties.get(EXT_FIELD_CANDIDATE_HANDLER_KEY,ext.getStr(EXT_FIELD_CANDIDATE_HANDLER_KEY)));
            taskModel.setCandidatePosts(properties.get(CANDIDATE_POSTS_KEY, ext.get(CANDIDATE_POSTS_KEY)));
            taskModel.setCandidateDeptIds(properties.get(CANDIDATE_DEPT_IDS_KEY, ext.get(CANDIDATE_DEPT_IDS_KEY)));
            // 解析会签属性
            taskModel.setCountersignType(CountersignTypeEnum.codeOf(properties.get(EXT_FIELD_COUNTERSIGN_TYPE_KEY,ext.getStr(EXT_FIELD_COUNTERSIGN_TYPE_KEY))));
            taskModel.setCountersignCompletionCondition(properties.get(EXT_FIELD_COUNTERSIGN_COMPLETION_CONDITION_KEY,ext.getStr(EXT_FIELD_COUNTERSIGN_COMPLETION_CONDITION_KEY)));
        } else {
            taskModel.setExt(Dict.create());
        }
        // 将其他properties添加到ext中
        properties.forEach((k,v)->{
            if(!ReflectUtil.hasField(TaskModel.class,k)){
                taskModel.getExt().set(k,v);
            }
        });
    }

    @Override
    public NodeModel newModel() {
        return new TaskModel();
    }
}
