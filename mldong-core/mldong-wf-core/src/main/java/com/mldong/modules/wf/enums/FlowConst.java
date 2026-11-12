package com.mldong.modules.wf.enums;
/**
 *
 * 流程常量
 * @author mldong
 * @date 2023/6/9
 */
public interface FlowConst {
    // 业务流程号
    String BUSINESS_NO = "BUSINESS_NO";
    // 超级管理员ID
    String ADMIN_ID = "flow.admin";
    // 自动执行ID
    String AUTO_ID = "flow.auto";
    String PROCESS_NAME_KEY = "name";
    String PROCESS_DISPLAY_NAME_KEY = "displayName";
    String PROCESS_TYPE = "type";
    // 流程定义id，key
    String PROCESS_DEFINE_ID_KEY = "processDefineId";
    // 流程设计id，key
    String PROCESS_DESIGN_ID_KEY = "processDesignId";
    // 流程任务id
    String PROCESS_TASK_ID_KEY = "processTaskId";
    // 流程实例id
    String PROCESS_INSTANCE_ID_KEY = "processInstanceId";
    // 表单数据前辍
    String FORM_DATA_PREFIX = "f_";
    // 任务表单数据前辍
    String TASK_FORM_DATA_PREFIX = "tf_";
    // 审批意见
    String APPROVAL_COMMENT = "tf_approvalComment";
    // 审批提交附件
    String APPROVAL_ATTACHMENT = "tf_approvalAttachment";
    // 下一节点执行人
    String NEXT_NODE_OPERATOR = "tf_nextNodeOperator";
    // 流程启动时的下一步节点执行人
    String PROCESS_START_NEXT_NODE_OPERATOR = "f_nextNodeOperator";
    // 抄送人
    String CC_ACTORS = "tf_ccActors";
    // 后加签：本次提交指定的**本节点**后继办理人（规范 04 · 后加签）
    String ADD_SIGN_OPERATORS = "tf_addSignOperators";
    // 后加签追加式账本（落已完成任务行变量，形状照 tf_transferHistory）
    String ADD_SIGN_HISTORY = "tf_addSignHistory";
    // 后加签轮次号键前缀（拼 _{节点名}）；不复用会签的 loopCounter（后者是退回复活时被剔的会签簿记）
    String ADD_SIGN_ROUND = "addSignRound";
    // 动态会签（征询模式）发起原因（选填，每条成员行自足，单行出证不回查主办行）
    String ADD_SIGN_REASON = "tf_addSignReason";
    // 已办撤回追加式账本（落被撤回的旧行变量，recalledTaskId 指向复活的新行）
    String RECALL_HISTORY = "tf_recallHistory";
    // 转办（issues/115）跨跳追加式账本：每一跳 append 一条
    // {submitType,fromActor,toActor,reason,time,operator}，只追加不覆盖——B 办结时 submitType 槽位
    // 会被 B 的办理动作覆盖，没有这本账多跳转办就只剩末跳、办结后转办事实整体消失
    String TRANSFER_HISTORY = "tf_transferHistory";
    // 转办单跳便捷键：末跳接手人（前端可省一次遍历，全量以 tf_transferHistory 为准）
    String TRANSFER_TO = "tf_transferTo";
    // 转办单跳便捷键：末跳原因（无值写 "" 不写 null）
    String TRANSFER_REASON = "tf_transferReason";
    // 动态协办（issues/253）追加式账本：落主办行变量，每次派生 append 一条
    // {round,fromActor,toActors,reason,time,operator}，只追加不覆盖；清场条目另带 abandoned:true
    String AIDANT_HISTORY = "tf_aidantHistory";
    // 动态协办派生原因（选填，每条协办行自足，单行出证不回查主办行）；不占 tf_approvalComment
    String AIDANT_REASON = "tf_aidantReason";
    // 动态协办等待闸开关（issues/253）：派生时盖在主办行变量上，缺省 false＝不等协办办结；
    // 多轮派生后一次的值生效，投影 ext.aidant.wait 同源
    String AIDANT_WAIT = "tf_aidantWait";
    // 已办撤回节点开关快照（issues/251）：办理时由引擎从 TaskModel 盖到本行变量，值＝办理时刻的
    // allowRecall 定义值；tf_ 前缀不进实例变量（不传播）。查询出口搬运成行顶层 allowRecall 供前端预判
    String ALLOW_RECALL = "tf_allowRecall";
    // 用户ID
    String USER_USER_ID = "u_userId";
    // 用户姓名
    String USER_REAL_NAME = "u_realName";
    // 用户所属部门ID
    String USER_DEPT_ID = "u_deptId";
    // 用户所属部门名称
    String USER_DEPT_NAME = "u_deptName";
    // 用户所属岗位id
    String USER_POST_ID = "u_postId";
    // 用户所属岗位名称
    String USER_POST_NAME = "u_postName";
    // 提交类型
    String SUBMIT_TYPE = "submitType";
    // 自动生成的标题
    String AUTO_GEN_TITLE = "autoGenTitle";
    // 节点名称
    String TASK_NAME = "taskName";
    // 是否第一个任务节点
    String IS_FIRST_TASK_NODE = "isFirstTaskNode";
    // 会签变量前辍
    String COUNTERSIGN_VARIABLE_PREFIX = "csv_";
    // 活跃的会签操作人数
    String NR_OF_ACTIVATE_INSTANCES = "nrOfActivateInstances";
    // 循环计数器，办理人在列表中的索引
    String LOOP_COUNTER = "loopCounter";
    // 会签总实例数
    String NR_OF_INSTANCES = "nrOfInstances";
    // 会签已完成实例数
    String NR_OF_COMPLETED_INSTANCES = "nrOfCompletedInstances";
    // 会签操作人列表
    String COUNTERSIGN_OPERATOR_LIST = "operatorList";
    // 会签类型 PARALLEL表示并行会签，SEQUENTIAL表示串行会签
    String COUNTERSIGN_TYPE = "countersignType";
    // 会签不同意标识
    String COUNTERSIGN_DISAGREE_FLAG = "countersignDisagreeFlag";
    String ACTOR_IDS_KEY = "actorIds";
    // 自定义节点默认返回值变量
    String CUSTOM_RETURN_VAL = "custom_return_val";
    // 启动参数中的抄送人
    String CC_ACTORS_START = "f_ccActors";
}
