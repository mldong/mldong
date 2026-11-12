package com.mldong.modules.wf.enums;

import com.mldong.annotation.DictEnum;
import com.mldong.base.CodedEnum;

/**
 * @author mldong
 * @date 2023/12/5
 */
@DictEnum(key = "wf_process_event_type_enum", name = "流程事件类型")
public enum ProcessEventTypeEnum implements CodedEnum {
    PROCESS_INSTANCE_START(1,"流程实例开始事件"),
    PROCESS_INSTANCE_END(2, "流程实例结束事件"),
    PROCESS_TASK_START(3, "流程任务开始事件"),
    // issues/140：内置版码位从 4 挪到 11。内置版与 jeeflow 两套引擎的号段此前在 4 正面撞号——
    // 这里的 4 是"任务结束(活码)"，而 jeeflow/spec 11 的 A 套里 4 = CC_CREATE（抄送创建，
    // PHP v1.3.8 起、java/go/python/node/php/rust/moon/csharp 同套已发布）。一个进程内同时挂两套
    // 监听器时（业务既跑内置版又跑 jeeflow 集成），码 4 会被两边的监听器互相接走。
    // 挪到 10 时以为落进了 spec 11 的"10+ 扩展预留段"，但 jeeflow issues/246（2026-11-04 发版）
    // 又把 TASK_RECALL 定成了 10 ⇒ 二次撞号，issues/140 的故障模式原样复发。本次再挪到 11，
    // 并给内置版自己的 TASK_RECALL 发 12（jeeflow 的 TASK_RECALL=10 仍归 jeeflow）。
    // ⚠️ 号段只影响本枚举的 code 值：监听器（WfMessageProcessEventListener /
    // SchedulerProcessEventListener）按枚举常量分派、不比较数字，字典 wf_process_event_type_enum
    // 是 @DictEnum 代码注册（交付库 SQL 里零行），故不需要数据迁移。
    PROCESS_TASK_END(11, "流程任务结束事件"),
    // issues/246：已办撤回（复活行的待办另走码 11 流程任务结束事件／新待办的码 3 任务开始事件）
    TASK_RECALL(12, "已办任务撤回事件"),
    // issues/115：转办（摘原办理人＋换新参与人，同一任务行不新建 ⇒ 不伴随码 3）。
    // 号段照上面 issues/140 的惯例续到 13：jeeflow/spec 11 的 TASK_TRANSFER=7 归 jeeflow，
    // 内置版不用 7（内置 1-9 段整段让给 jeeflow A 套，避免一个进程内挂两套监听器时互相接走）。
    // 转办不新建任务行，故与码 11/12 一样只影响本枚举 code 值：监听器按枚举常量分派、
    // 字典 wf_process_event_type_enum 是 @DictEnum 代码注册，不需要数据迁移。
    TASK_TRANSFER(13, "转办事件"),
    ;
    private final Integer code;

    private final String message;


    ProcessEventTypeEnum(Integer code, String message) {
        this.code = code;
        this.message = message;
    }

    public Integer getCode() {
        return code;
    }

    public String getMessage() {
        return message;
    }
}
