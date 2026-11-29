package com.mldong.modules.wf.engine.model;

import cn.hutool.core.lang.Dict;
import com.mldong.modules.wf.engine.core.Execution;
import com.mldong.modules.wf.engine.handlers.impl.AddSignHandler;
import com.mldong.modules.wf.engine.handlers.impl.CountersignHandler;
import com.mldong.modules.wf.enums.ProcessTaskPerformTypeEnum;
import com.mldong.modules.wf.enums.ProcessTaskTypeEnum;
import com.mldong.modules.wf.enums.CountersignTypeEnum;
import lombok.Data;

@Data
public class TaskModel extends NodeModel {
    private String form; // 表单标识
    private String assignee; // 参与人
    private String assignmentHandler; // 参与人处理类
    private ProcessTaskTypeEnum taskType; // 任务类型(主办/协办)
    private ProcessTaskPerformTypeEnum performType; // 参与类型(普通参与/会签参与)
    private String reminderTime; // 提醒时间
    private String reminderRepeat; // 重复提醒间隔
    private String expireTime; // 期待任务完成时间变量key
    private String autoExecute; // 到期是否自动执行Y/N
    private String callback; // 自动执行回调类
    private Dict ext = Dict.create(); // 自定义扩展属性
    // 候选用户标识
    private String candidateUsers; // ext.getStr("candidateUsers");
    private Object candidateUsersValue;
    // 候选用户组标识
    private String candidateGroups; // ext.getStr("candidateGroups");
    private Object candidateGroupsValue;
    // 候选用户处理类字符串
    private String candidateHandler; // ext.getStr("candidateHandler");
    // 候选岗位编码（逗号串、集合或数组）
    private Object candidatePosts;
    // 候选部门 ID（逗号串、集合或数组）
    private Object candidateDeptIds;
    // 会签类型 PARALLEL表示并行会签，SEQUENTIAL表示串行会签
    private CountersignTypeEnum countersignType;
    // 会签完成条件
    /**
     * ● 全部完成：为空
     * ● 按数量通过：#nrOfCompletedInstances==n，这里表示n人完成任务，会签结束。
     * ● 按比例通过：#nrOfCompletedInstances/nrOfInstances==n，这里表示已完成会签数与总实例数达到一定比例时，会签结束
     * ● 一票通过：#nrOfCompletedInstances==1，这里表示1人完成任务，会签结束。
     * ● 一票否决：ONE_VOTE_VETO
     */
    private String countersignCompletionCondition;
    // 退回发起人后的重提方式；缺省 NORMAL
    private com.mldong.modules.wf.enums.ReapplyModeEnum reapplyMode;
    // 后加签开关；缺省 false（节点不可加签，行为与既有普通任务逐字一致）
    private boolean allowAddSign;
    // 后加签轮次上限；0＝不限（缺省）
    private int addSignMaxRounds;
    // 已办撤回开关（issues/246）；缺省 false＝关闭
    private boolean allowRecall;
    // 动态会签（征询模式）开关（issues/247）；缺省 false＝关闭（解析期与 allowAddSign 互斥）
    private boolean dynamicCountersign;

    public Object getCandidateUsersValue() {
        return candidateUsersValue != null ? candidateUsersValue : candidateUsers;
    }

    public Object getCandidateGroupsValue() {
        return candidateGroupsValue != null ? candidateGroupsValue : candidateGroups;
    }

    @Override
    public void exec(Execution execution) {
        // 执行任务节点自定义执行逻辑
        System.out.println(super.toString());
        if(ProcessTaskPerformTypeEnum.COUNTERSIGN.equals(performType)) {
            // 会签任务处理
            fire(new CountersignHandler(this),execution);
            if(execution.isMerged()) {
                runOutTransition(execution);
            }
        } else if (allowAddSign) {
            // 后加签档：推进闸交给 AddSignHandler 裁决（本次点人→同节点续建且不流转；
            // 没点人但本节点还有兄弟待办→不流转；两者皆否→放行出边）。
            fire(new AddSignHandler(this),execution);
            if(execution.isMerged()) {
                abandonAidantOnLeave(execution);
                runOutTransition(execution);
            }
        } else if (dynamicCountersign) {
            // 征询档（issues/247）：发起腿在引擎 tryDynamicCountersign（带 tf_addSignOperators
            // 的提交不办结主办行，到不了这里）；能走进执行闸的只有成员行办结与主办行收齐后的拍板
            // ——两者复用 AddSignHandler 推进闸：主办还 DOING ⇒ merged=false 节点不动；
            // 主办办结且成员清零 ⇒ 放行出边。
            fire(new AddSignHandler(this),execution);
            if(execution.isMerged()) {
                abandonAidantOnLeave(execution);
                runOutTransition(execution);
            }
        } else {
            abandonAidantOnLeave(execution);
            runOutTransition(execution);
        }
    }

    /**
     * 离开节点时清场未办结协办行（issues/253，规范 04「动态协办」）：{@code waitCompletion=false}
     * （缺省）时主办可随时办结推进，未办结协办行随废弃腿清场、账本记废弃，不留孤儿待办。
     *
     * <p>只在<b>真要离开本节点</b>（merged／普通档放行出边）时调用——串行会签/加签续建/征询未收齐
     * 那些"留在本节点"的分支不调，否则会把还在办的协办行提前废弃。会签档的清场由
     * {@code CountersignHandler} 合并块里的协办腿负责（先记账再废弃，顺序不能反）。
     * 幂等：已废弃行不再命中，重复调用不重复记账。</p>
     */
    private void abandonAidantOnLeave(Execution execution) {
        com.mldong.modules.wf.engine.core.AidantSupport.abandonPendingOnNode(
                execution.getEngine().processTaskService(), execution.getProcessInstanceId(),
                getName(), execution.getOperator());
    }
}
