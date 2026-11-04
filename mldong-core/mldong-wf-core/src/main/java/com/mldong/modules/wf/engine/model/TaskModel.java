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
    // 候选用户组标识
    private String candidateGroups; // ext.getStr("candidateGroups");
    // 候选用户处理类字符串
    private String candidateHandler; // ext.getStr("candidateHandler");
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
                runOutTransition(execution);
            }
        } else if (dynamicCountersign) {
            // 征询档（issues/247）：发起腿在引擎 tryDynamicCountersign（带 tf_addSignOperators
            // 的提交不办结主办行，到不了这里）；能走进执行闸的只有成员行办结与主办行收齐后的拍板
            // ——两者复用 AddSignHandler 推进闸：主办还 DOING ⇒ merged=false 节点不动；
            // 主办办结且成员清零 ⇒ 放行出边。
            fire(new AddSignHandler(this),execution);
            if(execution.isMerged()) {
                runOutTransition(execution);
            }
        } else {
            runOutTransition(execution);
        }
    }
}
